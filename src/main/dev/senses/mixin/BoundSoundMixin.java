package dev.senses.mixin;

import dev.senses.LocalSounds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="net.minecraft.client.resources.sounds.EntityBoundSoundInstance",remap=false)
abstract class BoundSoundMixin implements LocalSounds.Bound {
    @Unique private Object senses$owner;

    @Inject(method="<init>(Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFLnet/minecraft/world/entity/Entity;J)V",
            at=@At("RETURN"),require=0)
    private void senses$bind(@Coerce Object sound, @Coerce Object source, float volume, float pitch,
                             @Coerce Object entity, long seed, CallbackInfo ci) {
        senses$owner=entity;
    }

    public Object senses$soundOwner() { return senses$owner; }
}
