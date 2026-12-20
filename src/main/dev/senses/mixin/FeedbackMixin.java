package dev.senses.mixin;

import dev.senses.Client;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="dev.isxander.controlify.impl.feedback.FeedbackEngine",remap=false)
abstract class FeedbackMixin {
    @Inject(method={"fire","hold"},at=@At("HEAD"),cancellable=true,require=0)
    private void senses$feedback(@Coerce Object event,Object params,@Coerce Object pos,CallbackInfo ci) {
        if (Client.suppress(event)) ci.cancel();
    }
}
