package dev.senses.mixin;

import dev.senses.Audio;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.sonicether.soundphysics.SoundPhysics", remap=false)
abstract class PhysicsMixin {
    @Inject(method="setEnvironment(IFFFFFFFFFF)V", at=@At("RETURN"), require=0)
    private static void senses$room(int id, float a, float b, float c, float d,
            float ca, float cb, float cc, float cd, float cutoff, float direct, CallbackInfo ci) {
        Audio.environment(id, a, b, c, d, cutoff, direct);
    }
}
