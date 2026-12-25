package dev.senses.mixin;

import dev.senses.GyroCast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.pockyl.handson_fishing.client.rod.CastMotion",remap=false)
abstract class CastMotionMixin {
    @Inject(method="pose",at=@At("RETURN"),cancellable=true,require=0)
    private static void senses$wind(@Coerce Object player,float partial,CallbackInfoReturnable<Object> ci) {
        Object pose=GyroCast.pose(player);
        if (pose!=null) ci.setReturnValue(pose);
    }

    @Inject(method="bend",at=@At("RETURN"),cancellable=true,require=0)
    private static void senses$bend(@Coerce Object player,float partial,CallbackInfoReturnable<Float> ci) {
        float bend=GyroCast.bend(player);
        if (bend>ci.getReturnValueF()) ci.setReturnValue(bend);
    }
}
