package dev.senses.mixin;

import dev.senses.Stations;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets="com.pockyl.diegesis.impl.client.ClientStation",remap=false)
abstract class StationMixin {
    @ModifyArg(method="playSound(Lnet/minecraft/sounds/SoundEvent;Ljava/lang/String;FF)V",at=@At(value="INVOKE",
            target="Lnet/minecraft/client/sounds/SoundManager;m_120367_(Lnet/minecraft/client/resources/sounds/SoundInstance;)V"),index=0,require=0)
    private net.minecraft.client.resources.sounds.SoundInstance senses$clipLegacy(net.minecraft.client.resources.sounds.SoundInstance sound) {
        Stations.markSound(this,sound); return sound;
    }
    @ModifyArg(method="playSound(Lnet/minecraft/sounds/SoundEvent;Ljava/lang/String;FF)V",at=@At(value="INVOKE",
            target="Lnet/minecraft/client/sounds/SoundManager;play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V"),index=0,require=0)
    private net.minecraft.client.resources.sounds.SoundInstance senses$clip(net.minecraft.client.resources.sounds.SoundInstance sound) {
        Stations.markSound(this,sound); return sound;
    }
    @ModifyArg(method="playSound(Lnet/minecraft/sounds/SoundEvent;Ljava/lang/String;FF)V",at=@At(value="INVOKE",
            target="Lnet/minecraft/client/sounds/SoundManager;play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;"),index=0,require=0)
    private net.minecraft.client.resources.sounds.SoundInstance senses$clipModern(net.minecraft.client.resources.sounds.SoundInstance sound) {
        Stations.markSound(this,sound); return sound;
    }

    @Inject(method="isPointerHeld()Z",at=@At("RETURN"),cancellable=true,require=0)
    private void senses$held(CallbackInfoReturnable<Boolean> ci) {
        if (!ci.getReturnValueZ() && Stations.held(this)) ci.setReturnValue(true);
    }

    @Inject(method="perform(Lcom/pockyl/diegesis/impl/action/StationAction;)Z",at=@At("RETURN"),require=0)
    private void senses$performed(@Coerce Object action,CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValueZ()) Stations.feedback(this,action,action.getClass().getSimpleName());
    }

    @Inject(method="playSound(Lnet/minecraft/sounds/SoundEvent;Ljava/lang/String;FF)V",at=@At("TAIL"),require=0)
    private void senses$stationSound(@Coerce Object sound,String node,float volume,float pitch,CallbackInfo ci) {
        if (volume>0) Stations.feedback(this,sound,"Sound");
    }
}
