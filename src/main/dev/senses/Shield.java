package dev.senses;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Set;
import static dev.senses.Access.*;

/** Read-only prediction. Never call an interaction handler to see whether it consumes a click. */
final class Shield {
    private static final Set<String> BLOCK=Set.of("use","m_6227_","useWithoutItem","useItemOn");
    private static final Set<String> ON_BLOCK=Set.of("useOn","m_6225_");
    private static final Set<String> USE=Set.of("use","m_7203_");
    private static final Set<String> ENTITY=Set.of("interact","m_6096_","interactAt","m_7111_","mobInteract","m_6071_");
    private static boolean overrides(Class<?> type,Set<String> names,String base,boolean entity) {
        for (Class<?> c=type;c!=null && !c.getName().equals(base);c=c.getSuperclass()) {
            if (entity && c.getName().equals("net.minecraft.world.entity.Mob")) continue;
            for (Method m:c.getDeclaredMethods()) if (names.contains(m.getName())) return true;
        }
        return false;
    }
    private static final ClassValue<Boolean> blocks=classifier(BLOCK,"net.minecraft.world.level.block.state.BlockBehaviour");
    private static final ClassValue<Boolean> entities=classifier(ENTITY,"net.minecraft.world.entity.Entity");
    private static final ClassValue<Boolean> items=classifier(USE,"net.minecraft.world.item.Item");
    private static final ClassValue<Boolean> placement=classifier(ON_BLOCK,"net.minecraft.world.item.Item");
    private static final ClassValue<Boolean> stackCooldown=new ClassValue<>() {
        protected Boolean computeValue(Class<?> type) {
            for (Method m:type.getMethods()) {
                if (m.getName().equals("isOnCooldown") && m.getParameterCount()==1
                        && m.getParameterTypes()[0].getName().equals("net.minecraft.world.item.ItemStack")) return true;
            }
            return false;
        }
    };
    private static ClassValue<Boolean> classifier(Set<String> names,String base) {
        return new ClassValue<>() {
            protected Boolean computeValue(Class<?> type) { return overrides(type,names,base,names==ENTITY); }
        };
    }

    // The loader's simulation API includes modded stripping and copper
    // transformations. Never invoke useOn, which can actually modify the world.
    private record AxeTools(Constructor<?> context,Object mainHand,Object[] actions) {
        static AxeTools find() throws ReflectiveOperationException {
            Class<?> hand=Class.forName("net.minecraft.world.InteractionHand");
            Class<?> ctx=Class.forName("net.minecraft.world.item.context.UseOnContext");
            Constructor<?> constructor=ctx.getConstructor(Class.forName("net.minecraft.world.entity.player.Player"),
                    hand,Class.forName("net.minecraft.world.phys.BlockHitResult"));
            for (String name:new String[]{"net.neoforged.neoforge.common.ItemAbilities",
                    "net.neoforged.neoforge.common.ToolActions","net.minecraftforge.common.ToolActions"}) {
                try {
                    Class<?> tools=Class.forName(name);
                    return new AxeTools(constructor,hand.getField("MAIN_HAND").get(null),new Object[]{
                            tools.getField("AXE_STRIP").get(null),tools.getField("AXE_SCRAPE").get(null),
                            tools.getField("AXE_WAX_OFF").get(null)});
                } catch (ClassNotFoundException | NoSuchFieldException ignored) {}
            }
            throw new ClassNotFoundException("Axe tool actions");
        }
    }
    private static AxeTools axeTools;
    private static final ClassValue<Boolean> shieldFirst=new ClassValue<>() {
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> c=type;c!=null;c=c.getSuperclass())
                for (Method m:c.getDeclaredMethods())
                    if (m.getName().equals("playerHasShieldUseIntent") ||
                            m.getName().equals("playerHasBlockingItemUseIntent")) return true;
            return false;
        }
    };

    // 26.3+ moved axe actions to data components. Query the block providers
    // with a separate random source so prediction never advances the world's RNG.
    private static final class Components {
        static final Object transformer=find();
        private static Object find() {
            try { return Class.forName("net.minecraft.core.component.DataComponents").getField("BLOCK_TRANSFORMER").get(null); }
            catch (ReflectiveOperationException ignored) { return null; }
        }
    }

    private static boolean componentAction(Object stack,Object level,Object hit) throws ReflectiveOperationException {
        Object holder=call(stack,"get",Components.transformer);
        if (holder==null) return false;
        Object rng=Class.forName("net.minecraft.util.RandomSource").getMethod("create",long.class).invoke(null,0L);
        Object pos=call(hit,"getBlockPos"),face=call(hit,"getDirection");
        for (Object entry:(Iterable<?>)call(call(holder,"value"),"transforms")) {
            if (((java.util.List<?>)call(entry,"disallowedFaces")).contains(face)) continue;
            Object provider=call(call(entry,"blockStateProvider"),"value");
            if (call(provider,"getOptionalState",level,rng,pos)!=null) return true;
        }
        return false;
    }

    static boolean transforms(Object state,Object context,Object[] actions) throws ReflectiveOperationException {
        for (Object action:actions)
            if (call(state,"getToolModifiedState",context,action,true)!=null) return true;
        return false;
    }

    static boolean ready(Object mc,Object player,Object main,String hand) {
        try {
            Object shield=main;
            boolean off=!hand.endsWith("shield");
            if (off) {
                shield=call(player,"getOffhandItem/m_21206_");
                Object item=call(shield,"getItem/m_41720_");
                if (!call(item,"getDescriptionId/m_5524_").toString().endsWith("shield")) return false;
            }
            return canUse(mc,player,main,hand,shield,off);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) { return false; }
    }

    // Shared by shield prediction and a light bow pull. Respect normal interaction priority.
    static boolean canUse(Object mc,Object player,Object main,String hand,Object stack,boolean off) {
        try {
            Object cooldowns=call(player,"getCooldowns/m_36335_");
            boolean byStack=stackCooldown.get(cooldowns.getClass());
            if ((boolean)call(cooldowns,"isOnCooldown/m_41519_",byStack?stack:call(stack,"getItem/m_41720_"))) return false;
            Object hit=field(mc,"hitResult/f_91077_");
            String kind=hit==null?"MISS":((Enum<?>)call(hit,"getType/m_6662_")).name();
            if (kind.equals("ENTITY") && entities.get(call(hit,"getEntity/m_82443_").getClass())) return false;
            boolean onBlock=kind.equals("BLOCK");
            boolean secondary=onBlock && (boolean)call(player,"isSecondaryUseActive/m_36341_");
            Object state=null;
            if (onBlock) {
                state=call(field(mc,"level/f_91073_"),"getBlockState/m_8055_",call(hit,"getBlockPos/m_82425_"));
                if (!secondary && blocks.get(call(state,"getBlock/m_60734_").getClass())) return false;
            }
            if (!off || (boolean)call(main,"isEmpty/m_41619_")) return true;
            Object item=call(main,"getItem/m_41720_");
            if ((boolean)call(cooldowns,"isOnCooldown/m_41519_",byStack?main:item)) return true;
            if (onBlock && hand.endsWith("_axe")) {
                // Newer vanilla axes yield to an offhand shield unless sneaking.
                boolean blocking=!secondary && call(call(stack,"getItem/m_41720_"),"getDescriptionId/m_5524_").toString().endsWith("shield");
                if (Components.transformer!=null)
                    return blocking || !componentAction(main,field(mc,"level"),hit);
                if (blocking && shieldFirst.get(item.getClass())) return true;
                if (axeTools==null) axeTools=AxeTools.find();
                Object ctx=axeTools.context.newInstance(player,axeTools.mainHand,hit);
                return !transforms(state,ctx,axeTools.actions);
            }
            String anim=((Enum<?>)call(main,"getUseAnimation/m_41780_")).name();
            if (anim.equals("EAT")) {
                Object food;
                try { food=call(item,"getFoodProperties/m_41473_"); }
                catch (NoSuchMethodException modern) {
                    Object component=Class.forName("net.minecraft.core.component.DataComponents").getField("FOOD").get(null);
                    food=call(main,"get",component);
                }
                if (food==null || (boolean)call(player,"canEat/m_36391_",call(food,"canAlwaysEat/m_38747_"))) return false;
                return !onBlock || !placement.get(item.getClass());
            }
            return anim.equals("NONE") && !items.get(item.getClass()) && (!onBlock || !placement.get(item.getClass()));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) { return false; }
    }
}
