package dev.senses.mixin;

import dev.senses.Client;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="dev.isxander.controlify.rumble.RumbleManager",remap=false)
abstract class RumbleMixin {
    @Inject(method="play(Ldev/isxander/controlify/rumble/RumbleSource;Ldev/isxander/controlify/rumble/RumbleEffect;)V",
            at=@At("HEAD"),cancellable=true,require=0)
    private void senses$rumble(@Coerce Object source,@Coerce Object effect,CallbackInfo ci) {
        if (Client.suppress(source)) ci.cancel();
    }
}
