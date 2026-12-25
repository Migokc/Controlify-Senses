package dev.senses.mixin;

import com.pockyl.diegesis.api.client.StationView;
import dev.senses.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import java.util.Optional;
import org.joml.Vector3f;

@Pseudo
@Mixin(targets="com.pockyl.handson_delight.client.BakingMatBehavior",remap=false)
abstract class BakingMatMixin {
    @Shadow private boolean held;
    @Shadow private static boolean mouseDown() { throw new AssertionError(); }
    @Shadow private float pinZ,progress;
    @Unique private final KitchenMotion senses$pin=new KitchenMotion();
    @Unique private float senses$before;

    @Redirect(method="pin",at=@At(value="INVOKE",
            target="Lcom/pockyl/handson_delight/client/BakingMatBehavior;mouseDown()Z"),require=0)
    private boolean senses$held(StationView view,float dt) {
        return mouseDown() || Stations.held(view);
    }

    @Inject(method="pin",at=@At("HEAD"),require=0)
    private void senses$start(StationView view,float dt,CallbackInfo ci) {
        senses$before=progress;
        if (!held || !Stations.gyroEnabled()) senses$pin.reset();
    }

    @Redirect(method="pin",at=@At(value="INVOKE",
            target="Lcom/pockyl/diegesis/api/client/StationView;cursorOn(F)Ljava/util/Optional;"),require=0)
    private Optional<Vector3f> senses$roll(StationView view,float height,StationView station,float dt) {
        if (!held || !Stations.gyroEnabled()) return view.cursorOn(height);
        return Optional.of(new Vector3f(8,height,senses$pin.roll(Stations.gyro(view,dt,false),pinZ,2,14)));
    }

    @Inject(method="goOver",at=@At("HEAD"),cancellable=true,require=0)
    private void senses$manual(boolean all,CallbackInfo ci) {
        if (Stations.gyroEnabled()) ci.cancel();
    }

    @Inject(method="pin",at=@At("RETURN"),require=0)
    private void senses$texture(StationView view,float dt,CallbackInfo ci) {
        if (held) Stations.rolling(view,progress-senses$before,dt);
    }
}
