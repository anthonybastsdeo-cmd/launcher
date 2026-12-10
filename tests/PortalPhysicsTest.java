package com.aurora.launcher;
public class PortalPhysicsTest {
    private static int checks;
    private static void check(boolean ok){if(!ok)throw new AssertionError("portal check "+(checks+1));checks++;}
    public static void main(String[] args){
        PortalPhysics p=new PortalPhysics();
        check(p.progress==0);
        check(PortalPhysics.horizontal(0)==0 && PortalPhysics.vertical(0)==0);
        check(PortalPhysics.horizontal(1)==1 && PortalPhysics.vertical(1)==1);
        check(PortalPhysics.vertical(.5f)<PortalPhysics.horizontal(.5f));
        check(PortalPhysics.grow(.25f)>1 && PortalPhysics.grow(-.02f)<1);
        int i;
        for(i=0;i<60&&p.progress<.995f;i++)p.step(1,1f/60,true);
        check(i>=10&&i<=35);
        p.progress=1;p.velocity=0;
        for(i=0;i<60&&!p.settled(0);i++)p.step(0,1f/60,false);
        check(i>15&&i<=60&&Math.abs(p.progress)<.001f);
        p.progress=.45f;p.velocity=2;
        p.turnToward(false);
        check(p.progress==.45f);
        p.step(0,1f/120,false);
        check(p.progress<.45f);
        float before=p.progress;
        p.turnToward(true);
        check(p.progress==before);
        p.step(1,1f/120,true);
        check(p.progress>before);
        p.turnToward(false);
        for(i=0;i<60;i++)p.step(0,1f/60,false);
        check(p.settled(0));
        p.progress=0;p.velocity=0;
        for(i=0;i<20;i++)p.step(1,.05f,true);
        check(p.settled(1));
        for(int stiffness:new int[]{65,100,145})for(int damping:new int[]{80,100,125}){
            PortalPhysics tuned=new PortalPhysics();
            tuned.tune(stiffness,damping);
            for(int frame=0;frame<12;frame++)tuned.step(1,1f/60,true);
            float position=tuned.progress;
            tuned.turnToward(false);
            check(Math.abs(tuned.progress-PortalPhysics.clamp(position,0,1))<.00001f);
            for(int frame=0;frame<150;frame++)tuned.step(0,1f/60,false);
            check(tuned.settled(0));
            check(tuned.deadline(true)>=.45f&&tuned.deadline(false)<=1.2f);
        }
        System.out.println(checks+" testes do motor de animação aprovados.");
    }
}
