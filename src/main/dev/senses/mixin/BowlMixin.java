package dev.senses.mixin;

import com.pockyl.diegesis.api.client.StationView;
import dev.senses.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import java.util.Optional;
import org.joml.Vector3f;

@Pseudo
@Mixin(targets="com.pockyl.handson_delight.client.BowlBehavior",remap=false)
abstract class BowlMixin {
    @Shadow private boolean stroking;
    @Shadow private float tipX,tipZ;
    @Unique private final KitchenMotion senses$spoon=new KitchenMotion();
    @Unique private float senses$x,senses$z;

    @Inject(method="spoon",at=@At("HEAD"),require=0)
    private void senses$before(StationView view,float dt,CallbackInfo ci) {
        senses$x=tipX; senses$z=tipZ;
        if (!stroking || !Stations.gyroEnabled()) senses$spoon.reset();
    }

    @Redirect(method="spoon",at=@At(value="INVOKE",
            target="Lcom/pockyl/diegesis/api/client/StationView;cursorOn(F)Ljava/util/Optional;"),require=0)
    private Optional<Vector3f> senses$spoonTarget(StationView view,float height,StationView station,float dt) {
        if (!stroking || !Stations.gyroEnabled()) return view.cursorOn(height);
        senses$spoon.circle(Stations.gyro(view,dt,true),tipX,tipZ,false);
        return Optional.of(new Vector3f(8+senses$spoon.x(),height,8+senses$spoon.z()));
    }

    @Inject(method="spoon",at=@At("RETURN"),require=0)
    private void senses$stir(StationView view,float dt,CallbackInfo ci) {
        if (stroking && Stations.localStation(view))
            Stations.stir(view,(float)Math.hypot(tipX-senses$x,tipZ-senses$z),dt,true);
    }
}
