package dev.senses;

import java.util.WeakHashMap;
import static dev.senses.Access.*;

/** One pending cap per server player. Never replaces vanilla's projectile, ammo or enchantment logic. */
public final class BowDraw {
    private record Shot(Object stack,int tick,int percent) {}
    private static final WeakHashMap<Object,Shot> shots=new WeakHashMap<>();

    static boolean bow(Object stack) throws ReflectiveOperationException {
        return stack!=null && "item.minecraft.bow".equals(call(call(stack,"getItem/m_41720_"),"getDescriptionId/m_5524_"));
    }

    static int cap(int elapsed,int percent) {
        return Math.min(elapsed,Math.round(Math.min(100,Math.max(0,percent))*.2f));
    }

    static float power(float vanilla,int percent) {
        return percent>0 && percent<=100 ? Math.min(vanilla,percent/100f) : vanilla;
    }

    private static int tick(Object player) throws ReflectiveOperationException {
        return (int)field(player,"tickCount/f_19797_");
    }

    static synchronized void arm(Object player,int percent) {
        if (player==null || percent<1 || percent>100) return;
        try {
            Object stack=call(player,"getUseItem/m_21211_");
            if (bow(stack)) shots.put(player,new Shot(stack,tick(player),percent));
        } catch (ReflectiveOperationException | RuntimeException e) { BowNetwork.problem(e); }
    }

    public static synchronized float release(Object player,Object stack,float vanilla) {
        Shot shot=shots.remove(player);
        if (shot==null || shot.stack!=stack) return vanilla;
        try {
            int age=tick(player)-shot.tick;
            return age>=0 && age<=3 ? power(vanilla,shot.percent) : vanilla;
        } catch (ReflectiveOperationException | RuntimeException e) { BowNetwork.problem(e); return vanilla; }
    }
}
