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
    private int wall;
    private double impactSpeed;

    private void hit(Spring spring,double speed) {
        spring.hit(clip(speed,72));
        // Simultaneous stops produce one tap. Keep the speed before the visual
        // spring's safety clamp so a hard hit still feels stronger.
        impactSpeed=Math.max(impactSpeed,Math.abs(speed));
    }

    float impactStrength() {
        return impactSpeed<1 ? 0 : (float)(impactSpeed/(impactSpeed+38));
    }

    private static final class Spring {
        private double offset,velocity;
        void hit(double speed) { velocity=clip(velocity+speed,72); }
        void reset() { offset=velocity=0; }

        // Exact critically damped spring. Peaks at 50 ms, then settles without
        // oscillating through the obstacle, regardless of render frequency.
        double step(double dt) {
            double decay=Math.exp(-20*dt), slope=velocity+20*offset;
            offset=(offset+slope*dt)*decay;
            velocity=(velocity-20*slope*dt)*decay;
            if (Math.abs(offset)<1e-5 && Math.abs(velocity)<1e-4) reset();
            return clip(offset,1.5);
        }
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
        double oldPitch=pitch,oldYaw=yaw,oldRoll=roll;
        pitch=clip(pitch-motion.down()*1.7,.50);
        yaw=clip(yaw-motion.turn()*1.7,.52);
        roll=clip(roll-motion.roll()*1.7,.48);
        double lift=Math.max(clearance(pitch,roll),.90+Math.max(0,18*Math.sin(pitch)));
        double x=-13*Math.sin(yaw);
        double z=13*(1-Math.cos(yaw)*Math.cos(pitch));
        Pose target=new Pose(x,lift,z,pitch,yaw,roll);
        Pose previous=grip;
        grip=grip.toward(target,-Math.expm1(-dt/.03));
        var hit=space.sweep(grip);
        Pose stopped=hit.pose();
        if (hit.normal()!=0 && hit.normal()!=wall) {
            double travel=Math.abs(grip.x()-previous.x())+Math.abs(grip.y()-previous.y())
                    +Math.abs(grip.z()-previous.z())+7*Math.abs(grip.roll()-previous.roll());
            double kick=Math.copySign(travel*1.6/dt,hit.normal());
            switch (Math.abs(hit.normal())) {
                case 1 -> hit(sideways,kick);
                case 2 -> hit(vertical,kick);
                case 3 -> hit(depth,kick);
            }
        } else if (hit.normal()==0) {
            // At the grip's own stops, recoil opposite the swinging rim.
            if (Math.abs(yaw)==.52 && yaw!=oldYaw) hit(sideways,-motion.turn()*24/dt);
            if (Math.abs(roll)==.48 && roll!=oldRoll) hit(sideways,-motion.roll()*24/dt);
            if (Math.abs(pitch)==.50 && pitch!=oldPitch) hit(depth,motion.down()*24/dt);
        }
        wall=hit.normal();
        double dx=sideways.step(dt),dy=vertical.step(dt),dz=depth.step(dt);
        pose=stopped;
        if (dx!=0 || dy!=0 || dz!=0) {
            double floor=clearance(stopped.pitch(),stopped.roll());
            pose=space.limit(new Pose(stopped.x()+dx,Math.max(floor,stopped.y()+dy),stopped.z()+dz,
                    stopped.pitch(),stopped.yaw(),stopped.roll()));
        }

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
        if (impulse<.105 || pitch<=0 || space.limit(target).y()<lift*.9) return -1;
        flickSpent=true;
        quietTime=impulse=0;
        return (float)Math.min(1,.2+(speed-2)*.16);
    }

    private static double clearance(double pitch,double roll) {
        double sp=Math.sin(pitch), cp=Math.cos(pitch), sr=Math.abs(Math.sin(roll));
        double rim=7*(Math.abs(sp)+cp*sr);
        double handle=13*sp+6*Math.abs(sp)+cp*(sr-Math.cos(roll));
        return Math.max(rim,handle);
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
        wall=0;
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
