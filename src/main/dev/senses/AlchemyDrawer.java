package dev.senses;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

/** Use Alchemy's own layout functions only for the obsolete two-argument update hook. */
public final class AlchemyDrawer {
    private static final String ROOT="dev.vitral.diegesiscauldron.";
    private static final String OLD="(Lcom/pockyl/diegesis/impl/client/ClientStation;Lnet/minecraft/world/entity/player/Inventory;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V";
    private record Hooks(Method update,Method center,Method contains) {}
    private static Hooks hooks=lookup();

    private static Hooks lookup() {
        var loader=AlchemyDrawer.class.getClassLoader();
        String resource=ROOT.replace('.','/')+"mixin/DiegesisHotbarMixin.class";
        try (var bytes=loader.getResourceAsStream(resource)) {
            if (bytes==null || !new String(bytes.readAllBytes(),StandardCharsets.ISO_8859_1).contains(OLD)) return null;
            var type=Class.forName(ROOT+"client.CauldronClient",false,loader);
            return new Hooks(type.getMethod("drawerAfterLibrary"),type.getMethod("drawerCenter",int.class),
                    type.getMethod("drawerOnRows",double.class,double.class));
        } catch (Exception | LinkageError e) {
            Device.log("Alchemy drawer support unavailable: "+e);
            return null;
        }
    }

    private static Object invoke(Method method,Object... args) {
        try { return method.invoke(null,args); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            hooks=null;
            Device.log("Falling back to Diegesis drawer: "+e);
            return null;
        }
    }
    public static void update() { if (hooks!=null) invoke(hooks.update()); }
    public static int[] center(int slot) {
        return hooks==null || slot<9 || slot>=36 ? null : (int[])invoke(hooks.center(),slot);
    }
    public static boolean contains(double x,double y) {
        return hooks!=null && Boolean.TRUE.equals(invoke(hooks.contains(),x,y));
    }
}
