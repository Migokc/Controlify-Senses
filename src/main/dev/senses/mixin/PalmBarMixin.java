package dev.senses.mixin;

import com.pockyl.diegesis.api.client.StationView;
import dev.senses.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.pockyl.handson_letsdo.station.Swings;
import net.minecraft.nbt.CompoundTag;
import org.joml.Vector3f;

@Pseudo
@Mixin(targets="com.pockyl.handson_letsdo.client.PalmBarBehavior",remap=false)
abstract class PalmBarMixin {
    @Shadow @Final private Vector3f pointer,grabbed;
    @Shadow @Final private Swings swings;
    @Shadow private boolean stroking;
    @Shadow private float pourAge;
    @Shadow private boolean isPouring() { throw new AssertionError(); }
    @Shadow private static void rattle(StationView view,float volume) { throw new AssertionError(); }
    @Unique private final KitchenMotion senses$shake=new KitchenMotion();

    @Redirect(method="onEvent",at=@At(value="INVOKE",
            target="Lcom/pockyl/handson_letsdo/station/Swings;report(FF)Z"),require=0)
    private boolean senses$mouse(Swings detector,float x,float y) {
        return !Stations.gyroEnabled() && detector.report(x,y);
    }

    @Inject(method="letGo",at=@At("HEAD"),require=0)
    private void senses$drop(CallbackInfo ci) { senses$shake.reset(); }

    @Inject(method="frame",at=@At("HEAD"),require=0)
    private void senses$shakeBar(StationView view,float dt,CallbackInfo ci) {
        if (pourAge>=.2f && pourAge<.65f) Stations.stream(view,(pourAge-.2f)/.45f);
        if (!stroking || !Float.isFinite(grabbed.x) || !Stations.gyroEnabled() || !Stations.localStation(view)) {
            if (senses$shake.active()) swings.reset();
            senses$shake.reset();
            return;
        }
        if (!senses$shake.active()) {
            swings.reset();
            swings.report(grabbed.x,grabbed.y);
        }
        senses$shake.circle(Stations.gyro(view,dt,false),0,0,true);
        pointer.x=grabbed.x+senses$shake.x();
        pointer.y=grabbed.y+senses$shake.z();
        pointer.z=grabbed.z;
        if (swings.report(pointer.x,pointer.y) && !isPouring()) {
            view.sendAction("swing",new CompoundTag());
            rattle(view,.4f);
        }
    }

    @Inject(method="rattle",at=@At("HEAD"),require=0)
    private static void senses$rattle(StationView view,float volume,CallbackInfo ci) {
        if (volume>.3f) Stations.shake(view);
    }
}
