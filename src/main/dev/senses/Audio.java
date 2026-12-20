package dev.senses;

import java.nio.ByteBuffer;
import java.util.*;
import javax.sound.sampled.AudioFormat;
import static dev.senses.Access.*;

/** Join the decoder, playback event and optional reverb by the actual channel/source. */
public final class Audio {
    private static final Map<Object,Mixer.Pcm> clips = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Object,Source> channels = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Integer,Mixer.Track> sources = new java.util.concurrent.ConcurrentHashMap<>();
    private static final ThreadLocal<Source> filling = new ThreadLocal<>();
    private static boolean warned;
    private static final class Source {
        final int id;
        final Mixer.Track track = new Mixer.Track();
        volatile Mixer.Route route;
        Source(int id) { this.id = id; }
    }

    public static void open(Object channel, int id) {
        Source source = new Source(id);
        channels.put(channel,source);
        sources.put(id,source.track);
    }

    public static void buffer(Object buffer, ByteBuffer data, AudioFormat fmt) {
        Source source = filling.get();
        if (source != null) {
            if (source.route == null || source.route != Mixer.Route.IGNORE)
                source.track.add(Mixer.Pcm.copy(data,fmt,2));
        } else {
            Mixer.Pcm clip = Mixer.Pcm.copy(data,fmt,2);
            if (clip != null) clips.put(buffer,clip);
        }
    }

    public static void attach(Object channel, Object buffer) {
        Source s = channels.get(channel);
        if (s != null) s.track.add(clips.get(buffer));
    }
    public static void pumping(Object channel) {
        if (channel == null) filling.remove();
        else filling.set(channels.get(channel));
    }
    public static void volume(Object channel, float value) {
        Source s = channels.get(channel);
        if (s != null) s.track.volume = value;
    }
    public static void pitch(Object channel, float value) {
        Source s = channels.get(channel);
        if (s != null) s.track.pitch = value;
    }
    public static void pause(Object channel, boolean paused) {
        Source s = channels.get(channel);
        if (s != null) s.track.paused = paused;
    }
    public static void stop(Object channel) {
        Source s = channels.remove(channel);
        if (s == null) return;
        sources.remove(s.id,s.track);
        s.track.stopped = true;
    }
    public static void environment(int id, float a, float b, float c, float d, float cutoff, float direct) {
        Mixer.Track t = sources.get(id);
        if (t != null) t.room = Mixer.Room.from(a,b,c,d,direct,cutoff);
    }

    public static void play(Object channel, Object sound) {
        Source s = channels.get(channel);
        Client.State player = Client.state;
        if (s == null || sound == null || s.route != null || !player.enabled()) return;
        try {
            String id = call(sound,"getIdentifier/getLocation/m_7904_").toString();
            String category = ((Enum<?>)call(sound,"getSource/m_8070_")).name();
            double d2 = 0;
            if (!(boolean)call(sound,"isRelative/m_7796_")) {
                double x = coordinate(sound,0,true) - player.x();
                double y = coordinate(sound,1,true) - player.y();
                double z = coordinate(sound,2,true) - player.z();
                d2 = x*x + y*y + z*z;
            }
            s.route = Mixer.route(id,category,d2,player.mining());
            if (s.route==Mixer.Route.THROW && id.endsWith(":entity.ender_pearl.throw") && d2<=3.25)
                Client.PEARLS.thrown();
            if (id.endsWith(".teleport") && !category.equals("MUSIC") && !category.equals("RECORDS")) {
                if (Client.PEARLS.sound(id,d2)) s.route=Mixer.Route.TELEPORT;
                else if (s.route==Mixer.Route.TELEPORT) s.route=Mixer.Route.IGNORE;
            }
            if (s.route == Mixer.Route.IGNORE) return;
            if (Client.CONFIG.debug) Device.log(s.route + " " + id + " " + s.track.room);
            if (s.route==Mixer.Route.EXPLOSION || s.route==Mixer.Route.LIGHTNING) {
                double radius=s.route==Mixer.Route.EXPLOSION?64:256;
                s.track.distanceGain=(float)Math.max(0,1-Math.sqrt(d2)/radius);
            }
            Client.MIXER.start(s.track,s.route);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (!warned) Device.log("Playback hook unavailable: " + e);
            warned = true;
        }
    }
}
