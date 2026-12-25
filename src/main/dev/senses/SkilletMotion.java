package dev.senses;

import java.util.Optional;
import static dev.senses.Access.call;
import static dev.senses.SkilletSpace.Pose;

/** A held pose relative to the handle pickup. One instance per skillet view. */
public final class SkilletMotion {
    private final SkilletSpace space;
    public SkilletMotion() { this(new SkilletSpace()); }
    SkilletMotion(SkilletSpace space) { this.space=space; }
    private boolean warned;
    private double pitch,yaw,roll,impulse,quietTime;
    private boolean flickSpent;
    // Keep the requested grip independent of the displayed recoil. A held
    // contact must not generate a fresh impact on every render frame.
    private Pose grip=Pose.REST, pose=Pose.REST;
    private final Spring sideways=new Spring(), vertical=new Spring(), depth=new Spring();
    private static final double SWING=.52, RADIUS=13, LIFT=.90;
    private final Flex yawFlex=new Flex(),rollFlex=new Flex(),pitchFlex=new Flex();
    private int wall;
    private Pose contact;
    private double impactSpeed;

    float impactStrength() {
        return impactSpeed<1 ? 0 : (float)(impactSpeed/(impactSpeed+38));
    }

    // Integrate only the angle rejected by a stop. Never put that angle
    // back into the grip, so a reversal still turns the pan immediately.
    private static final class Flex {
        private final Spring twist=new Spring();
        private double excess;
        private int face;
        private boolean block;
        void reset() { excess=0; face=0; block=false; }
        void release() { reset(); twist.reset(); }
        double angle(double dt) {
            // Turn about the pan centre as the displaced rim gains clearance.
            // Match the translational spring, with about nine degrees of give.
            return twist.step(dt,excess,0)/16;
        }
        void drive(double turn,double rejected,int normal,int stop) {
            if (turn*excess<0) {
                double remaining=Math.abs(excess)-1.5*Math.abs(turn);
                if (remaining<=0) reset();
                else excess=Math.copySign(remaining,excess);
            }
            if (Math.abs(rejected)<1e-8) return;
            int direction=normal!=0 ? normal : stop;
            if (face!=direction || rejected*excess<0) reset();
            face=direction;
            block=normal!=0;
            excess=clip(excess+rejected,.75);
        }
        double load(int axis) {
            return Math.abs(face)==axis ? Math.copySign(Math.abs(excess),face) : 0;
        }
    }

    private static final class Spring {
        private double offset,velocity;
        void reset() { offset=velocity=0; }

        // Exact damped response to the current deflection. Small pushes are
        // nearly linear, with increasing resistance near the travel limit.
        double step(double dt,double load,double impact) {
            double goal=2.65*Math.tanh(load/.45);
            double error=offset-goal;
            double decay=Math.exp(-20*dt), slope=velocity+20*error;
            offset=goal+(error+slope*dt)*decay;
            velocity=(velocity-20*slope*dt)*decay+clip(impact*.65,60);
            if (Math.abs(offset-goal)<.0001 && Math.abs(velocity)<.002) {
                velocity=0;
                offset=goal;
            }
            return clip(offset,3);
        }
    }

    private double load(int axis) {
        return pitchFlex.load(axis)+yawFlex.load(axis)+rollFlex.load(axis);
    }

    private Pose returningFrom;
    private double returnTime;
    private Object pan;

    private static double clip(double value,double limit) {
        return Math.max(-limit,Math.min(limit,value));
    }

    float advance(Stations.Motion motion) {
        impactSpeed=0;
        double dt=motion.seconds();
        if (returningFrom!=null) grip=pose;
        returningFrom=null;
        // SDL positive yaw turns left. The handle is on +Z, so rotate around
        // the grip and move the pan centre in the opposite direction to the handle.
        double dp=-motion.down()*1.7, da=-motion.turn()*1.7, dr=-motion.roll()*1.7;
        double rawPitch=pitch+dp,rawYaw=yaw+da,rawRoll=roll+dr;
        pitch=Math.max(-SWING,Math.min(.50,rawPitch));
        yaw=clip(rawYaw,SWING);
        roll=clip(rawRoll,.48);
        // Below neutral the pan follows the same arc and travel as a side
        // swing. Only actual collision boxes can stop it at stove height.
        double lift=LIFT+(pitch<0 ? RADIUS : 18)*Math.sin(pitch);
        double x=-RADIUS*Math.sin(yaw);
        double z=RADIUS*(1-Math.cos(yaw)*Math.cos(pitch));
        Pose target=new Pose(x,lift,z,pitch,yaw,roll);
        Pose previous=grip;
        Pose requested=previous.toward(target,-Math.expm1(-dt/.03));
        var hit=space.sweep(previous,requested);
        grip=hit.pose();
        int face=hit.normal();
        if (face!=0) {
            // Only load axes the obstacle actually blocked. The others keep
            // their smoothing targets even when pushing against the wall.
            grip=space.slide(grip,requested);
            if (Math.abs(grip.pitch()-requested.pitch())>1e-8) pitch=grip.pitch();
            if (Math.abs(grip.yaw()-requested.yaw())>1e-8) yaw=grip.yaw();
            if (Math.abs(grip.roll()-requested.roll())>1e-8) roll=grip.roll();
        }
        // Pulling back a little unloads the spring a little. Check the actual
        // contact location, not the withdrawing grip, for a removed block.
        if (wall!=0 && ((face!=0 && face!=wall) || (face==0 && !space.touching(contact,wall)))) {
            wall=0;
            if (yawFlex.block) yawFlex.reset();
            if (rollFlex.block) rollFlex.reset();
            if (pitchFlex.block) pitchFlex.reset();
        }
        pitchFlex.drive(dp,rawPitch-pitch,face,rawPitch>0 ? -2 : 2);
        yawFlex.drive(da,rawYaw-yaw,face,rawYaw>0 ? 1 : -1);
        rollFlex.drive(dr,rawRoll-roll,face,rawRoll>0 ? 1 : -1);
        double kick=0;
        if (face!=0 && face!=wall) {
            double travel=Math.abs(requested.x()-previous.x())+Math.abs(requested.y()-previous.y())
                    +Math.abs(requested.z()-previous.z())+7*Math.abs(requested.roll()-previous.roll());
            kick=Math.copySign(travel*1.6/dt,face);
            impactSpeed=Math.abs(kick);
        }
        if (face!=0) {
            wall=face;
            contact=grip;
        } else if (!yawFlex.block && !rollFlex.block && !pitchFlex.block) {
            wall=0;
        }
        double dx=sideways.step(dt,load(1),Math.abs(face)==1?kick:0);
        double dy=vertical.step(dt,load(2),Math.abs(face)==2?kick:0);
        double dz=depth.step(dt,load(3),Math.abs(face)==3?kick:0);
        pose=grip;
        if (dx!=0 || dy!=0 || dz!=0) {
            pose=space.sweep(grip,new Pose(grip.x()+dx,grip.y()+dy,grip.z()+dz,
                    grip.pitch(),grip.yaw(),grip.roll())).pose();
        }
        // Resolve the extra rotation in the space opened by the rebound.
        // It never feeds back into gyro integration, tosses or hit detection.
        pose=space.twist(pose,pitchFlex.angle(dt),yawFlex.angle(dt),rollFlex.angle(dt));

        // Only an upward pitch flick can toss, even during a fast roll.
        double speed=-motion.downSpeed();
        // Consume a flick even if the station refuses it during cooldown.
        // Lowering the nose or pausing briefly readies another on this grip.
        if (flickSpent) {
            quietTime=speed<1 ? quietTime+dt : 0;
            if (speed<-.5 || quietTime>=.06) flickSpent=false;
            return -1;
        }
        impulse=speed>=2 ? impulse+speed*dt : 0;
        if (impulse<.105 || pitch<=0 || space.sweep(grip,target).pose().y()<lift*.9) return -1;
        flickSpent=true;
        quietTime=impulse=0;
        return (float)Math.min(1,.2+(speed-2)*.16);
    }

    Pose pose() { return pose; }

    public float frame(Object view,float dt) {
        if (dt==0) return -1;
        // Discard an unfinished flick after a stall, keeping the grip.
        if (!(dt>0 && dt<=.15f)) {
            impulse=0;
            return -1;
        }
        Stations.Motion motion=Stations.gyro(view,dt,false);
        if (motion==null) {
            impulse=0;
            return -1;
        }
        try {
            if (pan==null) pan=((Optional<?>)call(view,"node","pan")).orElse(null);
            if (pan==null) return -1;
            space.refresh(view,dt);
            float toss=advance(motion);
            float strength=impactStrength();
            if (strength>0 && Stations.listening() && Client.CONFIG.stations>0 && Client.CONFIG.haptics>0)
                Client.MIXER.skilletImpact(strength);
            return toss;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            problem(e);
            close();
            return -1;
        }
    }

    public void draw() { if (pan!=null) apply(pose); }

    private void apply(Pose p) {
        try {
            call(pan,"moveTo",(float)p.x(),(float)p.y(),(float)p.z(),0f);
            call(pan,"rotateTo",(float)Math.toDegrees(p.pitch()),(float)Math.toDegrees(p.yaw()),(float)Math.toDegrees(p.roll()),0f);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) { problem(e); }
    }

    private void problem(Throwable e) {
        if (!warned) Device.log("Skillet motion unavailable: "+e);
        warned=true;
    }

    public void release() {
        if (returningFrom!=null || (pan==null && pose==Pose.REST)) return;
        returningFrom=pose;
        returnTime=0;
        space.reset();
        sideways.reset();
        vertical.reset();
        depth.reset();
        yawFlex.release();
        rollFlex.release();
        pitchFlex.release();
        wall=0;
        contact=null;
        flickSpent=false;
        pitch=yaw=roll=impulse=quietTime=impactSpeed=0;
    }

    public void returnFrame(double dt) {
        release();
        if (returningFrom==null || !(dt>0)) return;
        returnTime+=dt;
        if (returnTime>=.25) { close(); return; }
        pose=returningFrom.scale(Math.pow(2,-10*returnTime/.25));
        draw();
    }

    public void close() {
        release();
        grip=pose=Pose.REST;
        draw();
        returningFrom=null;
        pan=null;
    }
}
