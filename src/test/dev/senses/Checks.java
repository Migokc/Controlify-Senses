package dev.senses;

import java.nio.*;
import java.util.*;
import javax.sound.sampled.AudioFormat;
import static dev.senses.Mixer.*;

public final class Checks {
    private static final Settings CONFIG = new Settings();
    private static final short[] OUTPUT = new short[FRAMES*4];

    public static final class BowUser {
        public int tickCount=10;
        public BowStack stack=new BowStack();
        public BowStack getUseItem() { return stack; }
    }
    public static final class BowStack {
        public BowStack getItem() { return this; }
        public String getDescriptionId() { return "item.minecraft.bow"; }
    }

    public static final class UsePlayer {
        Object using;
        public boolean isUsingItem() { return using!=null; }
        public Object getUseItem() { return using; }
        public Object getOffhandItem() { throw new AssertionError("idle shield must be ignored"); }
    }

    private static short[] stir(float speed) {
        Mixer mixer=new Mixer();
        short[] samples=new short[2048*4];
        mixer.stir(speed*.05f,.05f);
        mixer.render(samples,new Settings(),1);
        return samples;
    }

    public record Gyro(float x,float y,float z) {}

    private static void stationTools() throws ReflectiveOperationException {
        var still=new Stations.Motion(0,0,0,0,.05);
        for (boolean integrated : List.of(false,true)) {
            float unit=integrated?.05f:1;
            var yaw=Stations.axes(new Gyro(0,unit,0),1,.05,integrated,true);
            var roll=Stations.axes(new Gyro(0,0,unit),1,.05,integrated,true);
            var reverse=Stations.axes(new Gyro(0,0,-unit),1,.05,integrated,true);
            var pitch=Stations.axes(new Gyro(unit,0,0),1,.05,integrated,true);
            assert yaw.turn()==0 && yaw.roll()==0 && yaw.down()==0;
            assert roll.roll()>0 && reverse.roll()==-roll.roll() : "Ladle must follow both roll directions";
            assert roll.down()==0 && reverse.down()==0 && pitch.roll()==0 && pitch.down()<0;
            var board=Stations.axes(new Gyro(-2*unit,unit,unit),1,.05,integrated,false);
            assert board.down()>0 && board.turn()<0 && board.roll()<0 && board.downSpeed()>1.5;
        }
        var tool=new BoardMotion();
        var down=new Stations.Motion(.15,0,0,1,.05);
        var up=new Stations.Motion(-.15,0,0,-1,.05);
        var left=new Stations.Motion(0,-.15,0,0,.05);
        var right=new Stations.Motion(0,.15,0,0,.05);
        var twist=new Stations.Motion(0,0,-.15,0,.05);
        var untwist=new Stations.Motion(0,0,.15,0,.05);
        Object item=new Object();
        assert !tool.update(null,"CUT",down,true);
        assert tool.update(item,"CUT",down,true) && tool.height(item,5)<5;
        assert !tool.update(item,"CUT",still,true) && !tool.update(item,"CUT",down,true);
        assert !tool.update(item,"CUT",up,true) && !tool.update(item,"CUT",down,false);
        assert !tool.update(item,"CUT",still,true) : "No queued stroke";
        assert !tool.update(item,"SMASH",down,true);
        assert tool.height(item,4)<4 : "Slow positioning before a smash";
        assert tool.update(item,"SMASH",new Stations.Motion(.12,0,0,2,.05),true);
        assert tool.update(item,"PRY",up,true);
        assert tool.update(item,"STRIP",right,true);
        assert !tool.update(item,"STRIP",left,true);
        assert tool.update(item,"STRIP",left,true);
        for (var test : Map.of("CHOP",List.of(up,down),"DIG",List.of(down,up),
                "SNIP",List.of(twist,untwist),"GRATE",List.of(right,left),"SPLIT",List.of(twist,down)).entrySet()) {
            String action=test.getKey();
            var first=test.getValue().get(0);
            var second=test.getValue().get(1);
            assert !tool.update(item,action,first,true);
            assert !tool.update(item,action,still,true);
            assert tool.update(item,action,second,true) : action;
            assert !tool.update(item,action,still,true);
        }
        assert !tool.update(item,"CHOP",up,true);
        assert !tool.update(new Object(),"CHOP",down,true) : "Changing tools drops partial gestures";
        assert !tool.update(item,"CHOP",up,true);
        assert !tool.update(null,"CHOP",down,true) && tool.height(item,5)==5;
        assert !tool.update(item,"CHOP",down,true);
        assert !tool.update(item,"CHOP",up,true);
        for(int i=0;i<26;i++) assert !tool.update(item,"CHOP",still,true);
        assert !tool.update(item,"CHOP",down,true) : "Old wind-up expired";
        assert !tool.update(item,"CUT",up,true) && tool.height(item,5)>5;
        assert !tool.update(item,"CUT",null,true) && tool.height(item,5)==5;
        short[] slow=stir(1), fast=stir(7);
        assert Arrays.equals(fast,stir(40)) : "Respect ladle cap";
        assert Arrays.equals(stir(0),new short[fast.length]);
        long a=0,b=0,diff=0;
        for (int i=0;i<fast.length;i+=4) {
            assert fast[i]==0 && fast[i+1]==0 && fast[i+2]==fast[i+3];
            a+=Math.abs(slow[i+2]);
            b+=Math.abs(fast[i+2]);
            if (i>0) diff+=Math.abs(fast[i+2]-fast[i-2]);
        }
        assert a>0 && b>3*a && diff<b/2 : "Stirring should give speed-dependent low-frequency noise";
        System.out.println("Automatic board tools, rearming, ladle roll/pitch, brown noise cap and routing passed");
    }

    public static void main(String[] args) throws Exception {
        UsePlayer usePlayer=new UsePlayer();
        assert Effects.activeStack(usePlayer)==null;
        for(String active : List.of("bread","shield","bow","crossbow","trident","spear")) {
            usePlayer.using=active;
            assert Effects.activeStack(usePlayer)==active;
            var pair=Effects.profile("iron_axe",active,5,false,0);
            assert pair.attack().mode()==0x25;
            assert pair.use().equals(Effects.OFF)==active.equals("bread");
        }
        assert Effects.profile("shield","",0,false,0).equals(Effects.FREE);
        UsbChecks.run();
        Fishing fishing=new Fishing();
        Object line=new Object();
        assert fishing.sample(line,"WIND_UP",true,0,false,0,false,false).force()==1;
        assert fishing.sample(line,"WIND_UP",true,16,false,0,false,false).force()==6;
        assert fishing.sample(line,"FLIGHT",false,0,false,0,false,false).pulse()==Fishing.Pulse.CAST;
        assert fishing.sample(line,"WAIT",false,0,false,1,false,false).force()==0;
        fishing.queue(new Object(),41);
        assert fishing.sample(line,"NIBBLE",false,0,false,0,false,false).pulse()==null;
        fishing.queue(line,41);
        assert fishing.sample(line,"NIBBLE",false,0,false,0,false,false).pulse()==Fishing.Pulse.NIBBLE;
        assert fishing.sample(line,"HIT",false,0,true,1,false,false).force()==0;
        assert fishing.sample(line,"FIGHT",false,0,true,.3f,false,false).force()==3;
        assert fishing.sample(line,"FIGHT",false,0,true,1,true,false).force()==7;
        assert fishing.sample(line,"FIGHT",false,0,false,1,true,false).force()==0;
        fishing.queue(line,44);
        assert fishing.sample(line,"WAIT",false,0,false,0,false,false).pulse()==Fishing.Pulse.SNAP;
        fishing.queue(line,43);
        fishing.reset();
        assert fishing.sample(line,"REEL",false,0,true,0,false,false).pulse()==Fishing.Pulse.REEL;
        assert fishing.sample(line,"LIFT",false,0,true,0,false,false).pulse()==Fishing.Pulse.LIFT;
        assert Stations.cue("Custom","install")!=null && Stations.cue("Custom","dye")!=null;
        assert fishing.update(null,null,null,0,Effects.FREE)==Effects.FREE;
        System.out.println("Optional fishing, casting, local bite isolation, tension, release and reset passed");
        WirelessChecks.run();
        TouchPath trail=new TouchPath();
        for(int i=0;i<5000;i++) trail.frame(42,19,i*1000L);
        assert trail.size()==TouchPath.CAPACITY;
        assert trail.opacity(0,5_000_000L)<trail.opacity(trail.size()-1,5_000_000L);
        trail.frame(13,2,1_000_000_000L);
        assert trail.size()==1 && trail.x(0)==13 && trail.y(0)==2;
        trail.frame(13,2,1_010_000_000L);
        assert trail.size()==2 && trail.opacity(0,1_050_000_000L)<trail.opacity(1,1_050_000_000L);
        trail.clear();
        assert trail.size()==0;
        TouchPath.Motion drag=new TouchPath.Motion();
        assert drag.sample(true,.24,.6);
        assert drag.x==.24 && drag.y==.6;
        assert !drag.sample(false,0,0);
        assert drag.sample(true,1,0) && drag.x==1 && drag.y==0;
        assert !drag.sample(true,Double.NaN,.5);
        assert !drag.sample(true,-.1,1);
        assert TouchPath.pixel(.5,1920)==960 && TouchPath.pixel(1,1080)==1079;
        assert TouchPath.pixel(.25,800)==200 && TouchPath.pixel(0,800)==0;
        ShieldChecks.run();
        InputChecks.run();
        stationTools();
        SkilletChecks.run();
        MiningChecks.run();
        LocalSoundChecks.run();
        assert route("minecraft:entity.generic.explode","BLOCKS",64,false)==Route.EXPLOSION;
        assert route("minecraft:entity.firework_rocket.blast_far","AMBIENT",289,false)==Route.EXPLOSION;
        assert route("minecraft:entity.lightning_bolt.thunder","WEATHER",4096,false)==Route.LIGHTNING;
        assert route("minecraft:entity.lightning_bolt.impact","WEATHER",1,false)==Route.LIGHTNING;
        assert route("minecraft:entity.generic.explode","BLOCKS",5000,false)==Route.IGNORE;
        assert Damage.legacy("controlify:world","x.ClientPacketListener","handler$onClientExplosion",CONFIG);
        assert Damage.legacy("controlify:world","x.LightningBolt","handler$onLightningStrike",CONFIG);
        assert !Damage.legacy("controlify:world","x.LightningBolt","tick",CONFIG);
        assert Damage.replaced("controlify:lightning",CONFIG) && Damage.replaced("controlify:explosion",CONFIG);
        Settings noBlast=new Settings(); noBlast.blasts=0; assert !Damage.replaced("controlify:explosion",noBlast);
        Mixer sky=new Mixer();
        sky.flight(1);
        sky.render(OUTPUT,CONFIG,1);
        boolean wind=false;
        for(int i=0;i<OUTPUT.length;i+=4) {
            assert OUTPUT[i]==0 && OUTPUT[i+1]==0;
            wind|=OUTPUT[i+2]!=0;
        }
        assert wind;
        sky.clear();
        sky.render(OUTPUT,CONFIG,1);
        for(short v:OUTPUT) assert v==0;
        assert BowDraw.cap(20,50)==10 && BowDraw.cap(20,100)==20;
        assert BowDraw.cap(3,100)==3 && BowDraw.cap(500,101)==20;
        assert BowDraw.power(.2f,100)==.2f && BowDraw.power(1,50)==.5f;
        assert BowDraw.power(1,0)==1 && BowDraw.power(1,101)==1;
        assert BowDraw.power(.7f,50)==.5f;
        BowUser shooter=new BowUser();
        BowUser other=new BowUser();
        BowDraw.arm(shooter,50);
        assert BowDraw.release(other,other.stack,1)==1;
        assert BowDraw.release(shooter,shooter.stack,1)==.5f;
        assert BowDraw.release(shooter,shooter.stack,1)==1;
        BowDraw.arm(shooter,25);
        shooter.tickCount+=4;
        assert BowDraw.release(shooter,shooter.stack,1)==1;
        BowDraw.arm(shooter,50);
        shooter.stack=new BowStack();
        assert BowDraw.release(shooter,shooter.stack,1)==1;
        BowDraw.arm(shooter,255);
        assert BowDraw.release(shooter,shooter.stack,1)==1;
        assert !BowNetwork.supported(new Object());
        System.out.println("Bow caps, mining activation, wind and world feedback passed");
        Settings touchSettings=new Settings();
        touchSettings.trackpad=.2f;
        touchSettings.trail=false;
        touchSettings.fishing=.32f;
        assert touchSettings.keepFullscreen;
        touchSettings.keepFullscreen=false;
        Settings copySettings=new Settings();
        copySettings.load(touchSettings.values());
        assert !copySettings.keepFullscreen && copySettings.fishing==.32f;
        assert !copySettings.trail && copySettings.trackpad==.2f;
        System.out.println("Trackpad absolute motion, lift, per-frame fade, capacity and settings passed");
        for(String id : List.of("store","door","doors","crank","press","draw","draw_back",
                "pour","fuel","offer","throw","take_back")) assert Stations.cue("Custom",id)!=null : id;
        assert Stations.cue("Sound","minecraft:block.anvil.land").ms()>Stations.cue("Sound","minecraft:item.book.page_turn").ms();
        assert Stations.cue("Sound","minecraft:block.fire.ambient")==null;
        assert Stations.cue("Menu","")!=null;
        assert Stations.cue("Custom","stir") == null;
        assert Stations.cue("Custom","chop")==null;
        assert Stations.cue("Custom","toss")!=null && Stations.cue("Custom","cut")==null;
        assert Stations.cue("SetControl","") != null && Stations.cue("Pour","") != null;
        assert Stations.cue("Pose","") == null && Stations.cue("Effect","") == null;
        assert Stations.motion(0.02,.02,1,.05,false)==0;
        assert Stations.motion(.5,.5,0,.05,false)==0;
        assert Stations.motion(-1,1,.5,.05,false)>0;
        assert Stations.motion(.5,.5,.5,.05,false)==Stations.motion(.025,.025,.5,.05,true);
        assert Stations.motion(Double.NaN,0,1,.01,false)==0;
        assert Stations.motion(800,0,1,5,false)==0;
        assert Stations.motion(.035,0,.35,.05,false)<0;
        assert Stations.motion(4,0,1,.05,false)==2*Stations.motion(4,0,.5,.05,false);
        assert Math.abs(Stations.motion(4,0,1,.05,false)-100*Stations.motion(.04,0,1,.05,false))<1e-9;
        assert Stations.focusScreen("com.pockyl.diegesis.impl.client.focus.FocusScreen");
        assert !Stations.focusScreen("net.minecraft.client.gui.screens.inventory.CraftingScreen");
        assert !Stations.focusScreen("another.mod.FocusScreen");
        assert route("minecraft:entity.player.swim","PLAYERS",1,false)==Route.SWIM;
        assert route("minecraft:entity.player.splash.high_speed","PLAYERS",6,false)==Route.SPLASH;
        assert route("minecraft:entity.player.splash","PLAYERS",20,false)==Route.IGNORE;
        assert route("minecraft:entity.generic.swim","NEUTRAL",0,false)==Route.IGNORE;
        for (String item:List.of("egg","snowball","ender_pearl","experience_bottle","fishing_bobber",
                                 "splash_potion","lingering_potion","wind_charge"))
            assert route("minecraft:entity."+item+".throw","NEUTRAL",1,false)==Route.THROW;
        assert route("minecraft:item.trident.throw","PLAYERS",2,false)==Route.THROW;
        assert route("minecraft:entity.witch.throw","HOSTILE",1,false)==Route.IGNORE;
        assert route("minecraft:entity.egg.throw","PLAYERS",24,false)==Route.IGNORE;
        assert route("minecraft:entity.player.teleport","PLAYERS",1,false)==Route.TELEPORT;
        assert route("minecraft:entity.enderman.teleport","HOSTILE",1,false)==Route.IGNORE;
        assert Damage.replaced("controlify:water_land",CONFIG);
        assert Damage.legacy("controlify:player","client.LocalPlayer","lambda$splashRumble$1",CONFIG);
        Settings muted=new Settings();
        muted.water=0;
        assert !Damage.replaced("controlify:water_land",muted);
        assert !Damage.legacy("controlify:player","client.LocalPlayer","lambda$splashRumble$1",muted);
        assert !Damage.legacy("controlify:player","client.LocalPlayer","lambda$fishing$1",CONFIG);
        Pearls pearls=new Pearls();
        pearls.moved();
        for (int i=0;i<5;i++) assert !pearls.tick();
        pearls.thrown();
        pearls.moved();
        assert !pearls.tick() && !pearls.tick() && pearls.tick();
        assert !pearls.tick() && !pearls.sound("minecraft:entity.player.teleport",0);
        pearls.thrown();
        pearls.moved();
        assert pearls.sound("minecraft:entity.player.teleport",400);
        for (int i=0;i<6;i++) assert !pearls.tick();
        assert !pearls.sound("minecraft:entity.enderman.teleport",1);
        pearls.thrown();
        for (int i=0;i<301;i++) assert !pearls.tick();
        pearls.moved();
        assert !pearls.sound("minecraft:entity.player.teleport",400);
        Lights.Startup startup=new Lights.Startup();
        assert !startup.reset(0,true,false);
        assert startup.reset(1,true,true);
        assert !startup.reset(2,true,true) && !startup.reset(4200,true,true);
        assert startup.reset(4201,true,true) && !startup.reset(9999,true,true);
        startup.restart();
        assert startup.reset(10000,false,true) && startup.reset(10900,false,true);
        Settings contexts=new Settings();
        contexts.mode="Context";
        contexts.dots="Player 3";
        contexts.brightness=1;
        Settings saved=new Settings();
        saved.load(contexts.values());
        assert saved.mode.equals("Context");
        byte[] menu=new byte[47];
        Lights.apply(menu,saved,.5f,0,0,Lights.context("InventoryScreen"));
        assert menu[44]!=0 && menu[44]==menu[45] && menu[45]==menu[46] && menu[43]==21;
        Lights.apply(menu,saved,.5f,0,0,Lights.context("PauseScreen"));
        assert (menu[1]&20)==20 && menu[44]==0 && menu[45]==0 && menu[46]==0 && menu[43]==21;
        Lights.apply(menu,saved,.5f,0,0,Lights.context("BlastFurnaceScreen"));
        assert (menu[44]&255)>(menu[45]&255) && menu[43]==21;
        Lights.apply(menu,saved,.5f,0,0,Lights.context("CraftingScreen"));
        assert (menu[45]&255)>(menu[44]&255);
        Lights.apply(menu,saved,1,0,0,Lights.Context.PLAY);
        assert (menu[46]&255)==saved.color.getBlue();
        saved.mode="Solid";
        Lights.apply(menu,saved,1,0,0,Lights.Context.PAUSE);
        assert (menu[46]&255)==saved.color.getBlue();
        short[] wireless = new short[512*4];
        Mixer btMixer = new Mixer();
        btMixer.tone(120,100,Route.DAMAGE);
        btMixer.render(wireless, CONFIG, 1);
        assert wireless[511*4+2]!=0 : "Bluetooth needs all 512 frames of a 10.67ms interval";
        assert Effects.mining(1f/6)==0 : "Leaves should have a free pull";
        assert Effects.mining(1f/45) - Effects.mining(1f/8) >= 4 : "Tool should substantially reduce resistance";
        assert route("minecraft:entity.player.hurt_on_fire","PLAYERS",0,false) != Route.IGNORE : "Fire hurt missing";
        assert route("minecraft:entity.player.big_fall","PLAYERS",0,false) != Route.IGNORE : "Fall hurt missing";
        assert route("minecraft:music.game","MUSIC",0,false) == Route.IGNORE : "Music should stay off the pad";
        assert Effects.mining(0.025f) > Effects.mining(0.3f) : "Harder blocks should resist more";
        assert Effects.mining(1) == 0 : "Instant break should be free";
        assert Effects.mining(0) == 0 : "Never lock on unbreakable blocks";
        assert Effects.mining(Float.NaN) == 0;
        for (int i=2; i<1000; i++) {
            int value = Effects.mining(1f/i);
            assert value >= Effects.mining(1f/(i-1)) && value <= 7;
        }
        var slow = Effects.profile("pickaxe","",0,false,.025f);
        byte[] report = slow.report(false,false,false);
        assert report[10] == 0x21 && report[21] == 5 && report[0] == 12;
        assert (report[11]&255) == 248 && report[12] == 3;
        assert slow.report(true,false,false)[21] == 0x21;
        var bow = Effects.profile("", "bow",20,false,0);
        assert bow.use().mode() == 0x26 && bow.report(false,false,false)[30] == 32;
        assert Effects.profile("","bow",19,false,0).use().force() > Effects.profile("","bow",4,false,0).use().force();
        var crossbow = Effects.profile("", "crossbow",0,true,0);
        assert crossbow.use().mode() == 0x25 && crossbow.report(false,true,false)[22] == 40;
        assert crossbow.report(false,true,false)[7] == 0x30;
        assert Effects.profile("", "trident",10,false,0).use().frequency() == 14;
        byte[] off = Effects.FREE.report(false,false,true);
        assert off[10] == 5 && off[21] == 5 && off[7] == 0;
        assert (off[0]&255) == 0xac;
        System.out.println("Mining, weapons, trigger packing and reset passed");

        assert route("presencefootsteps:pf_presence.dirt.dirt_walk","PLAYERS",1,false) == Route.STEP;
        assert route("presencefootstepsmono:pf_presence.grass.grass_run","PLAYERS",1,false) == Route.STEP;
        assert route("minecraft:block.grass.step","PLAYERS",5,false) == Route.IGNORE;
        assert route("minecraft:entity.cow.step","NEUTRAL",1,false) == Route.IGNORE : "Nearby cows are not the player's footsteps";
        assert route("minecraft:block.stone.hit","BLOCKS",10,true) == Route.BLOCK;
        assert route("minecraft:block.stone.break","BLOCKS",10,false) == Route.BLOCK;
        assert route("minecraft:entity.arrow.shoot","PLAYERS",1,false) == Route.WEAPON;
        assert route("minecraft:entity.cow.ambient","NEUTRAL",1,false) == Route.IGNORE;
        assert route("minecraft:entity.player.hurt_freeze","PLAYERS",1,false)==Route.DAMAGE;
        assert route("minecraft:entity.player.hurt_drown","PLAYERS",1,false)==Route.DAMAGE;
        assert route("minecraft:entity.player.hurt","PLAYERS",9,false)==Route.IGNORE;
        assert route("minecraft:entity.player.burp","PLAYERS",0,false)==Route.PLAYER;
        Damage detector=new Damage();
        Object player=new Object();
        assert !detector.update(player,20,0);
        assert detector.update(player,18,0);
        assert !detector.update(player,18,10);
        assert !detector.update(player,18,9);
        assert detector.update(player,18,10);
        assert !Damage.replaced("controlify:gui",CONFIG);
        assert !Damage.replaced("controlify:world",CONFIG);
        assert !Damage.replaced("controlify:master",CONFIG);
        assert !Damage.replaced("controlify:ui_navigate",CONFIG);
        assert !Damage.replaced("controlify:fishing_bite",CONFIG);
        assert Damage.replaced("controlify:use_item",CONFIG);
        assert Damage.legacy("controlify:interaction","client.MultiPlayerGameMode","controlify$startRumble",CONFIG);
        assert !Damage.legacy("controlify:player","client.LocalPlayer","waterLand",CONFIG);
        Settings lights=new Settings();
        lights.mode="Health";
        lights.dots="Health";
        lights.brightness=1;
        Settings restored=new Settings();
        restored.load(lights.values());
        byte[] led=bow.report(false,true,false);
        Lights.apply(led,restored,1,0,0);
        assert (led[1]&255)==148 && led[43]==31 && (led[46]&255)==255;
        assert led[37]==2 && led[7]==48 && led[5]==100;
        Lights.apply(led,restored,.1f,1,0);
        assert led[43]==4 && (led[44]&255)==255;
        byte[] reset=Effects.FREE.report(false,false,true);
        Lights.release(reset,led);
        assert (reset[1]&8)!=0 && reset[37]==0;
        System.out.println("Damage, duplicate suppression, settings and LED checks passed");
        var data = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN);
        data.putShort((short)99).putShort((short)12000).putShort((short)-4000).flip().position(2);
        Pcm pcm = Pcm.copy(data, new AudioFormat(24000,16,2,true,false),2);
        assert data.position() == 2 && pcm.mono()[0] == 4000;
        Mixer mixer = new Mixer();
        Track track = new Track();
        track.add(pcm);
        mixer.start(track,Route.STEP);
        mixer.render(OUTPUT,CONFIG,1);
        assert energy(0)==0 && energy(1)==0 && energy(2)>energy(3) && energy(3)>0;
        track.stopped = true;
        mixer.render(OUTPUT,CONFIG,1);
        assert energy(2)==0 && energy(3)==0;
        Track song = new Track();
        song.add(pcm);
        song.add(pcm);
        song.paused = true;
        mixer.start(song,Route.SPEAKER);
        mixer.render(OUTPUT,CONFIG,1);
        assert energy(0)==0;
        song.paused=false;
        mixer.render(OUTPUT,CONFIG,1);
        assert OUTPUT[0]!=0 && OUTPUT[8]!=0 && energy(0)==energy(1) && energy(2)==0 && energy(3)==0;
        mixer.clear();
        assert echo(1) > echo(0) : "Wet sends should add an audible tail";
        assert strength(85,1,.5f)>strength(85,0,.5f);
        assert strength(600,.5f,1)>strength(600,.5f,0);
        mixer.tone(730,100,Route.PLAYER);
        mixer.tone(105,100,Route.DAMAGE);
        Settings gripOnly=new Settings();
        gripOnly.speaker=0;
        mixer.render(OUTPUT,gripOnly,1);
        assert energy(0)==0 && energy(1)==0 && energy(2)>0;
        mixer.clear();
        mixer.tone(820,100,Route.DAMAGE);
        mixer.render(OUTPUT,CONFIG,1);
        assert energy(0)>0 && energy(1)>0 && energy(2)>0 && energy(3)>0;
        mixer.clear();
        Track hit = new Track();
        hit.add(new Pcm(new short[]{20000},RATE));
        mixer.start(hit,Route.BLOCK);
        mixer.render(OUTPUT,CONFIG,1);
        long first = energy(3);
        mixer.clear();
        Track second = new Track();
        second.add(new Pcm(new short[]{10000},RATE));
        mixer.start(second,Route.BLOCK);
        mixer.render(OUTPUT,CONFIG,1);
        assert first > energy(3) && energy(3) > 0 : "Each hit should use its own PCM";
        Settings silent = new Settings();
        silent.haptics=0;
        mixer.render(OUTPUT,silent,1);
        assert energy(3)==0;
        mixer.clear();
        for (Route route:List.of(Route.SWIM,Route.SPLASH,Route.THROW,Route.TELEPORT)) {
            mixer.clear();
            mixer.tone(110,100,route);
            mixer.render(OUTPUT,CONFIG,1);
            assert energy(0)==0 && energy(1)==0 && energy(2)>0 && energy(3)>0;
            muted.throwsLevel=0;
            mixer.render(OUTPUT,muted,1);
            assert energy(2)==0 && energy(3)==0;
        }
        mixer.clear();
        System.out.println("Water, throwables, pearl timing and context lights passed");
        mixer.cue(132,45);
        mixer.render(OUTPUT,CONFIG,1);
        assert energy(2)>0 && energy(3)>0 && energy(0)==0 && energy(1)==0;
        System.out.println("PCM, routing, stream order, pause, stop and reverb passed");
    }

    private static long strength(int hz,float bass,float sharpness) {
        Settings s=new Settings();
        s.bass=bass;
        s.sharpness=sharpness;
        Mixer mix=new Mixer();
        mix.cue(hz,80);
        long total=0;
        for(int i=0;i<16;i++) {
            mix.render(OUTPUT,s,1);
            total+=energy(2);
        }
        return total;
    }

    private static long echo(float wet) {
        Mixer mix = new Mixer();
        Track t = new Track();
        t.add(new Pcm(new short[]{22000},RATE));
        t.room = Room.from(wet,wet,0,0,1,1);
        mix.start(t,Route.SPEAKER);
        for(int i=0;i<10;i++) mix.render(OUTPUT,CONFIG,1);
        return energy(0);
    }

    static long energy(int channel) {
        long n=0;
        for (int i=channel; i<OUTPUT.length; i+=4) n+=Math.abs(OUTPUT[i]);
        return n;
    }
}
