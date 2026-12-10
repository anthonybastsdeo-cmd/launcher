package com.aurora.launcher;
public final class FlowMathTest {
    static int n;
    static void check(boolean yes){if(!yes)throw new AssertionError("flow check "+n);n++;}
    static FlowMath.State state(float x,float v){FlowMath.State s=new FlowMath.State();s.x=x;s.v=v;return s;}
    public static void main(String[] args){
        for(int profile=0;profile<3;profile++){
            for(float hz:new float[]{30,60,90,120,144})for(float stiffness:new float[]{65,100,145})for(float damping:new float[]{80,100,125}){
                float k=270*FlowMath.stiffness(profile)*stiffness/100;
                float d=2*FlowMath.dampingRatio(profile)*(float)Math.sqrt(k)*damping/100;
                FlowMath.State s=state(0,0);
                for(int i=0;i<(int)(hz*.3f);i++){s.step(1,1/hz,k,d);check(Float.isFinite(s.x)&&Float.isFinite(s.v));}
                float x=s.x,v=s.v;
                s.step(0,0,k,d);check(s.x==x&&s.v==v);
                for(int i=0;i<(int)(hz*2);i++){s.step(0,1/hz,k,d);check(Float.isFinite(s.x)&&Math.abs(s.x)<2);}
                check(Math.abs(s.x)<.001&&Math.abs(s.v)<.01);
                FlowMath.State a=state(.3f,1.4f),b=state(.3f,1.4f);
                a.step(1,.1f,k,d);for(int i=0;i<10;i++)b.step(1,.01f,k,d);
                check(Math.abs(a.x-b.x)<.00001&&Math.abs(a.v-b.v)<.0001);
            }
        }
        for(float[] p:new float[][]{{5.7f,8.4f},{7,8},{9,4}}){
            check(FlowMath.response(0,p[0],p[1])==0);check(FlowMath.response(1,p[0],p[1])==1);
            check(Math.abs(FlowMath.response(.0001f,p[0],p[1]))<.00001f);
            for(int i=0;i<=1000;i++){float y=FlowMath.response(i/1000f,p[0],p[1]);check(y>=0&&y<1.12f);}
        }
        check(FlowMath.completeGesture(.2f,2));check(!FlowMath.completeGesture(.4f,-2));check(!FlowMath.completeGesture(.01f,5));check(FlowMath.completeGesture(.8f,0));
        System.out.println(n+" verificações novas de fluidez, frequência, reversão e gesto aprovadas.");
    }
}
