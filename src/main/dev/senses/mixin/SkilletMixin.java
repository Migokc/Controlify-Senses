package dev.senses.mixin;

import com.pockyl.diegesis.api.client.StationView;
import dev.senses.SkilletMotion;
import dev.senses.Stations;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.pockyl.handson_delight.client.SkilletBehavior",remap=false)
abstract class SkilletMixin {
    @Shadow private float pressedAt;
    @Shadow private boolean tossedThisPress;
    @Shadow private boolean toss(StationView view,float strength) { throw new AssertionError(); }
    @Shadow private boolean tossing() { throw new AssertionError(); }
    @Unique private final SkilletMotion senses$pan=new SkilletMotion();

    // Keep handle pickup, ingredient placement and retrieval. Block both the food
    // click and the handle's drag/tap shortcuts while gesture controls are enabled.
    @Redirect(method={"onEvent","stroked"},at=@At(value="INVOKE",
        target="Lcom/pockyl/handson_delight/client/SkilletBehavior;toss(Lcom/pockyl/diegesis/api/client/StationView;F)Z"),require=0)
    private boolean senses$manualToss(@Coerce Object skillet,StationView view,float strength) {
        return !Stations.gyroEnabled() && toss(view,strength);
    }

    // Only an accepted local toss arms the hit. Remote animation events call tossed() directly.
    @Inject(method="toss",at=@At("RETURN"),require=0)
    private void senses$takeoff(StationView view,float strength,CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValueZ()) Stations.skilletToss(view);
    }

    // Hands-On Delight schedules the landing sound and splatter according to toss strength.
    @Inject(method="lambda$tossed$38",at=@At("HEAD"),require=0)
    private void senses$impact(StationView view,CallbackInfo ci) { Stations.skilletLand(view); }

    @Inject(method="frame",at=@At("RETURN"),require=0)
    private void senses$swing(StationView view,float dt,CallbackInfo ci) {
        if (!tossing()) Stations.skilletSettled(view);
        if (Float.isNaN(pressedAt) || !Stations.gyroEnabled()) {
            senses$pan.returnFrame(dt);
            return;
        }
        float strength=senses$pan.frame(view,dt);
        // Mark the press handled so release cannot toss again. The native
        // cooldown still applies to each new gyro flick on the same grip.
        if (strength>=0 && toss(view,strength)) tossedThisPress=true;
        senses$pan.draw();
    }

    @Inject(method="stroked",at=@At("RETURN"),require=0)
    private void senses$letGo(CallbackInfo ci) {
        if (Float.isNaN(pressedAt)) senses$pan.release();
    }

    @Inject(method="onClose",at=@At("HEAD"),require=0)
    private void senses$closePan(StationView view,CallbackInfo ci) {
        Stations.skilletClosed(view);
        senses$pan.close();
    }
}
