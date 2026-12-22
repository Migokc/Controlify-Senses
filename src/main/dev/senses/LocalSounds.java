package dev.senses;

import java.util.ArrayDeque;
import java.util.ArrayList;
import static dev.senses.Access.*;
import static dev.senses.Mixer.Route;

/** Only the client thread reads the world. Playback can arrive on the audio thread. */
public final class LocalSounds {
    public interface Bound { Object senses$soundOwner(); }

    record Point(double x, double y, double z) {
        static Point of(Object entity) throws ReflectiveOperationException {
            return new Point(coordinate(entity,0,false),coordinate(entity,1,false),coordinate(entity,2,false));
        }
        double distance2(Point p) {
            double dx=x-p.x, dy=y-p.y, dz=z-p.z;
            return dx*dx+dy*dy+dz*dz;
        }
    }

    private record Block(Point center, int expires) {}
    private record Pending(Mixer.Track track, int expires) {}
    private final ArrayDeque<Block> blocks = new ArrayDeque<>();
    private final ArrayDeque<Pending> pending = new ArrayDeque<>();
    private final ArrayDeque<Point> positions = new ArrayDeque<>();
    private final ArrayList<Point> others = new ArrayList<>();
    private Object listener, level;
    private int tick, attacked, used, hurt;

    synchronized void reset() {
        listener=level=null;
        tick=attacked=used=hurt=0;
        positions.clear();
        others.clear();
        blocks.clear();
        pending.clear();
    }

    synchronized void update(Object player, Object world, Point here, boolean hit, Mixer mixer) {
        if (player!=listener || world!=level) reset();
        listener=player;
        level=world;
        tick++;
        positions.addFirst(here);
        while (positions.size()>4) positions.removeLast();
        others.clear();
        try {
            for (Object other : (Iterable<?>)call(world,"players/m_6907_")) {
                if (other==player) continue;
                Point p=Point.of(other);
                if (here.distance2(p)<=16*16) others.add(p);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Keep action and damage checks even with a nonstandard player list.
        }
        while (!blocks.isEmpty() && blocks.getFirst().expires<tick) blocks.removeFirst();
        while (!pending.isEmpty() && pending.getFirst().expires<tick) pending.removeFirst();
        if (hit) {
            hurt=tick+3;
            for (Pending p : pending) if (!p.track.stopped) mixer.start(p.track,Route.DAMAGE);
            pending.clear();
        }
    }

    public synchronized void attack() { attacked=tick+7; }
    public synchronized void use() { used=tick+7; }

    public synchronized void block(Object pos) {
        try {
            Point center=new Point((int)call(pos,"getX/m_123341_")+.5,
                    (int)call(pos,"getY/m_123342_")+.5,(int)call(pos,"getZ/m_123343_")+.5);
            if (blocks.size()==12) blocks.removeFirst();
            blocks.addLast(new Block(center,tick+5));
        } catch (ReflectiveOperationException | RuntimeException ignored) {}
    }

    // For coordinate-only packets, compare against recent local positions to allow
    // for movement between the server sending a sound and the decoder starting it.
    private boolean nearSelf(Point source, boolean action) {
        if (source==null) return true; // listener-relative
        double own=Double.POSITIVE_INFINITY;
        for (Point p : positions) own=Math.min(own,p.distance2(source));
        for (Point other : others) {
            double remote=other.distance2(source);
            if (remote<own || (!action && remote==own)) return false;
        }
        return true;
    }

    synchronized Route route(Route route, String id, Object owner, Point source, double distance2, Pearls pearls) {
        if (route==Route.EXPLOSION || route==Route.LIGHTNING) return route;
        if (listener==null || (owner!=null && owner!=listener)) return Route.IGNORE;
        if (route==Route.BLOCK) {
            for (Block block : blocks)
                if (source!=null && block.center.distance2(source)<.01) return route;
            return Route.IGNORE;
        }
        if (id.endsWith(":entity.player.teleport") || id.endsWith(":entity.ender_pearl.teleport")
                || id.endsWith(":entity.enderman.teleport")) {
            if (owner==null && !nearSelf(source,false)) return Route.IGNORE;
            return pearls.sound(id,distance2,owner==listener) ? Route.TELEPORT : Route.IGNORE;
        }
        if (route==Route.IGNORE || owner==listener) return route;
        boolean attack=id.contains(".player.attack.") || id.contains(".mace.") || id.contains(".sweep");
        boolean item=route==Route.THROW || (route==Route.WEAPON && !attack) || id.endsWith(":item.shield.block");
        if ((attack && attacked<tick) || (item && used<tick)) return Route.IGNORE;
        if (!nearSelf(source,attack || item)) return Route.IGNORE;
        return route;
    }

    // Hurt sounds can precede the local health/hurtTime update by a tick.
    // Keep layered clips together, but never start unconfirmed damage on the pad.
    synchronized boolean deferDamage(String id, Object owner, Mixer.Track track) {
        if (owner!=null || id.endsWith(":item.shield.block") || hurt>=tick) return false;
        if (pending.size()==8) pending.removeFirst();
        pending.addLast(new Pending(track,tick+2));
        return true;
    }
}
