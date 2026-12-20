package dev.senses.mixin;

import dev.senses.Fishing;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.pockyl.handson_fishing.client.tackle.WaterCues",remap=false)
abstract class FishingMixin {
    @Inject(method="onEvent(Lcom/pockyl/handson_fishing/tackle/TackleEntity;B)V",at=@At("HEAD"),require=0)
    private static void senses$fishing(@Coerce Object tackle,byte event,CallbackInfo ci) {
        Fishing.waterEvent(tackle,event);
    }
}
