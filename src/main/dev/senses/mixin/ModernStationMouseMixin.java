package dev.senses.mixin;

import dev.senses.Stations;
import dev.senses.Trackpad;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets="dev.isxander.controlify.impl.screenop.VirtualMouseState",remap=false)
abstract class ModernStationMouseMixin {
    @Shadow(remap=false) private double targetX, targetY;
    @Shadow(remap=false) private boolean enabled;

    @Inject(method="isRequired()Z",at=@At("RETURN"),cancellable=true,require=0)
    private void senses$cursor(CallbackInfoReturnable<Boolean> ci) {
        if ((Stations.needsCursor(true) || Trackpad.requested()) && !ci.getReturnValueZ()) ci.setReturnValue(true);
    }

    @Inject(method="updatePosition(F)V",at=@At("HEAD"),require=0)
    private void senses$move(CallbackInfo ci) {
        if (!enabled) return;
        Stations.Point next=Trackpad.move(targetX,targetY);
        if (next==null) next=Stations.pointer(targetX,targetY,true);
        if (next!=null) {
            targetX=next.x();
            targetY=next.y();
        }
    }
}
