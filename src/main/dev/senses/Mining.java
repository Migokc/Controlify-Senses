package dev.senses;

import static dev.senses.Access.*;

/** Client-thread evidence of block damage for the current tick only. */
public final class Mining {
    private static Object target;

    private Mining() {}

    public static void step(Object pos) { target = pos; }

    static Object takeStep() {
        Object pos = target;
        target = null;
        return pos;
    }

    static float progress(Object mc, Object player, Object world, boolean destroying, Object step, float travel)
            throws ReflectiveOperationException {
        if (!(travel > .05f) || (!destroying && step == null)) return 0;
        // A held attack can advance a remembered target without setting isDestroying again.
        // Prefer that exact position over the crosshair, which can still point at the torch.
        Object pos = step;
        if (pos == null) {
            Object hit = field(mc,"hitResult/f_91077_");
            if (hit == null || !((Enum<?>)call(hit,"getType/m_6662_")).name().equals("BLOCK")) return 0;
            pos = call(hit,"getBlockPos/m_82425_");
        }
        if ((boolean)call(player,"isCreative/m_7500_")) return 1;
        Object block = call(world,"getBlockState/m_8055_",pos);
        if ((boolean)call(block,"isAir/m_60795_")) return 0;
        float progress = (float)call(block,"getDestroyProgress/m_60625_",player,world,pos);
        return progress > 0 ? progress : 1;
    }
}
