package dev.senses;

import java.util.Optional;
import static dev.senses.Access.*;

/** A temporary virtual mouse request scoped to one screen. Never edits Controlify's screen list. */
public final class Trackpad {
    private static final TouchPath.Motion motion=new TouchPath.Motion();
    private static final TouchPath trail=new TouchPath();
    private static Object game, screen, controller;
    private static Device device;
    private static boolean modern, detected, missing, warned;
    private static double width,height;

    static void reset() {
        game=screen=controller=device=null;
        motion.sample(false,0,0);
        trail.clear();
    }

    public static boolean requested() {
        return screen!=null && screen==Stations.screen(game);
    }

    private static void release(Object api) throws ReflectiveOperationException {
        boolean restore=requested() && !modern && api!=null;
        reset();
        if (restore) {
            Object handler=call(api,"virtualMouseHandler");
            if (!(boolean)call(handler,"requiresVirtualMouse")) call(handler,"disableVirtualMouse");
        }
    }

    static void tick(Object mc,boolean focused) {
        if (missing) return;
        Object api=null;
        try {
            Object current=Stations.screen(mc);
            if (current!=screen && screen!=null) reset();
            if (current==null || (!focused || Client.CONFIG.trackpad<=0) && screen==null) return;
            if (!detected) {
                try {
                    Class.forName("dev.isxander.controlify.impl.Controlify",false,Trackpad.class.getClassLoader());
                    modern=true;
                } catch (ClassNotFoundException legacy) {
                    try { Class.forName("dev.isxander.controlify.Controlify",false,Trackpad.class.getClassLoader()); }
                    catch (ClassNotFoundException absent) { missing=true; return; }
                }
                detected=true;
            }
            api=Stations.api(modern);
            if (api==null) return;
            Object pad=((Optional<?>)call(api,"getCurrentController")).orElse(null);
            if (!focused || Client.CONFIG.trackpad<=0 || pad==null ||
                    ((Optional<?>)call(pad,modern?"dualsense":"dualSense")).isEmpty()) {
                if (screen!=null) release(api);
                return;
            }
            if (controller!=null && pad!=controller) release(api);
            Device output=Client.controller();
            boolean down=output.sample(motion,true);
            Object mode=call(api,"currentInputMode");
            if (!down) {
                if (screen!=null && (output.navigating() || !(boolean)call(mode,"isController"))) release(api);
                return;
            }
            if (!(boolean)call(mode,"isController")) {
                String target=ControllerInput.mixed(api,pad) ? "MIXED" : "CONTROLLER";
                call(api,"setInputMode",mode.getClass().getField(target).get(null));
            }
            if (current!=Stations.screen(mc)) { reset(); return; }
            Object window=call(mc,"getWindow/m_91268_");
            width=(int)call(window,"getScreenWidth/m_85443_");
            height=(int)call(window,"getScreenHeight/m_85444_");
            if (width<=0 || height<=0) { reset(); return; }
            screen=current;
            game=mc;
            controller=pad;
            device=output;
            // 4.x synchronizes isRequired every frame. Earlier handlers only check on screen changes.
            if (!modern) {
                Object handler=call(api,"virtualMouseHandler");
                if (!(boolean)call(handler,"isVirtualMouseEnabled")) call(handler,"enableVirtualMouse");
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError | java.io.IOException e) {
            try { release(api); } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { reset(); }
            if (!warned) Device.log("Trackpad input unavailable: "+e);
            warned=true;
        }
    }

    public static Stations.Point move(double x,double y) {
        if (!requested()) return null;
        if (!device.sample(motion,false)) return null;
        return new Stations.Point(TouchPath.pixel(motion.x,width),TouchPath.pixel(motion.y,height));
    }

    public static void draw(Object graphics,double x,double y) {
        if (!requested() || !Client.CONFIG.trail) return;
        CursorTrail.draw(trail,graphics,game,modern,x/width,y/height);
    }

    private static java.lang.reflect.Method virtualMouse;
    public static void drawModern(Object graphics) {
        if (!requested() || !Client.CONFIG.trail) return;
        try {
            if (virtualMouse==null) virtualMouse=Class.forName("dev.isxander.controlify.impl.screenop.ScreenRuntime").getMethod("virtualMouse");
            Object mouse=((Optional<?>)virtualMouse.invoke(null)).orElse(null);
            if (mouse!=null) draw(graphics,(double)call(mouse,"x"),(double)call(mouse,"y"));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (!warned) Device.log("Cannot get cursor location: "+e);
            warned=true;
        }
    }
}
