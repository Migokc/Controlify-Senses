package dev.senses.mixin;

import dev.senses.BowInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="net.minecraft.client.KeyMapping",remap=false)
abstract class BowKeyMixin {
    @Inject(method={"isDown()Z","m_90857_()Z"},at=@At("RETURN"),cancellable=true,require=0)
    private void senses$use(CallbackInfoReturnable<Boolean> ci) {
        if (!ci.getReturnValueZ() && BowInput.held(this)) ci.setReturnValue(true);
    }
}
