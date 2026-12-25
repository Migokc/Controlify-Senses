package dev.senses.mixin;

import dev.senses.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets="com.pockyl.handson_vanilla.client.petting.PetGesture",remap=false)
abstract class PetGestureMixin {
    @Shadow abstract boolean touched();
    @Shadow abstract float strokes(float now);
    @Shadow abstract float contact(float now);

    @Inject(method="tick",at=@At("RETURN"),require=0)
    private void senses$stroke(float now,CallbackInfo ci) {
        if (touched()) Stations.pet(strokes(now),contact(now));
    }
}
