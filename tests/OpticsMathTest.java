package com.aurora.launcher;

import java.util.Arrays;
import java.util.Random;

public final class OpticsMathTest {
    private static int checks;
    private static void check(boolean valid){
        if(!valid)throw new AssertionError("optics "+(checks+1));
        checks++;
    }
    public static void main(String[] args){
        check(OpticsMath.smoother(0)==0 && OpticsMath.smoother(1)==1);
        check(OpticsMath.smoother(-9)==0 && OpticsMath.smoother(4)==1);
        check(OpticsMath.smoother(Float.NaN)==0);
        float last=0;
        for(int i=0;i<=100;i++){
            float t=i/100f,value=OpticsMath.smoother(t);
            check(value>=last-1e-5f && value>=0 && value<=1.000001f);
            check(Math.abs(value+OpticsMath.smoother(1-t)-1)<1e-5f);last=value;
        }
        check(OpticsMath.smoother(.001f)<.000001f);
        check(1-OpticsMath.smoother(.999f)<.000002f);
        check(OpticsMath.resistance(Float.NaN,50)==0);
        check(OpticsMath.resistance(7,0)==0);
        last=0;
        for(int i=0;i<1000;i++){
            float value=OpticsMath.resistance(i,90);
            check(value>=last && value<90);
            check(Math.abs(value+OpticsMath.resistance(-i,90))<.000001f);last=value;
        }
        int[] pixels=new int[15],pass=new int[15],out=new int[15];
        Arrays.fill(pixels,0xff3468ac);
        OpticsMath.blur(pixels,pass,5,3,4,true);
        OpticsMath.blur(pass,out,5,3,4,false);
        check(Arrays.equals(pixels,out));
        Random random=new Random(20261203L);
        for(int w:new int[]{1,2,7,13})for(int h:new int[]{1,3,9})for(int radius=0;radius<=6;radius++){
            int[] input=new int[w*h],actual=new int[w*h];
            for(int i=0;i<input.length;i++)input[i]=random.nextInt();
            for(boolean horizontal:new boolean[]{true,false}){
                OpticsMath.blur(input,actual,w,h,radius,horizontal);
                for(int y=0;y<h;y++)for(int x=0;x<w;x++){
                    int a=0,r=0,g=0,b=0,n=radius*2+1;
                    for(int off=-radius;off<=radius;off++){
                        int sx=Math.max(0,Math.min(w-1,x+(horizontal?off:0)));
                        int sy=Math.max(0,Math.min(h-1,y+(horizontal?0:off)));
                        int value=input[sy*w+sx];
                        a+=value>>>24;r+=(value>>>16)&255;g+=(value>>>8)&255;b+=value&255;
                    }
                    int expected=(a/n)<<24|(r/n)<<16|(g/n)<<8|b/n;
                    check(expected==actual[y*w+x]);
                }
            }
        }
        System.out.println(checks+" verificações de óptica, resistência e desfoque aprovadas.");
    }
}
