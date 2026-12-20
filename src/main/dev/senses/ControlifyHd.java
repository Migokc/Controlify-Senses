package dev.senses;

import java.lang.reflect.Proxy;
import java.util.Optional;
import java.util.function.Consumer;
import javax.sound.sampled.AudioFormat;
import static dev.senses.Access.call;

/** Optional links to the real Controlify components, before controller finalisation. */
public final class ControlifyHd {
    private static final String PREFIX = "dev.isxander.controlify.";

    public static void attach(Object controller) {
        try {
            boolean modern = controller.getClass().getName().startsWith(PREFIX+"impl.");
            String component = modern ? "pcmHaptics" : "hdHaptics";
            if (((Optional<?>)call(controller,modern ? "dualsense" : "dualSense")).isEmpty()
                    || ((Optional<?>)call(controller,modern ? "bluetoothDevice" : "bluetooth")).isEmpty()
                    || ((Optional<?>)call(controller,component)).isPresent()) return;
            HdAudio output = Client.openHd();
            if (output==null) return;
            Object hd = install(controller,modern,output);
            if (((Optional<?>)call(controller,component)).orElse(null)==hd) {
                Client.hdInstalled(controller);
                Device.log("Controlify HD haptics connected over Bluetooth.");
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError | java.io.IOException e) {
            Device.log("Controlify Bluetooth HD haptics unavailable: "+e);
        }
    }

    static Object install(Object controller, boolean modern, HdAudio output) throws ReflectiveOperationException {
        ClassLoader loader = controller.getClass().getClassLoader();
        Object hd;
        if (modern) {
            Class<?> sink = loader.loadClass(PREFIX+"impl.feedback.PcmSink");
            Object adapter = Proxy.newProxyInstance(loader,new Class<?>[]{sink},(self,method,args) -> switch(method.getName()) {
                case "sampleRate" -> Mixer.RATE;
                case "queuedFrames" -> output.queued();
                case "write" -> { output.write((float[])args[0],(int)args[1]); yield null; }
                case "toString" -> "Controlify Senses Bluetooth PCM";
                case "equals" -> self == args[0];
                case "hashCode" -> System.identityHashCode(self);
                default -> throw new UnsupportedOperationException(method.getName());
            });
            hd = loader.loadClass(PREFIX+"impl.controller.haptic.PcmHapticsComponent")
                    .getConstructor(sink).newInstance(adapter);
            call(controller,"addComponent",hd);
        } else {
            hd = loader.loadClass(PREFIX+"controller.haptic.HDHapticComponent").getConstructor().newInstance();
            call(hd,"acceptPlayHaptic",(Consumer<Object>)sound -> {
                if (sound==null || !output.available()) return;
                try {
                    output.play((byte[])call(sound,"audio"),(AudioFormat)call(sound,"format"));
                } catch (ReflectiveOperationException | RuntimeException e) {
                    Device.log("Cannot read Controlify HD clip: "+e);
                }
            });
            call(controller,"setComponent",hd);
        }
        return hd;
    }

    public static boolean ready(Object controller) {
        return Client.hdReady(controller);
    }
}
