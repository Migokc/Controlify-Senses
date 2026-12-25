package dev.senses;

/** A bounded target for the station's own tool animation. Never moves the screen cursor. */
public final class KitchenMotion {
    private float x,z;
    private boolean active;

    public void reset() { active=false; }
    public boolean active() { return active; }
    public float x() { return x; }
    public float z() { return z; }

    public void circle(Stations.Motion motion,float startX,float startZ,boolean shaker) {
        if (!active) { x=startX; z=startZ; active=true; }
        if (motion==null) return;
        double radius=shaker?3.5:3.6;
        x+=(shaker?motion.turn():motion.roll())*radius*4;
        z+=motion.down()*radius*(shaker?-4:4);
        double length=Math.hypot(x,z);
        if (length>radius) { x*=radius/length; z*=radius/length; }
    }

    public float roll(Stations.Motion motion,float current,float min,float max) {
        if (!active) { z=current; active=true; }
        if (motion!=null) z-=motion.down()*20;
        z=Math.max(min,Math.min(max,z));
        return z;
    }
}
