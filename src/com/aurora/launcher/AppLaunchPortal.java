package com.aurora.launcher;

import android.graphics.*;
import android.os.Build;
import android.view.Choreographer;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import java.util.function.BooleanSupplier;

/**
 * Icon-to-card transition rendered only in the launcher window.
 * Motion equations and rendering stages adapted from Expressive Launcher,
 * Copyright (c) 2026 kotlalipopus, MIT. See assets/licenses.
 */
final class AppLaunchPortal implements Choreographer.FrameCallback {
    private enum Phase { IDLE, OPENING, OPEN, CLOSING }
    private final FrameLayout root;
    private final Card card;
    private final PortalPhysics physics=new PortalPhysics();
    private final Rect anchor=new Rect();
    private Phase phase=Phase.IDLE;
    private BooleanSupplier launch;
    private View anchorView,desktop;
    private Bitmap icon;
    private String key;
    private int shape;
    private long lastFrame,startFrame;
    private boolean started,paused,centerFallback,expandedCard;
    private final Runnable closeTimeout=()->{if(phase==Phase.OPEN&&!paused){phase=Phase.CLOSING;startFrame=lastFrame=0;queue();}};
    private float density;

    AppLaunchPortal(FrameLayout root){
        this.root=root;
        density=root.getResources().getDisplayMetrics().density;
        card=new Card();
        card.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    boolean active(){return phase!=Phase.IDLE;}
    boolean launched(){return started;}
    boolean opening(){return phase==Phase.OPENING;}
    boolean isPaused(){return paused;}
    boolean sameOpening(View source,String id){return (phase==Phase.OPENING||phase==Phase.OPEN)&&sameSource(source,id);}

    static boolean screenBounds(View v,Rect out){
        if(v==null||!v.isShown()||!v.getGlobalVisibleRect(out))return false;
        int[] position=new int[2];v.getLocationOnScreen(position);
        if(Build.VERSION.SDK_INT>=29){
            Matrix matrix=new Matrix();v.transformMatrixToGlobal(matrix);
            float[] origin={0,0};matrix.mapPoints(origin);
            RectF bounds=new RectF(0,0,v.getWidth(),v.getHeight());matrix.mapRect(bounds);
            bounds.offset(position[0]-origin[0],position[1]-origin[1]);
            bounds.roundOut(out);
        }else out.set(position[0],position[1],position[0]+v.getWidth(),position[1]+v.getHeight());
        return !out.isEmpty();
    }

    boolean contains(View v){
        View cursor=v;
        while(cursor!=null){
            if(cursor==root)return true;
            cursor=cursor.getParent() instanceof View?(View)cursor.getParent():null;
        }
        return false;
    }

    boolean open(View source,String identifier,Rect origin,Bitmap snapshot,int iconShape,BooleanSupplier action){
        if(!contains(source)||!source.isAttachedToWindow()||snapshot==null||origin.isEmpty()||root.getWidth()<=0)return false;
        if(active() && sameSource(source,identifier)){
            if(phase==Phase.OPENING||phase==Phase.OPEN)return true;
            if(phase==Phase.CLOSING&&!centerFallback){
                physics.turnToward(true);
                started=false;paused=false;launch=action;phase=Phase.OPENING;
                root.removeCallbacks(closeTimeout);startFrame=lastFrame=0;queue();return true;
            }
        }
        reset();
        anchorView=source;key=identifier;anchor.set(origin);icon=snapshot;shape=iconShape;launch=action;
        expandedCard=source.getBackground() instanceof TileSurface;
        tune();
        phase=Phase.OPENING;physics.progress=0;physics.velocity=0;
        attach();drawFrame();queue();return true;
    }

    private void tune(){
        android.content.SharedPreferences prefs=root.getContext().getSharedPreferences("aurora",0);
        physics.profile(MotionProfile.get(root.getContext()));
        physics.tune(prefs.getInt("springStiffness",100),prefs.getInt("springDamping",100));
    }

    private boolean sameSource(View source,String identifier){
        return source==anchorView || (source!=null&&anchorView!=null&&anchorView.getParent()==source) || (identifier!=null && identifier.equals(key));
    }

    boolean pause(){
        if(!active())return false;
        root.removeCallbacks(closeTimeout);
        if(!started) cancelOpening();
        paused=true;
        Choreographer.getInstance().removeFrameCallback(this);
        detach();
        restoreDesktop();
        return started;
    }

    boolean resume(boolean animate){
        if(!active()||!paused)return false;
        if(!animate){reset();return false;}
        paused=false;
        if(started){physics.progress=1;physics.velocity=0;retarget();}
        phase=Phase.CLOSING;
        lastFrame=startFrame=0;
        attach();drawFrame();queue();return true;
    }

    boolean returnFrom(Rect origin,Bitmap snapshot,String identifier,int iconShape){
        if(origin==null||origin.isEmpty()||snapshot==null||root.getWidth()<=0)return false;
        reset();
        anchor.set(origin);icon=snapshot;key=identifier;shape=iconShape;
        tune();
        physics.progress=1;physics.velocity=0;started=true;
        retarget();
        phase=Phase.CLOSING;attach();drawFrame();queue();return true;
    }

    boolean cancelOpening(){
        if(phase==Phase.CLOSING && !started)return true;
        if(phase!=Phase.OPENING||started)return false;
        physics.turnToward(false);
        root.removeCallbacks(closeTimeout);launch=null;phase=Phase.CLOSING;
        lastFrame=startFrame=0;
        queue();
        return true;
    }

    void reset(){
        root.removeCallbacks(closeTimeout);
        Choreographer.getInstance().removeFrameCallback(this);
        detach();restoreDesktop();
        phase=Phase.IDLE;started=paused=centerFallback=expandedCard=false;
        lastFrame=startFrame=0;
        launch=null;anchorView=null;key=null;icon=null;
        physics.progress=physics.velocity=0;
    }

    private void retarget(){
        View candidate=anchorView!=null&&contains(anchorView)?anchorView:findAnchor(root);
        Rect visible=new Rect();
        if(candidate!=null&&candidate.isShown()&&screenBounds(candidate,visible)){
            anchor.set(visible);anchorView=candidate;centerFallback=false;expandedCard=candidate.getBackground() instanceof TileSurface;return;
        }
        if(anchorView!=null&&contains(anchorView)&&anchorView.isShown()&&screenBounds(anchorView,visible)){
            anchor.set(visible);centerFallback=false;return;
        }
        int[] pos=new int[2];root.getLocationOnScreen(pos);
        int side=Math.max(Math.round(44*density),Math.min(anchor.width(),anchor.height()));
        int x=pos[0]+root.getWidth()/2,y=pos[1]+root.getHeight()/2;
        anchor.set(x-side/2,y-side/2,x+side/2,y+side/2);
        centerFallback=true;
    }

    private View findAnchor(View view){
        if(key==null || view.getVisibility()!=View.VISIBLE)return null;
        if(key.equals(view.getTag(R.id.launch_anchor)) && view.getWidth()>0)return view;
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++){
                View found=findAnchor(group.getChildAt(i));if(found!=null)return found;
            }
        }
        return null;
    }

    private void attach(){
        root.getOverlay().remove(card);
        card.layout(0,0,root.getWidth(),root.getHeight());
        root.getOverlay().add(card);
    }

    private void detach(){root.getOverlay().remove(card);}

    private void restoreDesktop(){
        if(desktop!=null){
            desktop.setScaleX(1);desktop.setScaleY(1);desktop.setAlpha(1);
            desktop=null;
        }
    }

    private void drawFrame(){
        if(root.getChildCount()==0)return;
        View current=root.getChildAt(root.getChildCount()-1);
        if(current!=desktop){restoreDesktop();desktop=current;}
        float p=PortalPhysics.clamp(physics.progress,0,1);
        desktop.setScaleX(1-.08f*p);desktop.setScaleY(1-.08f*p);
        desktop.setAlpha(1-p);
        if(card.getWidth()!=root.getWidth()||card.getHeight()!=root.getHeight())
            card.layout(0,0,root.getWidth(),root.getHeight());
        card.invalidate();
    }

    private void queue(){
        Choreographer.getInstance().removeFrameCallback(this);
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override public void doFrame(long frame){
        if(!active()||paused)return;
        if(startFrame==0){
            if(phase==Phase.CLOSING&&started)retarget();
            startFrame=frame;
        }
        float elapsed=(frame-startFrame)*1e-9f;
        float dt=lastFrame==0?1f/120:Math.max(0,(frame-lastFrame)*1e-9f);
        lastFrame=frame;
        if(phase==Phase.OPEN)return;
        boolean opening=phase==Phase.OPENING;
        float target=opening?1:0;
        physics.step(target,dt,opening);
        boolean finished=physics.settled(target) || (opening && physics.progress>=1f)
                || elapsed>physics.deadline(opening);
        if(finished){physics.progress=target;physics.velocity=0;}
        drawFrame();
        if(opening&&!started&&finished){
            started=true;
            BooleanSupplier action=launch;launch=null;
            boolean success=action!=null&&action.getAsBoolean();
            if(!success){started=false;phase=Phase.CLOSING;startFrame=lastFrame=0;queue();return;}
        }
        if(finished){
            if(opening){phase=Phase.OPEN;startFrame=lastFrame=0;if(!paused)root.postDelayed(closeTimeout,2500);}
            else reset();
        }else queue();
    }

    private final class Card extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final RectF box=new RectF(),imageBounds=new RectF();
        private final Path mask=new Path(),windowMask=new Path();
        private final int[] position=new int[2];
        Card(){super(root.getContext());}

        @Override protected void onDraw(Canvas canvas){
            if(!active()||paused||icon==null)return;
            float p=physics.progress;
            float m=PortalPhysics.horizontal(p),mh=PortalPhysics.vertical(p);
            float grow=PortalPhysics.grow(p);
            root.getLocationOnScreen(position);
            float x=anchor.exactCenterX()-position[0],y=anchor.exactCenterY()-position[1];
            float halfW=anchor.width()*grow*.5f,halfH=anchor.height()*grow*.5f;
            box.set(PortalPhysics.mix(x-halfW,0,m),PortalPhysics.mix(y-halfH,0,mh),
                    PortalPhysics.mix(x+halfW,getWidth(),m),PortalPhysics.mix(y+halfH,getHeight(),mh));
            if(box.width()<=0||box.height()<=0)return;
            float opacity=centerFallback?PortalPhysics.smooth(0,.35f,p):1;
            paint.setColor(Color.BLACK);paint.setAlpha(Math.round(30*PortalPhysics.clamp(p,0,1)*opacity));
            canvas.drawRect(0,0,getWidth(),getHeight(),paint);
            float finalRadius=34*density;
            if(Build.VERSION.SDK_INT>=31&&root.getRootWindowInsets()!=null){
                android.view.RoundedCorner corner=root.getRootWindowInsets().getRoundedCorner(android.view.RoundedCorner.POSITION_TOP_LEFT);
                if(corner!=null&&corner.getRadius()>0)finalRadius=corner.getRadius();
            }
            boolean rectangular=expandedCard||anchor.width()>anchor.height()*1.22f||anchor.height()>anchor.width()*1.22f;
            float earlyRadius=rectangular?20*density:IconShape.radiusRatio(root.getContext(),shape)*Math.min(box.width(),box.height());
            float r=PortalPhysics.mix(earlyRadius,Math.min(finalRadius,Math.min(box.width(),box.height())*.5f),
                    PortalPhysics.smooth(.12f,1,m));
            paint.setColor(AuraPalette.PANEL);
            paint.setAlpha(Math.round(255*opacity));
            if(shape==0||rectangular){ContinuousShape.build(windowMask,box,r);canvas.drawPath(windowMask,paint);}
            else canvas.drawRoundRect(box,r,r,paint);
            float imageAlpha=(1-PortalPhysics.smooth(.5f,.97f,m))*opacity;
            float fraction=PortalPhysics.smooth(0,1,m);
            float captureScale=PortalPhysics.mix(grow,112*density/Math.max(anchor.width(),anchor.height()),fraction);
            float w=anchor.width()*captureScale,h=anchor.height()*captureScale;
            float fit=Math.min(1f,Math.min(box.width()/Math.max(1,w),box.height()/Math.max(1,h)));
            w*=fit;h*=fit;
            imageBounds.set(box.centerX()-w*.5f,box.centerY()-h*.5f,box.centerX()+w*.5f,box.centerY()+h*.5f);
            if(imageAlpha>0&&w>0&&h>0){
                canvas.save();
                float ir=rectangular?20*density:Math.min(w,h)*IconShape.radiusRatio(root.getContext(),shape);
                if(rectangular)ContinuousShape.build(mask,imageBounds,ir);
                else IconShape.path(mask,imageBounds,ir,shape);
                canvas.clipPath(mask);
                paint.setAlpha(Math.round(255*imageAlpha));
                canvas.drawBitmap(icon,null,imageBounds,paint);
                canvas.restore();
            }
        }
    }
}
