package dev.senses;

import java.lang.reflect.*;
import java.util.Arrays;
import static dev.senses.Access.*;

/** Client-only adapter for Hands-On Fishing's optional hand cast protocol. */
public final class GyroCast {
    private static final String MOD="com.pockyl.handson_fishing.";
    private static final class Api {
        final Method rodHand,of,missing,tracking,present,send;
        final Constructor<?> cast,vec,pose;

        Api() throws ReflectiveOperationException {
            Class<?> player=Class.forName("net.minecraft.world.entity.player.Player");
            Class<?> link=Class.forName(MOD+"tackle.AnglerLink");
            rodHand=link.getMethod("rodHand",player);
            of=link.getMethod("of",player);
            missing=Class.forName(MOD+"rod.RodData").getMethod("missing",Class.forName("net.minecraft.world.item.ItemStack"));
            tracking=Class.forName(MOD+"client.vr.RodHandling").getMethod("works");
            Class<?> net=Class.forName(MOD+"hands.HandsNetwork");
            present=net.getMethod("present",Class.forName("net.minecraft.network.Connection"));
            send=Arrays.stream(net.getMethods()).filter(m->m.getName().equals("send") && m.getParameterCount()==1)
                    .findFirst().orElseThrow();
            Class<?> v=Class.forName("net.minecraft.world.phys.Vec3");
            vec=v.getConstructor(double.class,double.class,double.class);
            cast=Class.forName(net.getName()+"$Cast").getConstructor(float.class,float.class,v);
            pose=Class.forName(MOD+"client.rod.CastMotion$HandPose")
                    .getDeclaredConstructor(float.class,float.class,float.class,float.class,float.class,float.class);
            pose.setAccessible(true);
        }

        boolean available(Object mc) throws ReflectiveOperationException {
            Object connection=call(call(mc,"getConnection/m_91403_"),"getConnection/m_104910_");
            return (boolean)call(connection,"isMemoryConnection/m_129531_") || (boolean)present.invoke(null,connection);
        }

        void launch(Object player,float power) throws ReflectiveOperationException {
            float yaw=(float)call(player,"getYRot/m_146908_");
            double rad=Math.toRadians(yaw);
            // The protocol takes an eye-relative offset. The server owns the trajectory and range.
            Object start=vec.newInstance(-Math.sin(rad)*.3,0.,Math.cos(rad)*.3);
            send.invoke(null,cast.newInstance(yaw,power,start));
        }
    }

    private static Api api;
    private static boolean unavailable;
    private static final Trigger trigger=new Trigger();

    // Keep the original press consumed after the sensor worker stops. Only a
    // distinct second press may be passed to Hands-On Fishing to reel.
    static final class Trigger {
        private boolean down,blocked,waitingForLine;

        void release() { down=blocked=waitingForLine=false; }
        boolean press(float pressure) {
            if (pressure<=.05f) release();
            if (down || pressure<.12f) return false;
            down=true;
            return true;
        }
        void consume() {down=blocked=true;}
        void reel(boolean linePresent) {blocked=waitingForLine=!linePresent;}
        boolean blocked() {return blocked;}
    }
    private static Object owner,rod;
    private static boolean off;
    private static int side;
    private static volatile CastSampler sampler;
    private static CastGesture.Pose last;
    private static long ended;
    private static boolean launched;

    public static boolean aiming() { return sampler!=null; }
    public static boolean blockUse() { return trigger.blocked(); }
    static int force() { return sampler.motion.pose().force(); }
    static int arm(boolean right,boolean offhand) {return right!=offhand?1:-1;}

    private static Object stack(Object player,boolean offhand) throws ReflectiveOperationException {
        return call(player,offhand?"getOffhandItem/m_21206_":"getMainHandItem/m_21205_");
    }

    private static boolean isRod(Object stack) throws ReflectiveOperationException {
        return call(stack,"getItem/m_41720_").getClass().getName().equals(MOD+"rod.RodItem");
    }

    private static boolean ready(Object mc,Object player) throws ReflectiveOperationException {
        return !(boolean)call(player,"isUsingItem/m_6117_") && !(boolean)call(player,"isSecondaryUseActive/m_36341_")
            && (boolean)call(player,"isAlive/m_6084_") && !(boolean)call(player,"isSpectator/m_5833_")
            && api.of.invoke(null,player)==null && !(boolean)api.tracking.invoke(null)
            && api.available(mc);
    }

    private static boolean prepare(Object mc,Object player) throws ReflectiveOperationException {
        Object main=stack(player,false);
        if (!isRod(main) && !isRod(stack(player,true))) return false;
        if (api==null) api=new Api();
        if (!ready(mc,player)) return false;
        Object hand=api.rodHand.invoke(null,player);
        if (hand==null) return false;
        boolean other=((Enum<?>)hand).name().equals("OFF_HAND");
        Object held=stack(player,other);
        if (api.missing.invoke(null,held)!=null) return false;
        String id=call(call(main,"getItem/m_41720_"),"getDescriptionId/m_5524_").toString();
        if (!Shield.canUse(mc,player,main,id,held,other)) return false;
        side=arm(((Enum<?>)call(player,"getMainArm/m_5737_")).name().equals("RIGHT"),other);
        off=other;
        rod=held;
        owner=player;
        return true;
    }

    public static void keys(Object mc) {
        try {
            if (unavailable || !Client.controllerActive() || Client.CONFIG.castGyro<=0 || Client.castDevice()==null) {
                reset();
                return;
            }
            float pressure=Client.usePressure();
            if (!trigger.down && owner==null && pressure<.12f) return;
            Object player=field(mc,"player/f_91074_");
            if (player==null || Stations.screen(mc)!=null || !(boolean)call(mc,"isWindowActive/m_91302_")
                    || !(boolean)call(field(mc,"mouseHandler/f_91067_"),"isMouseGrabbed/m_91600_")) {
                reset();
                return;
            }
            if (owner!=null && (owner!=player || stack(player,off)!=rod)) {
                clearPose();
            }
            if (sampler!=null) {
                boolean valid=ready(mc,player) && System.nanoTime()-sampler.lastSample<250_000_000L;
                boolean finished=sampler.finished;
                float power=sampler.motion.power();
                if (!valid || power>=0 || finished) {
                    last=sampler.motion.pose();
                    boolean released=sampler.released;
                    stop();
                    launched=valid && power>=0 && api.missing.invoke(null,rod)==null;
                    ended=System.nanoTime();
                    if (launched) api.launch(player,power);
                    if (released) trigger.release();
                } else return; // The sampler can still be measuring the stop after L2 came up.
            }
            if (trigger.waitingForLine && owner==player && api.of.invoke(null,player)!=null)
                trigger.reel(true);
            if (owner!=null && System.nanoTime()-ended>600_000_000L) clearPose();
            if (!trigger.press(pressure)) return;
            // A fresh press during the follow-through belongs to the line.
            // Don't start a second wind-up while the server is spawning the bobber.
            if (launched && owner==player) {
                trigger.reel(api.of.invoke(null,player)!=null);
                return;
            }
            if (prepare(mc,player)) {
                last=null;
                sampler=Client.castDevice().startCast(Client.CONFIG.castGyro);
                if (sampler!=null) trigger.consume();
                else clearPose();
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            boolean consume=trigger.blocked();
            reset();
            if (consume) trigger.consume();
            unavailable=e instanceof ClassNotFoundException || e instanceof NoSuchMethodException || e instanceof LinkageError;
            Device.log("Fishing gyro unavailable: "+e);
        }
    }

    private static void stop() {
        CastSampler active=sampler;
        sampler=null;
        if (active!=null) active.close();
    }

    private static void clearPose() {
        stop();
        owner=rod=last=null;
        launched=false;
    }

    static void reset() {
        clearPose();
        trigger.release();
    }

    private static CastGesture.Pose motion(Object player) {
        if (owner==null || player!=owner) return null;
        if (sampler!=null) return sampler.motion.pose();
        if (last==null) return null;
        float t=(System.nanoTime()-ended)/1_000_000f;
        if (!launched) return t>=220?null:last.scale(1-t/220);
        if (t>=600) return null;
        // The wrist has already stopped. Let the rod settle from its actual angle.
        float fade=1-t/600;
        return last.scale(fade*fade*(3-2*fade));
    }

    public static float bend(Object player) {
        CastGesture.Pose p=motion(player);
        return p==null?0:p.bend();
    }

    public static Object pose(Object player) {
        CastGesture.Pose p=motion(player);
        if (p==null) return null;
        try {
            float lift=Math.max(-.12f,Math.min(.24f,p.pitch()*.003f));
            return api.pose.newInstance(p.pitch(),lift,lift*.55f,(float)-Math.toRadians(p.pitch()),p.yaw(),side*p.roll());
        } catch (ReflectiveOperationException | RuntimeException e) {return null;}
    }
}
