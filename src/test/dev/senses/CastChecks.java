package dev.senses;

final class CastChecks {
    private static void require(boolean ok,String what) {
        if (!ok) throw new AssertionError("Fishing cast: "+what);
    }

    private static float swing(double dt,double speed,double x,double y,double sensitivity) {
        CastGesture g=new CastGesture(sensitivity);
        for (double t=0;t<.25;t+=dt) g.sample(3*x,3*y,.1,dt,true);
        require(g.power()<0 && g.pose().force()>1,"backswing");
        for (double t=0;t<.16;t+=dt) g.sample(-speed*x,-speed*y,0,dt,true);
        require(g.power()<0,"must stop before casting");
        for (double t=0;t<.2;t+=dt) g.sample(0,0,0,dt,true);
        float result=g.power();
        for (double t=0;t<.3;t+=dt) g.sample(-20,0,0,dt,true);
        require(g.power()==result,"single launch per hold");
        return result;
    }

    private static float stop(double dt,double duration,boolean release,double rebound) {
        CastGesture g=new CastGesture(.5);
        for (double t=0;t<.18;t+=dt) {
            g.sample(-8,0,0,dt,!release || t<.12);
            require(g.power()<0,"steady motion or trigger release cannot launch");
        }
        for (double t=0;t<duration;t+=dt)
            g.sample(-8*(1-t/duration),0,0,dt,!release);
        for (double t=0;t<.15;t+=dt)
            g.sample(t<.025?rebound:0,0,0,dt,!release);
        return g.power();
    }

    static void run() {
        GyroCast.Trigger trigger=new GyroCast.Trigger();
        require(trigger.press(.2f),"initial press arms");
        trigger.consume();
        for (int i=0;i<80;i++) require(!trigger.press(.7f) && trigger.blocked(),"holding cannot reel");
        require(!trigger.press(.08f) && trigger.blocked(),"partial release");
        require(!trigger.press(0) && !trigger.blocked() && trigger.press(.5f),"release and press to reel");
        trigger.reel(false);
        require(trigger.blocked(),"no timed cast while waiting for a server response");
        trigger.reel(true);
        require(!trigger.blocked() && !trigger.press(1),"reeling uses normal held input");
        for (double dt:new double[]{.004,.008,.016}) {
            float snap=stop(dt,0,false,0),soft=stop(dt,.15,false,0);
            require(soft>=0 && snap>soft+.12f,"same peak speed, different stops");
            require(stop(dt,0,true,0)==snap,"release mid-fling is optional");
            require(stop(dt,0,false,2)>=0,"rebound accepted");
            require(stop(dt,.48,false,0)<0,"slow drift to rest is not a fling");
            CastGesture sweep=new CastGesture(.5);
            for (double t=0;t<.45;t+=dt) sweep.sample(-6*t/.45,0,0,dt,true);
            for (double t=0;t<.14;t+=dt) sweep.sample(-6*(1-t/.14),0,0,dt,true);
            for (double t=0;t<.2;t+=dt) sweep.sample(0,0,0,dt,true);
            require(sweep.power()<0,"slow recenter while holding Use");
            float gentle=swing(dt,4,1,0,.5),medium=swing(dt,8,1,0,.5),strong=swing(dt,16,1,0,.5);
            require(gentle>=0 && gentle<medium && medium<strong && strong==1,"speed and cap");
            require(swing(dt,8,0,1,.5)==medium && swing(dt,8,0,-1,.5)==medium,"both sidearms");
            require(swing(dt,8,.8,.6,.5)>.4,"diagonal");
            require(swing(dt,8,1,0,.8)>medium,"sensitivity");
            CastGesture g=new CastGesture(.5);
            for (int i=0;i<200;i++) g.sample(.01,-.01,10,dt,true);
            require(g.power()<0 && g.pose().roll()==60 && g.pose().pitch()==0,"roll and jitter");
            for (int i=0;i<60;i++) g.sample(3,0,0,dt,true);
            for (int i=0;i<60;i++) g.sample(-2,0,0,dt,true);
            require(g.power()<0,"slow return");
            for (int i=0;i<50;i++) g.sample(-10,0,0,dt,false);
            require(g.power()<0 && !g.trackingStroke(),"cancel before fling");
            for (int i=0;i<20;i++) g.sample(-9,0,0,dt,true);
            g.sample(0,0,0,.25,true);
            for (int i=0;i<60;i++) g.sample(0,0,0,dt,true);
            require(g.power()<0,"a sensor gap is not a stop");
        }
        require(GyroCast.arm(true,false)==1 && GyroCast.arm(false,false)==-1 &&
                GyroCast.arm(true,true)==-1 && GyroCast.arm(false,true)==1,"physical arm");
        System.out.println("Fling stops, rebound, release timing, sidearm and rod hands passed");
    }
}
