package dev.senses;

/** Shield prediction must not execute an item or block interaction. */
public final class ShieldChecks {
    enum Anim { NONE,EAT }
    enum Hit { BLOCK,MISS,ENTITY }
    public static class Stack {
        final String name;
        Stack(String name) { this.name=name; }
        public Stack getItem() { return this; }
        public String getDescriptionId() {return name;}
        public boolean isEmpty(){return name.equals("air");}
        public Anim getUseAnimation(){return name.equals("bread") || canAlwaysEat()?Anim.EAT:Anim.NONE;}
        public Stack getFoodProperties(){return this;}
        public boolean canAlwaysEat(){return name.equals("golden_apple");}
    }
    public static class Chest {
        public void useWithoutItem() {throw new AssertionError("Prediction opened a chest");}
    }
    public static class Trader {
        public void mobInteract(){throw new AssertionError("Prediction started trading");}
    }
    public Object getEntity(){return new Trader();}
    public static class World {
        Object block=new Object();
        Object available;
        public Object getToolModifiedState(Object context,Object action,boolean simulate) {
            assert simulate;
            return action==available ? this : null;
        }
        public World getBlockState(Object pos){return this;}
        public Object getBlock(){return block;}
    }
    public final World level=new World();
    public final ShieldChecks hitResult=this;
    Hit type=Hit.BLOCK;
    boolean hungry, cooldown, sneak;
    public Hit getType(){return type;}
    public Object getBlockPos(){return this;}
    public boolean isSecondaryUseActive(){return sneak;}
    public ShieldChecks getCooldowns(){return this;}
    public boolean isOnCooldown(Stack item){return cooldown;}
    public Stack getOffhandItem(){return new Stack("shield");}
    public boolean canEat(boolean always){return hungry || always;}
    static void run() throws ReflectiveOperationException {
        ShieldChecks game=new ShieldChecks();
        Object[] actions={"strip","scrape","unwax"};
        assert !Shield.transforms(game.level,game,actions);
        for (Object action:actions) {
            game.level.available=action;
            assert Shield.transforms(game.level,game,actions);
        }
        Stack bread=new Stack("bread"),empty=new Stack("air");
        assert Shield.ready(game,game,bread,"bread");
        assert !Shield.ready(game,game,new Stack("golden_apple"),"golden_apple");
        assert Effects.profile("bread","shield",0,false,0).use().force()==4;
        game.hungry=true;
        assert !Shield.ready(game,game,bread,"bread");
        assert Shield.ready(game,game,empty,"air");
        game.level.block=new Chest();
        assert !Shield.ready(game,game,new Stack("iron_axe"),"iron_axe");
        assert !Shield.ready(game,game,empty,"air");
        game.sneak=true;
        assert Shield.ready(game,game,empty,"air");
        game.sneak=false;
        game.type=Hit.ENTITY;
        assert !Shield.ready(game,game,empty,"air");
        game.type=Hit.MISS;
        assert Shield.ready(game,game,new Stack("iron_axe"),"iron_axe");
        assert Shield.ready(game,game,empty,"air");
        game.cooldown=true;
        assert !Shield.ready(game,game,empty,"air");
        System.out.println("Shield priority for food, cooldown, chest, stone and air passed");
    }
}
