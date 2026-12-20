package dev.senses.mixin;

import dev.senses.ControlifyHd;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"dev.isxander.controlify.driver.sdl.SDLCommonDriver",
        "dev.isxander.controlify.impl.driver.sdl.SDLCommonDriver"}, remap=false)
abstract class HdDriverMixin {
    @Inject(method="addComponents",at=@At("RETURN"),require=0)
    private void senses$addHd(@Coerce Object controller,CallbackInfo ci) {
        ControlifyHd.attach(controller);
    }
}
