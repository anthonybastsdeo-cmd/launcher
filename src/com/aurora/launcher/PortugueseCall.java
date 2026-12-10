package com.aurora.launcher;

import java.io.*;

/** Streaming template matching for Brazilian pronunciations of "E aí Jarvis".
 * One spectral vector every 20 ms; samples and matches stay in memory. */
final class PortugueseCall {
    private static final int[] BINS={2,4,6,8,11,14,18,23,29,36,45,56,69,85,104,127,154,188,230};
    private final float[][][] words;
    private final float[][] rows;
    private final double[] real=new double[512], imag=new double[512], win=new double[320];
    private final double[] cosine=new double[256],sine=new double[256];
    private final float[] band=new float[18];
    private int frames;
    private final float cutoff;
    PortugueseCall(InputStream src) throws IOException{this(src,.14f);}
    PortugueseCall(InputStream src,float threshold) throws IOException{
        cutoff=threshold;
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(src))){
            words=new float[in.readInt()][][];rows=new float[words.length][];
            for(int n=0;n<words.length;n++){
                int size=in.readInt();words[n]=new float[size][18];rows[n]=new float[size+1];
                for(float[] f:words[n])for(int j=0;j<18;j++)f[j]=in.readFloat();
            }
        }
        for(int i=0;i<320;i++)win[i]=.5-.5*Math.cos(2*Math.PI*i/319);
        for(int i=0;i<256;i++){cosine[i]=Math.cos(-2*Math.PI*i/512);sine[i]=Math.sin(-2*Math.PI*i/512);}
        reset();
    }
    void reset(){for(float[] r:rows)java.util.Arrays.fill(r,1000f);frames=0;}
    boolean detect(short[] audio){
        double power=0;
        for(int i=0;i<320;i++){power+=(double)audio[i]*audio[i];real[i]=audio[i]*win[i];}
        if(power/320<60*60){if(++frames>12)reset();return false;}frames=0;
        java.util.Arrays.fill(real,320,512,0);java.util.Arrays.fill(imag,0);
        for(int i=1,j=0;i<512;i++){
            int bit=256;for(; (j&bit)!=0;bit>>=1)j^=bit;j^=bit;
            if(i<j){double z=real[i];real[i]=real[j];real[j]=z;}
        }
        for(int len=2;len<=512;len*=2){
            int half=len/2;
            for(int i=0;i<512;i+=len)for(int j=0;j<half;j++){
                int a=i+j,b=a+half,k=j*512/len;
                double x=real[b]*cosine[k]-imag[b]*sine[k],y=real[b]*sine[k]+imag[b]*cosine[k];
                real[b]=real[a]-x;imag[b]=imag[a]-y;real[a]+=x;imag[a]+=y;
            }
        }
        float avg=0;for(int j=0;j<18;j++){
            double s=0;for(int k=BINS[j];k<BINS[j+1];k++)s+=real[k]*real[k]+imag[k]*imag[k];
            band[j]=(float)Math.log1p(s/(BINS[j+1]-BINS[j]));avg+=band[j]/18;
        }
        float norm=0;for(int j=0;j<18;j++){band[j]-=avg;norm+=band[j]*band[j];}
        float scale=(float)(1/Math.max(1,Math.sqrt(norm)));
        for(int j=0;j<18;j++)band[j]*=scale;
        for(int w=0;w<words.length;w++){
            float[] r=rows[w];float diag=0;r[0]=0;
            for(int i=1;i<r.length;i++){
                float old=r[i],dot=0;float[] template=words[w][i-1];
                for(int j=0;j<18;j++)dot+=band[j]*template[j];
                r[i]=1-dot+Math.min(diag,Math.min(old+.09f,r[i-1]+.09f));diag=old;
            }
            if(r[r.length-1]/(r.length-1)<cutoff)return true;
        }return false;
    }
}
