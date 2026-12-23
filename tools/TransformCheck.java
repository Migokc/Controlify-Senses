import java.io.*;
import java.net.URL;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.launch.platform.container.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.transformer.*;
import org.spongepowered.asm.service.*;

/** Offline integration test. Transform actual target bytecode without starting a game or touching a world. */
public class TransformCheck extends MixinServiceAbstract implements IClassProvider, IClassBytecodeProvider, IClassTracker {
    protected org.spongepowered.asm.logging.ILogger createLogger(String n) {
        return new org.spongepowered.asm.logging.LoggerAdapterConsole(n);
    }
    public String getName() { return "SensesCheck"; }
    public boolean isValid() { return true; }
    public IClassProvider getClassProvider() { return this; }
    public IClassBytecodeProvider getBytecodeProvider() { return this; }
    public ITransformerProvider getTransformerProvider() { return null; }
    public IClassTracker getClassTracker() { return this; }
    public IMixinAuditTrail getAuditTrail() { return null; }
    public Collection<String> getPlatformAgents() { return List.of(); }
    public IContainerHandle getPrimaryContainer() { return new ContainerHandleVirtual("senses-test"); }
    public InputStream getResourceAsStream(String n) { return getClass().getClassLoader().getResourceAsStream(n); }
    public URL[] getClassPath() { return new URL[0]; }
    public Class<?> findClass(String n) throws ClassNotFoundException { return findClass(n, false); }
    public Class<?> findClass(String n, boolean init) throws ClassNotFoundException {
        return Class.forName(n, init, getClass().getClassLoader());
    }
    public Class<?> findAgentClass(String n, boolean init) throws ClassNotFoundException { return findClass(n, init); }
    public ClassNode getClassNode(String n) throws IOException, ClassNotFoundException { return getClassNode(n,true); }
    public ClassNode getClassNode(String n, boolean run) throws IOException, ClassNotFoundException { return getClassNode(n,run,0); }
    public ClassNode getClassNode(String n, boolean run, int flags) throws IOException, ClassNotFoundException {
        ClassNode node = new ClassNode();
        try (InputStream i = getResourceAsStream(n.replace('.','/')+".class")) {
            if (i == null) throw new ClassNotFoundException(n);
            new ClassReader(i).accept(node,flags);
        }
        return node;
    }
    public void registerInvalidClass(String n) {}
    public boolean isClassLoaded(String n) { return false; }
    public String getClassRestrictions(String n) { return ""; }

    @SuppressWarnings("unchecked")
    public static class Properties implements IGlobalPropertyService {
        record Key(String key) implements IPropertyKey {}
        final Map<IPropertyKey,Object> values = new HashMap<>();
        public IPropertyKey resolveKey(String k) { return new Key(k); }
        public <T> T getProperty(IPropertyKey k) { return (T)values.get(k); }
        public void setProperty(IPropertyKey k,Object v) { values.put(k,v); }
        public <T> T getProperty(IPropertyKey k,T d) { return (T)values.getOrDefault(k,d); }
        public String getPropertyString(IPropertyKey k,String d) { return values.getOrDefault(k,d).toString(); }
    }

    private static void verifyMouse(ClassNode node) {
        int physicalFilters=0, rightBindings=0, trail=0;
        for (MethodNode m:node.methods) {
            boolean inRightClick=false;
            for (AbstractInsnNode insn:m.instructions) {
                if (insn instanceof FieldInsnNode field && field.name.equals("VMOUSE_RCLICK")) {
                    inRightClick=true;
                    rightBindings++;
                }
                if (insn instanceof MethodInsnNode call) {
                    if (call.name.contains("senses$trail")) trail++;
                    if (call.name.contains("senses$right")) {
                        if (!inRightClick) throw new AssertionError("Touch click filter reached left click");
                        physicalFilters++;
                    }
                }
            }
        }
        if (trail!=1 || rightBindings!=2 || physicalFilters!=4)
            throw new AssertionError("Cursor trail / right binding / duplicate click checks: "+
                    trail+" / "+rightBindings+" / "+physicalFilters);
    }

    public static void main(String[] args) throws Exception {
        MixinBootstrap.init();
        MixinEnvironment.getDefaultEnvironment().setSide(MixinEnvironment.Side.CLIENT);
        Mixins.addConfiguration("senses.mixins.json");
        var service = (TransformCheck)MixinService.getService();
        var transformer = service.getInternal(IMixinTransformerFactory.class).createTransformer();
        String api = args[0].equals("forge") ? "net.minecraftforge" : "net.neoforged.neoforge";
        String events = api + ".client.event.sound.";
        var targets = new LinkedHashMap<String,Integer>();
        targets.put("net.minecraft.client.Minecraft",3);
        targets.put("net.minecraft.world.item.BowItem",1);
        targets.put("net.minecraft.client.multiplayer.MultiPlayerGameMode",6);
        targets.put("net.minecraft.client.resources.sounds.EntityBoundSoundInstance",1);
        targets.put("net.minecraft.world.entity.LivingEntity",1);
        targets.put("net.minecraft.client.KeyMapping",1);
        if (service.getResourceAsStream("net/minecraft/client/multiplayer/ClientPacketListener.class")!=null)
            targets.put("net.minecraft.client.multiplayer.ClientPacketListener",1);
        targets.put("com.mojang.blaze3d.audio.Channel",10);
        targets.put("com.mojang.blaze3d.audio.SoundBuffer",1);
        targets.put(events+"PlaySoundSourceEvent",1);
        targets.put(events+"PlayStreamingSourceEvent",1);
        if (args.length > 1) targets.put("com.sonicether.soundphysics.SoundPhysics",1);
        if (service.getResourceAsStream("com/pockyl/diegesis/impl/client/ClientStation.class")!=null) {
            targets.put("com.pockyl.diegesis.impl.client.ClientStation",3);
            targets.put("com.pockyl.diegesis.impl.client.menu.MenuSession",1);
            targets.put("com.pockyl.diegesis.impl.client.focus.FocusInput",3);
        }
        if (service.getResourceAsStream("com/pockyl/handson_fishing/client/tackle/WaterCues.class")!=null)
            targets.put("com.pockyl.handson_fishing.client.tackle.WaterCues",1);
        if (service.getResourceAsStream("com/pockyl/handson_delight/client/BoardBehavior.class")!=null) {
            targets.put("com.pockyl.handson_delight.client.BoardBehavior",4);
            targets.put("com.pockyl.handson_delight.client.PotBehavior",4);
            targets.put("com.pockyl.handson_delight.client.SkilletBehavior",6);
        }
        String base="dev.isxander.controlify.";
        for (String prefix: List.of("", "impl.")) {
            String factory=base+prefix+"gui.screen.ControllerConfigScreenFactory";
            if (service.getResourceAsStream(factory.replace('.','/')+".class")!=null) {
                targets.put(factory,1);
                if (prefix.isEmpty()) targets.put(base+"virtualmouse.VirtualMouseHandler",4);
                else {
                    targets.put(base+"impl.screenop.VirtualMouseState",2);
                    targets.put(base+"impl.screenop.behaviours.virtualmouse.CursorRenderBehaviour",1);
                }
                targets.put(base+prefix+"driver.sdl.SDLCommonDriver",1);
                if (prefix.isEmpty()) targets.put(base+"controller.haptic.HDHapticComponent",2);
                targets.put(base+(prefix.isEmpty()?"Controlify":"impl.controllermanager.ControllerCoordinator"),1);
                targets.put(base+(prefix.isEmpty()?"rumble.RumbleManager":"impl.feedback.FeedbackEngine"),prefix.isEmpty()?1:2);
            }
        }
        for (var entry : targets.entrySet()) {
            String name = entry.getKey();
            ClassNode node = service.getClassNode(name);
            transformer.transformClass(MixinEnvironment.getDefaultEnvironment(),name,node);
            int calls = 0;
            for (MethodNode m : node.methods) for (AbstractInsnNode insn : m.instructions)
                if (insn instanceof MethodInsnNode call && call.name.contains("senses$")) calls++;
            if (calls < entry.getValue()) throw new AssertionError(name+" injections: "+calls);
            if (name.endsWith(".VirtualMouseHandler")) verifyMouse(node);
            if (name.endsWith(".SkilletBehavior")) {
                for (var hook : Map.of("toss","takeoff","lambda$tossed$38","impact","frame","swing","onClose","closePan").entrySet()) {
                    if (node.methods.stream().filter(m -> m.name.equals(hook.getKey()))
                            .flatMap(m -> Arrays.stream(m.instructions.toArray()))
                            .noneMatch(i -> i instanceof MethodInsnNode c && c.name.contains("senses$"+hook.getValue())))
                        throw new AssertionError("Missing skillet hook "+hook);
                }
                for (String input : List.of("onEvent","stroked")) {
                    MethodNode handler=node.methods.stream().filter(m -> m.name.equals(input)).findFirst().orElseThrow();
                    int gated=0;
                    for (AbstractInsnNode instruction : handler.instructions) {
                        if (!(instruction instanceof MethodInsnNode call)) continue;
                        if (call.name.equals("toss")) throw new AssertionError("Ungated skillet toss in "+input);
                        if (call.name.contains("senses$manualToss")) gated++;
                    }
                    if (gated!=(input.equals("stroked") ? 2 : 1)) throw new AssertionError("Missing toss gate in "+input);
                }
                if (node.methods.stream().filter(m -> m.name.contains("senses$swing"))
                        .flatMap(m -> Arrays.stream(m.instructions.toArray()))
                        .noneMatch(i -> i instanceof MethodInsnNode c && c.name.equals("toss")))
                    throw new AssertionError("Missing gyro toss");
                if (node.methods.stream().filter(m -> m.name.contains("senses$swing"))
                        .flatMap(m -> Arrays.stream(m.instructions.toArray()))
                        .anyMatch(i -> i instanceof FieldInsnNode f && f.getOpcode()==Opcodes.GETFIELD
                                && f.name.equals("tossedThisPress")))
                    throw new AssertionError("A previous toss still blocks the next gyro flick");
            }
            if (name.endsWith(".BoardBehavior")) {
                for (String input : List.of("onEvent","onItemClick")) {
                    MethodNode handler=node.methods.stream().filter(m -> m.name.equals(input)).findFirst().orElseThrow();
                    int gated=0;
                    for (AbstractInsnNode instruction : handler.instructions) {
                        if (!(instruction instanceof MethodInsnNode call)) continue;
                        if (call.name.equals("chop")) throw new AssertionError("Ungated board stroke in "+input);
                        if (call.name.contains("senses$manualStroke")) gated++;
                    }
                    if (gated!=1) throw new AssertionError("Expected one board input gate in "+input);
                }
                if (node.methods.stream().filter(m -> m.name.contains("senses$cut"))
                        .flatMap(m -> Arrays.stream(m.instructions.toArray()))
                        .noneMatch(i -> i instanceof MethodInsnNode c && c.name.equals("chop")))
                    throw new AssertionError("Gyro stroke no longer calls chop");
                for (String hook : List.of("begin","knifeHeight","toolHeight","cut","drop")) {
                    String target=switch(hook) {
                        case "toolHeight" -> "moveTool";
                        case "drop" -> "onClose";
                        default -> "moveKnife";
                    };
                    long count=node.methods.stream().filter(m -> m.name.equals(target))
                        .flatMap(m -> Arrays.stream(m.instructions.toArray()))
                        .filter(i -> i instanceof MethodInsnNode c && c.name.contains("senses$"+hook)).count();
                    if (count==0 || (!hook.equals("cut") && count!=1))
                        throw new AssertionError("Board hook "+target+" / "+hook+" count "+count);
                }
            }
            if (name.endsWith(".ClientStation") && node.methods.stream().noneMatch(m -> m.name.contains("senses$clip")))
                throw new AssertionError("Station sound capture missing");
            if (name.endsWith(".ClientStation"))
                for (String hook : List.of("held","performed","stationSound"))
                    if (node.methods.stream().noneMatch(m -> m.name.contains("senses$"+hook)))
                        throw new AssertionError("Diegesis hook missing: "+hook);
            System.out.println(name+" injections: "+calls);
        }
    }
}
