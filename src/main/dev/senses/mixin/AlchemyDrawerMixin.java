package dev.senses.mixin;

import dev.senses.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets="com.pockyl.diegesis.impl.client.focus.HotbarLayout",priority=1100,remap=false)
abstract class AlchemyDrawerMixin {
    @Inject(method="update(Lcom/pockyl/diegesis/impl/client/ClientStation;Lnet/minecraft/world/entity/player/Inventory;IZ)V",
            at=@At("RETURN"),require=0)
    private static void senses$update(CallbackInfo ci) { AlchemyDrawer.update(); }

    @Inject(method="center",at=@At("HEAD"),cancellable=true,require=0)
    private static void senses$center(@Coerce Object station,@Coerce Object inventory,int slot,CallbackInfoReturnable<int[]> ci) {
        int[] at=AlchemyDrawer.center(slot);
        if (at!=null) ci.setReturnValue(at);
    }

    @Inject(method="contains",at=@At("HEAD"),cancellable=true,require=0)
    private static void senses$rows(@Coerce Object station,@Coerce Object inventory,double x,double y,CallbackInfoReturnable<Boolean> ci) {
        if (AlchemyDrawer.contains(x,y)) ci.setReturnValue(true);
    }
}
