package dev.senses;

import com.sun.jna.*;
import java.io.*;

/** Fixed-rate stereo CELT packets for the controller's Bluetooth speaker. */
final class SpeakerEncoder implements AutoCloseable {
    interface Opus extends Library {
        Pointer opus_encoder_create(int rate,int channels,int application,int[] error);
        int opus_encoder_ctl(Pointer encoder,int request,int value);
        int opus_encode(Pointer encoder,short[] pcm,int frames,byte[] data,int size);
        void opus_encoder_destroy(Pointer encoder);
    }

    private static Opus library;
    static synchronized Opus load() throws IOException {
        if (library==null) {
            File file=Native.extractFromResourcePath("/dev/senses/opus.dll",SpeakerEncoder.class.getClassLoader());
            if (!file.getName().equals("opus.dll")) file.deleteOnExit();
            library=Native.load(file.getAbsolutePath(),Opus.class);
        }
        return library;
    }

    private final Opus opus;
    private Pointer encoder;
    private final short[] stereo=new short[480*2];
    private final byte[] encoded=new byte[200];

    SpeakerEncoder() throws IOException {
        opus=load();
        int[] error={0};
        encoder=opus.opus_encoder_create(48000,2,2051,error); // restricted low delay
        if (encoder==null) throw new IOException("Opus create failed: "+error[0]);
        try {
            configure(4002,160000); // 200 bytes per 10 ms
            configure(4006,0);      // constant bitrate
            configure(4010,3);      // complexity
        } catch (IOException | LinkageError | RuntimeException e) {
            close();
            throw e;
        }
    }

    private void configure(int request,int value) throws IOException {
        int code=opus.opus_encoder_ctl(encoder,request,value);
        if (code!=0) throw new IOException("Opus setting "+request+" failed: "+code);
    }

    byte[] encode(short[] quad) throws IOException {
        // The controller clocks a 10 ms codec frame over a 10.667 ms haptic interval.
        // Interpolate 512 -> 480 so the speaker never gets ahead of the grips.
        for (int i=0;i<480;i++) {
            int p=(i*16/15)*4, fraction=i*16%15;
            for (int c=0;c<2;c++)
                stereo[2*i+c]=(short)((quad[p+c]*(15-fraction)+quad[p+4+c]*fraction)/15);
        }
        int bytes=opus.opus_encode(encoder,stereo,480,encoded,encoded.length);
        if (bytes!=encoded.length) throw new IOException("Unexpected Opus frame size: "+bytes);
        return encoded;
    }

    public void close() {
        if (encoder!=null) opus.opus_encoder_destroy(encoder);
        encoder=null;
    }
}
