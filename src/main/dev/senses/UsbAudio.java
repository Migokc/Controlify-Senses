package dev.senses;

import com.sun.jna.Pointer;
import java.util.function.IntSupplier;

/** Only the PCM thread opens, writes and closes the four-channel USB stream. */
final class UsbAudio implements AutoCloseable {
    private final Device.SDL sdl;
    private final IntSupplier findEndpoint;
    private final Mixer mixer;
    private final short[] samples=new short[Mixer.FRAMES*4];
    volatile HdAudio hd;
    HdAudio attachHd(Settings settings) {
        if (hd==null) hd=new HdAudio(settings,()->{},false);
        return hd;
    }
    private Pointer stream;
    private long retryAt=Long.MIN_VALUE, lastWrite;
    private long awaySince;
    private boolean away, warned;
    private volatile boolean reopen;
    volatile boolean ready;

    UsbAudio(Device.SDL sdl,IntSupplier findEndpoint,Mixer mixer) {
        this.sdl=sdl;
        this.findEndpoint=findEndpoint;
        this.mixer=mixer;
    }

    void focus(boolean focused,long now) {
        focus(focused,now,true);
    }

    void focus(boolean focused,long now,boolean enabled) {
        if (hd!=null) hd.focus(focused && enabled);
        if (!focused && !away) awaySince=now;
        if (focused && away && now-awaySince>=3000) reopen=true;
        away=!focused;
    }

    // Time is monotonic milliseconds. Return true when the writer can sleep.
    boolean step(long now,Settings settings,float volume) {
        if (reopen) {
            reopen=false;
            close();
            retryAt=now;
        }
        if (stream==null) {
            if (now<retryAt) return true;
            int id=findEndpoint.getAsInt();
            if (id==0) return retry(now,"waiting for a unique quad endpoint");
            stream=sdl.SDL_OpenAudioDeviceStream(id,new int[]{0x8010,4,Mixer.RATE},null,null);
            if (stream==null || sdl.SDL_ResumeAudioStreamDevice(stream)==0)
                return retry(now,"cannot open or resume the stream");
            lastWrite=now;
        }
        int queued=sdl.SDL_GetAudioStreamQueued(stream);
        if (queued<0) return retry(now,"queue unavailable");
        if (queued>=samples.length*2*4) {
            if (now-lastWrite>=1500) return retry(now,"queue stalled");
            return true;
        }
        mixer.render(samples,settings,volume);
        if (hd!=null) hd.mix(samples);
        if (sdl.SDL_PutAudioStreamData(stream,samples,samples.length*2)==0)
            return retry(now,"write failed");
        lastWrite=now;
        if (!ready) {
            ready=true;
            warned=false;
            Device.log("USB DualSense ready. Quad audio: true");
        }
        return false;
    }

    boolean retry(long now,String reason) {
        close();
        retryAt=now+2000;
        if (!warned) Device.log("USB audio retry in 2s, "+reason);
        warned=true;
        return true;
    }

    public void close() {
        ready=false;
        if (stream!=null) {
            Pointer old=stream;
            stream=null;
            sdl.SDL_DestroyAudioStream(old);
        }
    }
}
