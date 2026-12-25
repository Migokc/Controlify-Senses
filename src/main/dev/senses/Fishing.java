package dev.senses;

import java.lang.reflect.Method;
import static dev.senses.Access.call;

/** Optional Hands-On Fishing feedback. AnglerLink resolves the local player's own line. */
public final class Fishing {
    private Method lookup;
    private boolean unavailable;
    private Object line;
    private String previous="";
    private boolean wasRunning, wasTearing;
    private int beat;
    private Pulse pending;

    enum Pulse {
        CAST(115,85), LAND(79,105), NIBBLE(177,38), BITE(82,135), SNAG(61,84),
        HOOK(96,100), REEL(154,32), RUN(70,95), SHAKE(106,86), STRAIN(134,65),
        SNAP(192,62), LOST(67,118), LIFT(125,140);
        final int hz,ms;
        Pulse(int hz,int ms) { this.hz=hz; this.ms=ms; }
    }

    void reset() {
        line=null;
        previous="";
        wasRunning=wasTearing=false;
        beat=0;
        pending=null;
    }

    // WaterCues receives these from the server for every nearby player.
    public static void waterEvent(Object tackle,byte id) {
        if (Client.state.enabled()) Client.FISHING.queue(tackle,id);
    }

    void queue(Object tackle,int id) {
        if (line==null || tackle!=line) return;
        pending=switch(id) {
            case 41 -> Pulse.NIBBLE;
            case 42,45 -> Pulse.LOST;
            case 43 -> Pulse.SHAKE;
            case 44 -> Pulse.SNAP;
            default -> pending;
        };
    }

    record Feedback(int force,Pulse pulse) {}

    Feedback sample(Object tackle,String state,boolean charging,int chargeTicks,boolean reel,
                    float tension,boolean running,boolean tearing) {
        if (line!=tackle) { reset(); line=tackle; }
        boolean changed=!state.equals(previous);
        boolean fight=state.equals("FIGHT");
        boolean turning=reel && switch(state) {
            case "FIGHT","REEL","WAIT","SETTLE","APPROACH","SPOON","CHASE" -> true;
            default -> false;
        };
        float load=Float.isFinite(tension)?Math.max(0,Math.min(1,tension)):0;
        int force=0;
        if (charging && state.equals("WIND_UP")) force=1+Math.min(5,Math.max(0,chargeTicks)*5/16);
        if (turning) force=fight ? 1+Math.round(6*load) : 1;
        Pulse pulse=pending;
        pending=null;
        if (pulse==null && changed) pulse=switch(state) {
            case "FLIGHT" -> Pulse.CAST;
            case "SETTLE","SINK" -> Pulse.LAND;
            case "TAKE","HIT" -> Pulse.BITE;
            case "SNAG" -> Pulse.SNAG;
            case "FIGHT" -> Pulse.HOOK;
            case "LIFT" -> Pulse.LIFT;
            default -> null;
        };
        if (pulse==null && fight && tearing && !wasTearing) pulse=Pulse.STRAIN;
        if (pulse==null && fight && running && !wasRunning) pulse=Pulse.RUN;
        if (turning || (fight && running)) {
            if (beat<=0 && pulse==null) pulse=fight && running ? Pulse.RUN : Pulse.REEL;
            if (pulse!=null) beat=fight && running ? 5-Math.round(load*2) : 3;
            beat--;
        } else beat=0;
        previous=state;
        wasRunning=fight && running;
        wasTearing=fight && tearing;
        return new Feedback(force,pulse);
    }

    Effects.Pair update(Object mc,Object player,Object active,int ticks,Effects.Pair base) {
        if (GyroCast.aiming()) return new Effects.Pair(base.attack(),Effects.resist(GyroCast.force()));
        if (unavailable) return base;
        try {
            if (lookup==null) {
                Class<?> link=Class.forName("com.pockyl.handson_fishing.tackle.AnglerLink",false,getClass().getClassLoader());
                lookup=link.getMethod("of",Class.forName("net.minecraft.world.entity.player.Player"));
            }
            Object tackle=lookup.invoke(null,player);
            if (tackle==null) { if (line!=null) reset(); return base; }
            String state=((Enum<?>)call(tackle,"state")).name();
            boolean rod=active!=null && call(active,"getItem/m_41720_").getClass().getName()
                    .equals("com.pockyl.handson_fishing.rod.RodItem");
            // The mod remembers reel clicks for five ticks. Release resistance immediately on key-up.
            boolean reel=(active==null || rod) && (boolean)call(tackle,"reeling")
                    && (boolean)call(Access.field(Access.field(mc,"options/f_91066_"),"keyUse/f_92095_"),"isDown/m_90857_");
            Feedback feedback=sample(tackle,state,rod,ticks-(int)call(tackle,"baseWindUp"),reel,
                    (float)call(tackle,"tension"),(boolean)call(tackle,"running"),(boolean)call(tackle,"tearing"));
            Pulse p=feedback.pulse();
            if (p!=null && Client.state.enabled() && Client.CONFIG.fishing>0 && Client.CONFIG.haptics>0)
                Client.MIXER.tone(p.hz,p.ms,Mixer.Route.FISHING);
            if (feedback.force()>0 && base.use().equals(Effects.OFF))
                return new Effects.Pair(base.attack(),Effects.resist(feedback.force()));
        } catch (ClassNotFoundException absent) {
            unavailable=true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            reset();
            unavailable=true;
            Device.log("Hands-On Fishing integration unavailable: "+e);
        }
        return base;
    }
}
