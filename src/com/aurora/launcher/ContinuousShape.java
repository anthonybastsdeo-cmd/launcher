package com.aurora.launcher;

import android.graphics.Path;
import android.graphics.RectF;

final class ContinuousShape {
    private static final int SEGMENTS = 12;
    private static final float[] X = new float[SEGMENTS+1], Y = new float[SEGMENTS+1];
    private static final float[] DX = new float[SEGMENTS+1], DY = new float[SEGMENTS+1];
    static {
        float scale=1f/(3*SEGMENTS);
        for (int i=0;i<=SEGMENTS;i++){
            double t=i/(double)SEGMENTS;
            X[i]=(float)CornerCurve.x(t);
            Y[i]=(float)CornerCurve.y(t);
            DX[i]=(float)CornerCurve.dx(t)*scale;
            DY[i]=(float)CornerCurve.dy(t)*scale;
        }
    }
    private ContinuousShape(){}

    static void build(Path path,RectF box,float radius){
        path.reset();
        float r=Math.max(0,Math.min(radius,Math.min(box.width(),box.height())*.5f));
        if(r<=0){path.addRect(box,Path.Direction.CW);return;}
        path.moveTo(box.left+r,box.top);
        for(int corner=0;corner<4;corner++){
            path.lineTo(cx(box,r,corner,0,0),cy(box,r,corner,0,0));
            for(int i=0;i<SEGMENTS;i++){
                float xa=X[i]+DX[i],ya=Y[i]+DY[i];
                float xb=X[i+1]-DX[i+1],yb=Y[i+1]-DY[i+1];
                path.cubicTo(cx(box,r,corner,xa,ya),cy(box,r,corner,xa,ya),
                        cx(box,r,corner,xb,yb),cy(box,r,corner,xb,yb),
                        cx(box,r,corner,X[i+1],Y[i+1]),cy(box,r,corner,X[i+1],Y[i+1]));
            }
        }
        path.close();
    }
    private static float cx(RectF b,float r,int c,float x,float y){
        switch(c){
            case 0:return b.right-r+r*x;
            case 1:return b.right-r*y;
            case 2:return b.left+r-r*x;
            default:return b.left+r*y;
        }
    }
    private static float cy(RectF b,float r,int c,float x,float y){
        switch(c){
            case 0:return b.top+r*y;
            case 1:return b.bottom-r+r*x;
            case 2:return b.bottom-r*y;
            default:return b.top+r-r*x;
        }
    }
}
