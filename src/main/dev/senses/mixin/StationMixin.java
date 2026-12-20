package dev.senses.mixin;

import dev.senses.Stations;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.pockyl.diegesis.impl.client.ClientStation",remap=false)
abstract class StationMixin {
    @Inject(method="isPointerHeld()Z",at=@At("RETURN"),cancellable=true,require=0)
    private void senses$held(CallbackInfoReturnable<Boolean> ci) {
        if (!ci.getReturnValueZ() && Stations.held(this)) ci.setReturnValue(true);
    }

    @Inject(method="perform(Lcom/pockyl/diegesis/impl/action/StationAction;)Z",at=@At("RETURN"),require=0)
    private void senses$performed(@Coerce Object action,CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValueZ()) Stations.performed(this,action);
    }
}
