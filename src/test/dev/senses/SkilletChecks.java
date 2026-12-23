package dev.senses;

import java.util.List;
import static dev.senses.SkilletSpace.Pose;

final class SkilletChecks {
    record Pos(int getX,int getY,int getZ) {
        public Pos offset(int x,int y,int z) { return new Pos(getX+x,getY+y,getZ+z); }
    }
    static final class Vec {
        public final double x,y,z;
        Vec(double x,double y,double z) { this.x=x; this.y=y; this.z=z; }
    }
    static final class Shape {
        public double minX,minY,minZ,maxX=1,maxY=1,maxZ=1;
        public List<Shape> toAabbs() { return List.of(this); }
    }
    record State(boolean isAir,Shape shape) {
        public Shape getCollisionShape(View level,Pos pos) { return shape; }
    }
    static final class View {
        int cos,sin;
        Pos obstacle;
        Shape shape=new Shape();
        public Pos pos() { return new Pos(19,70,-8); }
        public View level() { return this; }
        public State getBlockState(Pos pos) { return new State(!pos.equals(obstacle),shape); }
        public Vec toWorld(float x,float y,float z) {
            return new Vec(19.5+((x-8)*cos-(z-8)*sin)/16,70+y/16,-7.5+((x-8)*sin+(z-8)*cos)/16);
        }
    }

    static void run() throws ReflectiveOperationException {
        feedback();
        recoil();
        var pan=new SkilletMotion();
        for (boolean integrated : List.of(false,true)) {
            for (int fps : new int[]{30,60,144}) {
                double dt=1.0/fps;
                float unit=integrated ? (float)dt : 1;
                var still=Stations.axes(new Checks.Gyro(0,0,0),.35,dt,integrated,false);
                var slow=Stations.axes(new Checks.Gyro(unit,0,0),.35,dt,integrated,false);
                var flick=Stations.axes(new Checks.Gyro(4*unit,0,0),.35,dt,integrated,false);
                var lower=Stations.axes(new Checks.Gyro(-unit,0,0),.35,dt,integrated,false);
                pan.close();
                for (int repeat=0;repeat<3;repeat++) {
                    int flips=0;
                    for (int n=0;n<fps;n++) if (pan.advance(flick)>=0) flips++;
                    assert flips==1 : "Expected one flip per upward flick on the same grip";
                    for (int n=0;n<fps/8;n++) assert pan.advance(repeat==0?lower:still)<0;
                }
                // A flick that the station rejects must not repeat when the cooldown expires.
                int attempts=0;
                for (int n=0;n<fps;n++) {
                    if (pan.advance(flick)>=0) {
                        assert n*dt<.42 : "Stale toss after cooldown";
                        attempts++;
                    }
                }
                assert attempts==1;
                pan.close();
                for(int n=0;n<fps;n++) assert pan.advance(slow)<0 : "Slow tilt tossed food";
                pan.close();
                float strength=-1;
                for(int n=0;n<fps/8;n++) strength=Math.max(strength,pan.advance(flick));
                assert strength>0 && strength<=1 && pan.pose().pitch()>0 : "Pitch-only toss";
                for (int n=0;n<fps;n++) pan.advance(still);
                Pose tipped=pan.pose();
                for (int n=0;n<fps*2;n++) pan.advance(still);
                assert Math.abs(pan.pose().pitch()-tipped.pitch())<1e-8 : "Pitch returned while held";
                for (int side : new int[]{-1,1}) {
                    pan.close();
                    var steer=Stations.axes(new Checks.Gyro(0,-side*unit*3,0),.35,dt,integrated,false);
                    for(int n=0;n<fps/8;n++) assert pan.advance(steer)<0;
                    assert pan.pose().x()*side>0 && pan.pose().yaw()*side<0 : "Pan must follow yaw";
                    for (int n=0;n<fps;n++) pan.advance(still);
                    Pose turned=pan.pose();
                    for (int n=0;n<fps*2;n++) pan.advance(still);
                    assert Math.abs(pan.pose().yaw()-turned.yaw())<1e-8 : "Yaw returned while held";
                }
                pan.close();
                assert pan.advance(still)<0;
                assert pan.pose().y()>0 && pan.pose().y()<.9 : "Pickup must be smoothed";
                for (int n=0;n<fps;n++) assert pan.advance(still)<0;
                assert Math.abs(pan.pose().y()-.9)<1e-8 && pan.pose().x()==0 && pan.pose().z()==0;
                for (int side : new int[]{-1,1}) {
                    pan.close();
                    var bank=Stations.axes(new Checks.Gyro(0,0,side*unit*4),.35,dt,integrated,false);
                    for(int n=0;n<fps/6;n++) assert pan.advance(bank)<0 : "Rolling tossed food";
                    for(int n=0;n<fps;n++) pan.advance(still);
                    Pose rolled=pan.pose();
                    assert Math.abs(rolled.roll()-side*.48)<1e-8 : "Wrong roll direction or limit";
                    assert rolled.y()>=7*Math.abs(Math.sin(rolled.roll()))-1e-8 : "Rim below stove";
                    assert rolled.x()==0 && rolled.z()==0 && rolled.pitch()==0 && rolled.yaw()==0;
                    assert pan.frame(null,.2f)<0 && pan.pose().equals(rolled) : "Long frame reset the grip";
                    pan.returnFrame(.025);
                    assert pan.pose().equals(rolled.scale(.5));
                    pan.advance(still);
                    assert Math.abs(pan.pose().roll())>0 && Math.abs(pan.pose().roll())<.24 : "Re-grab snapped";
                }
            }
        }
        pan.release();
        var start=pan.pose();
        assert start.y()>0;
        pan.returnFrame(.025);
        assert pan.pose().equals(start.scale(.5)) : "Expo out at 10%";
        pan.returnFrame(.10);
        assert pan.pose().equals(start.scale(1./32)) : "Expo out halfway";
        pan.returnFrame(.125);
        assert pan.pose().equals(Pose.REST);
        var space=new SkilletSpace();
        var view=new View();
        for(int turn=0;turn<4;turn++) {
            view.cos=(int)Math.round(Math.cos(turn*Math.PI/2));
            view.sin=(int)Math.round(Math.sin(turn*Math.PI/2));
            view.obstacle=view.pos().offset(view.cos,0,view.sin);
            space.refresh(view,.06);
            assert Math.abs(space.limit(new Pose(0,4,0,0,0,-.48)).roll())<.48 : "Rolled rim clips wall";
            assert space.limit(new Pose(0,4,0,0,0,.48)).roll()==.48 : "Roll away from wall blocked";
            Pose right=space.limit(new Pose(6,1,0,0,0,0));
            assert right.x()>.98 && right.x()<=1 : "Wall facing "+turn;
            assert space.limit(new Pose(-6,1,0,0,0,0)).x()==-6;
            assert Math.abs(space.limit(new Pose(6,1,0,0,-.45,0)).yaw())<.1;
        }
        view.cos=1; view.sin=0;
        view.obstacle=view.pos().offset(0,1,0);
        space.refresh(view,.06);
        assert space.limit(new Pose(0,14,0,0,0,0)).y()<=12;
        view.obstacle=view.pos().offset(1,0,0);
        view.shape.maxY=.125;
        space.refresh(view,.06);
        assert space.limit(new Pose(6,6,0,0,0,0)).x()<=1 : "Cannot pass through a low block";
        view.obstacle=view.pos().offset(1,0,1);
        view.shape.maxY=1;
        space.refresh(view,.06);
        assert space.limit(new Pose(0,1,0,0,.5,0)).yaw()<.5 : "Handle clips the corner";
        System.out.println("Skillet pitch, yaw, roll, quick flicks, pickup, held pose, release and block limits passed");
    }

    private static void recoil() throws ReflectiveOperationException {
        for (int fps:new int[]{30,60,144}) {
            double dt=1./fps;
            var still=new Stations.Motion(0,0,0,0,dt);
            for (int side:new int[]{-1,1}) {
                for (int axis=0;axis<4;axis++) {
                    float gentle=impact(fps,side,axis,.6);
                    float fast=impact(fps,side,axis,4);
                    assert gentle>0 && fast>gentle && fast<1 : "Impact strength for axis "+axis+" at "+fps;
                }
                var space=new SkilletSpace();
                var view=new View();
                view.cos=1;
                view.obstacle=view.pos().offset(side,0,0);
                space.refresh(view,.06);
                var pan=new SkilletMotion(space);
                for (int i=0;i<fps;i++) pan.advance(still);
                double rebound=0;
                for (int i=0;i<fps;i++) {
                    assert pan.advance(new Stations.Motion(0,side*3*dt,0,0,dt))<0;
                    Pose p=pan.pose();
                    double inset=-(p.x()+13*Math.sin(p.yaw()))*side;
                    rebound=Math.max(rebound,inset);
                    assert side*p.x()+7*(Math.cos(p.yaw())+Math.abs(Math.sin(p.yaw())))<=8.001 : "Spring crossed wall";
                }
                assert rebound>.5 && rebound<=1.51 : "Missing or excessive wall rebound "+rebound;
                double settled=pan.pose().x();
                for (int i=0;i<fps;i++) pan.advance(still);
                assert Math.abs(pan.pose().x()-settled)<1e-5 && settled*side>0 : "Repeated impact at rest";

                double previous=0;
                for (double speed:new double[]{.6,4}) {
                    pan.close();
                    double peak=0;
                    for (int i=0;i<fps;i++) {
                        assert pan.advance(new Stations.Motion(0,0,-side*speed*dt,0,dt))<0;
                        peak=Math.max(peak,side*pan.pose().x());
                    }
                    assert peak>previous+.15 && peak<=1.5 : "Roll impact did not scale with speed";
                    previous=peak;
                    for (int i=0;i<fps;i++) pan.advance(still);
                    assert pan.pose().x()==0 : "Roll rebound did not settle";
                }
                pan.close();
                pan.advance(new Stations.Motion(0,0,side*.4,0,dt));
                assert pan.pose().x()!=0;
                pan.returnFrame(.25);
                pan.advance(still);
                assert pan.pose().x()==0 : "Recoil leaked into the next grip";
            }
        }
        System.out.println("Skillet wall recoil, roll stops, speed response and spring reset passed");
    }

    private static float impact(int fps,int side,int axis,double speed) throws ReflectiveOperationException {
        double dt=1./fps, step=side*speed*dt;
        var space=new SkilletSpace();
        if (axis==3) {
            var view=new View();
            view.cos=1;
            view.obstacle=view.pos().offset(side,0,0);
            space.refresh(view,.06);
        }
        var pan=new SkilletMotion(space);
        var still=new Stations.Motion(0,0,0,0,dt);
        for (int i=0;i<fps;i++) pan.advance(still);
        assert pan.impactStrength()==0;
        var turn=new Stations.Motion(axis==0?step:0,axis==1 || axis==3?step:0,axis==2?step:0,0,dt);
        float strength=0;
        for (int i=0;i<fps*2;i++) {
            pan.advance(i<fps?turn:still);
            if (pan.impactStrength()==0) continue;
            assert strength==0 : "Repeated tap from holding a stop";
            strength=pan.impactStrength();
        }
        pan.release();
        assert pan.impactStrength()==0;
        return strength;
    }

    private static long grips(short[] samples) {
        long total=0;
        for(int i=0;i<samples.length;i+=4) {
            assert samples[i]==0 && samples[i+1]==0 && samples[i+2]==samples[i+3];
            total+=Math.abs(samples[i+2]);
        }
        return total;
    }

    private static void feedback() {
        Settings settings=new Settings();
        Mixer mixer=new Mixer();
        short[] block=new short[4*Mixer.FRAMES];
        short[] tap=new short[4*Mixer.RATE*80/1000];
        mixer.skilletImpact(.2f);
        mixer.render(tap,settings,1);
        long gentle=grips(tap);
        mixer.skilletImpact(.8f);
        mixer.render(tap,settings,1);
        assert gentle>0 && grips(tap)>gentle*3 : "Impact output must scale with speed";
        mixer.render(block,settings,1);
        assert grips(block)==0 : "Impact lasted longer than 80 ms";
        mixer.skilletImpact(.8f);
        mixer.endSkillet();
        mixer.render(block,settings,1);
        assert grips(block)==0 : "Tap after leaving station";
        mixer.skilletImpact(.8f);
        mixer.clear();
        mixer.render(block,settings,1);
        assert grips(block)==0 : "Tap after input handoff";
        float haptics=settings.haptics;
        settings.haptics=0;
        mixer.skilletImpact(.8f);
        mixer.render(tap,settings,1);
        assert grips(tap)==0;
        settings.haptics=haptics;
        short[] crackle=new short[2*Mixer.RATE];
        var random=new java.util.Random(48);
        for(int i=0;i<crackle.length;i++) crackle[i]=(short)(random.nextGaussian()*400);
        var track=new Mixer.Track();
        track.volume=.25f;
        track.add(new Mixer.Pcm(crackle,Mixer.RATE));
        mixer.start(track,Mixer.Route.SIZZLE);
        mixer.render(block,settings,1);
        assert grips(block)>0;
        mixer.skilletAirborne(true);
        for(int i=0;i<80;i++) {
            mixer.render(block,settings,1);
            assert grips(block)==0 : "Sizzle leaked during flight";
        }
        Mixer preview=new Mixer();
        mixer.skilletLanding();
        preview.skilletLanding();
        short[] pulse=new short[4*Mixer.RATE*280/1000];
        short[] reference=new short[pulse.length];
        mixer.render(pulse,settings,1);
        preview.render(reference,settings,1);
        assert java.util.Arrays.equals(reference,pulse) : "Landing differs from the Bluetooth preview";
        assert grips(pulse)>0;
        int cycles=0,peak=0,tail=0;
        for(int i=2;i<pulse.length;i+=4) {
            if (pulse[i]>0 && (i==2 || pulse[i-4]<=0)) cycles++;
            peak=Math.max(peak,Math.abs(pulse[i]));
            if(i>pulse.length*.8) tail=Math.max(tail,Math.abs(pulse[i]));
        }
        assert cycles==21 && peak>7000 && peak<7900 && tail>0 && tail<peak/20;
        mixer.render(block,settings,1);
        assert grips(block)==0;
        mixer.skilletAirborne(false);
        mixer.render(block,settings,1);
        assert grips(block)>0 : "Did not resume current sizzle";
        // Match the exact next block from an uninterrupted copy of the same recording.
        var uninterrupted=new Mixer();
        var original=new Mixer.Track();
        original.volume=track.volume;
        original.add(new Mixer.Pcm(crackle,Mixer.RATE));
        uninterrupted.start(original,Mixer.Route.SIZZLE);
        short[] expected=new short[block.length];
        for (int i=0;i<82;i++) uninterrupted.render(expected,settings,1);
        uninterrupted.render(new short[pulse.length],settings,1);
        uninterrupted.render(expected,settings,1);
        assert java.util.Arrays.equals(block,expected) : "Sizzle resumed with a fade or lost sync";
        mixer.skilletLanding();
        mixer.endSkillet();
        mixer.render(block,settings,1);
        assert grips(block)==0;
        settings.stations=0;
        mixer.skilletLanding();
        mixer.skilletImpact(.8f);
        mixer.render(block,settings,1);
        assert grips(block)==0;
        System.out.println("Skillet sizzle pause, exact 75 Hz landing, immediate full sizzle and cleanup passed");
    }
}
