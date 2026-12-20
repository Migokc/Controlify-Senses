package dev.senses;

import static dev.senses.Access.*;

/** Only the local player's vanilla bow uses the physical use axis on a negotiated connection. */
public final class BowInput {
    private static Object owner,connection,useKey;
    private static int percent,previous,older;
    private static boolean down;

    static void clear() {
        owner=connection=useKey=null;
        percent=previous=older=0;
        down=false;
    }

    public static void sample(Object mc) {
        try {
            Object player=field(mc,"player/f_91074_");
            if (player==null || !Client.CONFIG.analogBow || Stations.screen(mc)!=null ||
                    !(boolean)call(mc,"isWindowActive/m_91302_")) { clear(); return; }
            boolean using=(boolean)call(player,"isUsingItem/m_6117_");
            if (using ? !BowDraw.bow(call(player,"getUseItem/m_21211_")) :
                    !BowDraw.bow(call(player,"getMainHandItem/m_21205_")) &&
                    !BowDraw.bow(call(player,"getOffhandItem/m_21206_"))) { clear(); return; }
            Object listener=call(mc,"getConnection/m_91403_");
            if (player!=owner || listener!=connection || !using) clear();
            int position=Math.round(100*Client.usePressure());
            if (position<8) { down=false; return; }
            if (!BowNetwork.supported(listener)) { clear(); return; }
            owner=player;
            connection=listener;
            useKey=field(field(mc,"options/f_91066_"),"keyUse/f_92095_");
            down=true;
            // A rapid release crosses the intermediate positions on its way to zero.
            // Keep the last three ticks so that releasing a full draw doesn't turn it into a weak shot.
            older=previous;
            previous=percent;
            percent=position>=99?100:position;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            clear();
            BowNetwork.problem(e);
        }
    }

    public static boolean held(Object key) { return down && key==useKey; }

    static int strength() { return Math.max(percent,Math.max(previous,older)); }

    public static int remaining(Object player,int vanilla) {
        if (player!=owner || strength()==100 || vanilla<=0) return vanilla;
        return 72000-BowDraw.cap(72000-vanilla,strength());
    }

    public static void release(Object player) {
        if (player!=owner) return;
        try {
            if (BowDraw.bow(call(player,"getUseItem/m_21211_")))
                BowNetwork.send(connection,strength());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            BowNetwork.problem(e);
        } finally { clear(); }
    }
}
