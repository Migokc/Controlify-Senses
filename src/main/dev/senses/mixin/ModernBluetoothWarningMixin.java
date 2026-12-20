package dev.senses.mixin;

import dev.senses.ControlifyHd;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="dev.isxander.controlify.impl.controllermanager.ControllerCoordinator",remap=false)
abstract class ModernBluetoothWarningMixin {
    @Inject(method="lambda$onControllerAdded$5(Ldev/isxander/controlify/impl/controller/ControllerImpl;)Ljava/lang/Boolean;",
        at=@At(value="INVOKE",target="Ldev/isxander/controlify/impl/controller/ControllerImpl;bluetoothDevice()Ljava/util/Optional;"),
        cancellable=true,require=0)
    private static void senses$warning(@Coerce Object controller,CallbackInfoReturnable<Boolean> ci) {
        if (ControlifyHd.ready(controller)) ci.setReturnValue(false);
    }
}
