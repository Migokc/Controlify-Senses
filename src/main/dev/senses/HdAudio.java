package dev.senses;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import javax.sound.sampled.AudioFormat;

/** Dedicated stereo grip queue. Controlify 2/3 clips overlap, 4.x streams append. */
final class HdAudio {
    private static final int CAPACITY = Mixer.RATE * 2;
    private final float[] ring = new float[CAPACITY * 2];
    private final Settings config;
    private final Runnable wake;
    private int head, size;
    private boolean focused = true, stopped;

    private final boolean wireless;
    HdAudio(Settings config,Runnable wake) { this(config,wake,true); }
    HdAudio(Settings config, Runnable wake,boolean wireless) {
        this.wireless=wireless;
        this.config = config;
        this.wake = wake;
    }

    synchronized boolean available() {
        return !stopped && (!wireless || !"Off".equals(config.bluetooth));
    }

    synchronized void focus(boolean active) {
        focused = active;
        if (!enabled()) size = 0;
    }

    synchronized void stop() {
        stopped = true;
        size = 0;
    }

    private boolean enabled() {
        return focused && config.haptics > 0 && available();
    }

    synchronized int queued() {
        if (!enabled()) size = 0;
        return size;
    }

    // The game reuses its float buffer after each call.
    synchronized void write(float[] stereo, int frames) {
        if (!enabled() || frames <= 0 || frames > stereo.length/2) return;
        int count = Math.min(frames, CAPACITY-size);
        for (int i=0; i<count; i++) {
            int p = ((head+size+i)%CAPACITY)*2;
            ring[p] = finite(stereo[i*2]);
            ring[p+1] = finite(stereo[i*2+1]);
        }
        size += count;
        wake.run();
    }

    private static float finite(float value) {
        return Float.isFinite(value) ? Math.max(-1,Math.min(1,value)) : 0;
    }

    // Controlify's Ogg decoder returns interleaved signed 16-bit PCM.
    synchronized void play(byte[] data, AudioFormat format) {
        if (!enabled() || format.getSampleSizeInBits()!=16 ||
                !AudioFormat.Encoding.PCM_SIGNED.equals(format.getEncoding())) return;
        int channels = format.getChannels();
        double rate = format.getSampleRate();
        if ((channels!=1 && channels!=2) || !(rate>=8000 && rate<=192000)) return;
        int frames = data.length/(channels*2);
        if (frames==0) return;
        int length = (int)Math.min(CAPACITY, Math.ceil(frames* (double)Mixer.RATE/rate));
        var pcm = ByteBuffer.wrap(data).order(format.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN).asShortBuffer();
        for (int i=0; i<length; i++) {
            double at = i*rate/Mixer.RATE;
            int a = Math.min((int)at, frames-1);
            int b = Math.min(a+1, frames-1);
            int p = ((head+i)%CAPACITY)*2;
            for (int side=0; side<2; side++) {
                int ch = channels==1 ? 0 : side;
                float x = pcm.get(a*channels+ch);
                float y = pcm.get(b*channels+ch);
                float sample = (x+(y-x)*(float)(at-a))/32768f;
                ring[p+side] = sample + (i<size ? ring[p+side] : 0);
            }
        }
        if (config.debug) Device.log("Controlify HD clip: "+frames+" frames at "+rate+" Hz, "+channels+" channels");
        size = Math.max(size,length);
        wake.run();
    }

    synchronized void mix(short[] quad) {
        int count = Math.min(queued(),quad.length/4);
        float gain = 32768f*config.haptics;
        for (int i=0; i<count; i++) {
            for (int side=0; side<2; side++) {
                int p = i*4+2+side;
                float sample = quad[p] + ring[head*2+side]*gain;
                quad[p] = (short)Math.max(-32768,Math.min(32767,Math.round(sample)));
            }
            head = (head+1)%CAPACITY;
        }
        size -= count;
    }
}
