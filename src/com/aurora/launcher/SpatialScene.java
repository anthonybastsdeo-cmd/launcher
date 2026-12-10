package com.aurora.launcher;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.drawable.Drawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import android.widget.ImageView;
import java.io.File;
import java.util.concurrent.Executor;

/** Two local image planes with bounded, filtered tilt input. */
final class SpatialScene implements SensorEventListener {
    private final Activity host;
    private final ImageView background,foreground;
    private final SharedPreferences prefs;
    private final Executor worker;
    private final SensorManager sensors;
    private final Sensor sensor;
    private final Runnable invalidateGlass;
    private final Matrix matrix=new Matrix();
    private String displayed;
    private int request;
    private boolean running,enabled,lock;
    private float offsetX,offsetY,baseX,baseY;
    private boolean calibrated;
    private long lastDraw;

    SpatialScene(Activity host,ImageView background,ImageView foreground,SharedPreferences prefs,
                 Executor worker,Runnable invalidateGlass){
        this.host=host;this.background=background;this.foreground=foreground;
        this.prefs=prefs;this.worker=worker;this.invalidateGlass=invalidateGlass;
        sensors=host.getSystemService(SensorManager.class);
        Sensor gravity=sensors==null?null:sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
        sensor=gravity!=null?gravity:sensors==null?null:sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        foreground.setVisibility(View.GONE);
        View.OnLayoutChangeListener layout=(v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot)refreshImage();};
        background.addOnLayoutChangeListener(layout);foreground.addOnLayoutChangeListener(layout);
    }

    File file(boolean lock){return new File(host.getFilesDir(),lock?"spatial-lock.png":"spatial-home.png");}

    void sync(boolean lock,boolean display,boolean resumed){
        this.lock=lock;
        enabled=prefs.getBoolean("spatialEnabled",false)&&display;
        syncForeground(enabled);
        PowerManager power=host.getSystemService(PowerManager.class);
        boolean animate=enabled&&resumed&&sensor!=null&&!prefs.getBoolean("reduceMotion",false)
                && android.animation.ValueAnimator.areAnimatorsEnabled()&&(power==null||!power.isPowerSaveMode());
        if(animate&&!running){
            calibrated=false;lastDraw=0;
            running=sensors.registerListener(this,sensor,SensorManager.SENSOR_DELAY_UI);
        }else if(!animate)stop();
        refreshImage();
    }

    private void syncForeground(boolean show){
        if(!show){
            if(displayed!=null){displayed=null;request++;foreground.setImageDrawable(null);}
            foreground.setVisibility(View.GONE);
            invalidateGlass.run();
            return;
        }
        File file=file(lock);
        String key=file.getName()+":"+file.lastModified()+":"+file.length();
        if(key.equals(displayed))return;
        displayed=key;
        int ticket=++request;
        foreground.setImageDrawable(null);
        foreground.setVisibility(View.GONE);
        if(!file.isFile())return;
        worker.execute(()->{
            BitmapFactory.Options options=new BitmapFactory.Options();
            options.inPreferredConfig=Bitmap.Config.ARGB_8888;
            Bitmap bitmap=BitmapFactory.decodeFile(file.getAbsolutePath(),options);
            host.runOnUiThread(()->{
                if(host.isDestroyed()||ticket!=request)return;
                if(bitmap!=null){foreground.setImageBitmap(bitmap);foreground.setVisibility(View.VISIBLE);refreshImage();invalidateGlass.run();}
            });
        });
    }

    void reload(){displayed=null;syncForeground(enabled);}
    void refreshImage(){
        if(!enabled){
            background.setScaleType(ImageView.ScaleType.CENTER_CROP);
            foreground.setScaleType(ImageView.ScaleType.CENTER_CROP);
            return;
        }
        float factor=StyleValues.value(prefs,"spatialDepth",45,5,100)/100f;
        float depth=StyleValues.value(prefs,"spatialForegroundDepth",70,0,100)/100f;
        float zoom=StyleValues.value(prefs,"spatialZoom",10,4,18)/100f;
        applyMatrix(background,offsetX*factor,offsetY*factor,zoom);
        if(foreground.getVisibility()==View.VISIBLE)
            applyMatrix(foreground,offsetX*factor*(1+depth),offsetY*factor*(1+depth),zoom);
    }

    private void applyMatrix(ImageView image,float x,float y,float zoom){
        Drawable drawable=image.getDrawable();
        if(drawable==null||image.getWidth()==0||image.getHeight()==0)return;
        int w=drawable.getIntrinsicWidth(),h=drawable.getIntrinsicHeight();
        if(w<=0||h<=0)return;
        float scale=Math.max(image.getWidth()/(float)w,image.getHeight()/(float)h)*(1+zoom);
        float roomX=Math.max(0,(w*scale-image.getWidth())*.5f);
        float roomY=Math.max(0,(h*scale-image.getHeight())*.5f);
        float dx=PortalPhysics.clamp(x,-1,1)*roomX;
        float dy=PortalPhysics.clamp(y,-1,1)*roomY;
        matrix.setScale(scale,scale);
        matrix.postTranslate(-roomX+dx,-roomY+dy);
        image.setScaleType(ImageView.ScaleType.MATRIX);
        image.setImageMatrix(matrix);
    }

    @Override public void onSensorChanged(SensorEvent event){
        if(!running)return;
        long now=SystemClock.uptimeMillis();
        if(now-lastDraw<48)return;
        lastDraw=now;
        float x=event.values[0],y=event.values[1];
        int rotation=host.getWindowManager().getDefaultDisplay().getRotation();
        if(rotation==android.view.Surface.ROTATION_90){float old=x;x=y;y=-old;}
        else if(rotation==android.view.Surface.ROTATION_180){x=-x;y=-y;}
        else if(rotation==android.view.Surface.ROTATION_270){float old=x;x=-y;y=old;}
        if(!calibrated){calibrated=true;baseX=x;baseY=y;}
        float nextX=PortalPhysics.clamp((x-baseX)/4f,-1,1);
        float nextY=PortalPhysics.clamp((y-baseY)/4f,-1,1);
        float beforeX=offsetX,beforeY=offsetY;
        offsetX+=(nextX-offsetX)*.22f;offsetY+=(nextY-offsetY)*.22f;
        if(Math.abs(offsetX-beforeX)+Math.abs(offsetY-beforeY)<.004f)return;
        refreshImage();invalidateGlass.run();
    }
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy){}
    void stop(){
        if(running&&sensors!=null)sensors.unregisterListener(this);
        running=false;calibrated=false;offsetX=offsetY=0;
    }

    void close(){
        stop();request++;foreground.setImageDrawable(null);
    }
}
