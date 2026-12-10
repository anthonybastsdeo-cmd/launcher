package com.aurora.launcher;

/** Motion and geometry adapted from Expressive Launcher LaunchPortal.kt (MIT). */
final class PortalPhysics {
    float progress, velocity;
    private float stiffnessScale=1f,dampingScale=1f;
    private int profile=FlowMath.BALANCED;
    private final FlowMath.State state=new FlowMath.State();
    void profile(int value){profile=value;}
    void tune(int stiffness,int damping){
        stiffnessScale=clamp(stiffness,65,145)/100f;
        dampingScale=clamp(damping,80,125)/100f;
    }
    static float clamp(float value,float low,float high){return Math.max(low,Math.min(high,value));}
    static float mix(float from,float to,float t){return from+(to-from)*t;}
    static float smooth(float start,float end,float p){
        float t=clamp((p-start)/(end-start),0,1);
        return t*t*(3-2*t);
    }

    void turnToward(boolean opening) {
        // Keep the drawn frame, redirect motion and brake near the destination.
        progress=clamp(progress,0,1);
        float distance=opening?1-progress:progress;
        float speed=Math.min(Math.abs(velocity),distance*10f);
        velocity=opening?speed:-speed;
    }

    void step(float target,float dt,boolean opening){
        float stiffness=(opening?300f:165f)*stiffnessScale*FlowMath.stiffness(profile);
        float damping=2f*(opening?.78f:.90f)*(float)Math.sqrt(stiffness)*dampingScale*FlowMath.dampingRatio(profile)/.92f;
        state.x=progress;state.v=velocity;state.step(target,dt,stiffness,damping);
        progress=state.x;velocity=state.v;
    }

    float deadline(boolean opening){
        return clamp((opening?.65f:.75f)*dampingScale*FlowMath.duration(profile)/(float)Math.sqrt(stiffnessScale),.45f,1.2f);
    }

    boolean settled(float target){
        return Math.abs(progress-target)<.0005f && Math.abs(velocity)<.025f;
    }

    static float grow(float p){
        return p>=0?1+.14f*smooth(0,.25f,p):Math.max(.6f,1+p*2.5f);
    }

    static float horizontal(float p){
        return (float)Math.pow(clamp((p-.06f)/.94f,0,1),1.35f);
    }

    static float vertical(float p){
        return (float)Math.pow(horizontal(p),1.5f);
    }
}
