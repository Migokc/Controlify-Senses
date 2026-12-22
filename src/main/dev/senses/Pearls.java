package dev.senses;

/** Correlate the local throw, server relocation and arrival sound across client/audio threads. */
final class Pearls {
    private int flight, waiting, played, relocated;

    synchronized void reset() {
        flight = waiting = played = relocated = 0;
    }

    synchronized void thrown() {
        flight = 300;
        waiting = played = relocated = 0;
    }

    synchronized void moved() {
        relocated=3;
        if (flight>0 && waiting==0) waiting=3;
    }

    synchronized boolean sound(String id, double distance2) {
        return sound(id,distance2,false);
    }

    synchronized boolean sound(String id, double distance2, boolean boundToPlayer) {
        if (played>0) return false;
        boolean player = id.endsWith(":entity.player.teleport") || id.endsWith(":entity.ender_pearl.teleport");
        if (!boundToPlayer && flight==0 && relocated==0) return false;
        // On some versions the playback event precedes the first tick at the new coordinates.
        if (waiting==0 && (!player || distance2>9)) return false;
        if (!player && !id.endsWith(":entity.enderman.teleport")) return false;
        finish();
        return true;
    }

    private void finish() {
        flight = waiting = 0;
        played = 6;
    }

    synchronized boolean tick() {
        if (relocated>0) relocated--;
        if (flight>0) flight--;
        if (played>0) played--;
        if (waiting==0 || --waiting>0) return false;
        finish();
        return true;
    }
}
