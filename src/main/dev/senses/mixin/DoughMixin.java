package dev.senses.mixin;

import com.pockyl.diegesis.api.client.StationView;
import dev.senses.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import java.util.Optional;
import org.joml.Vector3f;

@Pseudo
@Mixin(targets="com.pockyl.handson_delight.client.DoughShapingBehavior",remap=false)
abstract class DoughMixin {
    @Shadow private float pinZ,rolled,pressing;
    @Shadow private boolean cutterInHand;
    @Shadow private boolean press(StationView view) { throw new AssertionError(); }
    @Shadow private int placeUnderCursor(StationView view) { throw new AssertionError(); }
    @Shadow private void putCutterDown(StationView view) { throw new AssertionError(); }
    @Unique private final KitchenMotion senses$pin=new KitchenMotion();
    @Unique private final BoardMotion senses$cutter=new BoardMotion();
    @Unique private float senses$before;

    @Inject(method={"takePin","takeCutter","reset"},at=@At("HEAD"),require=0)
    private void senses$reset(CallbackInfo ci) {
        senses$pin.reset();
        senses$cutter.reset();
    }

    @Redirect(method="movePin",at=@At(value="INVOKE",
            target="Lcom/pockyl/diegesis/api/client/StationView;cursorOn(F)Ljava/util/Optional;"),require=0)
    private Optional<Vector3f> senses$roll(StationView view,float height,StationView station,float dt) {
        senses$before=rolled;
        if (!Stations.gyroEnabled()) {
            senses$pin.reset();
            return view.cursorOn(height);
        }
        float z=senses$pin.roll(Stations.gyro(view,dt,false),9.27f+pinZ,1,14.5f);
        return Optional.of(new Vector3f(7,height,z));
    }

    @Inject(method="movePin",at=@At("RETURN"),require=0)
    private void senses$texture(StationView view,float dt,CallbackInfo ci) {
        Stations.rolling(view,rolled-senses$before,dt);
    }

    @Inject(method="moveCutter",at=@At("RETURN"),require=0)
    private void senses$cut(StationView view,float dt,CallbackInfo ci) {
        if (cutterInHand && senses$cutter.update(this,"CUT",Stations.gyro(view,dt,false),pressing<0)
                && placeUnderCursor(view)>=0) press(view);
    }

    @Redirect(method="cutterStroke",at=@At(value="INVOKE",
            target="Lcom/pockyl/handson_delight/client/DoughShapingBehavior;press(Lcom/pockyl/diegesis/api/client/StationView;)Z"),require=0)
    private boolean senses$release(@Coerce Object self,StationView view) {
        if (!Stations.gyroEnabled()) return press(view);
        putCutterDown(view);
        return false;
    }

    @Inject(method="press",at=@At(value="FIELD",opcode=181,
            target="Lcom/pockyl/handson_delight/client/DoughShapingBehavior;pressed:I"),require=0)
    private void senses$cutThrough(StationView view,CallbackInfoReturnable<Boolean> ci) {
        Stations.contact(view,118,68);
    }
}
