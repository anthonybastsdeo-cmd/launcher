package io.homeassistant.companion.android.microwakeword;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Java binding for the Home Assistant microWakeWord JNI module. */
public final class MicroWakeWord implements AutoCloseable {
    static { System.loadLibrary("microwakeword"); }
    private final ByteBuffer data;
    private long handle;
    public MicroWakeWord(byte[] flatbuffer) {
        data = ByteBuffer.allocateDirect(flatbuffer.length).order(ByteOrder.nativeOrder());
        data.put(flatbuffer).rewind();
        handle = nativeCreate(data, 16000, 10, .97f, 5);
        if (handle == 0) throw new IllegalStateException("Detector indisponível");
    }
    public boolean detect(short[] samples) {return nativeProcessAudio(handle, samples);}
    public void reset() {nativeReset(handle);}
    public void close() {if(handle != 0) nativeDestroy(handle); handle = 0;}
    private static native long nativeCreate(ByteBuffer buffer,int rate,int step,float cutoff,int window);
    private static native boolean nativeProcessAudio(long handle,short[] samples);
    private static native void nativeReset(long handle);
    private static native void nativeDestroy(long handle);
}
