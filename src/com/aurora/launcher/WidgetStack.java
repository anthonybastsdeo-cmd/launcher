package com.aurora.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;

/**
 * Pilha vertical de cartões. O cartão acompanha o dedo, o próximo (ou o anterior) entra junto,
 * e dá para voltar antes de soltar. Ao soltar, o cartão termina ou reverte a partir da posição atual.
 * O botão de página continua funcionando com TalkBack e teclado.
 */
final class WidgetStack extends LinearLayout {
    private final FrameLayout cards;
    private final TextView next;
    private final String[] names={"Relógio","Calendário","Bateria"};
    private int page;
    private float start;
    private boolean sliding;
    /** Deslocamento atual do dedo em px: negativo leva ao próximo, positivo ao anterior. */
    private float offset;
    private int neighborDirection;
    private int neighbor;
    /** Mola de acabamento: continua com a velocidade do dedo e pode ser agarrada de novo a qualquer instante. */
    private final SpringRunner settle=new SpringRunner(new SpringRunner.Listener(){
        @Override public void onFrame(float x){render(x*settleUnit);}
        @Override public void onEnd(){finish(settleCommit,settleDirection);}
    });
    private float settleUnit=1f;
    private boolean settleCommit;
    private int settleDirection;
    private VelocityTracker velocity;
    private boolean resume;

    WidgetStack(Context c,View clock,View calendar,View battery){
        super(c);setOrientation(VERTICAL);
        cards=new FrameLayout(c);
        cards.setClipChildren(true);
        addView(cards,new LayoutParams(-1,0,1));
        for(View card:new View[]{clock,calendar,battery})cards.addView(card,new FrameLayout.LayoutParams(-1,-1));
        next=new TextView(c);next.setGravity(Gravity.CENTER);next.setTextSize(13);next.setTextColor(AuraPalette.INK);
        next.setBackground(PanelMaterial.action(c,18));
        LayoutParams control=new LayoutParams(-2,dp(44));control.gravity=Gravity.CENTER_HORIZONTAL;
        next.setPadding(dp(14),0,dp(14),0);addView(next,control);
        next.setOnClickListener(v->{cancelSettle();select(page+1,1);});
        select(c.getSharedPreferences("aurora",0).getInt("stackPage",0),0);
    }

    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}

    private void reset(View v){
        v.animate().cancel();
        v.setTranslationY(0);v.setScaleX(1);v.setScaleY(1);v.setRotationX(0);v.setAlpha(1);
    }

    private void select(int index,int direction){
        page=Math.floorMod(index,names.length);
        offset=0;neighborDirection=0;
        for(int i=0;i<cards.getChildCount();i++){
            View v=cards.getChildAt(i);reset(v);
            v.setVisibility(i==page?VISIBLE:GONE);
        }
        next.setText(names[page]+"   "+(page+1)+"/3");
        next.setContentDescription(names[page]+". Mostrar "+names[(page+1)%3]);
        if(direction==0)return;
        getContext().getSharedPreferences("aurora",0).edit().putInt("stackPage",page).apply();
        if(!PanelMotion.reduced(getContext()) && ValueAnimator.areAnimatorsEnabled()){
            View v=cards.getChildAt(page);v.setTranslationY(dp(12)*direction);v.setAlpha(.74f);
            v.animate().translationY(0).alpha(1).setDuration(220).setInterpolator(new DecelerateInterpolator()).start();
        }
    }

    /** Desenha o estado da pilha para um deslocamento do dedo. 0 mostra só o cartão atual. */
    private void render(float shift){
        offset=shift;
        View current=cards.getChildAt(page);
        int height=Math.max(1,cards.getHeight());
        if(shift==0){
            if(neighborDirection!=0)cards.getChildAt(neighbor).setVisibility(GONE);
            neighborDirection=0;reset(current);return;
        }
        int direction=StackMath.direction(shift);
        float p=Math.min(1f,Math.abs(shift)/height);
        if(neighborDirection!=direction){
            if(neighborDirection!=0)cards.getChildAt(neighbor).setVisibility(GONE);
            neighborDirection=direction;
            neighbor=Math.floorMod(page+direction,names.length);
            cards.getChildAt(neighbor).setVisibility(VISIBLE);
        }
        View incoming=cards.getChildAt(neighbor);
        current.setTranslationY(shift*.55f);
        current.setScaleX(1-.05f*p);current.setScaleY(1-.05f*p);
        current.setAlpha(1-.5f*p);
        incoming.setTranslationY(StackMath.incomingTranslation(shift,height));
        incoming.setScaleX(.95f+.05f*p);incoming.setScaleY(.95f+.05f*p);
        incoming.setAlpha(.45f+.55f*p);
    }

    private void cancelSettle(){settle.stop();}

    /** Termina ou reverte a partir do deslocamento atual, sem salto e levando a velocidade do dedo. */
    private void release(float velocityY){
        int height=Math.max(1,cards.getHeight());
        int direction=StackMath.direction(offset);
        boolean commit=StackMath.commit(offset,height,velocityY,dp(500));
        float to=commit?-direction*(float)height:0f;
        if(offset==to){finish(commit,direction);return;}
        if(PanelMotion.reduced(getContext())||!ValueAnimator.areAnimatorsEnabled()){render(to);finish(commit,direction);return;}
        cancelSettle();
        settleUnit=height;settleCommit=commit;settleDirection=direction;
        SpringTrack track=settle.track;
        float scale=FlowMath.duration(MotionProfile.get(getContext()));
        track.tune(26f/scale,SpringTrack.CRITICAL);
        track.stopAtTarget=true;
        track.set(offset/height,Math.max(-9f,Math.min(9f,velocityY/height)));
        settle.maxSeconds(.9f);
        settle.start(to/height);
    }

    private void finish(boolean commit,int direction){
        if(commit)select(page+direction,direction);
        else{render(0);}
        sliding=false;
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
            start=e.getY();sliding=false;getParent().requestDisallowInterceptTouchEvent(start<cards.getBottom());
            if(settle.running()){
                // Dedo novo durante a animação: continua de onde o cartão está.
                cancelSettle();sliding=true;resume=true;start=e.getY()-offset;return true;
            }
        }else if(e.getActionMasked()==MotionEvent.ACTION_MOVE && start<cards.getBottom() &&
                Math.abs(e.getY()-start)>ViewConfiguration.get(getContext()).getScaledTouchSlop()){
            sliding=true;return true;
        }
        return false;
    }

    @Override public boolean onTouchEvent(MotionEvent e){
        if(velocity==null)velocity=VelocityTracker.obtain();
        velocity.addMovement(e);
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                if(resume){resume=false;sliding=true;}
                else if(settle.running()){cancelSettle();start=e.getY()-offset;sliding=true;}
                else start=e.getY();
                return true;
            case MotionEvent.ACTION_MOVE:
                if(sliding||Math.abs(e.getY()-start)>ViewConfiguration.get(getContext()).getScaledTouchSlop()){
                    sliding=true;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    // O dedo controla o cartão; passar de volta pelo ponto inicial inverte a direção.
                    render(e.getY()-start);
                }
                return true;
            case MotionEvent.ACTION_UP:{
                velocity.computeCurrentVelocity(1000);
                float vy=velocity.getYVelocity();
                recycle();
                if(sliding)release(vy);
                else performClick();
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                recycle();
                if(sliding)release(0);
                return true;
            default:
                return true;
        }
    }

    private void recycle(){if(velocity!=null){velocity.recycle();velocity=null;}}

    @Override protected void onDetachedFromWindow(){
        cancelSettle();recycle();
        super.onDetachedFromWindow();
    }

    @Override public boolean performClick(){super.performClick();return true;}
}
