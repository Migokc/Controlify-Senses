package dev.senses.mixin;

import dev.senses.ControlifyHd;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="dev.isxander.controlify.Controlify",remap=false)
abstract class BluetoothWarningMixin {
    // Match only the Bluetooth wizard predicate, never the calibration or pairing stages.
    @Inject(method={
        "lambda$onControllerAdded$32(Ldev/isxander/controlify/controller/ControllerEntity;)Ljava/lang/Boolean;",
        "lambda$onControllerAdded$31(Ldev/isxander/controlify/controller/ControllerEntity;)Ljava/lang/Boolean;",
        "lambda$onControllerAdded$21(Ldev/isxander/controlify/controller/ControllerEntity;)Ljava/lang/Boolean;"},
        at=@At(value="INVOKE",target="Ldev/isxander/controlify/controller/ControllerEntity;bluetooth()Ljava/util/Optional;"),
        cancellable=true,require=0)
    private static void senses$warning(@Coerce Object controller,CallbackInfoReturnable<Boolean> ci) {
        if (ControlifyHd.ready(controller)) ci.setReturnValue(false);
    }
}
