package dev.senses.mixin;

import dev.senses.BowInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="net.minecraft.world.entity.LivingEntity",remap=false)
abstract class BowDisplayMixin {
    @Inject(method={"getUseItemRemainingTicks()I","m_21212_()I"},at=@At("RETURN"),cancellable=true,require=0)
    private void senses$draw(CallbackInfoReturnable<Integer> ci) {
        int actual=ci.getReturnValueI(), ticks=BowInput.remaining(this,actual);
        if (ticks!=actual) ci.setReturnValue(ticks);
    }
}
