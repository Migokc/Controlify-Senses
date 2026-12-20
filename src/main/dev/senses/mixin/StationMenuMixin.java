package dev.senses.mixin;

import dev.senses.Stations;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hands-On Vanilla can manipulate menu slots directly without ClientStation.perform. */
@Pseudo
@Mixin(targets="com.pockyl.diegesis.impl.client.menu.MenuSession",remap=false)
abstract class StationMenuMixin {
    @Inject(method="sendAll(Ljava/util/List;)Z",at=@At("RETURN"),require=0)
    private void senses$menuChanged(CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValueZ()) Stations.feedback(null,null,"Menu");
    }
}
