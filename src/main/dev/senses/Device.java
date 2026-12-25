package dev.senses;

import com.sun.jna.*;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.locks.LockSupport;

/** SDL gamepad calls run on the client thread. Audio writers own their output handles. */
final class Device implements AutoCloseable {
    interface SDL extends Library {
        byte SDL_InitSubSystem(int flags);
        void SDL_QuitSubSystem(int flags);
        void SDL_UpdateGamepads();
        byte SDL_GamepadSensorEnabled(Pointer pad,int type);
        byte SDL_SetGamepadSensorEnabled(Pointer pad,int type,byte enabled);
        byte SDL_GetGamepadSensorData(Pointer pad,int type,float[] data,int count);
        Pointer SDL_GetGamepads(int[] count);
        short SDL_GetGamepadVendorForID(int id);
        short SDL_GetGamepadProductForID(int id);
        Pointer SDL_OpenGamepad(int id);
        byte SDL_GamepadConnected(Pointer pad);
        byte SDL_GetGamepadTouchpadFinger(Pointer pad,int surface,int finger,byte[] down,float[] x,float[] y,float[] pressure);
        byte SDL_GetGamepadButton(Pointer pad,int button);
        short SDL_GetGamepadAxis(Pointer pad,int axis);
        void SDL_CloseGamepad(Pointer pad);
        int SDL_GetGamepadConnectionState(Pointer pad);
        String SDL_GetGamepadPath(Pointer pad);
        Pointer SDL_hid_open_path(String path);
        int SDL_hid_write(Pointer hid,byte[] data,long length);
        void SDL_hid_close(Pointer hid);
        byte SDL_SendGamepadEffect(Pointer pad, byte[] data, int length);
        Pointer SDL_GetAudioPlaybackDevices(int[] count);
        String SDL_GetAudioDeviceName(int id);
        byte SDL_GetAudioDeviceFormat(int id, int[] spec, Pointer samples);
        Pointer SDL_OpenAudioDeviceStream(int id, int[] spec, Pointer callback, Pointer data);
        byte SDL_ResumeAudioStreamDevice(Pointer stream);
        int SDL_GetAudioStreamQueued(Pointer stream);
        byte SDL_PutAudioStreamData(Pointer stream, short[] samples, int bytes);
        void SDL_DestroyAudioStream(Pointer stream);
        String SDL_GetError();
        void SDL_free(Pointer ptr);
    }
    interface Kernel extends Library {
        Pointer GetModuleHandleW(WString file);
        int GetModuleFileNameW(Pointer module, char[] file, int len);
    }
    static final int AUDIO = 0x10, GAMEPAD = 0x2000;
    final SDL sdl;
    volatile Settings config;
    float health=1, hurt;
    private final Mixer mixer;
    private final boolean shared;
    private final boolean audio;
    private Pointer pad;
    private UsbAudio usb;
    private String bluetoothPath;
    private WirelessAudio wireless;
    private boolean wirelessTried;
    private boolean routed, stationActive;
    private volatile boolean active;
    private int cooldown, refresh;
    private byte[] last;
    private final Lights.Startup startup=new Lights.Startup();
    private Thread writer;
    volatile float master = 1;
    private volatile boolean running;


    Device(Settings config, Mixer mixer) throws IOException {
        if (!Platform.isWindows() || !System.getProperty("os.arch").equals("amd64"))
            throw new IOException("This build needs Windows x64");
        this.config = config;
        this.mixer = mixer;
        Kernel kernel = Native.load("kernel32", Kernel.class);
        Pointer loaded = kernel.GetModuleHandleW(new WString("SDL3.dll"));
        shared = loaded != null;
        String path;
        if (shared) {
            char[] buf = new char[32768];
            int len = kernel.GetModuleFileNameW(loaded, buf, buf.length);
            if (len <= 0 || len >= buf.length) throw new IOException("Cannot resolve loaded SDL3");
            path = new String(buf, 0, len);
        } else {
            File file = Native.extractFromResourcePath("/dev/senses/SDL3.dll", Device.class.getClassLoader());
            file.deleteOnExit();
            path = file.getAbsolutePath();
        }
        sdl = Native.load(path, SDL.class);
        if (sdl.SDL_InitSubSystem(GAMEPAD) == 0) throw new IOException(sdl.SDL_GetError());
        audio = sdl.SDL_InitSubSystem(AUDIO) != 0;
        log((shared ? "Shared" : "Bundled") + " SDL3 initialized. Audio subsystem: " + audio);
    }

    // Forge does not always forward stdout from a native worker to latest.log.
    private static final java.util.function.Consumer<String> LOGGER=logger();
    private static java.util.function.Consumer<String> logger() {
        try {
            Object logger=Class.forName("org.slf4j.LoggerFactory").getMethod("getLogger",String.class)
                    .invoke(null,"Controlify Senses");
            var info=Class.forName("org.slf4j.Logger").getMethod("info",String.class);
            return message -> {
                try { info.invoke(logger,message); }
                catch (ReflectiveOperationException e) { System.out.println(message); }
            };
        } catch (ReflectiveOperationException | LinkageError e) { return System.out::println; }
    }
    static void log(String text) { LOGGER.accept("[Controlify Senses] "+text); }
    private int[] devices(boolean pads) {
        int[] count = {0};
        Pointer ptr = pads ? sdl.SDL_GetGamepads(count) : sdl.SDL_GetAudioPlaybackDevices(count);
        if (ptr == null) return new int[0];
        try { return ptr.getIntArray(0, count[0]); }
        finally { sdl.SDL_free(ptr); }
    }

    int findPad() {
        int found = 0;
        for (int id : devices(true)) {
            int product = sdl.SDL_GetGamepadProductForID(id) & 0xffff;
            if (sdl.SDL_GetGamepadVendorForID(id) != 0x054c || (product != 0x0ce6 && product != 0x0df2)) continue;
            if (found != 0) return 0; // never guess between controllers
            found = id;
        }
        return found;
    }

    int findAudio() {
        if (!audio) return 0;
        int found = 0;
        for (int id : devices(false)) {
            String name = sdl.SDL_GetAudioDeviceName(id);
            if (name == null) continue;
            name = name.toLowerCase(Locale.ROOT);
            if (!name.contains("dualsense") && !name.contains("wireless controller") && !name.contains("ps5")) continue;
            int[] format = new int[3];
            if (sdl.SDL_GetAudioDeviceFormat(id, format, null) == 0 || format[1] != 4) continue;
            if (found != 0) return 0;
            found = id;
        }
        return found;
    }

    private void connect() {
        int id = findPad();
        if (id == 0) return;
        pad = sdl.SDL_OpenGamepad(id);
        if (pad == null) return;
        String path=sdl.SDL_GetGamepadPath(pad);
        boolean bluetooth=isBluetooth(sdl.SDL_GetGamepadConnectionState(pad),path);
        if (bluetooth) {
            bluetoothPath=path;
            log("Bluetooth DualSense detected. Audio mode: "+config.bluetooth);
            return;
        }
        if (audio) {
            usb=new UsbAudio(sdl,this::findAudio,mixer);
            running=true;
            writer=new Thread(this::pump,"Senses PCM");
            writer.setDaemon(true);
            writer.start();
        } else log("USB DualSense opened without SDL audio");
    }

    static boolean isBluetooth(int state,String path) {
        // Windows HID Bluetooth service UUID also identifies pads with an unknown SDL state.
        return state==2 || (state!=1 && path!=null && path.toLowerCase(Locale.ROOT).contains("{00001124-"));
    }

    boolean bluetoothConnected() { return bluetoothPath!=null; }

    private final byte[] down=new byte[1];
    private final float[] touchX=new float[1],touchY=new float[1],pressure=new float[1];
    boolean sample(TouchPath.Motion motion,boolean tick) {
        boolean touched=(!tick || poll(true)) && pad!=null
                && sdl.SDL_GetGamepadTouchpadFinger(pad,0,0,down,touchX,touchY,pressure)!=0 && down[0]!=0;
        return motion.sample(touched,touchX[0],touchY[0]);
    }
    float trigger(boolean use) {
        if (pad==null) return 0;
        return Math.max(0,sdl.SDL_GetGamepadAxis(pad,(use ^ config.swap)?4:5)/32767f);
    }

    boolean navigating() {
        if (pad==null) return true;
        // SDL gamepad buttons 11..14 are the D-pad. Axes 0 and 1 are the left stick.
        for(int i=11;i<=14;i++) if(sdl.SDL_GetGamepadButton(pad,i)!=0) return true;
        return Math.abs((int)sdl.SDL_GetGamepadAxis(pad,0))>12000 || Math.abs((int)sdl.SDL_GetGamepadAxis(pad,1))>12000;
    }

    // Register while Controlify is constructing its controller, even at the title screen.
    // Never start gameplay effects, speaker routing or lights for a menu interaction.
    HdAudio openHd(boolean allowUsb) {
        if (pad!=null && sdl.SDL_GamepadConnected(pad)==0) disconnect();
        if (pad==null) connect();
        if (bluetoothPath==null) return allowUsb && usb!=null ? usb.attachHd(config) : null;
        if (!wirelessReady()) return null;
        return wireless.attachHd(config);
    }

    boolean hdReady() {
        return (wireless!=null && wireless.hdReady()) || (usb!=null && usb.hd!=null);
    }

    void hdFocus(boolean focused,boolean enabled) {
        if (usb!=null) usb.focus(focused,System.nanoTime()/1_000_000,enabled);
        if (wireless!=null) wireless.hdFocus(focused && enabled);
    }

    private boolean wirelessReady() {
        if (bluetoothPath==null) return false;
        if (config.bluetooth.equals("Off")) {
            // Keep Controlify's callback bound across an Off -> Full settings change.
            if (wireless!=null && wireless.hasHd()) {
                wireless.pause();
                return false;
            }
            if (wireless!=null) wireless.close();
            wireless=null;
            wirelessTried=false;
            return false;
        }
        if (!wirelessTried) {
            wirelessTried=true;
            try {
                wireless=new WirelessAudio(sdl,bluetoothPath,mixer);
                log("Bluetooth HID opened. Opus encoder ready: "+wireless.hasEncoder());
            } catch (IOException | RuntimeException | LinkageError e) {
                log("Bluetooth audio unavailable. Keeping triggers and LEDs: "+e);
            }
        }
        return wireless!=null && wireless.available();
    }

    private void pump() {
        try (UsbAudio output=usb) {
            while (running) {
                long now=System.nanoTime()/1_000_000;
                boolean wait;
                try { wait=output.step(now,config,active ? master : 0); }
                catch (RuntimeException e) { wait=output.retry(now,e.toString()); }
                if (wait) LockSupport.parkNanos(output.ready ? 2_000_000L : 50_000_000L);
            }
        }
    }

    private boolean poll(boolean needed) {
        if (!shared) sdl.SDL_UpdateGamepads();
        if (pad != null && sdl.SDL_GamepadConnected(pad) == 0) disconnect();
        if (pad == null && needed && --cooldown <= 0) {
            cooldown = 40;
            connect();
        }
        return pad!=null;
    }

    private final Lights.Transition lightbar=new Lights.Transition();
    private void lights(byte[] report,float damage,Lights.Context scene) {
        long now=System.nanoTime()/1_000_000;
        Lights.apply(report,config,health,damage,now,scene);
        lightbar.apply(report,config.mode,scene,damage,now);
    }

    void menu(Lights.Context screen, boolean station) {
        if (!poll(true)) return;
        // Stop the game audio, free both triggers and restore the headset on entry.
        // Subsequent menu updates touch only the selected LED channels.
        byte[] report;
        if (active && !stationActive) {
            pauseAudio();
            report=Effects.FREE.report(false,false,routed);
            if (last==null || (last[0]&12)==0) report[0]&=~12;
            routed=false;
        } else report=new byte[47];
        if (stationActive && !station) pauseAudio();
        stationActive=station;
        if (station) {
            active=true;
            master=1;
            if (wirelessReady()) wireless.update(config,1);
        }
        lights(report,0,screen);
        send(report);
    }

    boolean tick(Effects.Pair effect, boolean playing) {
        if (!poll(playing)) return false;
        if (!playing) {
            if (active || last!=null) release();
            return false;
        }
        if (stationActive) pauseAudio();
        active = true;
        boolean bt=wirelessReady();
        boolean quad = usb!=null && usb.ready;
        boolean speaker = (quad && config.speaker > 0) || (bt && wireless.speaker(config));
        byte[] report = effect.report(config.swap, speaker, routed && !speaker);
        // On Bluetooth the subpacket tag selects the speaker. Enable noise cancellation.
        if (bt && speaker) report[7]=0x08;
        // Reassert the motor power and haptic filter without touching mic mute or emulated rumble.
        if (bt && config.haptics>0) report[1]|=0x60;
        if (!config.triggers) report[0] &= ~0x0c;
        lights(report,hurt,Lights.Context.PLAY);
        if (!send(report)) return false;
        routed = speaker;
        if (bt) wireless.update(config,master);
        return quad || bt;
    }

    private boolean send(byte[] report) {
        if (startup.reset(System.nanoTime()/1_000_000,bluetoothConnected(),(report[1]&20)!=0)) {
            byte[] reset=new byte[47];
            reset[1]=8;
            sdl.SDL_SendGamepadEffect(pad,reset,reset.length);
            // Give the reset its own HID update before sending the saved colors.
            report[1]&=~20;
            refresh=0;
        }
        if ((report[0]!=0 || report[1]!=0) && (!Arrays.equals(last, report) || --refresh <= 0)) {
            if (sdl.SDL_SendGamepadEffect(pad, report, report.length) == 0) {
                log("Effect rejected: " + sdl.SDL_GetError());
                disconnect();
                return false;
            }
            last = report;
            refresh = 5;
        }
        return true;
    }

    private void pauseAudio() {
        stationActive=false;
        active = false;
        if (wireless!=null) wireless.pause();
        mixer.clear();
    }

    private void release() {
        startup.restart();
        lightbar.reset();
        pauseAudio();
        if (last != null && pad != null) {
            byte[] reset = Effects.FREE.report(false, false, routed);
            reset[0] &= (byte)(0xf3 | (last[0]&12));
            Lights.release(reset,last);
            sdl.SDL_SendGamepadEffect(pad, reset, reset.length);
        }
        last = null;
        routed = false;
    }

    private CastSampler sampler;
    CastSampler startCast(float sensitivity) {
        stopCast();
        return sampler=pad==null?null:CastSampler.open(sdl,pad,config.swap?5:4,sensitivity);
    }

    void stopCast() {
        if (sampler!=null) sampler.close();
        sampler=null;
    }

    private void disconnect() {
        stopCast();
        release();
        running = false;
        if (writer != null) {
            LockSupport.unpark(writer);
            boolean interrupted = false;
            while (writer.isAlive()) {
                try { writer.join(); } catch (InterruptedException e) { interrupted = true; }
            }
            if (interrupted) Thread.currentThread().interrupt();
            writer = null;
        }
        if (usb!=null && usb.hd!=null) usb.hd.stop();
        usb=null;
        if (wireless!=null) wireless.close();
        wireless=null;
        bluetoothPath=null;
        wirelessTried=false;
        mixer.clear();
        if (pad != null) sdl.SDL_CloseGamepad(pad);
        pad = null;
    }

    public void close() {
        disconnect();
        if (audio) sdl.SDL_QuitSubSystem(AUDIO);
        sdl.SDL_QuitSubSystem(GAMEPAD);
    }
}
