package dev.senses.mixin;

import dev.senses.BowInput;
import dev.senses.Client;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="net.minecraft.client.multiplayer.MultiPlayerGameMode",remap=false)
abstract class BowReleaseMixin {
    @Inject(method={"releaseUsingItem(Lnet/minecraft/world/entity/player/Player;)V","m_105277_(Lnet/minecraft/world/entity/player/Player;)V"},at=@At("HEAD"),require=0)
    private void senses$release(@Coerce Object player,CallbackInfo ci) {
        Client.SOUNDS.use();
        BowInput.release(player);
    }
}
