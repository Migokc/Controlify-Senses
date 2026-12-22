package dev.senses;

/** Simulates a held attack across a torch and stone with the crosshair one tick behind. */
public final class MiningChecks {
    public enum Hit { BLOCK, MISS }
    public enum Block {
        TORCH, STONE, AIR;
        public boolean isAir() { return this == AIR; }
        public float getDestroyProgress(MiningChecks player, MiningChecks world, Block pos) {
            assert pos == this && this != AIR;
            return this == TORCH ? Float.POSITIVE_INFINITY : player.speed;
        }
    }

    public MiningChecks hitResult = this;
    private Block target = Block.TORCH;
    private boolean creative, broken;
    private float speed = 1f / 150;
    public boolean isCreative() { return creative; }
    public Hit getType() { return target == null ? Hit.MISS : Hit.BLOCK; }
    public Block getBlockPos() { return target; }
    public Block getBlockState(Block pos) { return broken ? Block.AIR : pos; }

    private Effects.Pair tick(boolean destroying, float travel) throws ReflectiveOperationException {
        float progress = Mining.progress(this,this,this,destroying,Mining.takeStep(),travel);
        return Effects.profile("block.minecraft.air","",0,false,progress);
    }

    static void run() throws Exception {
        MiningChecks game = new MiningChecks();
        assert game.tick(true,1).equals(Effects.FREE) : "Torch must break freely";
        assert game.tick(false,1).equals(Effects.FREE) : "No resistance in the gap";
        for (int i=0; i<5; i++) {
            Mining.step(Block.STONE);
            Effects.Pair stone = game.tick(false,1);
            assert stone.attack().force()==7 : "Stone must resist during the same pull";
            assert stone.report(false,false,false)[10]==0x21;
            assert stone.report(true,false,false)[21]==0x21;
            game.target = Block.STONE;
        }
        assert game.tick(false,1).equals(Effects.FREE) : "No stale mining across ticks";
        assert game.tick(true,0).equals(Effects.FREE);
        assert game.tick(true,.45f).attack().force()==7 : "Normal mining";
        Mining.step(Block.STONE);
        assert game.tick(false,0).equals(Effects.FREE) : "Physical release wins";
        game.speed = 1f / 12;
        Mining.step(Block.STONE);
        assert game.tick(false,1).attack().force()==2 : "Recompute with the current tool";
        game.broken = true;
        Mining.step(Block.STONE);
        assert game.tick(false,1).equals(Effects.FREE) : "Block gone on final tick";
        game.broken = false;
        game.creative = true;
        Mining.step(Block.STONE);
        assert game.tick(false,1).equals(Effects.FREE);
        game.target = null;
        assert game.tick(true,1).equals(Effects.FREE);
        System.out.println("Held torch-to-stone mining, tool speed, release and break completion passed");
    }
}
