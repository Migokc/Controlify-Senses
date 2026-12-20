package dev.senses.mixin;

import dev.senses.Stations;
import dev.senses.Trackpad;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets="dev.isxander.controlify.virtualmouse.VirtualMouseHandler",remap=false)
abstract class StationMouseMixin {
    @Shadow(remap=false) private double targetX, targetY;
    @Shadow(remap=false) private double currentX, currentY;
    @Shadow(remap=false) private boolean virtualMouseEnabled;

    @Inject(method="requiresVirtualMouse()Z",at=@At("RETURN"),cancellable=true,require=0)
    private void senses$cursor(CallbackInfoReturnable<Boolean> ci) {
        if ((Stations.needsCursor(false) || Trackpad.requested()) && !ci.getReturnValueZ()) ci.setReturnValue(true);
    }

    @Inject(method="updateMouse()V",at=@At("HEAD"),require=0)
    private void senses$move(CallbackInfo ci) {
        if (!virtualMouseEnabled) return;
        Stations.Point next=Trackpad.move(targetX,targetY);
        if (next==null) next=Stations.pointer(targetX,targetY,false);
        if (next!=null) {
            targetX=next.x();
            targetY=next.y();
        }
    }

    @Inject(method="renderVirtualMouse",at=@At("HEAD"),require=0)
    private void senses$trail(@Coerce Object graphics,CallbackInfo ci) {
        if (virtualMouseEnabled) Trackpad.draw(graphics,currentX,currentY);
    }

    // Controlify 2/3 use the physical touchpad click for both mouse buttons.
    // Leave the right-click binding intact, but ignore the duplicate physical click.
    @ModifyVariable(method="handleCompatibilityBinds",index=5,at=@At("LOAD"),require=0,
            slice=@Slice(from=@At(value="FIELD",target="Ldev/isxander/controlify/bindings/ControlifyBindings;VMOUSE_RCLICK:Ldev/isxander/controlify/api/bind/InputBindingSupplier;")))
    private boolean senses$rightNow(boolean pressed) { return pressed && !Trackpad.requested(); }

    @ModifyVariable(method="handleCompatibilityBinds",index=6,at=@At("LOAD"),require=0,
            slice=@Slice(from=@At(value="FIELD",target="Ldev/isxander/controlify/bindings/ControlifyBindings;VMOUSE_RCLICK:Ldev/isxander/controlify/api/bind/InputBindingSupplier;")))
    private boolean senses$rightThen(boolean pressed) { return pressed && !Trackpad.requested(); }
}
