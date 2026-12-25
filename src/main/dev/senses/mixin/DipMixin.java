package dev.senses.mixin;

import com.pockyl.diegesis.api.client.StationView;
import dev.senses.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets="com.pockyl.handson_delight.client.KitchenMotions$Dip",remap=false)
abstract class DipMixin {
    @Inject(method="frame",at=@At(value="FIELD",opcode=181,
            target="Lcom/pockyl/handson_delight/client/KitchenMotions$Dip;dipped:Z"),require=0)
    private void senses$dip(StationView view,float dt,CallbackInfoReturnable<Boolean> ci) {
        Stations.contact(view,78,105);
    }
}
