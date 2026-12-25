package dev.senses.mixin;

import com.pockyl.diegesis.api.client.StationView;
import dev.senses.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets={"com.pockyl.handson_delight.client.MeltingPotBehavior",
        "com.pockyl.handson_delight.client.EdVatBehavior"},remap=false)
abstract class LiquidMixin {
    @Shadow(remap=false) private float bubbles;
    @Unique private float senses$before;

    @Inject(method="frame",at=@At("HEAD"),require=0)
    private void senses$start(StationView view,float dt,CallbackInfo ci) { senses$before=bubbles; }

    @Inject(method="frame",at=@At("RETURN"),require=0)
    private void senses$bubble(StationView view,float dt,CallbackInfo ci) {
        if (bubbles<senses$before && dt>0 && dt<.2f) Stations.contact(view,158,34);
    }
}
