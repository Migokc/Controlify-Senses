package dev.senses.mixin;

import dev.senses.Client;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Controlify 2/3 can play USB clips directly, outside the Senses mixer. */
@Pseudo
@Mixin(targets="dev.isxander.controlify.controller.haptic.HDHapticComponent",remap=false)
abstract class LegacyHdMixin {
    @Inject(method={"playHaptic(Lnet/minecraft/resources/ResourceLocation;)V",
            "playHaptic(Lnet/minecraft/resources/Identifier;)V",
            "playHaptic(Lnet/minecraft/sounds/SoundEvent;)V"},at=@At("HEAD"),cancellable=true,require=0)
    private void senses$clip(CallbackInfo ci) {
        if (Client.keyboardOnly()) ci.cancel();
    }
}
