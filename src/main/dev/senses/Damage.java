package dev.senses;

/** Health loss and the hurt animation can arrive one tick apart. */
final class Damage {
    private Object player;
    private float hp;
    private int hurt, debounce;

    void reset() { player=null; debounce=0; }

    boolean update(Object current,float health,int timer) {
        boolean hit=current==player && debounce==0 && (health<hp || timer>hurt);
        if (current!=player) debounce=0;
        player=current;
        hp=health;
        hurt=timer;
        debounce=hit ? 2 : Math.max(0,debounce-1);
        return hit;
    }

    static boolean replaced(String id,Settings config) {
        return switch(id) {
            case "controlify:explosion" -> config.blasts>0;
            case "controlify:lightning" -> config.lightning>0;
            case "controlify:elytra", "controlify:elytra_flight" -> config.flight>0;
            case "controlify:water_land" -> config.water>0;
            case "controlify:block_break" -> config.blocks>0;
            case "controlify:use_item","controlify:outgoing_damage" -> true;
            case "controlify:incoming_damage" -> config.damage>0;
            // Older Controlify groups several unrelated effects under each source.
            case "controlify:player","controlify:interaction","controlify:world" -> StackWalker.getInstance().walk(frames ->
                frames.limit(16).anyMatch(frame -> legacy(id,frame.getClassName(),frame.getMethodName(),config)));
            default -> false;
        };
    }

    static boolean legacy(String id,String owner,String name,Settings config) {
        if (id.equals("controlify:world"))
            return config.blasts>0 && owner.endsWith(".ClientPacketListener") && name.contains("onClientExplosion")
                    || config.lightning>0 && owner.endsWith(".LightningBolt") && name.contains("onLightningStrike");
        if (owner.endsWith(".LocalPlayer")) {
            if (id.equals("controlify:player")) return (config.damage>0 && name.contains("doDamageRumble"))
                    || (config.water>0 && name.contains("splashRumble"));
            return name.contains("startRumble") || name.contains("onStartUsingItem");
        }
        return owner.endsWith(".MultiPlayerGameMode") && config.blocks>0 && name.contains("startRumble");
    }
}
