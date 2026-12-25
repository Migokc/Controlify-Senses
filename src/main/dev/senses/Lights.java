package dev.senses;

import java.awt.Color;

final class Lights {
    private static final int[] PATTERNS={0,0,4,10,21,27,31};
    record Context(String key,int rgb) {
        static final Context PLAY=new Context("play",0), MENU=new Context("menu",0),
                INVENTORY=new Context("inventory",0x929292), CRAFT=new Context("craft",0x160a03),
                FURNACE=new Context("idle",0x171717), ENCHANT=new Context("enchant",0xad49ff),
                PAUSE=new Context("pause",0), BREW=new Context("brew",0x482063),
                STATION=new Context("station",0x16dead);
    }

    static Context context(String name) {
        return switch (name) {
            case "PauseScreen" -> Context.PAUSE;
            case "CreativeModeInventoryScreen","InventoryScreen","HorseInventoryScreen","ContainerScreen",
                 "ShulkerBoxScreen","HopperScreen","DispenserScreen","mount" -> Context.INVENTORY;
            case "CraftingScreen","crafting_table","crafting_bowl","cutting_board","dough_shaping","ubes_baking_mat" -> Context.CRAFT;
            case "palm_bar" -> new Context("cocktail",0xff7560);
            case "FurnaceScreen","BlastFurnaceScreen","SmokerScreen","furnace","blast_furnace","smoker" -> Context.FURNACE;
            case "EnchantmentScreen","enchanting_table" -> Context.ENCHANT;
            case "BrewingStandScreen","brewing_stand" -> Context.BREW;
            case "AnvilScreen","SmithingScreen","anvil","smithing_table" -> new Context("steel",0x415068);
            case "StonecutterScreen","GrindstoneScreen","stonecutter","grindstone" -> new Context("stone",0x726b5e);
            case "LoomScreen","loom" -> new Context("loom",0xbd4773);
            case "CartographyTableScreen","cartography_table","LecternScreen","BookViewScreen","BookEditScreen",
                 "lectern","journal" -> new Context("paper",0xd49847);
            case "BeaconScreen" -> new Context("beacon",0x50fff2);
            case "MerchantScreen" -> new Context("emerald",0x06ae46);
            case "skillet","grill","stove","cooking_pan","roaster","cfb_oven","ed_oven" -> new Context("stove",0xcd3905);
            case "fridge","freezer","cooler","chiller" -> new Context("cold",0x52bcff);
            case "rod" -> new Context("fishing",0x1266a7);
            case "alchemist_cauldron" -> new Context("cauldron",0x241930);
            case "FocusScreen" -> Context.STATION;
            default -> Context.MENU;
        };
    }

    // Smooth the actual RGB bytes after brightness has been applied. The player
    // dots and other HID report fields are deliberately outside this transition.
    static final class Transition {
        private String key;
        private int shown,from,target;
        private long start;
        private boolean moving,flashing;

        void reset() { key=null; moving=flashing=false; }

        void apply(byte[] report,String mode,Context scene,float hurt,long now) {
            if ((report[1]&4)==0) { reset(); return; }
            int next=(report[44]&255)<<16 | (report[45]&255)<<8 | report[46]&255;
            // A scene change uses the half-second fade. Within a station the
            // flame, brew and rendered liquids already supply their own timing.
            String current=mode.equals("Context") ? switch(scene.key()) {
                case "idle","fuel" -> "furnace";
                case "brew","brewing" -> "brewing";
                case "broth","emptyPot" -> "pot";
                case "cauldron","potion" -> "alchemy";
                default -> scene.key();
            } : mode;
            boolean animated=switch(current) {
                case "furnace","brewing","pot","alchemy","Spectrum","Breathing" -> true;
                default -> false;
            };
            // Minecraft's hurtTime is a hard attack and a ten-tick decay.
            // Include its last step to zero, even after a skipped frame.
            boolean flash=hurt>0 && (current.equals("play") || mode.equals("Health"));
            if (key==null || flash || (flashing && current.equals(key))) moving=false;
            else if (!key.equals(current) || (!animated && distance(target,next)>=20)) {
                from=shown;
                start=now;
                moving=true;
            }
            flashing=flash;
            key=current;
            target=next;
            if (moving && now-start>=500) moving=false;
            if (!moving) shown=target;
            else {
                double t=Math.max(0,now-start)/500.0;
                shown=mix(from,target,(1-Math.cos(Math.PI*t))*.5);
            }
            report[44]=(byte)(shown>>16);
            report[45]=(byte)(shown>>8);
            report[46]=(byte)shown;
        }

        private static int distance(int a,int b) {
            int max=0;
            for (int shift=0;shift<=16;shift+=8)
                max=Math.max(max,Math.abs(((a>>shift)&255)-((b>>shift)&255)));
            return max;
        }
    }

    static int mix(int a,int b,double t) {
        int result=0;
        for (int shift=0;shift<=16;shift+=8) {
            int x=(a>>shift)&255, y=(b>>shift)&255;
            result|=(int)Math.round(x+(y-x)*t)<<shift;
        }
        return result;
    }

    // Release the firmware startup animation before assigning the lightbar and player LEDs.
    // Bluetooth may ignore the first reset until its connection animation finishes.
    static final class Startup {
        private long first;
        private int stage;
        void restart() { stage=0; }
        boolean reset(long now,boolean wireless,boolean configured) {
            if (!configured) { restart(); return false; }
            if (stage==0) { first=now; stage=1; return true; }
            if (stage==1 && now-first>=(wireless?4200:900)) { stage=2; return true; }
            return false;
        }
    }

    static boolean configured(Settings s) {
        return !s.mode.equals("Unchanged") || !s.dots.equals("Unchanged");
    }

    static void apply(byte[] report,Settings s,float health,float hurt,long millis) {
        apply(report,s,health,hurt,millis,Context.PLAY);
    }

    static void apply(byte[] report,Settings s,float health,float hurt,long millis,Context screen) {
        health=Math.max(0,Math.min(1,health));
        float level=s.brightness;
        Color c=s.color;
        switch(s.mode) {
            case "Breathing" -> level *= .64f+.36f*(float)Math.sin(millis*Math.PI/1800);
            case "Context" -> {
                if (screen==Context.PLAY) c=blend(s.color,s.accent,Math.max(1-health,hurt));
                else if (screen!=Context.MENU) c=new Color(screen.rgb());
            }
            case "Health" -> c=blend(c,s.accent,Math.max(1-health,hurt));
            case "Spectrum" -> c=Color.getHSBColor((millis%9000)/9000f,.95f,1);
            case "Off" -> level=0;
        }
        if (!s.mode.equals("Unchanged")) {
            report[1] |= 4;
            report[44]=(byte)Math.round(c.getRed()*level);
            report[45]=(byte)Math.round(c.getGreen()*level);
            report[46]=(byte)Math.round(c.getBlue()*level);
        }
        if (!s.dots.equals("Unchanged")) {
            report[1] |= 16;
            report[43]=(byte)(s.dots.equals("Health")
                ? PATTERNS[1+(int)Math.ceil(health*5f)] : PATTERNS[Settings.DOTS.indexOf(s.dots)]);
        }
    }
    static void release(byte[] report,byte[] previous) {
        if (previous != null && (previous[1]&20)!=0) report[1] |= 8;
    }
    private static Color blend(Color a,Color b,float f) {
        return new Color(Math.round(a.getRed()*(1-f)+b.getRed()*f),
            Math.round(a.getGreen()*(1-f)+b.getGreen()*f),
            Math.round(a.getBlue()*(1-f)+b.getBlue()*f));
    }
}
