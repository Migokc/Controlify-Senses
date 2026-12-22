package dev.senses.mixin;

import dev.senses.Stations;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.pockyl.diegesis.api.client.StationView;

@Pseudo
@Mixin(targets="com.pockyl.handson_delight.client.BoardBehavior",remap=false)
abstract class BoardMixin {
    @Shadow private float chopAge;
    @Shadow private void chop(StationView view) { throw new AssertionError(); }
    @Shadow private java.util.Optional<?> tool(StationView view) { throw new AssertionError(); }
    @Unique private final Stations.Knife senses$knife=new Stations.Knife();
    @Unique private boolean senses$strike;

    // Only the native CUT branch reaches this point. Let other tools and tracked hands pass through.
    @Inject(method="chop",at=@At(value="INVOKE",target="Ljava/util/Optional;isEmpty()Z"),cancellable=true,require=0)
    private void senses$grip(StationView view,CallbackInfo ci) {
        if (senses$strike || Stations.gyro(view,.05f)==null) return;
        senses$knife.grip(!senses$knife.held());
        ci.cancel();
    }
    @Inject(method="onClose",at=@At("HEAD"),require=0)
    private void senses$drop(CallbackInfo ci) { senses$knife.grip(false); }

    @Inject(method="moveKnife",at=@At("HEAD"),require=0)
    private void senses$motion(StationView view,float dt,CallbackInfo ci) {
        if (!senses$knife.held() || !(dt>0) || dt>.15f) return;
        Stations.Point motion=tool(view).isPresent() ? Stations.gyro(view,dt) : null;
        if (motion==null) senses$knife.grip(false);
        else senses$knife.move(motion.y());
    }
    @ModifyArg(method="moveKnife",at=@At(value="INVOKE",target="Lcom/pockyl/diegesis/api/client/NodeView;moveTo(FFFF)V"),index=1,require=0)
    private float senses$height(float height) {
        return Float.isNaN(chopAge) ? senses$knife.height(height) : height;
    }
    @Inject(method="moveKnife",at=@At("RETURN"),require=0)
    private void senses$cut(StationView view,float dt,CallbackInfo ci) {
        if (senses$knife.strike(Float.isNaN(chopAge))) {
            senses$strike=true;
            try { chop(view); } finally { senses$strike=false; }
        }
    }
}
