package dev.senses;

import java.awt.Color;

final class Lights {
    private static final int[] PATTERNS={0,0,4,10,21,27,31};
    enum Context { PLAY, MENU, INVENTORY, CRAFT, FURNACE, ENCHANT, PAUSE }

    static Context context(String name) {
        return switch (name) {
            case "PauseScreen" -> Context.PAUSE;
            case "CreativeModeInventoryScreen","InventoryScreen","HorseInventoryScreen","ContainerScreen",
                 "ShulkerBoxScreen","HopperScreen","DispenserScreen" -> Context.INVENTORY;
            case "FocusScreen","CraftingScreen","SmithingScreen","StonecutterScreen","AnvilScreen","LoomScreen" -> Context.CRAFT;
            case "FurnaceScreen","BlastFurnaceScreen","SmokerScreen" -> Context.FURNACE;
            case "EnchantmentScreen","BrewingStandScreen" -> Context.ENCHANT;
            default -> Context.MENU;
        };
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
                c=switch(screen) {
                    case PLAY -> blend(s.color,s.accent,Math.max(1-health,hurt));
                    case PAUSE -> Color.BLACK;
                    case INVENTORY -> new Color(0x929292);
                    case CRAFT -> new Color(0x16DEAD);
                    case FURNACE -> new Color(0xFF640B);
                    case ENCHANT -> new Color(0xAD49FF);
                    case MENU -> s.color;
                };
                if (screen==Context.FURNACE) level *= .79f+.21f*(float)Math.sin(millis*Math.PI/780);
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
