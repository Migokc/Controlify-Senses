package dev.senses;

import java.util.Optional;
import static dev.senses.Access.call;

/** Adjust Controlify's digital edges before it queues clicks. Never filter Minecraft keys. */
public final class TriggerGate {
    private static final String LEFT="controlify:axis/left_trigger", RIGHT="controlify:axis/right_trigger";
    record Travel(float press,float release) {
        boolean down(float value,boolean held) { return held ? value>release : value>=press; }
    }
    private static final Travel SIXTY=new Travel(.60f,.50f);
    private static final Travel SEVENTY=new Travel(.70f,.60f);
    private static final Travel EIGHTY=new Travel(.80f,.70f);

    // A weapon's end zone is still part of the stop. Click at the next zone.
    static Travel travel(Effects.Trigger effect) {
        // Continuous resistance has no break point. Do not match bow draw
        // or fishing resistance just because the current force happens to match.
        if (effect==Effects.SHIELD || effect==Effects.SPEAR) return SIXTY;
        if (effect.mode()!=0x25) return null;
        return switch (effect.end()) {
            case 5 -> SIXTY;
            case 6 -> SEVENTY;
            case 7 -> EIGHTY;
            default -> null;
        };
    }

    private record Bindings(Object stage,Object attack,Object use) {
        static Bindings read(Object pad) throws ReflectiveOperationException {
            Object input=call(pad,"input");
            boolean legacy=input instanceof Optional<?>;
            if (legacy) input=((Optional<?>)input).orElseThrow();
            Object stage=legacy ? null : call(call(input,"inputPipeline"),"stageInputDomainExpansion");
            Object attack=null,use=null;
            for (Object action:(Iterable<?>)call(input,legacy?"getAllBindings":"getAllActions")) {
                String id=call(legacy?action:call(action,"spec"),"id").toString();
                if (id.equals("controlify:attack")) attack=action;
                if (id.equals("controlify:use")) use=action;
            }
            return new Bindings(stage,attack,use);
        }

        boolean matches(Object action,String axis) throws ReflectiveOperationException {
            if (action==null) return false;
            if (stage==null) {
                Object input=call(action,"boundInput");
                return input.getClass().getSimpleName().equals("AxisInput") && axis.equals(call(input,"axis").toString());
            }
            for (Object input:(Iterable<?>)call(action,"boundInputs"))
                if (input.getClass().getSimpleName().equals("Single") && axis.equals(call(input,"physicalInput").toString()))
                    return true;
            return false;
        }
    }

    private static Object selected;
    private static Bindings bindings;
    private static boolean warned;
    private static volatile TriggerGate current;
    private final Bindings source;
    private final Travel attack,use;
    private final boolean swap;
    private boolean attackHeld,useHeld;

    private TriggerGate(Bindings source,Travel attack,Travel use,boolean swap) {
        this.source=source;
        this.attack=attack;
        this.use=use;
        this.swap=swap;
    }

    static void clear() {
        current=null;
        bindings=null;
        selected=null;
    }

    private static void unavailable(Throwable e) {
        clear();
        if (!warned) Device.log("Keeping Controlify trigger defaults: "+e);
        warned=true;
    }

    static void update(Object pad,Effects.Trigger weapon,Effects.Trigger interact,boolean swap) {
        Travel a=travel(weapon),u=travel(interact);
        if (pad==null || (a==null && u==null)) { clear(); return; }
        try {
            if (pad!=selected) {
                bindings=Bindings.read(pad);
                selected=pad;
            }
            if (a!=null && !bindings.matches(bindings.attack,swap?LEFT:RIGHT)) a=null;
            if (u!=null && !bindings.matches(bindings.use,swap?RIGHT:LEFT)) u=null;
            TriggerGate old=current;
            if (old!=null && old.source==bindings && old.swap==swap && old.attack==a && old.use==u) return;
            TriggerGate next=new TriggerGate(bindings,a,u,swap);
            if (old!=null && old.source==bindings && old.swap==swap) {
                next.attackHeld=old.attack==a && old.attackHeld;
                next.useHeld=old.use==u && old.useHeld;
            }
            current=next;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) { unavailable(e); }
    }

    // Controlify 2/3 derives both click and hold from this binding's history.
    public static float legacy(Object binding,float value) {
        TriggerGate gate=current;
        if (gate==null || gate.source.stage!=null) return value;
        if (binding==gate.source.attack && gate.attack!=null)
            return (gate.attackHeld=gate.attack.down(value,gate.attackHeld)) ? 1 : 0;
        if (binding==gate.source.use && gate.use!=null)
            return (gate.useHeld=gate.use.down(value,gate.useHeld)) ? 1 : 0;
        return value;
    }

    // Controlify 4 keeps its own pressed set. Only change the digital comparison,
    // leaving the original continuous axis events intact for analog controls.
    public static double threshold(Object stage,Object event,boolean press,double fallback) {
        TriggerGate gate=current;
        if (gate==null || gate.source.stage!=stage) return fallback;
        try {
            String axis=call(event,"input").toString();
            Travel travel=axis.equals(gate.swap?LEFT:RIGHT) ? gate.attack :
                    axis.equals(gate.swap?RIGHT:LEFT) ? gate.use : null;
            if (travel!=null) return press ? travel.press : travel.release;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) { unavailable(e); }
        return fallback;
    }
}
