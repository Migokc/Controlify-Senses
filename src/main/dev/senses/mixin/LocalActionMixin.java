package dev.senses.mixin;

import dev.senses.Client;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(targets="net.minecraft.client.multiplayer.MultiPlayerGameMode",remap=false)
abstract class LocalActionMixin {
    @Inject(method={"attack","m_105223_"},at=@At("HEAD"),require=0)
    private void senses$attack(CallbackInfo ci) { Client.SOUNDS.attack(); }

    @Inject(method={"useItem","m_233721_","useItemOn","m_233732_"},at=@At("HEAD"),require=0)
    private void senses$use(CallbackInfoReturnable<?> ci) { Client.SOUNDS.use(); }
}
