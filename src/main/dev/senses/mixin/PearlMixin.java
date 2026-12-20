package dev.senses.mixin;

import dev.senses.Client;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="net.minecraft.client.multiplayer.ClientPacketListener",remap=false)
abstract class PearlMixin {
    @Inject(method={
        "handleMovePlayer(Lnet/minecraft/network/protocol/game/ClientboundPlayerPositionPacket;)V",
        "m_5682_(Lnet/minecraft/network/protocol/game/ClientboundPlayerPositionPacket;)V"},
        at=@At("RETURN"),require=0)
    private void senses$relocation(CallbackInfo ci) {
        Client.relocated();
    }
}
