package com.aurora.launcher;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.view.View;
import android.widget.ImageView;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

/** Wallpaper-backed optics. Existing lens geometry derives from
 * Kyant / OpenLiquidLauncher (Apache-2.0). New material profiles, cached
 * diffusion, C2 edge taper and directional highlights use original code. */
final class LiquidSurface extends Drawable {
    private static final WeakHashMap<Activity,WeakReference<ImageView>> BACKDROPS=new WeakHashMap<>();
    static void register(Activity activity,ImageView wallpaper){BACKDROPS.put(activity,new WeakReference<>(wallpaper));}

    private final Context context;
    private final WeakReference<View> fixedHost;
    private final WeakReference<ImageView> fixedBackdrop;
    private final Drawable fallback;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint highlight=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix mapping=new Matrix(),inverse=new Matrix();
    private final Matrix hostMatrix=new Matrix(),wallMatrix=new Matrix(),relative=new Matrix();
    private final float[] sample=new float[2];
    private final RectF box=new RectF(),border=new RectF();
    private final int[] a=new int[2],b=new int[2];
    private final float radius,density;
    private final int tint,strength,quality,mode,reflection,angle,wallpaperDim;
    private final float blur,height,amount,vibrancy,chroma;
    /** 0 padrão, 1 dock (mais leve), 2 menus (mais contraste), 3 bloqueio, 4 controles. Ver GlassKit. */
    private final int profile;
    private ColorFilter saturation;
    private final boolean adaptive,photon,lumen;
    private final float fresnel,progressive;
    private WallpaperTone tone;
    private Bitmap bitmap,texture;
    private BitmapShader lens;
    private Shader refraction,edge,sheen,body;
    private boolean shaderFailed,textureFrosted,suppressRim;
    private final Matrix lastPose = new Matrix(), lightMatrix = new Matrix();
    private GlassMotion motion;
    private final boolean directional;
    private float lightShift,touchShift,specularTouch,touchLocalX,touchLocalY;
    private final Veil veil=new Veil(),scrim=new Veil();
    /** Nível adaptativo de qualidade (GlassTuning): 1..4. */
    private final int tuneLevel;
    private final float tuneBand;
    /** Especular reativo ao toque (aumento de brilho quando o dedo está sobre o vidro). */
    private final float touchBoost;

    /** Gradiente radial elíptico em cache: centro quase limpo, borda com mais corpo. */
    private static final class Veil {
        private Shader shader;
        private int rgb,center,edge;
        private float w,h;
        private final Matrix fit=new Matrix();
        Shader get(RectF box,int rgb,int center,int edge){
            if(shader!=null&&rgb==this.rgb&&center==this.center&&edge==this.edge&&w==box.width()&&h==box.height())return shader;
            this.rgb=rgb;this.center=center;this.edge=edge;w=box.width();h=box.height();
            float r=Math.max(1f,Math.max(w,h)*.5f);
            shader=new RadialGradient(box.centerX(),box.centerY(),r,
                    new int[]{(Math.max(0,Math.min(255,center))<<24)|rgb,(Math.max(0,Math.min(255,center))<<24)|rgb,(Math.max(0,Math.min(255,edge))<<24)|rgb},new float[]{0f,.42f,1f},Shader.TileMode.CLAMP);
            fit.setScale(w/(2f*r),h/(2f*r),box.centerX(),box.centerY());
            shader.setLocalMatrix(fit);
            return shader;
        }
        void reset(){shader=null;}
    }
    private float cornerFraction;
    private int alpha=255;

    static Drawable material(Context context,float radius,int tone,int strength){
        return new LiquidSurface(context,null,null,radius,tone,strength,null,0);
    }

    static Drawable material(Context context,float radius,int tone,int strength,int profile){
        return new LiquidSurface(context,null,null,radius,tone,strength,null,profile);
    }

    static void attach(View host,ImageView wallpaper,int radius,int tone,int strength,boolean interactive){
        attach(host,wallpaper,radius,tone,strength,interactive,0);
    }

    static void attach(View host,ImageView wallpaper,int radius,int tone,int strength,boolean interactive,int profile){
        Drawable glass=new LiquidSurface(host.getContext(),host,wallpaper,radius,tone,strength,null,profile);
        host.setBackground(interactive?new RippleDrawable(ColorStateList.valueOf(0x25ffffff),glass,
                AuraPalette.solid(host.getContext(),Color.WHITE,radius)):glass);
    }

    void dockShape(float fraction) {
        suppressRim = true;
        cornerFraction = fraction;
    }

    private float corner() {
        float shortEdge = Math.min(box.width(), box.height());
        return cornerFraction > 0 ? shortEdge * cornerFraction : Math.min(radius, shortEdge * .5f);
    }

    static void preview(View host,ImageView wallpaper,int radius,int tone,int strength,java.util.Map<String,Integer> values,java.util.Map<String,Boolean> flags){
        host.setBackground(new LiquidSurface(host.getContext(),host,wallpaper,radius,tone,strength,new Draft(values,flags),0));
    }

    private static final class Draft{
        final java.util.Map<String,Integer> values;
        final java.util.Map<String,Boolean> flags;
        Draft(java.util.Map<String,Integer> values,java.util.Map<String,Boolean> flags){this.values=values;this.flags=flags;}
    }
    private static int choose(SharedPreferences prefs,Draft draft,String key,int initial,int min,int max){
        int value=draft!=null&&draft.values.containsKey(key)?draft.values.get(key):prefs.getInt(key,initial);
        return Math.max(min,Math.min(max,value));
    }
    private static boolean flag(SharedPreferences prefs,Draft draft,String key,boolean initial){
        return draft!=null&&draft.flags.containsKey(key)?draft.flags.get(key):prefs.getBoolean(key,initial);
    }
    private LiquidSurface(Context context,View host,ImageView backdrop,float radiusDp,int color,int strength,Draft draft,int profile){
        this.profile=profile;
        this.context=context;fixedHost=new WeakReference<>(host);fixedBackdrop=new WeakReference<>(backdrop);
        density=context.getResources().getDisplayMetrics().density;
        SharedPreferences prefs=context.getSharedPreferences("aurora",0);
        mode=flag(prefs,draft,"reduceTransparency",false)?GlassAppearance.OPAQUE:choose(prefs,draft,"glassMode",0,0,3);
        quality=choose(prefs,draft,"liquidQuality",4,0,4);
        // Nível adaptativo: classe do dispositivo (RAM) respeitando o teto do usuário,
        // com degradação em economia de energia. Nunca desliga o vidro no nível mínimo.
        ActivityManager activityManager=context.getSystemService(ActivityManager.class);
        float totalRamGb=4f;
        if(activityManager!=null){
            ActivityManager.MemoryInfo memory=new ActivityManager.MemoryInfo();
            activityManager.getMemoryInfo(memory);
            totalRamGb=memory.totalMem/(1024f*1024f*1024f);
        }
        tuneLevel=GlassTuning.adjust(GlassTuning.forDevice(totalRamGb,quality),GlassAppearance.lowPower(context),false);
        float chosenBlur=choose(prefs,draft,"liquidBlur",4,0,16);
        float profileBlur=profile==2?Math.max(chosenBlur,8):profile==3||profile==4?Math.max(chosenBlur,6):profile==1?Math.min(chosenBlur,5):chosenBlur;
        blur=GlassTuning.blurFor(profileBlur,tuneLevel);
        height=choose(prefs,draft,"liquidHeight",16,2,30);
        amount=GlassTuning.refractionFor(choose(prefs,draft,"liquidRefraction",30,0,40),tuneLevel);
        adaptive=flag(prefs,draft,"glassAdaptive",true);
        lumen=flag(prefs,draft,"lumenOptics",true);
        photon=flag(prefs,draft,"photonOptics",true);
        fresnel=choose(prefs,draft,"photonFresnel",45,0,100)/100f;
        progressive=choose(prefs,draft,"photonProgressive",70,0,100)/100f;
        vibrancy=profile == GlassKit.LIBRARY ? 1f : choose(prefs,draft,"glassVibrancy",145,70,190)/100f;
        chroma=GlassTuning.chromaFor(choose(prefs,draft,"glassChroma",8,0,20)/100f,tuneLevel);
        tuneBand=GlassTuning.bandFor(height,tuneLevel);
        directional = !flag(prefs,draft,"reduceMotion",false)
                && android.animation.ValueAnimator.areAnimatorsEnabled() && !GlassAppearance.lowPower(context);
        reflection=choose(prefs,draft,"glassReflection",65,0,100);
        angle=choose(prefs,draft,"glassLightAngle",135,0,360);
        // Reflexo especular aumenta enquanto o dedo pressiona o vidro (feedback reativo),
        // com intensidade menor nos perfis leves (dock) e maior nos de controle/menu.
        touchBoost=profile==GlassKit.LIBRARY?0f:profile==1?.10f:profile==2||profile==4?.22f:.16f;
        wallpaperDim=StyleValues.value(prefs,"wallpaperDim",0,0,60);
        float corner=mode==GlassAppearance.FROST?Math.min(radiusDp,26):mode==GlassAppearance.HUD?Math.min(radiusDp,12):radiusDp;
        radius=density*corner;tint=profile == GlassKit.LIBRARY ? color : GlassAppearance.tone(mode,color);this.strength=Math.max(0,Math.min(100,strength));
        fallback=mode==GlassAppearance.OPAQUE?AuraPalette.solid(context,GlassAppearance.opaqueColor(tint),corner)
                :AuraPalette.glass(context,corner,tint,strength);
    }

    private static Activity owner(Context ctx){
        while(ctx instanceof ContextWrapper){
            if(ctx instanceof Activity)return (Activity)ctx;
            Context next=((ContextWrapper)ctx).getBaseContext();if(next==ctx)break;ctx=next;
        }
        return null;
    }
    private View host(){
        View v=fixedHost.get();if(v!=null)return v;
        Drawable.Callback callback=getCallback();
        for(int depth=0;depth<5&&callback instanceof Drawable;depth++)callback=((Drawable)callback).getCallback();
        return callback instanceof View?(View)callback:null;
    }
    private ImageView backdrop(){
        ImageView v=fixedBackdrop.get();if(v!=null)return v;
        WeakReference<ImageView> ref=BACKDROPS.get(owner(context));
        return ref==null?null:ref.get();
    }

    @Override protected void onBoundsChange(Rect bounds){
        veil.reset();scrim.reset();
        fallback.setBounds(bounds);box.set(bounds);
        if(box.isEmpty())return;
        float theta=(float)Math.toRadians(angle);
        float rx=-(float)Math.cos(theta),ry=(float)Math.sin(theta);
        float cx=box.centerX(),cy=box.centerY();
        float distance=Math.max(box.width(),box.height())*.52f;
        int bias=mode==GlassAppearance.HUD?0xffe7ac68:0xffe8f8ff;
        boolean neutral = profile == GlassKit.LIBRARY;
        edge=new LinearGradient(cx-rx*distance,cy-ry*distance,cx+rx*distance,cy+ry*distance,
                neutral ? new int[]{0xfaffffff,0x44ffffff,0x12ffffff,0x99ffffff} : new int[]{bias,0x29e6ffff,0x107dabc2,profile==0?0x90dedbff:0x62dedbff},
                new float[]{0,.27f,.76f,1},Shader.TileMode.CLAMP);
        sheen=new LinearGradient(box.left,box.top,box.left,box.bottom,
                neutral ? new int[]{0x29ffffff,0x06ffffff,0x00ffffff,0x13ffffff} : new int[]{0x45efffff,0x08f4ffff,0x00ffffff,0x12d8dcff},
                new float[]{0,.095f,.47f,1},Shader.TileMode.CLAMP);
        int alphaBody=Math.min(190,54+Math.round(strength*1.1f));
        alphaBody=Math.round(alphaBody*(profile==1?.6f:profile==2?1.2f:1f));
        body=neutral ? new LinearGradient(box.left,box.top,box.left,box.bottom,0x35ffffff,0x32000000,Shader.TileMode.CLAMP) : new LinearGradient(box.left,box.top,box.left,box.bottom,
                (alphaBody<<24)|(WallpaperTone.mix(tint,0xffcfe3ff,.18f)&0xffffff),
                (Math.min(255,alphaBody+22)<<24)|(WallpaperTone.mix(tint,0xff060b16,.35f)&0xffffff),Shader.TileMode.CLAMP);
    }

    /** Vidro sem papel de parede por trás (janelas, folhas): corpo translúcido, brilho e borda de luz. */
    private void synthetic(Canvas canvas){
        if(box.isEmpty())return;
        if(mode==GlassAppearance.OPAQUE||body==null){fallback.draw(canvas);return;}
        float corner=corner();
        paint.setColorFilter(null);paint.setStyle(Paint.Style.FILL);paint.setShader(body);paint.setAlpha(alpha);
        canvas.drawRoundRect(box,corner,corner,paint);
        paint.setShader(null);
        rim(canvas,corner);
    }

    /** Brilho de vidro, brilho interno e borda fina com a luz concentrada de um lado.
     * Sob o dedo, um especular radial cresce no ponto de contato e reforça a borda. */
    private void rim(Canvas canvas,float corner){
        if(suppressRim||(reflection<=0&&!(specularTouch>.02f&&touchBoost>0))||edge==null)return;
        float amountRim=reflection<=0?0f:Math.min(1f,reflection/100f*(1f+specularTouch*touchBoost));
        if(amountRim>0){
            highlight.setStyle(Paint.Style.FILL);highlight.setShader(sheen);
            highlight.setAlpha(Math.round(alpha*amountRim));
            canvas.drawRoundRect(box,corner,corner,highlight);
            border.set(box);border.inset(1.6f*density,1.6f*density);
            if(!border.isEmpty()){
                highlight.setShader(edge);highlight.setStyle(Paint.Style.STROKE);highlight.setStrokeWidth(1.6f*density);
                highlight.setAlpha(Math.round(alpha*amountRim*.26f));
                canvas.drawRoundRect(border,Math.max(0,corner-1.6f*density),Math.max(0,corner-1.6f*density),highlight);
            }
            highlight.setStyle(Paint.Style.STROKE);
            highlight.setStrokeWidth(Math.max(1,.9f*density));highlight.setShader(edge);
            highlight.setAlpha(Math.round(alpha*amountRim*(mode==GlassAppearance.FROST?.6f:1f)));
            border.set(box);border.inset(.55f*density,.55f*density);
            if(!border.isEmpty())canvas.drawRoundRect(border,Math.max(0,corner-.55f*density),Math.max(0,corner-.55f*density),highlight);
        }
        if(specularTouch>.02f&&touchBoost>0){
            // Especular radial no ponto de contato: luz quente e curta, como vidro polido
            // comprimido pelo dedo. O raio acompanha o tamanho da superfície.
            float radius=Math.max(box.width(),box.height())*.55f;
            highlight.setShader(new RadialGradient(touchLocalX,touchLocalY,radius,
                    new int[]{(Math.round(120*specularTouch)<<24)|0xfff6fbff,
                            (Math.round(46*specularTouch)<<24)|0xffcfe8ff,0},
                    new float[]{0f,.55f,1f},Shader.TileMode.CLAMP));
            highlight.setStyle(Paint.Style.FILL);
            highlight.setAlpha(alpha);
            canvas.drawRoundRect(box,corner,corner,highlight);
        }
    }

    /** Relative transforms also change when a scrolling ancestor reuses the child's display list. */
    boolean refreshPose(GlassMotion source, View root) {
        View host = host();
        ImageView wall = backdrop();
        if (host == null || wall == null || motion != source || host.getRootView() != root) return false;
        if (host.isShown() && samplePose(host, wall)) host.invalidate();
        return true;
    }

    private boolean samplePose(View host, ImageView wall) {
        if (Build.VERSION.SDK_INT >= 29) {
            screenMatrix(host,hostMatrix,a);
            screenMatrix(wall,wallMatrix,b);
            if (hostMatrix.invert(inverse)) relative.setConcat(inverse,wallMatrix);
            else relative.setTranslate(b[0]-a[0],b[1]-a[1]);
        } else {
            host.getLocationOnScreen(a);
            wall.getLocationOnScreen(b);
            relative.setTranslate(b[0]-a[0],b[1]-a[1]);
        }
        float positional = 0, touchTarget = 0;
        if (directional && reflection > 0) {
            float w = Math.max(1, wall.getWidth()), h = Math.max(1, wall.getHeight());
            float x = (a[0] - b[0] + box.centerX()) / w - .5f;
            float y = (a[1] - b[1] + box.centerY()) / h - .5f;
            positional = clamp(x) * 36f + clamp(y) * 60f;
            if (motion != null && motion.touching) {
                sample[0] = motion.touchX - a[0];
                sample[1] = motion.touchY - a[1];
                if (Build.VERSION.SDK_INT >= 29 && hostMatrix.invert(inverse)) {
                    sample[0] = motion.touchX;
                    sample[1] = motion.touchY;
                    inverse.mapPoints(sample);
                }
                if (box.contains(sample[0], sample[1])) {
                    touchTarget = (sample[0]-box.centerX()) / box.width() * 84f
                            + (sample[1]-box.centerY()) / box.height() * 44f;
                }
            }
        }
        // O reflexo do toque se aproxima do alvo e para quando o dedo para; a posição não tem atraso.
        float follow = motion != null && motion.touching ? .5f : .2f;
        float nextTouch = touchShift + (touchTarget - touchShift) * follow;
        if (Math.abs(touchTarget - nextTouch) < .15f) nextTouch = touchTarget;
        // Especular reativo: brilho cresce devagar sob o dedo e decai rápido ao soltar.
        boolean overGlass = directional && reflection > 0 && touchBoost > 0 && motion != null
                && motion.touching && box.contains(sample[0], sample[1]);
        float specTarget = overGlass ? 1f : 0f;
        if (overGlass) { touchLocalX = sample[0]; touchLocalY = sample[1]; }
        float nextSpecular = specularTouch + (specTarget - specularTouch) * (specTarget > specularTouch ? .18f : .30f);
        if (Math.abs(specTarget - nextSpecular) < .02f) nextSpecular = specTarget;
        float shift = positional + nextTouch;
        if (lastPose.equals(relative) && Math.abs(shift-lightShift) < .05f && nextTouch == touchShift
                && Math.abs(nextSpecular-specularTouch) < .02f) return false;
        lastPose.set(relative);
        touchShift = nextTouch;
        specularTouch = nextSpecular;
        lightShift = shift;
        return true;
    }

    private static float clamp(float x) { return Math.max(-1f, Math.min(1f, x)); }

    void orientHighlight(Shader highlight) {
        if (highlight == null) return;
        lightMatrix.setRotate(lightShift, box.centerX(), box.centerY());
        highlight.setLocalMatrix(lightMatrix);
    }

    @Override public void draw(Canvas canvas){
        View host=host();ImageView backdrop=backdrop();
        if(box.isEmpty())return;
        if (host != null && backdrop != null && host != backdrop && quality > 0 && mode != GlassAppearance.OPAQUE) {
            View root = host.getRootView();
            if (motion == null || !motion.belongsTo(root)) motion = GlassMotion.track(root, this);
            samplePose(host, backdrop);
            orientHighlight(edge);
        }
        if(mode==GlassAppearance.OPAQUE||quality==0||host==null||backdrop==null||host==backdrop||!backdrop.isLaidOut()
                || !(backdrop.getDrawable() instanceof BitmapDrawable)){
            synthetic(canvas);return;
        }
        Bitmap current=((BitmapDrawable)backdrop.getDrawable()).getBitmap();
        if(current==null||current.isRecycled()){synthetic(canvas);return;}

        boolean optical=Build.VERSION.SDK_INT>=33&&canvas.isHardwareAccelerated()&&!shaderFailed
                &&mode!=GlassAppearance.FROST&&tuneLevel>=2&&!GlassAppearance.lowPower(context);
        boolean frost=blur>0&&(!optical||mode==GlassAppearance.FROST||blur>=7);
        if(current!=bitmap||lens==null||textureFrosted!=frost){
            bitmap=current;textureFrosted=frost;
            int bucket=Math.max(1,Math.min(6,Math.round(blur*.33f)));
            texture=frost?GlassTextureCache.forWallpaper(bitmap,bucket):bitmap;
            lens=new BitmapShader(texture,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
            refraction=null;tone=adaptive?WallpaperTone.of(bitmap):null;
        }
        Rect src=backdrop.getDrawable().getBounds();
        mapping.setScale(src.width()/(float)texture.getWidth(),src.height()/(float)texture.getHeight());
        mapping.postTranslate(src.left,src.top);
        mapping.postConcat(backdrop.getImageMatrix());
        mapping.postConcat(relative);
        // Distorção óptica leve (fallback sem RuntimeShader): a amostra do papel de parede
        // encolhe em direção ao centro, simulando a compressão da lente na faixa de borda.
        if(!optical&&amount>0){
            float shrink=1f-Math.min(.045f,amount*.0011f);
            mapping.postScale(shrink,shrink,box.centerX(),box.centerY());
        }
        lens.setLocalMatrix(mapping);
        float corner=corner();
        float luma=0f;
        int adjustedTint=tint;
        if(tone!=null&&mapping.invert(inverse)){
            sample[0]=box.centerX();sample[1]=box.centerY();inverse.mapPoints(sample);
            luma=WallpaperTone.luminance(tone.at(sample[0]/texture.getWidth(),sample[1]/texture.getHeight()));
            if (profile != GlassKit.LIBRARY) adjustedTint=WallpaperTone.mix(tint,tone.accent,mode==GlassAppearance.HUD?.09f:.18f);
        }
        paint.setColor(Color.WHITE);
        ColorFilter wallFilter=backdrop.getColorFilter();
        if(wallFilter==null&&!optical&&vibrancy>1.01f){
            if(saturation==null){ColorMatrix boost=new ColorMatrix();boost.setSaturation(Math.min(1.6f,vibrancy));saturation=new ColorMatrixColorFilter(boost);}
            wallFilter=saturation;
        }
        paint.setColorFilter(wallFilter);
        paint.setAlpha(alpha);paint.setStyle(Paint.Style.FILL);paint.setShader(lens);
        if(optical){
            try{
                if(refraction==null)refraction=LensApi.create();
                LensApi.update(refraction,lens,box,corner,Math.min(tuneBand*density,Math.min(box.width(),box.height())*.3f),
                        amount*density,frost?0:blur*density,tuneLevel,vibrancy,chroma,photon?fresnel:0,photon?progressive:0,angle-lightShift,Math.min(1f,reflection/100f*(1f+specularTouch*touchBoost)),lumen&&tuneLevel>=3?1f:0f);
                paint.setShader(refraction);
            }catch(RuntimeException unavailable){shaderFailed=true;paint.setShader(lens);host.postInvalidate();}
        }
        canvas.drawRoundRect(box,corner,corner,paint);
        paint.setShader(null);paint.setColorFilter(null);
        float l=Math.max(0f,Math.min(1f,luma));
        int shade,dark;
        if(profile==1){shade=Math.round(20+strength*.6f+l*18);dark=Math.round(6+l*48);}
        else if(profile==GlassKit.LIBRARY){
            adjustedTint = 0xffffffff;
            shade = Math.round(25 + strength * .24f);
            dark = Math.round(10 + l * (strength > 50 ? 120 : 70));
        }
        else if(profile==GlassKit.TILE){shade=Math.round(20+strength*.55f+l*16);dark=Math.round(16+l*108);}
        else if(profile==2){shade=Math.round(35+strength*.72f+l*32);dark=Math.round(28+l*116);}
        else if(profile==3||profile==4){shade=Math.round(30+strength*.9f+l*26);dark=Math.round(14+l*70);}
        else{
            shade=Math.min(150,20+Math.round(strength*.9f)+Math.round(luma*24));
            dark=Math.min(125,10+Math.round(strength*.45f)+Math.round(luma*(strength>=60?72:50)));
        }
        shade=Math.min(210,shade);dark=Math.min(170,dark);
        if(mode==GlassAppearance.FROST)shade=Math.max(90,shade);
        // Transparência dinâmica ao toque: o véu central afina sob o dedo (o vidro
        // "cede" e revela o papel de parede), enquanto a borda mantém corpo e legibilidade.
        float press=1f+specularTouch*.30f*Math.min(1f,touchBoost/.22f);
        float clearVeil=(profile==2?.78f:profile==0?.62f:profile==GlassKit.LIBRARY?.38f:.45f)*press;
        int edgeVeil=Math.round(shade*alpha/255f);
        paint.setColor(Color.WHITE);
        paint.setShader(veil.get(box,adjustedTint&0xffffff,Math.round(edgeVeil*clearVeil),edgeVeil));
        canvas.drawRoundRect(box,corner,corner,paint);
        dark=Math.round(dark+(255-dark)*wallpaperDim/100f);
        float clearScrim=(profile==2?.85f:profile==GlassKit.LIBRARY?.5f:.58f)*press;        int edgeScrim=Math.round(dark*alpha/255f);
        paint.setShader(scrim.get(box,profile==GlassKit.LIBRARY?0:0x0b111c,Math.round(edgeScrim*clearScrim),edgeScrim));
        canvas.drawRoundRect(box,corner,corner,paint);
        paint.setShader(null);

        rim(canvas,corner);
    }
    @android.annotation.TargetApi(29)
    private void screenMatrix(View view,Matrix matrix,int[] location){
        matrix.reset();
        view.transformMatrixToGlobal(matrix);
        sample[0]=sample[1]=0;matrix.mapPoints(sample);
        view.getLocationOnScreen(location);
        matrix.postTranslate(location[0]-sample[0],location[1]-sample[1]);
    }

    @android.annotation.TargetApi(33)
    private static final class LensApi {
        // Existing SDF lens, with bounded C2 taper and an undisturbed central sample.
        private static final String CODE=
            "uniform shader source; uniform float2 origin; uniform float2 size; uniform float radius; "+
            "uniform float band; uniform float lensAmount; uniform float blur; uniform float chroma; uniform float vibrance; uniform float fresnel; uniform float progressive; uniform float2 light; uniform float reflection; uniform float lumen; "+
            "half4 sampleAt(float2 p,float spread){ float x=blur*0.4*spread; if(x<0.5)return source.eval(p); "+
            "return (source.eval(p)*4.0+source.eval(p+float2(x,0))+source.eval(p-float2(x,0))+source.eval(p+float2(0,x))+source.eval(p-float2(0,x)))*0.125; } "+
            "half4 main(float2 xy){ float2 h=size*0.5;float2 center=xy-origin-h;float2 c=abs(center)-(h-float2(radius)); "+
            "float2 o=max(c,0.0);float len=length(o);float sd=len-radius+min(max(c.x,c.y),0.0); "+
            "float2 n; if(len>0.0001)n=sign(center)*o/len;else n=sign(center)*float2(step(c.y,c.x),1.0-step(c.y,c.x)); "+
            "float t=clamp(1.0+min(sd,0.0)/max(band,0.001),0.0,1.0);float taper=t*t*t*(10.0+t*(-15.0+6.0*t)); "+
            "float d=taper*lensAmount;float2 tangent=float2(-n.y,n.x);float2 p=xy-n*d-tangent*dot(tangent,light)*min(d,band)*0.20*reflection; p -= clamp(center*0.025,-band*0.26,band*0.26)*lumen*taper;float spread=mix(1.0,0.35+0.65*(1.0-taper),progressive); "+
            "half4 value=sampleAt(p,spread); if(chroma>0.0&&d>0.1){float2 shift=n*min(d*chroma,band*0.22); "+
            "value.r=mix(source.eval(p+shift).r,value.r,half(lumen*0.30));value.b=mix(source.eval(p-shift).b,value.b,half(lumen*0.30));} "+
            "half gray=dot(value.rgb,half3(0.2126,0.7152,0.0722));value.rgb=clamp(mix(half3(gray),value.rgb,half(vibrance)),0.0,1.0);float facing=clamp(dot(n,light)*0.5+0.5,0.0,1.0);float rim=pow(t,4.0)*fresnel*reflection*(0.06+0.19*pow(facing,3.0)); rim+=lumen*reflection*0.09*pow(t,8.0)*pow(facing,2.0); value.rgb=mix(value.rgb,half3(value.a),half(clamp(rim,0.0,0.35)));return value;}";
        static Shader create(){return new RuntimeShader(CODE);}
        static void update(Shader shader,BitmapShader input,RectF box,float radius,float band,float distance,float blur,int quality,float vibrancy,float chroma,float fresnel,float progressive,float angle,float reflection,float lumen){
            RuntimeShader r=(RuntimeShader)shader;
            r.setInputShader("source",input);r.setFloatUniform("origin",box.left,box.top);
            r.setFloatUniform("size",box.width(),box.height());r.setFloatUniform("radius",radius);
            r.setFloatUniform("band",Math.max(.1f,band));r.setFloatUniform("lensAmount",Math.min(distance,band*1.65f));
            r.setFloatUniform("blur",blur);r.setFloatUniform("chroma",quality>=3?chroma:0);
            r.setFloatUniform("vibrance",vibrancy);
            r.setFloatUniform("fresnel",quality>=3?fresnel:0);r.setFloatUniform("progressive",progressive);
            double radians=Math.toRadians(angle);r.setFloatUniform("light",(float)Math.cos(radians),-(float)Math.sin(radians));r.setFloatUniform("reflection",reflection);r.setFloatUniform("lumen",lumen);
        }
    }
    @Override public void setAlpha(int alpha){this.alpha=alpha;fallback.setAlpha(alpha);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){fallback.setColorFilter(filter);}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    @Override public void getOutline(Outline outline){
        Rect bounds=getBounds();outline.setRoundRect(bounds,Math.min(radius,Math.min(bounds.width(),bounds.height())*.5f));
    }
}
