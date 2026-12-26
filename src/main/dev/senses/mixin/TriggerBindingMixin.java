package dev.senses.mixin;

import dev.senses.TriggerGate;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="dev.isxander.controlify.bindings.InputBindingImpl",remap=false)
abstract class TriggerBindingMixin {
    @ModifyArg(method="pushState",at=@At(value="INVOKE",
            target="Ljava/lang/Float;valueOf(F)Ljava/lang/Float;"),index=0,require=0)
    private float senses$trigger(float value) {
        return TriggerGate.legacy(this,value);
    }
}
