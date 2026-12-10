package com.aurora.launcher;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.function.BiConsumer;

/** Four corner grips; drag previews the size and commits only on release. */
final class ResizeHandles {
    static void install(FrameLayout host,View surface,WorkspaceCanvas canvas,
                        WorkspacePacking.Cell cell,int columns,int rows,
                        BiConsumer<Integer,Integer> commit,Runnable sizePicker){
        add(host,surface,canvas,cell,columns,rows,-1,-1,Gravity.TOP|Gravity.LEFT,commit,sizePicker);
        add(host,surface,canvas,cell,columns,rows,1,-1,Gravity.TOP|Gravity.RIGHT,commit,sizePicker);
        add(host,surface,canvas,cell,columns,rows,-1,1,Gravity.BOTTOM|Gravity.LEFT,commit,sizePicker);
        add(host,surface,canvas,cell,columns,rows,1,1,Gravity.BOTTOM|Gravity.RIGHT,commit,sizePicker);
    }
    private static void add(FrameLayout host,View surface,WorkspaceCanvas canvas,WorkspacePacking.Cell cell,
                            int columns,int rows,int sx,int sy,int gravity,
                            BiConsumer<Integer,Integer> commit,Runnable sizePicker){
        float density=host.getResources().getDisplayMetrics().density;
        int size=Math.round(28*density);
        TextView handle=new TextView(host.getContext());
        handle.setText("•");
        handle.setTextSize(22);
        handle.setTypeface(Typeface.DEFAULT_BOLD);
        handle.setTextColor(0xff16344b);
        handle.setGravity(Gravity.CENTER);
        handle.setBackground(AuraPalette.solid(host.getContext(),0xffaee8ff,14));
        handle.setContentDescription("Redimensionar cartão");
        handle.setFocusable(true);
        handle.setOnClickListener(v->sizePicker.run());
        host.addView(handle,new FrameLayout.LayoutParams(size,size,gravity));
        handle.setOnTouchListener(new View.OnTouchListener(){
            float x,y;
            int width=cell.width,height=cell.height;
            boolean moved;
            @Override public boolean onTouch(View v,MotionEvent e){
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        x=e.getRawX();y=e.getRawY();moved=false;
                        width=cell.width;height=cell.height;
                        canvas.getParent().requestDisallowInterceptTouchEvent(true);
                        surface.setPivotX(sx<0?surface.getWidth():0);
                        surface.setPivotY(sy<0?surface.getHeight():0);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx=sx*(e.getRawX()-x),dy=sy*(e.getRawY()-y);
                        moved=moved||Math.abs(dx)+Math.abs(dy)>8*density;
                        float w=Math.max(1,Math.min(columns,cell.width+dx/Math.max(1,canvas.cellWidth())));
                        float h=Math.max(1,Math.min(rows,cell.height+dy/Math.max(1,canvas.cellHeight())));
                        int nextW=Math.round(w),nextH=Math.round(h);
                        if(nextW!=width||nextH!=height){
                            if(host.getContext().getSharedPreferences("aurora",0).getBoolean("gridHaptics",true))
                                v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                            width=nextW;height=nextH;
                        }
                        surface.setScaleX(w/cell.width);
                        surface.setScaleY(h/cell.height);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        surface.setScaleX(1);surface.setScaleY(1);
                        surface.setPivotX(surface.getWidth()/2f);surface.setPivotY(surface.getHeight()/2f);
                        canvas.getParent().requestDisallowInterceptTouchEvent(false);
                        if(e.getActionMasked()==MotionEvent.ACTION_UP){
                            if(!moved)handle.performClick();
                            else commit.accept(width,height);
                        }
                        return true;
                    default:return true;
                }
            }
        });
    }
}
