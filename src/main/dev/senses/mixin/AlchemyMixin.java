package dev.senses.mixin;

import com.pockyl.diegesis.api.client.StationView;
import dev.senses.AlchemyRod;
import dev.senses.Stations;
import dev.vitral.diegesiscauldron.client.Juice;
import dev.vitral.diegesiscauldron.client.Stir;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="dev.vitral.diegesiscauldron.client.CauldronBehavior",remap=false)
abstract class AlchemyMixin implements AlchemyRod.Liquid {
    @Shadow private boolean holding;
    @Shadow private int lastAmount;
    @Shadow @Final private Stir stir;
    @Shadow abstract Juice juiceState();
    @Shadow static float[] viewRight() { throw new AssertionError(); }
    @Unique private final AlchemyRod senses$rod=new AlchemyRod();

    @Override public int senses$brewColor() {
        return lastAmount>0 ? juiceState().shownColor() & 0xffffff : -1;
    }

    // Let Alchemy own pickup, click-to-hold, release, automatic stirring and
    // server progress. Replace the manual target immediately before simulation.
    @Inject(method="frame0",at=@At(value="INVOKE",
        target="Ldev/vitral/diegesiscauldron/client/CauldronBehavior;juice(F)V"),require=0)
    private void senses$steer(StationView view,float dt,CallbackInfo ci) {
        if (!holding) { senses$rod.reset(); return; }
        senses$rod.begin(stir.tipX(),stir.tipZ());
        Stations.Motion motion=Stations.gyro(view,dt,true);
        if (motion==null) { senses$rod.reset(); return; }
        float[] right=viewRight();
        senses$rod.move(motion,right[0],right[1]);
        stir.hold(true,senses$rod.x(),senses$rod.z(),true);
    }

    @Inject(method="frame0",at=@At(value="INVOKE",shift=At.Shift.AFTER,
        target="Ldev/vitral/diegesiscauldron/client/CauldronBehavior;juice(F)V"),require=0)
    private void senses$swirl(StationView view,float dt,CallbackInfo ci) {
        if (holding && lastAmount>0 && dt>0 && dt<=.15f && Stations.localStation(view))
            senses$rod.feedback(view,stir.tipX(),stir.tipZ(),dt);
    }

    @Inject(method="onClose",at=@At("HEAD"),require=0)
    private void senses$dropRod(CallbackInfo ci) { senses$rod.reset(); }
}
