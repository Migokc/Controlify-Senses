package dev.senses;

import java.util.Locale;

/** SDL_SendGamepadEffect takes the 47-byte DualSense state without a HID header. */
final class Effects {
    record Trigger(int mode, int start, int end, int force, int frequency) {
        void encode(byte[] dst, int offset) {
            dst[offset] = (byte) mode;
            if (mode == 5) return;
            int mask = 0, packed = 0;
            if (mode == 0x25) {
                mask = (1 << start) | (1 << end);
                packed = force - 1;
            } else {
                for (int z = start; z < 10; z++) {
                    mask |= 1 << z;
                    packed |= (force - 1) << (3 * z);
                }
            }
            dst[offset+1] = (byte) mask;
            dst[offset+2] = (byte) (mask >>> 8);
            for (int i = 0; i < 4; i++) dst[offset+3+i] = (byte) (packed >>> (8*i));
            dst[offset+9] = (byte) frequency;
        }
    }

    static final Trigger OFF = new Trigger(5,0,0,0,0);
    static final Pair FREE = new Pair(OFF, OFF);
    record Pair(Trigger attack, Trigger use) {
        byte[] report(boolean swap, boolean speaker, boolean restore) {
            byte[] data = new byte[47];
            data[0] = 0x0c;
            (swap ? use : attack).encode(data, 10);
            (swap ? attack : use).encode(data, 21);
            if (speaker || restore) {
                data[0] |= (byte) 0xa0;
                data[1] |= (byte)0x80; // apply speaker preamp independently of microphone controls
                data[37] = (byte)(speaker ? 2 : 0);
                data[5] = (byte) (speaker ? 100 : 0);
                data[7] = (byte) (speaker ? 0x30 : 0);
            }
            return data;
        }
    }

    static int mining(float progress) {
        if (!(progress > 0 && progress < 1)) return 0;
        float ticks = 1f / progress;
        if (ticks <= 6.01f) return 0;
        if (ticks <= 10) return 1;
        if (ticks <= 15) return 2;
        if (ticks <= 22) return 3;
        if (ticks <= 31) return 4;
        if (ticks <= 43) return 5;
        return ticks <= 70 ? 6 : 7;
    }

    // Minecraft resolves block/entity interaction, cooldowns and hand priority first.
    static Object activeStack(Object player) throws ReflectiveOperationException {
        return (boolean)Access.call(player,"isUsingItem/m_6117_")
                ? Access.call(player,"getUseItem/m_21211_") : null;
    }

    static Trigger resist(int force) {
        return force <= 0 ? OFF : new Trigger(0x21, 3, 9, Math.min(force, 7), 0);
    }

    static Pair profile(String main, String use, int ticks, boolean charged, float progress) {
        return profile(main,use,ticks,charged,progress,1,false);
    }

    private static final Trigger MACE = new Trigger(0x25,3,7,6,0), SWORD = new Trigger(0x25,2,5,2,0),
            AXE = new Trigger(0x25,3,6,4,0);
    static final Trigger SPEAR = resist(4), SHIELD = resist(4);

    static Trigger melee(String main) {
        String hand = main.toLowerCase(Locale.ROOT);
        return hand.endsWith("mace") ? MACE : hand.endsWith("sword") ? SWORD
            : hand.endsWith("_axe") ? AXE : hand.endsWith("spear") ? SPEAR : OFF;
    }

    static Pair profile(String main, String use, int ticks, boolean charged, float progress, float scale, boolean analog) {
        int force = Math.round(mining(progress)*scale);
        Trigger attack = progress > 0 ? (force == 0 ? OFF : new Trigger(0x21,6-force*5/7,9,force,0))
            : melee(main);
        Trigger left = OFF;
        if (use.endsWith("crossbow")) {
            left = charged ? new Trigger(0x25, 3, 5, 4, 0) : resist(2 + Math.min(4, ticks / 5));
        } else if (use.endsWith("bow")) {
            left = !analog && ticks == 20 ? new Trigger(0x26, 3, 9, 3, 32) : resist(1 + Math.min(5, ticks / 4));
        } else if (use.endsWith("trident")) {
            left = ticks >= 10 ? new Trigger(0x26, 3, 9, 2, 14) : resist(2 + ticks / 3);
        } else if (use.endsWith("shield")) {
            left = SHIELD;
        } else if (use.endsWith("spear")) {
            left = resist(2 + Math.min(4, ticks / 3));
        }
        return new Pair(attack, left);
    }

}
