package com.aurora.launcher;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.widget.ImageView;

final class Glass {
    private Glass() {}

    static Drawable surface(Context context, float radiusDp, int tint, int strength) {
        return LiquidSurface.material(context,radiusDp,tint,strength);
    }

    static Drawable surface(Context context, float radiusDp, int tint, int strength, int profile) {
        return LiquidSurface.material(context,radiusDp,tint,strength,profile);
    }

    static Drawable button(Context context, float radiusDp, int tint, int strength) {
        return new RippleDrawable(ColorStateList.valueOf(0x25ffffff),surface(context,radiusDp,tint,strength),AuraPalette.solid(context,Color.WHITE,radiusDp));
    }

    private static float unitStrength(int strength) {
        return Math.max(0, Math.min(strength, 100)) / 100f;
    }

    private static int opacity(int color, int alpha) {
        return (color & 0x00ffffff) | (alpha << 24);
    }

    private static int mix(int from, int to, float amount) {
        return Color.rgb(
                Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * amount),
                Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * amount),
                Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * amount));
    }

    private static final class Surface extends Drawable {
        private final RectF outer = new RectF();
        private final RectF inner = new RectF();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float radius;
        private final float density;
        private final int tint;
        private final float strength;
        private Shader material;
        private Shader edge;
        private Shader innerEdge;
        private Shader sheen;
        private int alpha = 255;

        Surface(float radius, float density, int tint, float strength) {
            this.radius = radius;
            this.density = density;
            this.tint = tint;
            this.strength = strength;
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            if (bounds.isEmpty()) {
                material = null;
                return;
            }
            outer.set(bounds);
            outer.inset(.6f * density, .6f * density);
            inner.set(outer);
            inner.inset(1.2f * density, 1.2f * density);

            int top = mix(0xff0a202c, tint, .43f);
            int middle = mix(0xff0a202c, tint, .24f);
            int bottom = mix(0xff0c142a, tint, .21f);
            material = new LinearGradient(outer.left, outer.top, outer.left, outer.bottom,
                    new int[] {
                            opacity(top, 53 + Math.round(strength * 178)),
                            opacity(middle, 22 + Math.round(strength * 207)),
                            opacity(bottom, 38 + Math.round(strength * 203)),
                            opacity(top, 55 + Math.round(strength * 180))
                    },
                    new float[] {0f, .25f, .77f, 1f}, Shader.TileMode.CLAMP);
            sheen = new LinearGradient(outer.left, outer.top, outer.left, outer.bottom,
                    new int[] {opacity(0xffffffff, 44 + Math.round(strength * 26)), 0x10ffffff, 0x00ffffff},
                    new float[] {0f, .2f, .5f}, Shader.TileMode.CLAMP);
            edge = new LinearGradient(outer.left, outer.top, outer.right, outer.bottom,
                    new int[] {0xe6ffffff, 0x5a9fe2f5, 0x2e75adc7, 0x7a9dbaff},
                    new float[] {0f, .27f, .69f, 1f}, Shader.TileMode.CLAMP);
            innerEdge = new LinearGradient(outer.left, outer.top, outer.left, outer.bottom,
                    new int[] {0x34fff6ee, 0x06fff6ee, 0x26ac6844, 0x6bf9cb9a},
                    new float[] {0f, .28f, .81f, 1f}, Shader.TileMode.CLAMP);
        }

        @Override
        public void draw(Canvas canvas) {
            if (material == null) {
                return;
            }

            paint.setAlpha(alpha);
            paint.setShader(material);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(outer, radius, radius, paint);

            paint.setShader(sheen);
            canvas.drawRoundRect(outer, radius, radius, paint);

            paint.setShader(edge);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(density);
            canvas.drawRoundRect(outer, radius, radius, paint);

            if (!inner.isEmpty()) {
                paint.setShader(innerEdge);
                paint.setStrokeWidth(.65f * density);
                float innerRadius = Math.max(0f, radius - 1.2f * density);
                canvas.drawRoundRect(inner, innerRadius, innerRadius, paint);
            }
        }

        @Override
        public void getOutline(Outline outline) {
            outline.setRoundRect(getBounds(), radius);
            outline.setAlpha(.5f);
        }

        @Override
        public void setAlpha(int alpha) {
            this.alpha = alpha;
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    static final class Clock extends View {
        static final int CRYSTAL_TONE = 0xffcbece9;

        private final float density;
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Path digits = new Path();
        private final RectF digitBounds = new RectF();
        private final Matrix transform = new Matrix();
        private final int[] wallpaperLocation = new int[2];
        private final int[] clockLocation = new int[2];
        private String time = "00:00";
        private float strength = .35f;
        private int tone = CRYSTAL_TONE;
        private boolean compact;
        private boolean stacked;
        void setStacked(boolean value){stacked=value;updatePath(getWidth(),getHeight());invalidate();}
        boolean tall;
        private float tallStretch=1.85f;
        void setTallStretch(float value){if(tallStretch==value)return;tallStretch=value;updatePath(getWidth(),getHeight());invalidate();}
        private int alignment=1;
        private Shader body;
        private Shader rim;
        private Shader shine;
        private int clockMaterial;
        void setClockMaterial(int value){clockMaterial=value;invalidate();}

        private ImageView backdrop;
        private ImageView foregroundScene;
        private boolean depthClock;
        private final int[] sceneLocation=new int[2];
        void setForegroundScene(ImageView foreground,boolean enabled){
            foregroundScene=foreground;depthClock=enabled;invalidate();
        }
        private Bitmap sampledBitmap;
        private BitmapShader refraction;

        Clock(Context context) {
            super(context);
            density = context.getResources().getDisplayMetrics().density;
            textPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            textPaint.setTextSize(100f);
            paint.setStrokeJoin(Paint.Join.ROUND);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            setContentDescription("Horário " + time);
        }

        void setTime(String hhmm) {
            if (hhmm == null || hhmm.isEmpty() || time.equals(hhmm)) {
                return;
            }
            time = hhmm;
            setContentDescription("Horário " + time);
            updatePath(getWidth(), getHeight());
            invalidate();
        }

        private int displayScale = 115;
        void setDisplayScale(int value) {
            displayScale = value;
            updatePath(getWidth(),getHeight());
            invalidate();
        }
        void setStrength(int strength) {
            float next = unitStrength(strength);
            if (this.strength == next) return;
            this.strength = next;
            updateShaders();
            invalidate();
        }

        void setTone(int tone) {
            if (this.tone == tone) return;
            this.tone = tone;
            updateShaders();
            invalidate();
        }

        void setCompact(boolean compact) {
            if (this.compact == compact) return;
            this.compact = compact;
            textPaint.setTypeface(Typeface.create(
                    compact ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
            updatePath(getWidth(), getHeight());
            requestLayout();
            invalidate();
        }

        void align(int which) {
            alignment=which; updatePath(getWidth(),getHeight()); invalidate();
        }

        void typeface(Typeface font) {
            textPaint.setTypeface(font);
            updatePath(getWidth(),getHeight());
            invalidate();
        }

        void setBackdrop(ImageView backdrop) {
            this.backdrop = backdrop;
            sampledBitmap = null;
            refraction = null;
            invalidate();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            setMeasuredDimension(
                    resolveSize(Math.round((compact ? 145f : 338f) * density), widthMeasureSpec),
                    resolveSize(Math.round((compact ? 49f : 112f) * density), heightMeasureSpec));
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            updatePath(w, h);
        }

        private void updatePath(int width, int height) {
            digits.rewind();
            digitBounds.setEmpty();
            float availableWidth = width - getPaddingLeft() - getPaddingRight() - 8f * density;
            float availableHeight = height - getPaddingTop() - getPaddingBottom() - 8f * density;
            if (availableWidth <= 0 || availableHeight <= 0) {
                return;
            }

            if(stacked && !compact && time.indexOf(':')>0){
                int split=time.indexOf(':');
                String top=time.substring(0,split), bottom=time.substring(split+1);
                textPaint.getTextPath(top,0,top.length(),0,0,digits);
                Path second=new Path();
                textPaint.getTextPath(bottom,0,bottom.length(),0,96,second);
                RectF firstBounds=new RectF(), secondBounds=new RectF();
                digits.computeBounds(firstBounds,true);second.computeBounds(secondBounds,true);
                second.offset(firstBounds.centerX()-secondBounds.centerX(),0);
                digits.addPath(second);
            }else textPaint.getTextPath(time, 0, time.length(), 0f, 0f, digits);
            // Variable fonts can contain overlapping contours. Merge them before stroking the glass rim.
            digits.op(digits, Path.Op.UNION);
            digits.computeBounds(digitBounds, true);
            if (digitBounds.isEmpty()) {
                return;
            }

            float scale = Math.min(
                    availableWidth * displayScale / 115f / digitBounds.width(), availableHeight / digitBounds.height());
            float centerX = getPaddingLeft()
                    + (width - getPaddingLeft() - getPaddingRight()) / 2f;
            if(alignment==0)centerX=getPaddingLeft()+4*density+digitBounds.width()*scale/2;
            if(alignment==2)centerX=width-getPaddingRight()-4*density-digitBounds.width()*scale/2;
            float centerY = getPaddingTop()
                    + (height - getPaddingTop() - getPaddingBottom()) / 2f;
            transform.setTranslate(-digitBounds.centerX(), -digitBounds.centerY());
            transform.postScale(scale, tall&&!stacked?Math.min(scale*tallStretch,availableHeight/digitBounds.height()):scale);
            transform.postTranslate(centerX, centerY);
            digits.transform(transform);
            digits.computeBounds(digitBounds, true);
            updateShaders();
        }

        private void updateShaders() {
            if (digitBounds.isEmpty()) {
                return;
            }
            float top = digitBounds.top;
            float bottom = digitBounds.bottom;
            body = new LinearGradient(0f, top, 0f, bottom,
                    new int[] {
                            opacity(mix(Color.WHITE, tone, .40f), 154 + Math.round(strength * 83)),
                            opacity(tone, 64 + Math.round(strength * 134)),
                            opacity(mix(tone, 0xff31273a, .28f), 58 + Math.round(strength * 137)),
                            opacity(mix(tone, Color.WHITE, .12f), 154 + Math.round(strength * 90))
                    },
                    new float[] {0f, .30f, .72f, 1f}, Shader.TileMode.CLAMP);
            rim = new LinearGradient(digitBounds.left, top, digitBounds.right, bottom,
                    new int[] {
                            opacity(mix(Color.WHITE, tone, .23f), 255),
                            opacity(mix(Color.WHITE, tone, .57f), 194),
                            opacity(tone, 99),
                            opacity(mix(tone, Color.WHITE, .32f), 241)
                    },
                    new float[] {0f, .35f, .65f, 1f}, Shader.TileMode.CLAMP);
            shine = new LinearGradient(0f, top, 0f, bottom,
                    new int[] {
                            0x90ffffff, 0x00ffffff, 0x1effffff, 0x00ffffff, 0x42ffffff
                    },
                    new float[] {0f, .22f, .44f, .65f, 1f}, Shader.TileMode.CLAMP);
        }

        private BitmapShader backdropShader() {
            if (backdrop == null || !(backdrop.getDrawable() instanceof BitmapDrawable)
                    || !backdrop.isLaidOut()) {
                return null;
            }
            BitmapDrawable drawable = (BitmapDrawable) backdrop.getDrawable();
            Bitmap bitmap = drawable.getBitmap();
            Rect bounds = drawable.getBounds();
            if (bitmap == null || bitmap.isRecycled() || bounds.isEmpty()) {
                return null;
            }
            if (bitmap != sampledBitmap) {
                sampledBitmap = bitmap;
                refraction = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            }

            backdrop.getLocationInWindow(wallpaperLocation);
            getLocationInWindow(clockLocation);
            transform.setScale(
                    bounds.width() / (float) bitmap.getWidth(),
                    bounds.height() / (float) bitmap.getHeight());
            transform.postTranslate(bounds.left, bounds.top);
            transform.postConcat(backdrop.getImageMatrix());
            transform.postTranslate(
                    wallpaperLocation[0] - clockLocation[0] + backdrop.getPaddingLeft(),
                    wallpaperLocation[1] - clockLocation[1] + backdrop.getPaddingTop());
            // The lens slightly magnifies the aligned wallpaper within the digits.
            transform.postScale(1.055f, 1.08f, digitBounds.centerX(), digitBounds.centerY());
            transform.postTranslate(1.5f * density, 2f * density);
            refraction.setLocalMatrix(transform);
            return refraction;
        }

        private void drawForeground(Canvas canvas){
            if(!depthClock||foregroundScene==null||!foregroundScene.isShown()||foregroundScene.getDrawable()==null||digits.isEmpty())return;
            foregroundScene.getLocationInWindow(sceneLocation);
            getLocationInWindow(clockLocation);
            int save=canvas.save();
            canvas.clipPath(digits);
            canvas.translate(sceneLocation[0]-clockLocation[0],sceneLocation[1]-clockLocation[1]);
            canvas.translate(foregroundScene.getPaddingLeft(),foregroundScene.getPaddingTop());
            canvas.concat(foregroundScene.getImageMatrix());
            Drawable drawable=foregroundScene.getDrawable();
            Rect bounds=drawable.getBounds();
            int layer=canvas.saveLayerAlpha(bounds.left,bounds.top,bounds.right,bounds.bottom,166);
            drawable.draw(canvas);
            canvas.restoreToCount(layer);
            canvas.restoreToCount(save);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (digits.isEmpty()) {
                return;
            }

            int appearance=GlassAppearance.mode(getContext());
            if(clockMaterial==2 && appearance!=GlassAppearance.OPAQUE){
                paint.setShader(null);paint.setColor(tone);paint.setAlpha(240);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.6f*density);canvas.drawPath(digits,paint);paint.setStyle(Paint.Style.FILL);drawForeground(canvas);return;
            }
            if(clockMaterial==1||appearance==GlassAppearance.OPAQUE||appearance==GlassAppearance.FROST){
                paint.setShader(null);
                paint.setAlpha(255);
                paint.setColor(clockMaterial==1?tone:AuraPalette.INK);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawPath(digits,paint);
                drawForeground(canvas);
                return;
            }
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL_AND_STROKE);
            paint.setStrokeWidth(2f * density);
            paint.setColor(0x7a221d29);
            canvas.save();
            canvas.translate(0f, 2.5f * density);
            canvas.drawPath(digits, paint);
            canvas.restore();

            paint.setStyle(Paint.Style.FILL);
            BitmapShader lens = backdropShader();
            if (lens != null) {
                paint.setShader(lens);
                paint.setColorFilter(backdrop.getColorFilter());
                paint.setAlpha(205 - Math.round(strength * 115f));
                canvas.drawPath(digits, paint);
                paint.setColorFilter(null);
            }
            paint.setAlpha(255);
            paint.setShader(body);
            canvas.drawPath(digits, paint);
            paint.setShader(shine);
            canvas.drawPath(digits, paint);

            paint.setShader(null);
            paint.setColor(opacity(mix(tone, 0xff2c1f32, .69f), 133));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.15f * density);
            canvas.save();
            canvas.translate(.55f * density, 1f * density);
            canvas.drawPath(digits, paint);
            canvas.restore();
            paint.setShader(rim);
            paint.setAlpha(255);
            paint.setStrokeWidth((compact ? .76f : .93f) * density);
            canvas.drawPath(digits, paint);
            drawForeground(canvas);
        }
    }
}
