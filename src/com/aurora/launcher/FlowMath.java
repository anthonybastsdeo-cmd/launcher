package com.aurora.launcher;

/** Closed-form damped oscillator; frame partition independence, no integration drift. */
final class FlowMath {
    static final int SOFT=0,BALANCED=1,QUICK=2;
    static float stiffness(int profile){return profile==SOFT?.78f:profile==QUICK?1.35f:1f;}
    static float dampingRatio(int profile){return profile==SOFT?.84f:profile==QUICK?1f:.92f;}
    static float duration(int profile){return profile==SOFT?1.16f:profile==QUICK?.82f:1f;}
    static float clamp(float x,float min,float max){return Math.max(min,Math.min(max,x));}
    static float smooth(float x){x=clamp(x,0,1);return x*x*(3-2*x);}
    static float projected(float position,float velocity){return position+clamp(velocity,-6,6)*.14f;}
    static boolean completeGesture(float position,float velocity){
        return position>.06f&&projected(position,velocity)>.39f&&velocity>-.9f;
    }
    static final class State {
        float x,v;
        void step(float target,float dt,float k,float damping){
            if(!Float.isFinite(dt)||dt<=0)return;
            dt=Math.min(dt,.1f);
            double y=x-target, velocity=v,a=damping*.5,w2=k-a*a;
            double e=Math.exp(-a*dt),newY,newV;
            if(w2>1e-5){
                double w=Math.sqrt(w2),c=Math.cos(w*dt),s=Math.sin(w*dt);
                newY=e*(y*c+(velocity+a*y)*s/w);
                newV=e*(velocity*c-(a*velocity+k*y)*s/w);
            }else if(w2 < -1e-5){
                double w=Math.sqrt(-w2),r1=-a+w,r2=-a-w;
                double c1=(velocity-r2*y)/(r1-r2),c2=y-c1;
                double e1=Math.exp(r1*dt),e2=Math.exp(r2*dt);
                newY=c1*e1+c2*e2;newV=r1*c1*e1+r2*c2*e2;
            }else{
                double b=velocity+a*y;
                newY=e*(y+b*dt);newV=e*(velocity-a*b*dt);
            }
            x=(float)(target+newY);v=(float)newV;
        }
    }
    static float response(float t,float decay,float frequency){
        if(t<=0)return 0;if(t>=1)return 1;
        double phase=frequency*t;
        double residual=Math.exp(-decay*t)*(Math.cos(phase)+decay/frequency*Math.sin(phase));
        // Fade only the final small residual, with a smooth derivative at both endpoints.
        return (float)(1-residual*(1-smooth((t-.82f)/.18f)));
    }
}
