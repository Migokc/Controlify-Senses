package dev.senses.mixin;

import dev.senses.Stations;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.pockyl.handson_delight.client.PotBehavior",remap=false)
abstract class PotMixin {
    @Shadow private boolean stroking;
    @Shadow private float tipX,tipZ;
    @Shadow @Final private float spoonReach;
    @Unique private boolean senses$gyro;
    @Unique private float senses$x,senses$z;
    @Inject(method="moveSpoon",at=@At("HEAD"),require=0)
    private void senses$ladle(@Coerce Object view,float dt,boolean stirred,CallbackInfo ci) {
        if (!stroking || !Stations.gyroEnabled()) { senses$gyro=false; return; }
        Stations.Motion motion=Stations.gyro(view,dt,true);
        // Hold the tip on a missing sample instead of letting the cursor stir.
        if (!senses$gyro || motion==null) { senses$x=tipX; senses$z=tipZ; }
        senses$gyro=true;
        if (motion==null) return;
        senses$x+=motion.roll()*spoonReach*4;
        senses$z+=motion.down()*spoonReach*4;
        double radius=Math.hypot(senses$x,senses$z);
        if (radius>spoonReach) { senses$x*=spoonReach/radius; senses$z*=spoonReach/radius; }
    }
    // The two requested offsets, before the station's exponential follow and speed cap.
    @ModifyVariable(method="moveSpoon",at=@At("LOAD"),index=6,require=0)
    private float senses$ladleX(float x) { return senses$gyro?senses$x:x; }
    @ModifyVariable(method="moveSpoon",at=@At("LOAD"),index=7,require=0)
    private float senses$ladleZ(float z) { return senses$gyro?senses$z:z; }
    @Inject(method="stirEffects",at=@At("HEAD"),require=0)
    private void senses$stir(@Coerce Object view,@Coerce Object pot,float moved,float dt,boolean hand,CallbackInfo ci) {
        Stations.stir(view,moved,dt,hand);
    }
}
