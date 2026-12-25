package dev.senses;

import java.util.Optional;
import static dev.senses.Lights.Context;

final class MenuChecks {
    record Fuel(int left,int total,int progress) {
        public int get(int index) { return switch(index) {
            case 0 -> left;
            case 1 -> total;
            case 2 -> progress;
            default -> throw new AssertionError(index);
        }; }
    }
    record FurnaceMenu(Fuel data) {}
    record FurnaceScreen(Object getMenu) {}
    record Flame(float getLitProgress, boolean isLit) {}
    record LegacyFlame(int getLitProgress, boolean isLit) {}
    record Brew(int getBrewingTicks,int getTotalBrewingTicks) {}
    record Type(String id) {}
    record Session(Object handle) {}
    record Liquid(float fraction,int color) {}
    record Node(Liquid liquid) {}
    record Surface(Type type,String expected,Liquid liquid) {
        public Optional<Node> node(String name) {
            assert expected.equals(name) : name;
            return Optional.of(new Node(liquid));
        }
    }
    record Station(Type type, Session menu, Liquid broth, Object behavior) {
        public Optional<Node> node(String name) {
            return name.equals("broth") && broth!=null ? Optional.of(new Node(broth)) : Optional.empty();
        }
    }
    private static final Settings OPTIONS=new Settings();
    private static int output(Lights.Transition fade,Context context,long time) {
        return output(fade,context,time,0);
    }
    private static int output(Lights.Transition fade,Context context,long time,float hurt) {
        var report=new byte[47];
        Lights.apply(report,OPTIONS,1,hurt,time,context);
        fade.apply(report,OPTIONS.mode,context,hurt,time);
        assert report[43]==21;
        return (report[44]&255)<<16 | (report[45]&255)<<8 | report[46]&255;
    }

    private static void fuelCycle() throws ReflectiveOperationException {
        // Three smelts on one piece of coal, then let it burn with an empty input.
        var screenFade=new Lights.Transition();
        var stationFade=new Lights.Transition();
        var type=new Type("handson_vanilla:furnace");
        for (int tick=0;tick<=1601;tick++) {
            int left=tick==1601 ? 1600 : 1600-tick;
            int cooking=tick<600 ? tick%200 : 0;
            var menu=new FurnaceMenu(new Fuel(left,1600,cooking));
            var screen=MenuLights.read(new FurnaceScreen(menu));
            var station=MenuLights.station(new Station(type,new Session(menu),null,null));
            int expected=left==0 ? 0x171717 : Lights.mix(0,0xff4a00,left/1600.0);
            assert output(screenFade,screen,tick*50L)==expected : "Vanilla fuel tick "+tick;
            assert output(stationFade,station,tick*50L)==expected : "Hands-On fuel tick "+tick;
        }
        assert MenuLights.machine(Context.FURNACE,new Flame(.5f,true)).rgb()==0x802500;
        assert MenuLights.machine(Context.FURNACE,new Flame(0,false))==Context.FURNACE;
        assert MenuLights.machine(Context.FURNACE,new LegacyFlame(13,true)).rgb()==0xff4a00;
        assert MenuLights.machine(Context.FURNACE,new LegacyFlame(0,true)).rgb()==0;
        assert MenuLights.machine(Context.FURNACE,new LegacyFlame(0,false))==Context.FURNACE;
        System.out.println("Vanilla and Hands-On flame across recipe resets, empty input, burnout and refuel passed");
    }

    static void run() throws ReflectiveOperationException {
        OPTIONS.mode="Context";
        OPTIONS.dots="Player 3";
        OPTIONS.brightness=1;
        OPTIONS.color=new java.awt.Color(0xc86432);
        var fade=new Lights.Transition();
        assert output(fade,Context.PLAY,0)==0xc86432;
        assert output(fade,Context.PAUSE,100)==0xc86432;
        assert (output(fade,Context.PAUSE,225)>>16)==171;
        assert output(fade,Context.PAUSE,350)==0x643219;
        assert output(fade,Context.PAUSE,600)==0;
        assert output(fade,Context.PLAY,650)==0;
        int midway=output(fade,Context.PLAY,900);
        assert midway==0x643219;
        assert output(fade,Context.CRAFT,901)==midway;
        assert output(fade,Context.CRAFT,1401)==0x160a03;
        assert output(fade,MenuLights.furnace(true,1),1500)==0x160a03;
        for(int i=1;i<=10;i++)
            assert output(fade,MenuLights.furnace(true,1-i*.01),1500+i*50)!=0;
        assert output(fade,MenuLights.furnace(true,.90),2000)==0xe64300;
        assert output(fade,MenuLights.furnace(true,.01),2100)==0x030100;
        assert output(fade,MenuLights.furnace(true,1),2150)==0xff4a00 : "Refuel lost its immediate attack";
        for (String mode:new String[]{"Health","Context"}) {
            OPTIONS.mode=mode;
            OPTIONS.accent=new java.awt.Color(0xff0000);
            fade.reset();
            assert output(fade,Context.PLAY,0)==0xc86432;
            assert output(fade,Context.PLAY,50,1)==0xff0000;
            assert output(fade,Context.PLAY,300,.5f)==0xe43219;
            assert output(fade,Context.PLAY,550)==0xc86432;
            assert output(fade,Context.PLAY,600,1)==0xff0000;
            if (mode.equals("Context")) {
                assert output(fade,Context.PAUSE,650)==0xff0000;
                assert output(fade,Context.PAUSE,1150)==0;
                assert output(fade,Context.PLAY,1200)==0;
                assert output(fade,Context.PLAY,1250,1)==0xff0000;
            }
        }
        assert MenuLights.furnace(true,0).rgb()==0;
        assert MenuLights.furnace(true,1).rgb()==0xff4a00;
        assert MenuLights.furnace(false,.7).rgb()==0x171717;
        assert MenuLights.read(new FurnaceScreen(new FurnaceMenu(new Fuel(800,1600,170)))).rgb()==0x802500;
        assert MenuLights.read(new FurnaceScreen(new FurnaceMenu(new Fuel(800,1600,0)))).rgb()==0x802500;
        fuelCycle();
        assert MenuLights.machine(Context.BREW,new Brew(120,120)).rgb()==0x6615cc;
        assert MenuLights.machine(Context.BREW,new Brew(0,120))==Context.BREW;
        assert MenuLights.machine(Context.BREW,new Brew(25,120)).rgb()!=0x6615cc;
        var fire=new Station(new Type("handson_vanilla:smoker"),new Session(new FurnaceMenu(new Fuel(400,1600,12))),null,null);
        assert MenuLights.station(fire).rgb()==0x401300;
        assert MenuLights.station(new Station(new Type("handson_vanilla:crafting_table"),null,null,null)).rgb()==0x160a03;
        for (var mapping:java.util.Map.of("melting_pot","melt","ed_vat","brew","mixing_bowl","batter").entrySet()) {
            var id=new Type("handson_delight:"+mapping.getKey());
            assert MenuLights.station(new Surface(id,mapping.getValue(),new Liquid(.25f,0xff1171bf))).rgb()==0x1171bf;
            assert MenuLights.station(new Surface(id,mapping.getValue(),new Liquid(0,0xff1171bf))).key().equals("emptyPot");
        }
        assert Lights.context("chiller").equals(Lights.context("freezer"));
        assert Lights.context("ed_oven").equals(Lights.context("stove"));
        assert Lights.context("palm_bar").rgb()==0xff7560;
        assert Lights.context("dough_shaping")==Context.CRAFT && Lights.context("ubes_baking_mat")==Context.CRAFT;
        var soup=new Liquid(.6f,0xaa1c630c);
        for(String id:new String[]{"handson_delight:cooking_pot","handson_letsdo:candlelight_cooking_pot"})
            assert MenuLights.station(new Station(new Type(id),null,soup,null)).rgb()==0x1c630c;
        var cauldron=new Type("diegesis_cauldron:alchemist_cauldron");
        assert MenuLights.station(new Station(cauldron,null,null,(AlchemyRod.Liquid)()->0x7c22ee)).rgb()==0x7c22ee;
        assert MenuLights.station(new Station(cauldron,null,null,(AlchemyRod.Liquid)()->-1)).rgb()==0x241930;
        assert AlchemyRod.sound("minecraft:item.bottle.fill");
        assert !AlchemyRod.sound("minecraft:entity.boat.paddle_water");
        for(int rot=0;rot<4;rot++) {
            var rod=new AlchemyRod();
            float rx=(float)Math.cos(Math.PI*rot/2),rz=(float)Math.sin(Math.PI*rot/2);
            rod.begin(8,8);
            rod.move(new Stations.Motion(0,0,.5,0,.05),rx,rz);
            assert Math.abs(rod.x()-8-4*rx)<.00001 && Math.abs(rod.z()-8-4*rz)<.00001;
            rod.reset();
            rod.begin(8,8);
            rod.move(new Stations.Motion(.0625,0,0,0,.05),rx,rz);
            assert Math.abs(rod.x()-8+rz)<.00001 && Math.abs(rod.z()-8-rx)<.00001;
        }
        System.out.println("Menu colors, half-second sine fades, fuel, brew, broth and cauldron steering passed");
    }
}
