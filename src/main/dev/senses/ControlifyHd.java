package dev.senses;

import java.lang.reflect.Proxy;
import java.lang.ref.WeakReference;
import java.util.Optional;
import java.util.function.Consumer;
import javax.sound.sampled.AudioFormat;
import static dev.senses.Access.call;

/** Optional links to the real Controlify components, before controller finalisation. */
public final class ControlifyHd {
    private static final String PREFIX = "dev.isxander.controlify.";

    private static long nextCheck;
    private static boolean modernApi;
    private static WeakReference<Object> bridged = new WeakReference<>(null);
    // Controlify may retain the component across a transport change. Its original
    // sink must then follow the new writer instead of feeding a stopped queue.
    private static final class Sink implements java.lang.reflect.InvocationHandler {
        volatile HdAudio output;
        Sink(HdAudio output) { this.output=output; }
        public Object invoke(Object self,java.lang.reflect.Method method,Object[] args) {
            return switch(method.getName()) {
                case "sampleRate" -> Mixer.RATE;
                case "queuedFrames" -> output.queued();
                case "write" -> { output.write((float[])args[0],(int)args[1]); yield null; }
                case "toString" -> "Controlify Senses grip PCM";
                case "equals" -> self == args[0];
                case "hashCode" -> System.identityHashCode(self);
                default -> throw new UnsupportedOperationException(method.getName());
            };
        }
    }
    static void maintain() {
        long now=System.nanoTime();
        if (now<nextCheck) return;
        nextCheck=now+1_000_000_000L;
        try {
            Object api;
            try { api=Stations.api(modernApi); }
            catch (ClassNotFoundException missing) { modernApi=true; api=Stations.api(true); }
            Object controller=((Optional<?>)call(api,"getCurrentController")).orElse(null);
            if (controller!=null && !Client.hdReady(controller)) attach(controller);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {}
    }

    public static void attach(Object controller) {
        try {
            boolean modern = controller.getClass().getName().startsWith(PREFIX+"impl.");
            String component = modern ? "pcmHaptics" : "hdHaptics";
            if (((Optional<?>)call(controller,modern ? "dualsense" : "dualSense")).isEmpty()
                    || Client.hdReady(controller)) return;
            Object existing=((Optional<?>)call(controller,component)).orElse(null);
            boolean ours=existing!=null && bridged.get()==existing;
            if (modern && existing!=null && !ours) return;
            HdAudio output = Client.openHd(existing==null || ours);
            if (output==null) return;
            Object hd=existing;
            if (hd==null) hd=install(controller,modern,output);
            else if (modern) ((Sink)Proxy.getInvocationHandler(call(hd,"sink"))).output=output;
            else bind(hd,output);
            if (((Optional<?>)call(controller,component)).orElse(null)==hd) {
                bridged=new WeakReference<>(hd);
                Client.hdInstalled(controller);
                Device.log("Controlify HD haptics connected to the DualSense grip audio.");
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError | java.io.IOException e) {
            Device.log("Controlify HD haptics unavailable: "+e);
        }
    }

    static Object install(Object controller, boolean modern, HdAudio output) throws ReflectiveOperationException {
        ClassLoader loader = controller.getClass().getClassLoader();
        Object hd;
        if (modern) {
            Class<?> sink = loader.loadClass(PREFIX+"impl.feedback.PcmSink");
            Object adapter = Proxy.newProxyInstance(loader,new Class<?>[]{sink},new Sink(output));
            hd = loader.loadClass(PREFIX+"impl.controller.haptic.PcmHapticsComponent")
                    .getConstructor(sink).newInstance(adapter);
            call(controller,"addComponent",hd);
        } else {
            hd = loader.loadClass(PREFIX+"controller.haptic.HDHapticComponent").getConstructor().newInstance();
            bind(hd,output);
            call(controller,"setComponent",hd);
        }
        return hd;
    }

    private static void bind(Object hd,HdAudio output) throws ReflectiveOperationException {
            call(hd,"acceptPlayHaptic",(Consumer<Object>)sound -> {
                if (sound==null || !output.available()) return;
                try {
                    output.play((byte[])call(sound,"audio"),(AudioFormat)call(sound,"format"));
                } catch (ReflectiveOperationException | RuntimeException e) {
                    Device.log("Cannot read Controlify HD clip: "+e);
                }
            });
    }

    public static boolean ready(Object controller) {
        return Client.hdReady(controller);
    }
}
