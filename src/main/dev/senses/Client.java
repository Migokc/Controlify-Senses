package dev.senses;

import java.io.IOException;
import static dev.senses.Access.*;

public final class Client {
    static final Settings CONFIG = Settings.read();
    static final Mixer MIXER = new Mixer();
    record State(double x, double y, double z, boolean mining, boolean enabled) {}
    static final State IDLE = new State(0,0,0,false,false);
    static volatile State state = IDLE;
    private static Device device;
    private static boolean disabled;
    private static long retryAt;
    static float usePressure() {
        return device==null || disabled ? 0 : device.trigger(true);
    }

    static Device controller() throws IOException {
        if (device==null) device=new Device(CONFIG,MIXER);
        return device;
    }
    private static java.lang.ref.WeakReference<Object> hdController = new java.lang.ref.WeakReference<>(null);

    static HdAudio openHd() throws IOException {
        if (disabled || CONFIG.bluetooth.equals("Off")) return null;
        if (device == null) device = new Device(CONFIG,MIXER);
        return device.openHd();
    }

    static void hdInstalled(Object controller) {
        hdController = new java.lang.ref.WeakReference<>(controller);
    }

    static boolean hdReady(Object controller) {
        return hdController.get()==controller && device!=null && device.hdReady();
    }
    private static Object master;
    private static boolean masterUnavailable;
    private static int previousUseTicks;
    static final Fishing FISHING=new Fishing();
    static final Pearls PEARLS = new Pearls();

    public static void relocated() {
        if (state.enabled) PEARLS.moved();
    }

    private static final Damage damage = new Damage();
    private static Settings preview;
    private static int previewTicks;
    private static boolean soundCheck;

    static void preview(Settings options, boolean sound) {
        preview = options;
        preview.triggers = false;
        previewTicks = 60;
        soundCheck = sound;
    }

    public static boolean suppress(Object event) {
        if (!state.enabled || !CONFIG.suppress || CONFIG.haptics == 0) return false;
        try {
            return Damage.replaced(call(event,"id").toString(), CONFIG);
        } catch (ReflectiveOperationException | RuntimeException e) { return false; }
    }

    private static String item(Object stack) throws ReflectiveOperationException {
        Object item = call(stack, "getItem/m_41720_");
        return String.valueOf(call(item, "getDescriptionId/m_5524_"));
    }

    private static float volume(Object mc) {
        if (masterUnavailable) return 1;
        try {
            if (master == null) {
                for (Object c : Class.forName("net.minecraft.sounds.SoundSource").getEnumConstants())
                    if (((Enum<?>)c).name().equals("MASTER")) master = c;
            }
            return (float)call(field(mc,"options/f_91066_"),"getSoundSourceVolume/m_92147_",master);
        } catch (ReflectiveOperationException | RuntimeException e) {
            masterUnavailable = true;
            Device.log("Master volume unavailable: " + e);
            return 1;
        }
    }

    public static void tick(Object mc) {
        Fullscreen.update(mc,CONFIG.keepFullscreen);
        if (disabled && System.nanoTime()-retryAt<0) return;
        disabled=false;
        try {
            boolean focused=(boolean)call(mc,"isWindowActive/m_91302_");
            Stations.observe(mc,focused);
            Trackpad.tick(mc,focused);
            if (!focused || Stations.screen(mc)!=null || field(mc,"player/f_91074_")==null) BowInput.clear();
            if (device!=null) device.hdFocus(focused);
            Object player = field(mc,"player/f_91074_");
            Object world = field(mc,"level/f_91073_");
            Object mode = field(mc,"gameMode/f_91072_");
            if (previewTicks > 0 && focused
                    && !(boolean)call(field(mc,"mouseHandler/f_91067_"),"isMouseGrabbed/m_91600_")) {
                state = IDLE;
                FISHING.reset();
                if (device == null) device = new Device(CONFIG,MIXER);
                if (previewTicks == 60) device.tick(Effects.FREE,false);
                device.config = preview;
                device.master = volume(mc);
                boolean open = device.tick(Effects.FREE,true);
                if (previewTicks == 56 && soundCheck) {
                    if (!open) Device.log("Preview requires a DualSense with USB quad audio or Bluetooth audio enabled.");
                    else MIXER.tone(740,180,Mixer.Route.SPEAKER);
                }
                if (previewTicks == 49 && soundCheck && open) MIXER.tone(988,170,Mixer.Route.SPEAKER);
                if (previewTicks == 34 && soundCheck && open) MIXER.tone(150,360,Mixer.Route.PULSE);
                previewTicks--;
                return;
            }
            if (preview != null) {
                if (device != null) { device.tick(Effects.FREE,false); device.config=CONFIG; }
                preview=null;
                previewTicks=0;
            }
            if (player == null || world == null || mode == null || (boolean)call(mc,"isPaused/m_91104_")
                    || !focused
                    || !(boolean)call(field(mc,"mouseHandler/f_91067_"),"isMouseGrabbed/m_91600_")
                    || !(boolean)call(player,"isAlive/m_6084_") || (boolean)call(player,"isSpectator/m_5833_")) {
                state = IDLE;
                FISHING.reset();
                previousUseTicks = 0;
                damage.reset();
                PEARLS.reset();
                Object screen = focused ? Stations.screen(mc) : null;
                boolean station = Stations.focused(screen) && CONFIG.stations>0 && CONFIG.haptics>0;
                if (focused && (Lights.configured(CONFIG) || station)) {
                    if (device == null) device = new Device(CONFIG,MIXER);
                    device.health=player==null ? 1 : health(player);
                    device.menu(Lights.context(screen==null ? "" : screen.getClass().getSimpleName()),station);
                } else if (device != null) device.tick(Effects.FREE, false);
                return;
            }
            if (device == null) device = new Device(CONFIG, MIXER);
            boolean mining = (boolean)call(mode,"isDestroying/m_105296_");
            Effects.Pair pair = triggers(mc, player, world,mining);
            device.master = volume(mc);
            float hp=(float)call(player,"getHealth/m_21223_");
            float max=(float)call(player,"getMaxHealth/m_21233_");
            device.health=hp/Math.max(1,max);
            int hurt=(int)field(player,"hurtTime/f_20916_");
            device.hurt=Math.min(1,hurt/10f);
            boolean hit=damage.update(player,hp,hurt);
            boolean audio = device.tick(pair, true);
            if (audio) MIXER.flight(CONFIG.flight>0 && (boolean)call(player,"isFallFlying/m_21255_")
                    ? (double)call(call(player,"getDeltaMovement/m_20184_"),"length/m_82553_") : 0);
            if (audio && PEARLS.tick()) MIXER.tone(92,115,Mixer.Route.TELEPORT);
            if (!audio) PEARLS.reset();
            if (audio && hit && CONFIG.damage>0) MIXER.tone(74,140,Mixer.Route.PULSE);
            state = new State(coordinate(player,0,false), coordinate(player,1,false),
                    coordinate(player,2,false), mining, audio);
        } catch (IOException | ReflectiveOperationException | RuntimeException | LinkageError e) {
            disabled = true;
            retryAt=System.nanoTime()+10_000_000_000L;
            Device.log("Client integration interrupted, retrying in 10s: " + e);
            shutdown();
        }
    }

    private static float health(Object player) throws ReflectiveOperationException {
        float hp=(float)call(player,"getHealth/m_21223_");
        float max=(float)call(player,"getMaxHealth/m_21233_");
        return hp/Math.max(1,max);
    }

    private static Effects.Pair triggers(Object mc, Object player, Object world,boolean mining) throws ReflectiveOperationException {
        Object hit = field(mc,"hitResult/f_91077_");
        float progress = 0;
        if (mining && hit != null && ((Enum<?>)call(hit,"getType/m_6662_")).name().equals("BLOCK")) {
            Object pos = call(hit,"getBlockPos/m_82425_");
            Object block = call(world,"getBlockState/m_8055_",pos);
            progress = (boolean)call(player,"isCreative/m_7500_") ? 1 :
                (float)call(block,"getDestroyProgress/m_60625_",player,world,pos);
            if (!(progress > 0)) progress = 1;
        }
        progress=Effects.miningProgress(progress,mining,device.trigger(false));
        Object main = call(player,"getMainHandItem/m_21205_");
        String hand = item(main);
        Object stack = Effects.activeStack(player);
        String use = stack==null ? "" : item(stack);
        int ticks = stack==null ? 0 : (int)call(player,"getTicksUsingItem/m_21252_");
        if (state.enabled && CONFIG.haptics > 0 && ticks > previousUseTicks) {
            if (ticks == 20 && use.endsWith("bow") && !use.endsWith("crossbow")) MIXER.cue(132,45);
            if (ticks == 10 && use.endsWith("trident")) MIXER.cue(82,80);
        }
        previousUseTicks = ticks;
        boolean charged=false;
        if (use.endsWith("crossbow")) {
            try { charged=(boolean)call(call(stack,"getItem/m_41720_"),"isCharged/m_40932_",stack); }
            catch (NoSuchMethodException ignored) { /* Custom crossbows can use other charge APIs. */ }
        }
        return FISHING.update(mc,player,stack,ticks,Effects.profile(hand,use,ticks,charged,progress,CONFIG.mining));
    }

    public static void shutdown() {
        FISHING.reset();
        Fullscreen.restore();
        Trackpad.reset();
        BowInput.clear();
        state = IDLE;
        PEARLS.reset();
        if (device != null) {
            try { device.close(); }
            catch (RuntimeException | LinkageError e) { Device.log("SDL shutdown: " + e); }
            device = null;
        }
    }
}
