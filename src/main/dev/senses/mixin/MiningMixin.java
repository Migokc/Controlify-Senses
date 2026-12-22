package dev.senses.mixin;

import dev.senses.Mining;
import dev.senses.Client;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="net.minecraft.client.multiplayer.MultiPlayerGameMode", remap=false)
abstract class MiningMixin {
    @Inject(method={"destroyBlock","m_105267_"},at=@At("HEAD"),require=0)
    private void senses$blockSound(@Coerce Object pos, CallbackInfoReturnable<Boolean> ci) {
        Client.SOUNDS.block(pos);
    }

    // Only the damage calculation counts. A successful return can also mean a break cooldown.
    @Inject(method={"continueDestroyBlock", "m_105283_"}, at={
        @At(value="INVOKE", target="Lnet/minecraft/world/level/block/state/BlockState;getDestroyProgress(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"),
        @At(value="INVOKE", target="Lnet/minecraft/world/level/block/state/BlockState;m_60625_(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F")
    }, require=0)
    private void senses$miningStep(@Coerce Object pos, @Coerce Object direction, CallbackInfoReturnable<Boolean> ci) {
        Mining.step(pos);
        Client.SOUNDS.block(pos);
    }
}
