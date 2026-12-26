package dev.senses;

import java.util.Optional;
import static dev.senses.Access.*;

/** Only the selected DualSense owns Senses output. Other controllers keep their own feedback. */
enum ControllerInput {
    OTHER, KEYBOARD, ACTIVE;

    private static boolean modernApi, warned;
    static Object selected;

    static ControllerInput read(ControllerInput previous,boolean focused) {
        selected=null;
        try {
            Object api;
            try { api=Stations.api(modernApi); }
            catch (ClassNotFoundException missing) { modernApi=true; api=Stations.api(true); }
            if (api==null) return OTHER;
            Object pad=((Optional<?>)call(api,"getCurrentController")).orElse(null);
            ControllerInput next=resolve(api,pad);
            if (next==KEYBOARD && previous!=KEYBOARD) clearRumble(pad);
            if (next==ACTIVE && focused) {
                ControlifyHd.maintain(pad);
                selected=pad;
            }
            return next;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (!warned) Device.log("Cannot read Controlify input mode, pausing effects: "+e);
            warned=true;
            return OTHER;
        }
    }

    static ControllerInput resolve(Object api,Object pad) throws ReflectiveOperationException {
        if (pad==null || ((Optional<?>)call(pad,"dualSense/dualsense")).isEmpty()) return OTHER;
        // isController includes MIXED. The setting can also be on before the first pad event.
        if ((boolean)call(call(api,"currentInputMode"),"isController") || mixed(api,pad)) return ACTIVE;
        return KEYBOARD;
    }

    static boolean mixed(Object api,Object pad) throws ReflectiveOperationException {
        Object config=call(api,"config");
        if (config==null) return false;
        if (config.getClass().getSimpleName().equals("ControlifyConfig")) {
            // Controlify 2 stores this per controller.
            Object input=((Optional<?>)call(pad,"input")).orElse(null);
            return input!=null && (boolean)field(call(input,"confObj"),"mixedInput");
        }
        return (boolean)field(call(call(config,"getSettings"),"globalSettings"),"mixedInput");
    }

    private static void clearRumble(Object pad) {
        try {
            if (pad.getClass().getName().startsWith("dev.isxander.controlify.impl.")) call(call(pad,"feedback"),"clear");
            else {
                Object rumble=((Optional<?>)call(pad,"rumble")).orElse(null);
                if (rumble!=null) call(call(rumble,"rumbleManager"),"clearEffects");
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {}
    }
}
