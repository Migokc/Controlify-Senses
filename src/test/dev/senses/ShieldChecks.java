package dev.senses;

/** Shield prediction must not execute an item or block interaction. */
public final class ShieldChecks {
    enum Anim { NONE,EAT }
    enum Hit { BLOCK,MISS,ENTITY }
    enum Face { UP,DOWN,SIDE }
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
    public static class ToolStack extends Stack {
        ToolStack(String name){super("item.minecraft.iron_"+name);}
        public void useOn(Object context){throw new AssertionError("Prediction used the tool");}
    }
    public static class Context {
        final ShieldChecks game;
        public Context(ShieldChecks player,String hand,ShieldChecks hit){
            assert hand.equals("main") && player==hit;
            game=player;
        }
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
        boolean covered;
        public boolean isEmptyBlock(Object pos){return !covered;}
        public Object getToolModifiedState(Object context,Object action,boolean simulate) {
            assert simulate;
            if ("till".equals(action) && covered && !"roots".equals(available)) return null;
            if ("till".equals(action) && "roots".equals(available)) return this;
            return action==available ? this : null;
        }
        public World getBlockState(Object pos){return this;}
        public Object getBlock(){return block;}
    }
    public final World level=new World();
    public final ShieldChecks hitResult=this;
    Hit type=Hit.BLOCK;
    Face face=Face.UP;
    public Face getDirection(){return face;}
    public ShieldChecks above(){return this;}
    boolean hungry, cooldown, sneak;
    public Hit getType(){return type;}
    public Object getBlockPos(){return this;}
    public boolean isSecondaryUseActive(){return sneak;}
    public ShieldChecks getCooldowns(){return this;}
    public boolean isOnCooldown(Stack item){return cooldown;}
    public Stack getOffhandItem(){return new Stack("shield");}
    public boolean canEat(boolean always){return hungry || always;}
    private boolean ready(Stack tool){return Shield.ready(this,this,tool,tool.name);}
    private void toolChecks(Object[] axe) throws ReflectiveOperationException {
        var old=Shield.tools;
        try {
            Shield.tools=new Shield.ToolActions(Context.class.getConstructor(ShieldChecks.class,String.class,ShieldChecks.class),
                    "main",axe,"till","flatten","douse");
            Stack hoe=new ToolStack("hoe"),shovel=new ToolStack("shovel"),hatchet=new ToolStack("axe");
            assert ready(hoe) && ready(shovel) && ready(hatchet) : "Stone should leave the shield ready";
            level.available="till";
            assert !ready(hoe) && ready(hatchet) && ready(shovel);
            level.covered=true;
            assert ready(hoe) : "Covered dirt cannot be tilled";
            level.available="roots";
            assert !ready(hoe) : "Use the loader's rooted dirt exception";
            level.available="flatten";
            assert ready(shovel);
            level.covered=false;
            assert !ready(shovel) && ready(hoe);
            face=Face.DOWN;
            assert ready(shovel);
            face=Face.SIDE;
            level.available="douse";
            assert !ready(shovel) && ready(hoe);
            level.available="strip";
            assert !ready(hatchet) && ready(hoe) && ready(shovel);
            level.available=null;
            level.block=new Chest();
            assert !ready(hoe) : "Opening the chest takes priority";
            sneak=true;
            assert ready(hoe);
            level.available="till";
            assert !ready(hoe) : "Sneaking still allows a valid tool action";
            type=Hit.MISS;
            assert ready(hoe);
        } finally { Shield.tools=old; }
    }
    static void run() throws ReflectiveOperationException {
        ShieldChecks game=new ShieldChecks();
        Object[] actions={"strip","scrape","unwax"};
        new ShieldChecks().toolChecks(actions);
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
