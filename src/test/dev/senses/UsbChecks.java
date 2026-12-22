package dev.senses;

import com.sun.jna.Pointer;
import java.lang.reflect.Proxy;

final class UsbChecks {
    int endpoint,opens,closes,queued;
    boolean resume=true,write=true;
    short[] last;

    static void run() { new UsbChecks().check(); }

    void check() {
        Device.SDL sdl=(Device.SDL)Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{Device.SDL.class},(self,method,args)->switch(method.getName()) {
                case "SDL_OpenAudioDeviceStream" -> {
                    assert endpoint!=0 && (int)args[0]==endpoint;
                    yield Pointer.createConstant(++opens);
                }
                case "SDL_ResumeAudioStreamDevice" -> (byte)(resume?1:0);
                case "SDL_GetAudioStreamQueued" -> queued;
                case "SDL_PutAudioStreamData" -> {
                    last=(short[])args[1];
                    yield (byte)(write?1:0);
                }
                case "SDL_DestroyAudioStream" -> { closes++; yield null; }
                default -> throw new AssertionError(method);
            });
        UsbAudio usb=new UsbAudio(sdl,()->endpoint,new Mixer());
        Settings settings=new Settings();
        usb.step(0,settings,0);
        assert !usb.ready && opens==0;
        endpoint=7;
        usb.step(100,settings,0);
        assert opens==0;
        usb.step(2500,settings,0);
        assert usb.ready && opens==1;
        settings.bluetooth="Off";
        HdAudio hd=usb.attachHd(settings);
        hd.write(new float[]{.6f,-.6f},1);
        usb.step(2505,settings,0);
        assert last[0]==0 && last[1]==0 && last[2]>0 && last[3]<0 : "Menu HD must reach USB grips";
        usb.focus(false,2510);
        hd.write(new float[]{.6f,-.6f},1);
        assert hd.queued()==0;
        usb.focus(true,2515);
        queued=1_000_000;
        usb.step(2550,settings,0);
        assert usb.ready;
        usb.step(4500,settings,0);
        assert !usb.ready && closes==1;
        queued=0;
        resume=false;
        usb.step(7000,settings,0);
        assert !usb.ready && closes==2;
        resume=true;
        usb.step(9500,settings,0);
        assert usb.ready && opens==3;
        usb.focus(false,9600);
        usb.focus(true,9700);
        usb.step(9701,settings,0);
        assert opens==3;
        hd.write(new float[]{.6f,-.6f},1);
        assert hd.queued()==1;
        usb.focus(true,9702,false);
        hd.write(new float[]{.6f,-.6f},1);
        assert hd.queued()==0 : "Keyboard must clear and mute grip cues";
        usb.focus(true,9703,true);
        usb.step(9704,settings,0);
        assert last[2]==0 && last[3]==0 && opens==3 : "No stale click or audio restart";
        hd.write(new float[]{.6f,-.6f},1);
        usb.step(9705,settings,0);
        assert last[2]>0 && last[3]<0;
        usb.focus(false,9800);
        endpoint=9;
        usb.focus(true,20000);
        usb.step(20001,settings,0);
        assert usb.ready && opens==4 && closes==3;
        write=false;
        usb.step(20002,settings,0);
        assert !usb.ready && closes==4;
        write=true;
        usb.step(23000,settings,0);
        assert usb.ready;
        usb.close();
        assert !usb.ready && opens==closes;
        System.out.println("USB endpoint delay, stalled queue, focus recovery and stream failures passed");
    }
}
