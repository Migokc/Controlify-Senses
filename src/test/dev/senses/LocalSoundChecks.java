package dev.senses;

import java.util.List;
import static dev.senses.Mixer.Route;
import static dev.senses.LocalSounds.Point;

public final class LocalSoundChecks {
    public record Actor(double getX, double getY, double getZ) {}
    public record World(List<Actor> players) {}
    public record Pos(int getX, int getY, int getZ) {}
    private final Actor self=new Actor(0,64,0), other=new Actor(.65,64,0);
    private final World world=new World(List.of(self,other));
    private final Point here=new Point(0,64,0), there=new Point(.65,64,0);
    private final LocalSounds sounds=new LocalSounds();
    private final Mixer mixer=new Mixer();
    private final Pearls pearls=new Pearls();

    private void tick(boolean hit) { sounds.update(self,world,here,hit,mixer); }
    private Route route(String sound, Object owner, Point pos) {
        String id="minecraft:"+sound;
        double d2=pos==null ? 0 : pos.distance2(here);
        Route raw=Mixer.route(id,"PLAYERS",d2,true);
        return sounds.route(raw,id,owner,pos,d2,pearls);
    }
    private static Mixer.Track clip() {
        Mixer.Track track=new Mixer.Track();
        track.add(new Mixer.Pcm(new short[]{12000,12000,12000},Mixer.RATE));
        return track;
    }
    private boolean audible() {
        short[] output=new short[Mixer.FRAMES*4];
        mixer.render(output,new Settings(),1);
        return output[0]!=0 && output[2]!=0;
    }

    static void run() {
        LocalSoundChecks test=new LocalSoundChecks();
        test.combat();
        test.activities();
        System.out.println("Multiplayer ownership, PvP, delayed hurt audio, mining and projectile checks passed");
    }

    private void combat() {
        tick(false);
        assert route("entity.player.attack.strong",null,here)==Route.IGNORE;
        sounds.attack();
        for (String attack : List.of("knockback","crit","strong","weak","sweep","nodamage")) {
            String id="entity.player.attack."+attack;
            assert route(id,null,here)==Route.PLAYER : attack;
            assert route(id,null,there)==Route.IGNORE;
        }
        for (String id : List.of("entity.player.hurt","entity.player.hurt_drown","entity.player.hurt_on_fire",
                "entity.player.hurt_freeze","entity.player.death","entity.player.big_fall","entity.thorns.hit")) {
            assert route(id,other,here)==Route.IGNORE : id;
            assert route(id,null,there)==Route.IGNORE : id;
            assert route(id,self,there)==Route.DAMAGE;
        }
        assert Mixer.route("minecraft:entity.cow.small_fall","NEUTRAL",0,false)==Route.IGNORE;
        assert sounds.deferDamage("minecraft:entity.player.hurt",null,clip());
        assert !audible();
        tick(false); tick(false); tick(false); tick(true);
        assert !audible() : "Unconfirmed hurt must expire";
        assert !sounds.deferDamage("minecraft:entity.player.hurt_on_fire",null,clip());
        assert route("entity.player.hurt",null,there)==Route.IGNORE : "Simultaneous remote damage";
        for (int i=0;i<5;i++) tick(false);
        assert sounds.deferDamage("minecraft:entity.player.hurt",null,clip());
        assert sounds.deferDamage("minecraft:entity.player.hurt_drown",null,clip());
        tick(true);
        assert audible() : "Health update must release local clips to both speaker and grips";
        assert !sounds.deferDamage("minecraft:entity.player.hurt",self,clip());
    }

    private void activities() {
        tick(false);
        for (String id : List.of("block.stone.step","entity.player.swim","entity.player.splash",
                "entity.generic.eat","entity.generic.drink","item.armor.equip_iron","entity.item.pickup",
                "item.break","entity.player.burp")) {
            assert route(id,null,here)!=Route.IGNORE : id;
            assert route(id,null,there)==Route.IGNORE : id;
            assert route(id,other,null)==Route.IGNORE : id;
        }
        assert route("entity.ender_pearl.throw",null,here)==Route.IGNORE;
        assert route("entity.player.teleport",null,here)==Route.IGNORE;
        sounds.use();
        for (String id : List.of("entity.egg.throw","entity.ender_pearl.throw","entity.arrow.shoot",
                "item.crossbow.shoot","item.shield.block","item.trident.throw")) {
            assert route(id,null,there)==Route.IGNORE : id;
            assert route(id,null,here)!=Route.IGNORE : id;
        }
        pearls.thrown();
        pearls.moved();
        assert route("entity.player.teleport",null,there)==Route.IGNORE;
        assert route("entity.player.teleport",null,here)==Route.TELEPORT;
        Point block=new Point(3.5,64.5,.5);
        assert route("block.stone.hit",null,block)==Route.IGNORE;
        sounds.block(new Pos(3,64,0));
        assert route("block.stone.hit",null,block)==Route.BLOCK;
        assert route("block.stone.break",null,new Point(2.5,64.5,.5))==Route.IGNORE;
        assert route("block.stone.break",null,block)==Route.BLOCK;
        for (int i=0;i<8;i++) tick(false);
        assert route("block.stone.break",null,block)==Route.IGNORE;
        assert route("entity.egg.throw",null,here)==Route.IGNORE;
        assert route("entity.generic.explode",other,there)==Route.EXPLOSION;
        assert route("entity.lightning_bolt.thunder",other,there)==Route.LIGHTNING;
        sounds.reset();
        assert route("entity.player.hurt",self,here)==Route.IGNORE;
    }
}
