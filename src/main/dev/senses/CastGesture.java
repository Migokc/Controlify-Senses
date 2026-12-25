package dev.senses;

/** Local gyro rates in radians/second. No player-specific templates or stored sensor history. */
final class CastGesture {
    record Pose(float pitch,float yaw,float roll,float bend) {
        static final Pose HOME=new Pose(0,0,0,0);
        Pose scale(float k) {return new Pose(pitch*k,yaw*k,roll*k,bend*k);}
        int force() {return 1+Math.min(5,Math.round(Math.max(0,pitch)/25+Math.abs(yaw)/35+bend*3));}
    }

    private final double gain;
    private double pitch,yaw,roll,dx,dy,bend,time;
    private double backX,backY,backAt=-10,forward,arc,peak,rise,started;
    private double axisX,axisY,brakeAt,releasedAt;
    private boolean armed;
    private volatile Pose pose=Pose.HOME;
    private volatile float power=-1;

    CastGesture(double sensitivity) {gain=.5+sensitivity;}
    Pose pose() {return pose;}
    float power() {return power;}
    private static double clamp(double v,double lo,double hi) {return Math.max(lo,Math.min(hi,v));}

    void sample(double x,double y,double z,double dt,boolean held) {
        if (power>=0 || !(dt>0)) return;
        if (dt>.09 || !Double.isFinite(x+y+z)) {
            resetStroke();
            return;
        }
        time+=dt;
        // Filter rate for detection, but integrate the actual rotation for the rod.
        double k=-Math.expm1(-dt/.018);
        dx+=(x-dx)*k;
        dy+=(y-dy)*k;
        double rate=Math.hypot(dx,dy);
        double deg=Math.toDegrees(dt)*gain;
        if (Math.abs(x)>.065) pitch=clamp(pitch+x*deg,-65,110);
        if (Math.abs(y)>.065) yaw=clamp(yaw-y*deg,-85,85);
        if (Math.abs(z)>.065) roll=clamp(roll+z*deg,-60,60);
        bend+=(Math.min(.52,rate*.035)-bend)*(-Math.expm1(-dt/.048));
        pose=new Pose((float)pitch,(float)yaw,(float)roll,(float)bend);

        // A forward flick works directly from rest. For a lateral swing, require
        // a change of direction so turning to aim cannot cast on its own.
        double speed=rate*gain;
        if (!armed) {
            if (!held) return;
            boolean returning=time-backAt<1.1 && dx*backX+dy*backY<-.42*rate;
            if (!returning && rate>1.25 && (dx>.65 || Math.abs(dy)>Math.abs(dx)*1.35)) {
                backX=dx/rate;
                backY=dy/rate;
                backAt=time;
            }
            boolean forwardFlick=dx<-.55*rate || (returning && dx<.25*rate);
            if (!forwardFlick || speed<.85) {
                arc=rise=forward=0;
                return;
            }
            if (arc==0) started=time;
            arc+=speed*dt;
            rise=Math.max(rise,speed-forward);
            forward+=(speed-forward)*(-Math.expm1(-dt/.075));
            if (speed<3 || rise<1.15 || arc<.14 || time-started>.32) return;
            armed=true;
            releasedAt=-1;
        }

        // Track the velocity along the fling, not the magnitude of a rebound.
        // Once the stroke is underway a trigger release gets a short grace
        // period to observe the actual stop. A release never launches a cast.
        if (!held && releasedAt<0) releasedAt=time;
        if (releasedAt>=0 && time-releasedAt>.22) {resetStroke();return;}
        double along=(dx*axisX+dy*axisY)*gain;
        if (peak==0 || (speed>peak && along>.75*speed)) {
            peak=speed;
            axisX=dx/rate;
            axisY=dy/rate;
            along=speed;
        }
        if (along>=peak*.9) brakeAt=time;
        double elapsed=time-brakeAt;
        // A long sweep back to neutral while aiming isn't a quick fling.
        if (elapsed>.21+Math.min(dt,.04) || time-started>.43) {resetStroke();return;}
        if (along>peak*.25 || (speed>peak*.60 && along>0)) return;

        // Measure loss of forward speed per second. The filter imposes a small
        // minimum braking time even on a hard stop. Cap the effect of a rebound.
        double braking=(peak*.9-Math.max(-peak*.1,along))/Math.max(.032,elapsed);
        double pace=clamp((peak-3)/9,0,1);
        double snap=clamp((braking-18)/145,0,1);
        power=(float)(.55*pace+.45*snap);
    }

    boolean trackingStroke() {return armed && power<0;}

    private void resetStroke() {
        armed=false;
        peak=arc=rise=dx=dy=forward=0;
        backAt=-10;
    }
}
