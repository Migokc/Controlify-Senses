package dev.senses;

import static dev.senses.Access.*;

/** Only the local player's vanilla bow uses the physical use axis on a negotiated connection. */
public final class BowInput {
    private static Object owner,connection,useKey;
    private static final Pull pull=new Pull();
    private static boolean starting;

    // The use axis is sampled at the start of handleKeybinds, before vanilla
    // releases the item. One percent is an existing, valid bow_v1 power cap
    // below vanilla's 10% firing threshold, including on older Senses servers.
    static final class Pull {
        static final int CANCEL=1;
        static final float START=.05f, RELEASE=.03f;
        private int anchor,settling,display,previousTicks,shot;
        private long heldAt,settlingAt;
        private boolean capped;

        void reset() {
            anchor=settling=display=previousTicks=shot=0;
            heldAt=settlingAt=0;
            capped=false;
        }

        // Test the raw axis before rounding power. A small gap prevents chatter around 5%.
        int position(float pressure) {
            return pressure>=(held() ? RELEASE : START) ? Math.round(100*pressure) : 0;
        }

        void sample(int position,long now) {
            if (position==0) {
                if (anchor!=0 && shot==0)
                    shot=now-heldAt<=120 && anchor-position>=Math.max(12,anchor*.8) ? anchor : CANCEL;
                return;
            }
            if (shot!=0) reset();
            int level=position>=98 ? 100 : position;
            // Don't let a couple of noisy readings flip a model or force step.
            previousTicks=ticks();
            if (Math.abs(level-display)>2 || level==100) display=level;
            if (level>=anchor-2) {
                anchor=Math.max(level,anchor);
                heldAt=now;
                settling=0;
            } else if (Math.abs(level-settling)>2) {
                settling=level;
                settlingAt=now;
            } else if (now-settlingAt>=100) {
                // A deliberate adjustment to a new steady draw can fire again.
                anchor=level;
                heldAt=now;
                settling=0;
            }
        }

        int ticks() { return BowDraw.cap(20,display); }
        boolean held() { return anchor!=0 && shot==0; }
        int releasePower() { return shot==0 ? CANCEL : shot; }

        int remaining(int vanilla) {
            int elapsed=72000-vanilla;
            capped=elapsed>ticks();
            if (capped) previousTicks=Math.min(previousTicks,elapsed-1);
            return capped ? 72000-ticks() : vanilla;
        }

        float frame(float partial) {
            // Vanilla draws elapsed - 1 + partial every frame. Replaying
            // that last tick at a fixed pressure makes the bow shiver.
            if (!capped) return partial;
            return 1+(previousTicks-ticks())*(1-partial);
        }
    }

    static void clear() {
        owner=connection=useKey=null;
        starting=false;
        pull.reset();
    }

    static boolean canStart(Object mc,Object player) throws ReflectiveOperationException {
        Object main=call(player,"getMainHandItem/m_21205_");
        boolean off=!BowDraw.bow(main);
        Object bow=off ? call(player,"getOffhandItem/m_21206_") : main;
        if (off && !BowDraw.bow(bow)) return false;
        if ((boolean)call(player,"isSpectator/m_5833_")) return false;
        String hand=(String)call(call(main,"getItem/m_41720_"),"getDescriptionId/m_5524_");
        return Shield.canUse(mc,player,main,hand,bow,off)
                && ((boolean)call(player,"isCreative/m_7500_")
                    || !(boolean)call(call(player,"getProjectile/m_6298_",bow),"isEmpty/m_41619_"));
    }

    public static void sample(Object mc) {
        try {
            Object player=field(mc,"player/f_91074_");
            if (!Client.controllerActive() || player==null || !Client.CONFIG.analogBow || Stations.screen(mc)!=null ||
                    !(boolean)call(mc,"isWindowActive/m_91302_")) { clear(); return; }
            update(mc,player,Client.usePressure());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            clear();
            BowNetwork.problem(e);
        }
    }

    static void update(Object mc,Object player,float pressure) throws ReflectiveOperationException {
        if (owner==null && pressure<Pull.START) return;
        boolean using=(boolean)call(player,"isUsingItem/m_6117_");
        if (!using || player!=owner) clear();
        if (using && !BowDraw.bow(call(player,"getUseItem/m_21211_"))) { clear(); return; }
        if (!using && (pressure<Pull.START || !canStart(mc,player))) return;
        Object listener=call(mc,"getConnection/m_91403_");
        if (listener!=connection) clear();
        int position=pull.position(pressure);
        long now=System.nanoTime()/1_000_000;
        if (position==0) { pull.sample(position,now); return; }
        if (!BowNetwork.supported(listener)) { clear(); return; }
        // Let vanilla's held-use path start the bow, including its normal right-click delay.
        starting=!using;
        owner=player;
        connection=listener;
        useKey=field(field(mc,"options/f_91066_"),"keyUse/f_92095_");
        pull.sample(position,now);
    }

    public static void afterKeys() {
        if (!starting) return;
        starting=false;
        try {
            // A delay or another mod can decline use. Never leave a synthetic press behind.
            if (!(boolean)call(owner,"isUsingItem/m_6117_") || !BowDraw.bow(call(owner,"getUseItem/m_21211_"))) clear();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            clear();
            BowNetwork.problem(e);
        }
    }

    public static boolean held(Object key) { return pull.held() && key==useKey; }
    static boolean active(Object player) { return owner!=null && owner==player; }
    public static float frame(float partial) { return owner==null ? partial : pull.frame(partial); }

    public static int remaining(Object player,int vanilla) {
        if (!active(player) || vanilla<=0) return vanilla;
        return pull.remaining(vanilla);
    }

    public static void release(Object player) {
        if (player!=owner) return;
        try {
            if (BowDraw.bow(call(player,"getUseItem/m_21211_"))) {
                int power=pull.releasePower();
                BowNetwork.send(connection,power);
                BowDraw.arm(player,power);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            BowNetwork.problem(e);
        } finally { clear(); }
    }
}
