package com.aurora.launcher;

public final class CornerCurveTest {
    private static int checks;
    private static void check(boolean condition){
        if(!condition)throw new AssertionError("Corner check "+(checks+1));
        checks++;
    }
    public static void main(String[] args){
        check(CornerCurve.x(0)==0 && CornerCurve.y(0)==0);
        check(CornerCurve.x(1)==1 && CornerCurve.y(1)==1);
        check(CornerCurve.dy(0)==0 && CornerCurve.dx(1)==0);
        check(CornerCurve.dx(0)>0&&CornerCurve.dy(1)>0);
        check(CornerCurve.dy(.00001)<.000001 && CornerCurve.dx(.99999)<.000001);
        double oldX=0,oldY=0;
        for(int i=1;i<=100;i++){
            double t=i/100.0,x=CornerCurve.x(t),y=CornerCurve.y(t);
            check(x>=oldX&&y>=oldY && x<=1&&y<=1);
            check(Math.abs(x+CornerCurve.y(1-t)-1)<1e-10);
            check(CornerCurve.dx(t)>=0&&CornerCurve.dy(t)>=0);
            oldX=x;oldY=y;
        }
        System.out.println(checks+" verificações da curva contínua aprovadas.");
    }
}
