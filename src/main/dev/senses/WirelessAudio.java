package dev.senses;

import com.sun.jna.Pointer;
import java.io.IOException;
import java.util.concurrent.locks.LockSupport;

/** Dedicated BT audio writer. SDL still owns gamepad input, triggers and lights. */
final class WirelessAudio implements AutoCloseable {
    static final long PERIOD=1_000_000_000L*BluetoothReport.FRAMES/Mixer.RATE;
    private final Device.SDL sdl;
    private final Pointer hid;
    private final BluetoothReport reports=new BluetoothReport();
    private final short[] samples=new short[BluetoothReport.FRAMES*4];
    private final Mixer mixer;
    private final Thread thread;
    private volatile boolean running=true, failed;
    private volatile SpeakerEncoder encoder;
    private volatile Settings current;
    private volatile float gain;
    private volatile boolean sending;
    private volatile HdAudio hd;
    private boolean initialized;
    private int tail, speakerTail;

    WirelessAudio(Device.SDL sdl,String path,Mixer mixer) throws IOException {
        this.sdl=sdl;
        this.mixer=mixer;
        hid=sdl.SDL_hid_open_path(path);
        if (hid==null) throw new IOException("Bluetooth HID open failed: "+sdl.SDL_GetError());
        try {
            encoder=new SpeakerEncoder();
        } catch (IOException | RuntimeException | LinkageError e) {
            Device.log("Bluetooth speaker unavailable, keeping grip audio: "+e);
        }
        thread=new Thread(this::loop,"Senses Bluetooth audio");
        thread.setDaemon(true);
        thread.start();
    }

    HdAudio attachHd(Settings settings) {
        if (hd!=null) hd.stop();
        hd = new HdAudio(settings, () -> LockSupport.unpark(thread));
        return hd;
    }

    boolean hasHd() { return hd!=null; }
    boolean hdReady() { return available() && hd!=null && hd.available(); }
    void hdFocus(boolean focused) { if (hd!=null) hd.focus(focused); }

    boolean available() { return running && !failed; }
    boolean hasEncoder() { return encoder!=null; }
    boolean speaker(Settings settings) {
        return settings!=null && available() && encoder!=null && settings.bluetooth.equals("Full") && settings.speaker>0;
    }

    void update(Settings settings,float master) {
        gain=master;
        current=settings;
        if (!sending) LockSupport.unpark(thread);
    }

    void pause() {
        current=null;
        LockSupport.unpark(thread);
    }

    private void send(byte[] frame) throws IOException {
        // Windows HIDAPI may return the padded length of the largest output report.
        if (sdl.SDL_hid_write(hid,frame,frame.length)<frame.length)
            throw new IOException("Bluetooth audio write failed: "+sdl.SDL_GetError());
    }

    private void loop() {
        long deadline=System.nanoTime();
        try {
            while (running) {
                Settings settings=current;
                HdAudio cues=hd;
                // Menu cues run even when the gameplay mixer and speaker are paused.
                if (settings==null && (cues==null || (cues.queued()==0 && tail==0))) {
                    tail=speakerTail=0;
                    initialized=false;
                    sending=false;
                    if (running && current==null && (hd==null || hd.queued()==0)) LockSupport.park();
                    deadline=System.nanoTime();
                    continue;
                }
                sending=true;
                long left=deadline-System.nanoTime();
                if (left>0) { LockSupport.parkNanos(left); continue; }
                if (settings==null) java.util.Arrays.fill(samples,(short)0);
                else mixer.render(samples,settings,gain);
                if (cues!=null) cues.mix(samples);
                if (running && current==settings) transmit(settings);
                deadline+=PERIOD;
                long now=System.nanoTime();
                if (deadline<now) deadline=now+PERIOD; // never flood after a GC stall
            }
        } catch (IOException | RuntimeException | LinkageError e) {
            failed=true;
            if (hd!=null) hd.stop();
            Device.log("Bluetooth audio stopped. Triggers and LEDs remain available. "+e);
        }
    }

    private void transmit(Settings s) throws IOException {
        boolean sound=false,grip=false;
        for (int p=0;p<samples.length;p+=4) {
            sound|=samples[p]!=0 || samples[p+1]!=0;
            grip|=samples[p+2]!=0 || samples[p+3]!=0;
        }
        if (sound && speaker(s)) speakerTail=16;
        if (grip) tail=4;
        if (!speaker(s)) speakerTail=0;
        if (tail==0 && speakerTail==0) return;
        if (!initialized) { send(reports.initialize()); initialized=true; }
        byte[] packet=null;
        if (speakerTail>0) {
            speakerTail--;
            try { packet=encoder.encode(samples); }
            catch (IOException | RuntimeException | LinkageError e) {
                encoder.close();
                encoder=null;
                speakerTail=0;
                Device.log("Using Bluetooth grip audio only: "+e);
            }
        }
        if (tail>0) tail--;
        send(reports.frame(samples,packet));
    }

    public void close() {
        running=false;
        if (hd!=null) hd.stop();
        LockSupport.unpark(thread);
        boolean interrupted=false;
        while (thread.isAlive()) {
            try { thread.join(); } catch (InterruptedException e) { interrupted=true; }
        }
        if (encoder!=null) encoder.close();
        sdl.SDL_hid_close(hid);
        if (interrupted) Thread.currentThread().interrupt();
    }
}
