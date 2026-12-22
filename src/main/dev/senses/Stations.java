package dev.senses;

import java.util.Optional;
import static dev.senses.Access.*;

/** Optional local-only integration. No generated clicks, game actions or network messages. */
public final class Stations {
    private static Object minecraft;
    private static boolean screenOnGui, windowActive;
    private static Object controlify;
    private static long nextCue;
    private static boolean inputWarned, actionWarned;

    private static Object heldScreen;

    static void observe(Object game,boolean active) {
        minecraft=game;
        windowActive=active;
        Object current=active ? screen(game) : null;
        if (current!=stationScreen) lastSlot=-1;
        stationScreen=current;
        if (heldScreen!=current) heldScreen=null;
    }

    static Object screen(Object game) {
        try {
            if (!screenOnGui) {
                try { return field(game,"screen/f_91080_"); }
                catch (NoSuchFieldException missing) { screenOnGui=true; }
            }
            return call(field(game,"gui"),"screen");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            inputProblem(e);
            return null;
        }
    }

    static boolean focusScreen(String type) {
        return type.equals("com.pockyl.diegesis.impl.client.focus.FocusScreen");
    }

    static boolean focused(Object screen) {
        return screen!=null && focusScreen(screen.getClass().getName());
    }

    private static boolean inStation() {
        return minecraft!=null && focused(screen(minecraft));
    }

    // Recipe books poll GLFW/SDL, which cannot see Controlify's virtual press.
    public static void press(boolean down) {
        heldScreen=null;
        if (!down || !inStation() || controlify==null || !Client.CONFIG.stationCursor) return;
        try {
            if ((boolean)call(call(controlify,"currentInputMode"),"isController"))
                heldScreen=screen(minecraft);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            inputProblem(e);
        }
    }

    public static boolean held(Object station) {
        if (heldScreen==null || heldScreen!=screen(minecraft)) return false;
        try {
            return (boolean)call(station,"isFocused") && (boolean)call(minecraft,"isWindowActive/m_91302_");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            inputProblem(e);
            return false;
        }
    }

    static Object api(boolean modern) throws ReflectiveOperationException {
        if (controlify==null) {
            String name="dev.isxander.controlify."+(modern?"impl.":"")+"Controlify";
            controlify=Class.forName(name).getMethod("instance").invoke(null);
        }
        return controlify;
    }

    private static void inputProblem(Throwable e) {
        if (!inputWarned) Device.log("Station pointer unavailable: "+e);
        inputWarned=true;
    }

    public static boolean needsCursor(boolean modern) {
        try {
            if (!inStation() || !Client.CONFIG.stationCursor) return false;
            Object api=api(modern);
            return (boolean)call(call(api,"currentInputMode"),"isController")
                    && ((Optional<?>)call(api,"getCurrentController")).isPresent();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            inputProblem(e);
            return false;
        }
    }

    // Legacy Controlify supplies radians/second. Controlify 4 integrates each frame itself.
    static double motion(double axis,double other,double sensitivity,double dt,boolean integrated) {
        if (!Double.isFinite(axis) || !Double.isFinite(other) || sensitivity<=0 || dt<=0) return 0;
        double length=Math.hypot(axis,other);
        double deadzone=.04*(integrated?dt:1);
        if (length<=deadzone) return 0;
        double delta=-axis*(integrated?1:dt)*(1-deadzone/length)*sensitivity*2.2;
        return Math.max(-.15,Math.min(.15,delta));
    }

    public record Point(double x,double y) {}

    public record Motion(double down,double turn,double roll,double downSpeed,double seconds) {}

    static Motion axes(Object state,double sensitivity,double dt,boolean integrated,boolean ladle)
            throws ReflectiveOperationException {
        double pitch=(float)call(state,"x");
        // The pot's horizontal axis runs opposite to the board's roll axis.
        double roll=(float)call(state,"z");
        if (ladle) roll=-roll;
        double yaw=ladle ? 0 : (float)call(state,"y");
        return new Motion(motion(pitch,ladle?roll:0,sensitivity,dt,integrated),
                motion(yaw,0,sensitivity,dt,integrated),
                motion(roll,ladle?pitch:0,sensitivity,dt,integrated),
                -pitch/(integrated?dt:1),dt);
    }

    // Input ownership follows the setting even between samples or when the pad disconnects.
    public static boolean gyroEnabled() { return Client.CONFIG.stationGyro>0; }

    public static Motion gyro(Object station,float dt,boolean ladle) {
        if (minecraft==null || !windowActive || !gyroEnabled() || dt<=0 || dt>.15 || !inStation()) return null;
        try {
            if (!(boolean)call(station,"isFocused")) return null;
            if (controlify==null) {
                try { api(false); } catch (ClassNotFoundException missing) { api(true); }
            }
            if (!(boolean)call(call(controlify,"currentInputMode"),"isController")) return null;
            Object pad=((Optional<?>)call(controlify,"getCurrentController")).orElse(null);
            if (pad==null) return null;
            Object gyro=((Optional<?>)call(pad,"gyro")).orElse(null);
            if (gyro==null) return null;
            Object state=call(gyro,"getState");
            boolean modern=controlify.getClass().getName().startsWith("dev.isxander.controlify.impl.");
            return axes(state,Client.CONFIG.stationGyro,dt,modern,ladle);
        } catch (ReflectiveOperationException | RuntimeException e) { inputProblem(e); return null; }
    }

    public static void stir(Object station,float moved,float dt,boolean hand) {
        if (hand && windowActive && inStation()) Client.MIXER.stir(moved,dt);
    }

    private static final java.util.Map<Object,Object> stationSounds=
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static volatile Object stationScreen;
    public static void markSound(Object station,Object sound) {
        try {
            if (stationScreen!=null && inStation() && (boolean)call(station,"isFocused"))
                stationSounds.put(sound,stationScreen);
        } catch (ReflectiveOperationException ignored) {}
    }
    static boolean knifeSound(Object sound,String id) {
        if (!id.equals("farmersdelight:block.cutting_board.knife_cut")) return false;
        Object from=stationSounds.remove(sound);
        return from!=null && from==stationScreen;
    }

    private static int lastSlot=-1;
    public static void inventoryHover(Object input) {
        if (!windowActive || !inStation() || controlify==null) return;
        try {
            int slot=(int)call(input,"hoveredInventorySlot");
            int old=lastSlot;
            lastSlot=slot;
            if (slot<0 || old==slot || !(boolean)call(call(controlify,"currentInputMode"),"isController")) return;
            Object controller=((Optional<?>)call(controlify,"getCurrentController")).orElse(null);
            if (controller==null) return;
            if (controlify.getClass().getName().startsWith("dev.isxander.controlify.impl.")) {
                Object ctx=call(screen(minecraft),"controlify$existingScreenContext");
                if (ctx!=null) call(ctx,"playNavigationHaptic",controller);
            } else {
                Object hd=((Optional<?>)call(controller,"hdHaptics")).orElse(null);
                if (hd!=null) {
                    Object cue=Class.forName("dev.isxander.controlify.controller.haptic.HapticEffects").getField("NAVIGATE").get(null);
                    hd.getClass().getMethod("playHaptic",cue.getClass()).invoke(hd,cue);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) { inputProblem(e); }
    }

    record Cue(int hz,int ms) {}
    static Cue cue(String type,String action) {
        return switch(type) {
            case "Custom" -> switch(action) {
                case "stir", "chop", "cut" -> null;
                case "carve" -> new Cue(176,54);
                case "toss","turn","throw" -> new Cue(95,132);
                case "install" -> new Cue(157,62);
                case "dye" -> new Cue(91,50);
                case "crank" -> new Cue(112,62);
                case "press" -> new Cue(64,135);
                case "pour","draw","draw_back","fill","scoop","water" -> new Cue(86,90);
                case "lid","door","doors","open","rack","tap" -> new Cue(138,65);
                case "store","fuel","offer","take_back","assemble","place","lay","take","pick","put","shape","season","skewer" -> new Cue(146,43);
                default -> null;
            };
            case "Sound" -> switch(action) {
                case "minecraft:block.anvil.land","minecraft:block.anvil.place" -> new Cue(68,108);
                case "minecraft:block.grindstone.use","minecraft:block.netherite_block.hit" -> new Cue(105,94);
                case "minecraft:item.book.page_turn","minecraft:item.book.put",
                     "minecraft:ui.loom.select_pattern","minecraft:ui.stonecutter.select_recipe" -> new Cue(175,35);
                case "minecraft:block.enchantment_table.use","minecraft:block.amethyst_block.chime" -> new Cue(145,105);
                case "minecraft:block.glass.hit","minecraft:block.glass.place" -> new Cue(192,40);
                case "minecraft:block.wool.hit","minecraft:block.wool.place",
                     "minecraft:block.wool.break" -> new Cue(88,42);
                default -> null;
            };
            case "Menu" -> new Cue(152,37);
            case "SetControl" -> new Cue(128,38);
            case "Press" -> new Cue(164,47);
            case "Pour" -> new Cue(80,78);
            case "Place","Spread","Click" -> new Cue(152,37);
            default -> null;
        };
    }

    public static void feedback(Object station,Object action,String type) {
        try {
            if (!windowActive || Client.CONFIG.stations<=0 || Client.CONFIG.haptics<=0 || !inStation()
                    || (station!=null && !(boolean)call(station,"isFocused"))) return;
            String id=switch(type) {
                case "Custom" -> (String)call(action,"action");
                case "Sound" -> call(action,"getLocation/m_11660_/location").toString();
                default -> "";
            };
            Cue cue=cue(type,id);
            long now=System.nanoTime();
            if (cue==null || now<nextCue) return;
            nextCue=now+Math.max(40,cue.ms()/2)*1_000_000L;
            Client.MIXER.tone(cue.hz(),cue.ms(),Mixer.Route.STATION);
            if (Client.CONFIG.debug) Device.log("Station "+type+" "+id);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (!actionWarned) Device.log("Station feedback unavailable: "+e);
            actionWarned=true;
        }
    }
}
