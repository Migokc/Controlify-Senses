package dev.senses;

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
    static boolean ready(Object mc,Object player,Object main,String hand) {
        try {
            Object shield=main;
            boolean off=!hand.endsWith("shield");
            if (off) {
                shield=call(player,"getOffhandItem/m_21206_");
                Object item=call(shield,"getItem/m_41720_");
                if (!call(item,"getDescriptionId/m_5524_").toString().endsWith("shield")) return false;
            }
            Object cooldowns=call(player,"getCooldowns/m_36335_");
            Object shieldItem=call(shield,"getItem/m_41720_");
            boolean byStack=stackCooldown.get(cooldowns.getClass());
            if ((boolean)call(cooldowns,"isOnCooldown/m_41519_",byStack?shield:shieldItem)) return false;
            Object hit=field(mc,"hitResult/f_91077_");
            String kind=hit==null?"MISS":((Enum<?>)call(hit,"getType/m_6662_")).name();
            if (kind.equals("ENTITY") && entities.get(call(hit,"getEntity/m_82443_").getClass())) return false;
            boolean onBlock=kind.equals("BLOCK");
            if (onBlock && !(boolean)call(player,"isSecondaryUseActive/m_36341_")) {
                Object state=call(field(mc,"level/f_91073_"),"getBlockState/m_8055_",call(hit,"getBlockPos/m_82425_"));
                if (blocks.get(call(state,"getBlock/m_60734_").getClass())) return false;
            }
            if (!off || (boolean)call(main,"isEmpty/m_41619_")) return true;
            Object item=call(main,"getItem/m_41720_");
            if ((boolean)call(cooldowns,"isOnCooldown/m_41519_",byStack?main:item)) return true;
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
