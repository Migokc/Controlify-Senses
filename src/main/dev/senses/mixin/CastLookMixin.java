package dev.senses.mixin;

import dev.senses.GyroCast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="dev.isxander.controlify.ingame.InGameInputHandler",remap=false)
abstract class CastLookMixin {
    @Inject(method="handleGyroLook",at=@At("HEAD"),cancellable=true,require=0)
    private void senses$aimRod(CallbackInfo ci) {
        if (GyroCast.aiming()) ci.cancel();
    }
}
