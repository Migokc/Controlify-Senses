package dev.senses.mixin;

import dev.senses.Client;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="net.minecraft.client.Minecraft", remap=false)
abstract class ClientMixin {
    @Inject(method={"handleKeybinds()V","m_91279_()V"},at=@At("HEAD"),require=0)
    private void senses$bow(CallbackInfo ci) { dev.senses.BowInput.sample(this); }

    @Inject(method={"tick()V","m_91398_()V"}, at=@At("RETURN"))
    private void senses$tick(CallbackInfo ci) { Client.tick(this); }

    @Inject(method="close()V", at=@At("HEAD"))
    private void senses$close(CallbackInfo ci) { Client.shutdown(); }
}
