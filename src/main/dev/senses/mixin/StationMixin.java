package dev.senses.mixin;

import dev.senses.Stations;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets="com.pockyl.diegesis.impl.client.ClientStation",remap=false)
abstract class StationMixin {
    @Inject(method="isPointerHeld()Z",at=@At("RETURN"),cancellable=true,require=0)
    private void senses$held(CallbackInfoReturnable<Boolean> ci) {
        if (!ci.getReturnValueZ() && Stations.held(this)) ci.setReturnValue(true);
    }

    @Inject(method="perform(Lcom/pockyl/diegesis/impl/action/StationAction;)Z",at=@At("RETURN"),require=0)
    private void senses$performed(@Coerce Object action,CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValueZ()) Stations.feedback(this,action,action.getClass().getSimpleName());
    }

    @Inject(method="playSound(Lnet/minecraft/sounds/SoundEvent;Ljava/lang/String;FF)V",at=@At("TAIL"),require=0)
    private void senses$stationSound(@Coerce Object sound,String node,float volume,float pitch,CallbackInfo ci) {
        if (volume>0) Stations.feedback(this,sound,"Sound");
    }
}
