package dev.senses;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.*;

/** A bounded 48 kHz mixer. Nothing in this class changes Minecraft's OpenAL data. */
final class Mixer {
    static final int RATE = 48000, FRAMES = 240;
    enum Route { IGNORE, STEP, BLOCK, WEAPON, PLAYER, DAMAGE, SPEAKER, PULSE, SWIM, SPLASH, THROW, TELEPORT, STATION, SIZZLE, FISHING, EXPLOSION, LIGHTNING }
    static Route route(String id, String category, double distance2, boolean mining) {
        if (category.equals("MUSIC") || category.equals("RECORDS")) return Route.IGNORE;
        if (distance2<=4096 && (id.endsWith(":entity.generic.explode")
                || id.contains(":entity.firework_rocket.blast") || id.contains(":entity.firework_rocket.large_blast")
                || id.endsWith(":entity.wind_charge.wind_burst") || id.endsWith(":entity.breeze.wind_burst")))
            return Route.EXPLOSION;
        if (distance2<=65536 && (id.endsWith(":entity.lightning_bolt.impact")
                || id.endsWith(":entity.lightning_bolt.thunder"))) return Route.LIGHTNING;
        if (category.equals("HOSTILE")) return Route.IGNORE;
        // A fast splash can start several blocks above the last sampled position.
        if (distance2 <= 16 && (id.contains(":entity.player.splash") ||
                id.endsWith(":entity.generic.splash") && category.equals("PLAYERS"))) return Route.SPLASH;
        if (distance2 <= 6.25 && (id.endsWith(":entity.player.swim") ||
                id.endsWith(":entity.generic.swim") && category.equals("PLAYERS") ||
                id.endsWith(":block.bubble_column.upwards_inside") ||
                id.endsWith(":block.bubble_column.whirlpool_inside"))) return Route.SWIM;
        if (distance2 <= 9 && (id.endsWith(":entity.player.teleport") ||
                id.endsWith(":entity.ender_pearl.teleport"))) return Route.TELEPORT;
        // Vanilla eggs and snowballs use NEUTRAL. Modded throwables often use PLAYERS.
        if (distance2 <= 6.25 && !id.endsWith(":entity.witch.throw")
                && (id.endsWith(".throw") || id.endsWith(":entity.ender_eye.launch")
                    || id.endsWith(":entity.firework_rocket.launch") || id.endsWith(":item.firecharge.use")))
            return Route.THROW;
        if (distance2 <= 3.25) {
            if (id.contains(":entity.player.hurt") || id.contains(":entity.player.death")
                    || id.endsWith(":entity.player.small_fall") || id.endsWith(":entity.player.big_fall")
                    || category.equals("PLAYERS") && (id.endsWith(":entity.generic.small_fall") || id.endsWith(":entity.generic.big_fall"))
                    || id.endsWith(":entity.generic.hurt") && category.equals("PLAYERS")
                    || id.endsWith(":entity.thorns.hit") || id.endsWith(":item.shield.block"))
                return Route.DAMAGE;
            if (id.contains(":entity.player.") || category.equals("PLAYERS") && id.contains(":item.armor.equip")
                    || id.endsWith(":item.break") || id.endsWith(":item.shield.break")
                    || category.equals("PLAYERS") && (id.contains(":entity.generic.")
                        || id.contains(":entity.item.pickup") || id.endsWith(".drink") || id.endsWith(".eat")))
                return Route.PLAYER;
        }
        boolean step = id.endsWith(".step") && (category.equals("PLAYERS") || category.equals("BLOCKS"));
        if (distance2 <= 4 && (step || id.startsWith("presencefootsteps:")
                || id.startsWith("presencefootstepsmono:") || id.contains(":pf_presence."))) return Route.STEP;
        if (distance2 > 42) return Route.IGNORE;
        if (id.contains(":block.") && (id.endsWith(".hit") || id.endsWith(".break"))
                && (mining || category.equals("BLOCKS"))) return Route.BLOCK;
        if (id.contains(".crossbow.") || id.contains(".trident.") || id.contains(".arrow.shoot")
                || id.contains(".player.attack.") || id.contains(".mace.") || id.contains(".shield.")
                || id.contains(".spear.") || id.contains(".sweep") || id.contains(".bow.")) return Route.WEAPON;
        return Route.IGNORE;
    }

    record Pcm(short[] mono, int rate) {
        static Pcm copy(ByteBuffer original, AudioFormat fmt, int maxSeconds) {
            if (original == null || fmt.getSampleSizeInBits() != 16 ||
                !AudioFormat.Encoding.PCM_SIGNED.equals(fmt.getEncoding())) return null;
            int ch = fmt.getChannels(), hz = (int)fmt.getSampleRate();
            if (ch < 1 || ch > 2 || hz < 8000 || hz > 192000) return null;
            ByteBuffer src = original.duplicate().order(fmt.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
            int count = Math.min(src.remaining() / (2*ch), hz*maxSeconds);
            if (count == 0) return null;
            short[] samples = new short[count];
            for (int i = 0; i < count; i++) {
                short x = src.getShort();
                samples[i] = ch == 1 ? x : (short)((x + src.getShort()) / 2);
            }
            return new Pcm(samples, hz);
        }
    }

    record Room(float wet, float direct, float cutoff) {
        static final Room DRY = new Room(0,1,1);
        static Room from(float a, float b, float c, float d, float direct, float cutoff) {
            return new Room(unit((a+b+c+d)*.5f), unit(direct), unit(cutoff));
        }
        static float unit(float x) { return Float.isFinite(x) ? Math.max(0, Math.min(x, 1)) : 0; }
    }

    static final class Track {
        volatile float volume = 1, pitch = 1, distanceGain=1;
        volatile Room room = Room.DRY;
        volatile boolean paused, stopped;
        final Deque<Pcm> queue = new ArrayDeque<>();
        synchronized void add(Pcm block) {
            if (!stopped && block != null && queue.size() < 7) queue.addLast(block);
        }
        synchronized Pcm next() { return queue.pollFirst(); }
    }

    private static final class Voice {
        final Track track;
        final Route route;
        final float pan;
        final float[] echo = new float[2377];
        Pcm pcm;
        int head, idle;
        double pos;
        float low, dc, envelope, sub, speaker;
        Voice(Track track, Route route, float pan) {
            this.track = track;
            this.route = route;
            this.pan = pan;
        }
        float sample(Settings s) {
            float dry = 0;
            if (pcm == null || pos >= pcm.mono.length) {
                if (pcm != null) pos -= pcm.mono.length;
                pcm = track.next();
            }
            if (pcm != null) {
                idle = 0;
                int i = (int)pos;
                if (i < pcm.mono.length) {
                    float a = pcm.mono[i], b = pcm.mono[Math.min(i+1, pcm.mono.length-1)];
                    dry = (a + (b-a)*(float)(pos-i))/32768f;
                }
                pos += pcm.rate * Math.max(.25, Math.min(4, track.pitch)) / RATE;
            } else idle++;
            Room room = track.room;
            float delayed = echo[head];
            echo[head] = dry + delayed * .47f;
            head = (head+1) % echo.length;
            float input = dry * room.direct + s.reverb * room.wet * delayed * .54f;
            speaker = input * track.volume;
            if (route == Route.SPEAKER) return 0;
            // Preserve the timing of the actual waveform and translate treble transients to a low pulse.
            envelope += .024f * (Math.abs(input) - envelope);
            float signal = input + envelope * .48f;
            dc += .004f * (signal - dc);
            low += (.009f + (.009f + .048f*s.sharpness)*room.cutoff) * (signal - dc - low);
            sub += .014f * (low - sub);
            float grip=(low + (s.bass*2.4f-1)*sub) * 2.4f;
            // The three quiet fry clips overlap. Lift small crackles and bound loud pack replacements.
            if (route==Route.SIZZLE) grip=.85f*grip/(.022f+Math.abs(grip));
            return grip * track.volume;
        }
    }

    private final List<Voice> voices = new ArrayList<>();
    private boolean foot, stroke;
    synchronized void start(Track track, Route route) {
        if (route == Route.IGNORE) return;
        if (voices.size() >= 24) {
            voices.remove(0);
        }
        float pan = switch (route) {
            case STATION -> (stroke = !stroke) ? -.22f : .22f;
            case SWIM -> (stroke = !stroke) ? -.46f : .46f;
            case THROW -> .35f;
            case STEP -> (foot = !foot) ? -.30f : .30f;
            case BLOCK -> .24f;
            case WEAPON -> -.12f;
            default -> 0;
        };
        voices.add(new Voice(track, route, pan));
    }
    private float stirLevel, brown, stirEnvelope;
    private long stirUntil;
    private int noise=1234567;
    private float randomGrip() {
        noise ^= noise<<13; noise ^= noise>>>17; noise ^= noise<<5;
        return noise/(float)Integer.MAX_VALUE;
    }
    public synchronized void stir(float moved,float dt) {
        if (!(dt>0) || !Float.isFinite(dt) || !Float.isFinite(moved)) return;
        // Match PotBehavior's normalized swirl after the ladle has followed the input.
        texture(moved/dt/7f);
    }
    synchronized void texture(float level) {
        stirLevel=Float.isFinite(level)?Math.max(0,Math.min(1,level)):0;
        stirUntil=System.nanoTime()+120_000_000L;
    }

    // Two uneven bursts as the contents hit the end of the shaker and settle.
    synchronized void rattle() {
        short[] samples=new short[86*MS];
        float grit=0;
        for (int i=0;i<samples.length;i++) {
            double ms=(double)i/MS;
            double envelope=Math.exp(-ms/16)+(ms>=33?.65*Math.exp(-(ms-33)/13):0);
            grit=.94f*grit+.29f*randomGrip();
            samples[i]=(short)(13000*grit*envelope);
        }
        Track t=new Track();
        t.add(new Pcm(samples,RATE));
        start(t,Route.STATION);
    }

    // Hands-On Delight draws the axe down the bark from 70 to 270 ms.
    private static final int MS=RATE/1000;
    private static final int SCRAPE=200*MS;
    private int stripFrame=SCRAPE;
    private float white;
    synchronized void strip() {
        stripFrame=-70*MS;
    }
    synchronized void endTools() {
        stripFrame=SCRAPE;
        stirLevel=stirEnvelope=brown=white=0;
        stirUntil=0;
    }
    private float wind, speed;
    private double phase, flutter;
    synchronized void flight(double blocksPerTick) {
        speed=Double.isFinite(blocksPerTick) && blocksPerTick>0 ?
                (float)Math.min(1,.12+blocksPerTick*.34) : 0;
    }
    // A short, higher tap for a hard stop, separate from the food landing.
    private static final float[] IMPACT=skilletWave(125,80,.019);
    private static final float[] LANDING=skilletWave(75,280,.063);
    private static float[] skilletWave(int hz,int ms,double decay) {
        float[] wave=new float[RATE*ms/1000];
        for (int i=0;i<wave.length;i++) {
            double t=(double)i/RATE;
            wave[i]=(float)(.88*Math.sin(2*Math.PI*hz*t)*Math.exp(-t/decay)*Math.min(1,(ms*.001-t)/.02));
        }
        return wave;
    }
    private int impact=IMPACT.length;
    private float impactGain;
    synchronized void skilletImpact(float strength) {
        if (!(strength>0)) return;
        // Merge close contacts without queuing pulses or restarting the waveform.
        if (impact<RATE/25) {
            impactGain=Math.max(impactGain,strength);
            return;
        }
        impactGain=strength;
        impact=0;
    }
    private int landing=LANDING.length;
    private boolean airborne;
    synchronized void skilletAirborne(boolean value) { airborne=value; }
    synchronized void skilletLanding() { landing=0; }
    synchronized void endSkillet() {
        airborne=false;
        impact=IMPACT.length;
        landing=LANDING.length;
        voices.removeIf(v -> v.route==Route.SIZZLE);
    }
    synchronized void clear() {
        voices.clear();
        impact=IMPACT.length;
        speed=wind=0;
        endTools();
        landing=LANDING.length;
        airborne=false;
    }

    // The vanilla bow is silent at full draw. Supply a short tactile cue at the transition.
    void cue(int hz, int milliseconds) {
        tone(hz,milliseconds,Route.WEAPON);
    }
    void tone(int hz, int milliseconds, Route route) {
        short[] pulse = new short[RATE * milliseconds / 1000];
        for (int i=0; i<pulse.length; i++) {
            double edge = Math.sin(Math.PI*i/pulse.length);
            pulse[i] = (short)(6500 * edge * edge * Math.sin(2*Math.PI*hz*i/RATE));
        }
        Track t = new Track();
        t.add(new Pcm(pulse,RATE));
        start(t,route);
    }

    private float[] sum = new float[FRAMES*4];
    synchronized void render(short[] output, Settings config, float master) {
        if (output.length!=sum.length) sum=new float[output.length];
        Arrays.fill(sum, 0);
        for (int i=0;i<sum.length && impact<IMPACT.length;i+=4) {
            float tap=IMPACT[impact++]*impactGain*config.stations*config.haptics;
            sum[i+2]+=tap;
            sum[i+3]+=tap;
        }
        for (int i=0;i<sum.length && landing<LANDING.length;i+=4) {
            float hit=LANDING[landing++]*config.stations*config.haptics;
            sum[i+2]+=hit;
            sum[i+3]+=hit;
        }
        for (int i=0;i<sum.length && stripFrame<SCRAPE;i+=4) {
            int t=stripFrame++;
            if (t<0) continue;
            // White samples at the controller's haptic rate. Keep the
            // texture continuous across USB and Bluetooth packet boundaries.
            if (t%(RATE/3000)==0) white=randomGrip();
            float edge=Math.min(1,Math.min(t,SCRAPE-1-t)/(3f*MS));
            float scrape=white*edge*config.stations*config.haptics;
            sum[i+2]+=scrape;
            sum[i+3]+=scrape;
        }
        float stirTarget=System.nanoTime()<stirUntil ? stirLevel : 0;
        if (stirTarget>0 || stirEnvelope>.0001f) {
            for (int i=0;i<sum.length;i+=4) {
                // Leaky integration gives brown noise without accumulating a DC offset.
                brown=.993f*brown+.09f*randomGrip();
                stirEnvelope+=(stirTarget-stirEnvelope)*.002f;
                float grip=brown*stirEnvelope*config.stations*config.haptics;
                sum[i+2]+=grip; sum[i+3]+=grip;
            }
        }
        if (speed>0 || wind>.0001f) {
            for (int i=0;i<sum.length;i+=4) {
                wind+=(speed-wind)*.00055f;
                phase=(phase+(63+wind*75)/RATE)%1;
                flutter=(flutter+(3+wind*5)/RATE)%1;
                float pan=(float)Math.sin(flutter*2*Math.PI);
                float air=wind*config.flight*config.haptics*(float)(.31*Math.sin(phase*2*Math.PI)
                        +.14*Math.sin((phase*2+flutter)*2*Math.PI));
                sum[i+2]+=air*(1+.32f*pan);
                sum[i+3]+=air*(1-.32f*pan);
            }
        }
        for (Iterator<Voice> it = voices.iterator(); it.hasNext();) {
            Voice v = it.next();
            boolean local = v.route==Route.DAMAGE || v.route==Route.PLAYER || v.route==Route.SPEAKER;
            float amount = switch(v.route) {
                case STEP -> config.steps;
                case BLOCK -> config.blocks;
                case DAMAGE, PULSE -> config.damage;
                case SWIM -> .48f * config.water;
                case SPLASH -> config.water;
                case STATION, SIZZLE -> config.stations;
                case FISHING -> config.fishing;
                case EXPLOSION -> config.blasts;
                case LIGHTNING -> config.lightning;
                case THROW, TELEPORT -> config.throwsLevel;
                case PLAYER -> .42f;
                default -> 1;
            };
            if (v.track.stopped || v.idle > RATE/3) { it.remove(); continue; }
            if (v.track.paused) continue;
            for (int i = 0; i < sum.length; i += 4) {
                float x = v.sample(config);
                // Advance the real audio while airborne. Resume in sync, without replaying the start.
                if (v.route==Route.SIZZLE && airborne) continue;
                if (local) {
                    sum[i] += v.speaker * config.speaker;
                    sum[i+1] += v.speaker * config.speaker;
                }
                float gain = x * config.haptics * amount * v.track.distanceGain;
                sum[i+2] += gain * (1-v.pan);
                sum[i+3] += gain * (1+v.pan);
            }
        }
        for (int i=0; i<sum.length; i++) {
            float v = sum[i] * master;
            output[i] = (short) (30000 * v / (1 + Math.abs(v)));
        }
    }
}
