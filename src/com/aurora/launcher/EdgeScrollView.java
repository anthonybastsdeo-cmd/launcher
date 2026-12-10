package com.aurora.launcher;

import android.content.Context;
import android.view.HapticFeedbackConstants;
import android.widget.ScrollView;

/** A single tactile tick on reaching an edge during a user drag. */
final class EdgeScrollView extends ScrollView {
    private int lastEdge;
    EdgeScrollView(Context context){
        super(context);
    }
    @Override protected void onOverScrolled(int x,int y,boolean clampedX,boolean clampedY){
        super.onOverScrolled(x,y,clampedX,clampedY);
        int edge=clampedY?(y<=0?-1:1):0;
        if(edge!=0 && edge!=lastEdge && getContext().getSharedPreferences("aurora",0).getBoolean("gridHaptics",true)
                && getChildCount()>0 && getChildAt(0).getHeight()>getHeight()){
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
        lastEdge=edge;
    }
}
