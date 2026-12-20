package dev.senses.mixin;

import dev.senses.Trackpad;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="dev.isxander.controlify.impl.screenop.behaviours.virtualmouse.CursorRenderBehaviour",remap=false)
abstract class ModernCursorMixin {
    @Inject(method="extractRenderState",at=@At(value="INVOKE",
            target="Ldev/isxander/controlify/impl/screenop/VirtualMouseState;x()D"),require=0)
    private void senses$trail(@Coerce Object graphics,float delta,@Coerce Object controller,Runnable next,CallbackInfo ci) {
        Trackpad.drawModern(graphics);
    }
}
