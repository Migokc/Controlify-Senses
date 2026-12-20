package dev.senses;

import com.sun.jna.*;
import java.io.File;
import java.util.Arrays;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

final class WirelessChecks {
    interface Decoder extends Library {
        Pointer opus_decoder_create(int rate,int channels,int[] error);
        int opus_decode(Pointer state,byte[] data,int len,short[] out,int frames,int fec);
        void opus_decoder_destroy(Pointer state);
    }

    private static int checksum(byte[] packet) {
        return ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN).getInt(packet.length-4);
    }

    private static void controlifyHd() {
        Settings settings=new Settings();
        settings.haptics=1;
        settings.bluetooth="Haptics only";
        HdAudio hd=new HdAudio(settings,()->{});
        short[] frame=new short[BluetoothReport.FRAMES*4];
        var format=new javax.sound.sampled.AudioFormat(44100,16,2,true,false);
        ByteBuffer data=ByteBuffer.allocate(441*4).order(ByteOrder.LITTLE_ENDIAN);
        for (int i=0;i<441;i++) data.putShort((short)16384).putShort((short)-8192);
        hd.play(data.array(),format);
        assert hd.queued()==480;
        hd.mix(frame);
        assert hd.queued()==0 && frame[0]==0 && frame[1]==0;
        assert frame[2]==16384 && frame[3]==-8192 && frame[4*480+2]==0;
        byte[] report=new BluetoothReport().frame(frame,null);
        assert report[13]==64 && report[14]==-32;
        float[] stereo={1f,-1f,.5f,-.5f};
        hd.write(stereo,2);
        Arrays.fill(stereo,0);
        hd.write(new float[]{.25f,Float.NaN},1);
        assert hd.queued()==3;
        hd.mix(frame);
        assert frame[2]==32767 && frame[3]==Short.MIN_VALUE;
        assert frame[6]==32767 && frame[7]==-24576 && frame[10]==24576 && frame[11]==-8192;
        hd.play(data.array(),format);
        hd.focus(false);
        hd.play(data.array(),format);
        assert hd.queued()==0;
        hd.focus(true);
        settings.bluetooth="Off";
        hd.write(new float[]{1,1},1);
        assert hd.queued()==0;
        settings.bluetooth="Full";
        hd.play(new byte[]{0,32},new javax.sound.sampled.AudioFormat(48000,16,1,true,false));
        hd.play(new byte[]{32,0},new javax.sound.sampled.AudioFormat(48000,16,1,true,true));
        Arrays.fill(frame,(short)0);
        hd.mix(frame);
        assert frame[2]==16384 && frame[3]==16384;
        hd.stop();
        hd.play(data.array(),format);
        assert hd.queued()==0;
        System.out.println("Controlify HD stereo, menu cues, overlap, stream order and mute passed");
    }

    static void run() throws Exception {
        controlifyHd();
        assert Device.isBluetooth(2,null);
        assert Device.isBluetooth(0,"hid#{00001124-0000-1000-8000-00805f9b34fb}");
        assert !Device.isBluetooth(1,"hid#vid_054c");
        Settings options=new Settings();
        options.bluetooth="Haptics only";
        Settings restored=new Settings();
        var old=options.values();
        old.setProperty("btGain","1");
        restored.load(old);
        assert restored.values().equals(options.values());
        assert !restored.values().containsKey("btGain");
        assert restored.bluetooth.equals(options.bluetooth);
        BluetoothReport wire=new BluetoothReport();
        // Independent zlib vectors for the control block and opposite constant grip signals.
        assert checksum(wire.initialize())==0x49a707de;
        short[] quad=new short[512*4];
        for(int i=0;i<512;i++) {
            quad[4*i+2]=16384;
            quad[4*i+3]=-16384;
        }
        byte[] h=wire.frame(quad,null);
        assert h.length==142 && h[0]==0x32 && h[1]==16 && h[10]==0;
        assert checksum(h)==0x34519ee6;
        for (int i=13;i<77;i+=2) assert h[i]==64 && h[i+1]==-64;
        BluetoothReport both=new BluetoothReport();
        byte[] full=both.frame(quad,new byte[200]);
        assert Arrays.equals(full,13,77,h,13,77);
        Arrays.fill(quad,(short)0);
        for (int i=1;i<=256;i++) {
            h=wire.frame(quad,null);
            assert h[10]==(byte)i && h[1]==(byte)((i+1)<<4);
        }
        System.out.println("Bluetooth report checksums, channel order, counters and settings passed");
        if (!Platform.isWindows() || !System.getProperty("os.arch").equals("amd64")) return;
        File dll=Native.extractFromResourcePath("/dev/senses/opus.dll",WirelessChecks.class.getClassLoader());
        Decoder codec=Native.load(dll.getAbsolutePath(),Decoder.class);
        int[] error={0};
        Pointer decoder=codec.opus_decoder_create(48000,2,error);
        assert decoder!=null && error[0]==0;
        try (SpeakerEncoder enc=new SpeakerEncoder()) {
            short[] decoded=new short[960];
            long total=0;
            for(int block=0;block<12;block++) {
                for(int i=0;i<512;i++) {
                    double phase=2*Math.PI*750*(block*512+i)/48000;
                    quad[4*i]=quad[4*i+1]=(short)(4500*Math.sin(phase));
                }
                byte[] combined=wire.frame(quad,enc.encode(quad));
                assert combined.length==398 && combined[0]==0x36 && combined[77]==(byte)0x93 && (combined[78]&255)==200;
                for(int i=13;i<77;i++) assert combined[i]==0 : "Speaker leaked into motors";
                byte[] encoded=Arrays.copyOfRange(combined,79,279);
                assert codec.opus_decode(decoder,encoded,encoded.length,decoded,480,0)==480;
                for(short sample:decoded) total+=Math.abs(sample);
            }
            assert total>10_000_000 : "Decoded Bluetooth speaker tone is too quiet";
        } finally { codec.opus_decoder_destroy(decoder); }
        System.out.println("Bluetooth Opus speaker round-trip passed");
    }
}
