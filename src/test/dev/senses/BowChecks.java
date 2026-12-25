package dev.senses;

final class BowChecks {
    public static final class Game {
        public final Game options=this;
        public final Object keyUse=new Object();
        public final ShieldChecks.World level=new ShieldChecks.World();
        public ShieldChecks hitResult;
        ShieldChecks.Stack main=new ShieldChecks.Stack("item.minecraft.bow"),off=new ShieldChecks.Stack("air");
        boolean using,ammo=true,cooldown;
        public Game getConnection(){return this;}
        public boolean isMemoryConnection(){return true;}
        public boolean isUsingItem(){return using;}
        public boolean isSpectator(){return false;}
        public boolean isCreative(){return false;}
        public boolean isSecondaryUseActive(){return false;}
        public Game getCooldowns(){return this;}
        public boolean isOnCooldown(Object item){return cooldown;}
        public Object getMainHandItem(){return main;}
        public Object getOffhandItem(){return off;}
        public Object getUseItem(){return main;}
        public Object getProjectile(Object bow){return new ShieldChecks.Stack(ammo?"arrow":"air");}
    }

    private static void lightPull() throws ReflectiveOperationException {
        Game g=new Game();
        var ready=BowNetwork.class.getDeclaredField("ready");
        ready.setAccessible(true);
        boolean previous=ready.getBoolean(null);
        try {
            ready.setBoolean(null,false);
            BowInput.update(g,g,.05f);
            assert !BowInput.held(g.keyUse);
            ready.setBoolean(null,true);
            BowInput.update(g,g,.04999f);
            assert !BowInput.held(g.keyUse);
            BowInput.update(g,g,.05f);
            assert BowInput.held(g.keyUse) && !BowInput.held(new Object());
            BowInput.afterKeys();
            assert !BowInput.held(g.keyUse) : "Declined use kept the key down";
            BowInput.update(g,g,.05f);
            g.using=true;
            BowInput.afterKeys();
            assert BowInput.remaining(g,71970)==71999;
            BowInput.update(g,g,.03f);
            assert BowInput.held(g.keyUse);
            BowInput.update(g,g,.02999f);
            assert !BowInput.held(g.keyUse);
            g.using=false;
            g.ammo=false;
            BowInput.update(g,g,.05f);
            assert !BowInput.held(g.keyUse);
            g.ammo=true;
            g.cooldown=true;
            assert !BowInput.canStart(g,g);
            g.cooldown=false;
            g.hitResult=new ShieldChecks();
            g.level.block=new ShieldChecks.Chest();
            assert !BowInput.canStart(g,g);
            g.level.block=new Object();
            assert BowInput.canStart(g,g);
            g.off=g.main;
            g.main=new ShieldChecks.Stack("air");
            assert BowInput.canStart(g,g);
            g.off=new ShieldChecks.Stack("crossbow");
            assert !BowInput.canStart(g,g);
        } finally {
            BowInput.clear();
            ready.setBoolean(null,previous);
        }
        System.out.println("Bow 5% start, 3% release, server support, hands, ammo and interaction priority passed");
    }

    private static int release(int... samples) {
        var pull=new BowInput.Pull();
        long t=0;
        for (int p:samples) {
            pull.sample(p,t);
            t+=50;
        }
        assert !pull.held();
        return pull.releasePower();
    }

    static void run() throws ReflectiveOperationException {
        lightPull();
        assert release(5,0)==1;
        assert release(100,100,52,0)==100;
        assert release(50,49,22,0)==50;
        assert release(25,0)==25;
        assert release(100,80,60,40,20,0)==1;
        assert release(60,45,30,15,7,0)==1;
        assert release(100,75,50,50,50,0)==50;
        var pull=new BowInput.Pull();
        pull.sample(100,0);
        pull.sample(0,180);
        assert pull.releasePower()==1 : "Stale sample fired";
        pull.reset();
        pull.sample(50,0);
        assert pull.remaining(71996)==71996 && pull.frame(.25f)==.25f;
        for(int i=1;i<40;i++) {
            pull.sample(48+i%5,50*i);
            assert pull.held();
            assert pull.remaining(71960)==71990;
            for(float phase:new float[]{0,.25f,.75f,1}) assert pull.frame(phase)==1 : "Sawtooth";
        }
        pull.sample(70,2000);
        assert pull.remaining(71960)==71986;
        assert 14-1+pull.frame(0)==10 && 14-1+pull.frame(.5f)==12;
        pull.sample(70,2050);
        assert pull.remaining(71960)==71986 && pull.frame(.5f)==1;
        assert Effects.profile("bow","bow",20,false,0,1,true).use().frequency()==0;
        var shooter=new Checks.BowUser();
        BowDraw.arm(shooter,release(100,75,50,25,0));
        assert BowDraw.release(shooter,shooter.stack,1)<.1f;
        assert BowDraw.release(shooter,shooter.stack,1)==1;
        System.out.println("Quick bow releases, slow let-down, partial draw, stable frames and trigger passed");
    }
}
