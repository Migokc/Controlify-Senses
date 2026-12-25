package dev.senses.mixin;

import dev.senses.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets="com.pockyl.handson_vanilla.client.hands.FrameHands",remap=false)
abstract class FrameHandsMixin {
    @Inject(method="play",at=@At("HEAD"),require=0)
    private static void senses$touch(@Coerce Object entity,@Coerce Object motion,CallbackInfo ci) {
        Stations.touch(motion);
    }
}
