package dev.senses;

/** A rod follows a circle in world space, while gyro axes follow the camera. */
public final class AlchemyRod {
    public interface Liquid { int senses$brewColor(); }

    private static final float CENTER=8, RADIUS=4;
    private boolean steering;
    private float x,z,oldX,oldZ;

    public void reset() { steering=false; }

    public void begin(float tipX,float tipZ) { oldX=tipX; oldZ=tipZ; }

    public void move(Stations.Motion motion,float rightX,float rightZ) {
        if (!steering) {
            x=oldX-CENTER;
            z=oldZ-CENTER;
            steering=true;
        }
        x+=RADIUS*4*(motion.roll()*rightX-motion.down()*rightZ);
        z+=RADIUS*4*(motion.roll()*rightZ+motion.down()*rightX);
        double radius=Math.hypot(x,z);
        if (radius>RADIUS) { x*=RADIUS/radius; z*=RADIUS/radius; }
    }

    public float x() { return CENTER+x; }
    public float z() { return CENTER+z; }

    public void feedback(Object view,float tipX,float tipZ,float dt) {
        // Use the rod's actual travel after Alchemy has applied its follow rate.
        // Its swirl tops out at 1.7 times 16.69 model pixels per second.
        float moved=(float)Math.hypot(tipX-oldX,tipZ-oldZ);
        Stations.stir(view,moved*7/(16.689713f*1.7f),dt,true);
    }

    static boolean sound(String id) {
        return switch(id) {
            case "minecraft:item.book.page_turn","minecraft:ui.button.click",
                 "minecraft:entity.generic.splash","minecraft:item.bottle.fill",
                 "minecraft:block.bubble_column.bubble_pop","minecraft:block.amethyst_cluster.hit",
                 "minecraft:block.amethyst_block.chime","minecraft:block.amethyst_block.resonate" -> true;
            default -> false;
        };
    }
}
