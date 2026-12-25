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
        if (current!=stationScreen) {
            lastSlot=-1;
            if (stationScreen!=null) {
                airbornePan=null;
                Client.MIXER.endSkillet();
                Client.MIXER.endTools();
            }
        }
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
        if (!Double.isFinite(axis) || !Double.isFinite(other) || sensitivity<=0 || !(dt>0 && dt<=.15)) return 0;
        // Reject sensor chatter before applying gain. Preserve the whole angle
        // once moving, including fast turns on a low frame rate.
        if (Math.hypot(axis,other)<=.032*(integrated?dt:1)) return 0;
        return -axis*(integrated?1:dt)*sensitivity*2.2;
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
        if (!Double.isFinite(pitch+yaw+roll)) return null;
        double period=integrated?dt:1;
        return new Motion(motion(pitch,ladle?roll:0,sensitivity,dt,integrated),
                motion(yaw,0,sensitivity,dt,integrated),
                motion(roll,ladle?pitch:0,sensitivity,dt,integrated),
                -pitch/period,dt);
    }

    // Controlify can switch modes on the click itself, before the next client tick.
    // Block native station gestures only while a controller can supply gyro input.
    static Object stationGyro(Object api,double sensitivity) throws ReflectiveOperationException {
        if (sensitivity<=0 || api==null || !(boolean)call(call(api,"currentInputMode"),"isController")) return null;
        Object pad=((Optional<?>)call(api,"getCurrentController")).orElse(null);
        return pad==null ? null : ((Optional<?>)call(pad,"gyro")).orElse(null);
    }

    public static boolean gyroEnabled() {
        try {
            return stationGyro(controlify,Client.CONFIG.stationGyro)!=null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            inputProblem(e);
            return false;
        }
    }

    public static Motion gyro(Object station,float dt,boolean ladle) {
        if (minecraft==null || !windowActive || Client.CONFIG.stationGyro<=0 || dt<=0 || dt>.15 || !inStation()) return null;
        try {
            if (!(boolean)call(station,"isFocused")) return null;
            if (controlify==null) {
                try { api(false); } catch (ClassNotFoundException missing) { api(true); }
            }
            Object gyro=stationGyro(controlify,Client.CONFIG.stationGyro);
            if (gyro==null) return null;
            Object state=call(gyro,"getState");
            boolean modern=controlify.getClass().getName().startsWith("dev.isxander.controlify.impl.");
            return axes(state,Client.CONFIG.stationGyro,dt,modern,ladle);
        } catch (ReflectiveOperationException | RuntimeException e) { inputProblem(e); return null; }
    }

    public static void stir(Object station,float moved,float dt,boolean hand) {
        if (hand && windowActive && inStation()) Client.MIXER.stir(moved,dt);
    }

    public static void strip(Object station) {
        if (localStation(station) && Client.CONFIG.stations>0 && Client.CONFIG.haptics>0)
            Client.MIXER.strip();
    }

    public static boolean localStation(Object station) {
        if (!windowActive || !inStation() || stationScreen!=screen(minecraft)) return false;
        try { return (boolean)call(station,"isFocused"); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError e) { return false; }
    }

    public static void contact(Object view,int hz,int ms) {
        if (localStation(view)) Client.MIXER.tone(hz,ms,Mixer.Route.STATION);
    }
    public static void rolling(Object view,float progress,float dt) {
        if (progress>0 && dt>0 && localStation(view))
            Client.MIXER.texture(Math.min(.68f,progress/dt*.58f));
    }
    public static void stream(Object view,float fraction) {
        if (localStation(view)) Client.MIXER.texture(.44f*(float)Math.sin(Math.PI*fraction));
    }
    public static void shake(Object view) {
        if (localStation(view)) Client.MIXER.rattle();
    }

    private static boolean inWorld() {
        return minecraft!=null && windowActive && Client.controllerActive() && screen(minecraft)==null;
    }
    static float strokeLevel(float strokes,float contact) {
        if (!(strokes>=0 && contact>0)) return 0;
        double phase=strokes-Math.floor(strokes);
        return phase>=.6 ? 0 : (float)(.32*contact*Math.sin(Math.PI*phase/.6));
    }
    public static void pet(float strokes,float contact) {
        if (inWorld()) Client.MIXER.texture(strokeLevel(strokes,contact));
    }
    static Cue handCue(String clip) {
        if (clip.endsWith("frame_turn")) return new Cue(194,31);
        if (clip.endsWith("frame_put")) return new Cue(122,59);
        if (clip.endsWith("stand_take")) return new Cue(156,56);
        if (clip.endsWith("stand_put")) return new Cue(88,93);
        return null;
    }
    // Attach to the animation's contact marker, including when playback is delayed.
    public static void touch(Object motion) {
        if (!inWorld()) return;
        try {
            Object player=call(motion,"player");
            if (player!=field(minecraft,"player/f_91074_")) return;
            Cue cue=handCue(call(motion,"clip").toString());
            if (cue!=null) call(motion,"on","touch",(Runnable)()-> {
                if (!inWorld()) return;
                try {
                    if (player==field(minecraft,"player/f_91074_"))
                        Client.MIXER.tone(cue.hz(),cue.ms(),Mixer.Route.STATION);
                } catch (ReflectiveOperationException e) { inputProblem(e); }
            });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) { inputProblem(e); }
    }

    private record Source(Object screen,boolean alchemy) {}
    private static final java.util.Map<Object,Source> stationSounds=
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static volatile Object stationScreen;
    private static boolean alchemy(Object station) {
        try { return MenuLights.stationId(station).equals("alchemist_cauldron"); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError e) { return false; }
    }
    public static void markSound(Object station,Object sound) {
        if (localStation(station)) stationSounds.put(sound,new Source(stationScreen,alchemy(station)));
    }
    static boolean listening() { return stationScreen!=null; }
    static Mixer.Route stationRoute(Object sound,String id) {
        Source from=stationSounds.remove(sound);
        if (from==null || from.screen()!=stationScreen) return Mixer.Route.IGNORE;
        if (from.alchemy() && AlchemyRod.sound(id)) return Mixer.Route.STATION;
        return switch(id) {
            case "farmersdelight:block.cutting_board.knife_cut" -> Mixer.Route.STATION;
            case "farmersdelight:block.skillet.sizzle" -> Mixer.Route.SIZZLE;
            default -> Mixer.Route.IGNORE;
        };
    }

    private static Object airbornePan;
    private static int pendingLandings;
    public static void skilletToss(Object view) {
        if (!listening() || !inStation() || Client.CONFIG.stations<=0 || Client.CONFIG.haptics<=0) return;
        try {
            if (!(boolean)call(view,"isFocused")) return;
            // A hard toss can still be coming down when the next one is accepted.
            pendingLandings=view==airbornePan ? Math.min(2,pendingLandings+1) : 1;
            airbornePan=view;
            Client.MIXER.skilletAirborne(true);
        } catch (ReflectiveOperationException | RuntimeException e) { inputProblem(e); }
    }

    public static void skilletLand(Object view) {
        if (view!=airbornePan || pendingLandings==0 || !inStation()) return;
        pendingLandings--;
        Client.MIXER.skilletLanding();
    }

    public static void skilletSettled(Object view) {
        if (view!=airbornePan) return;
        // Fallback for versions that rename the scheduled landing callback.
        if (pendingLandings>0) skilletLand(view);
        airbornePan=null;
        Client.MIXER.skilletAirborne(false);
    }

    public static void skilletClosed(Object view) {
        if (airbornePan!=null && view!=airbornePan) return;
        airbornePan=null;
        Client.MIXER.endSkillet();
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
                case "pan" -> new Cue(102,94);
                case "back" -> new Cue(152,39);
                case "roll" -> new Cue(84,68);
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
            // Alchemy uses the original sound clip, including page turns.
            if (type.equals("Sound") && AlchemyRod.sound(id) && alchemy(station)) return;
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
