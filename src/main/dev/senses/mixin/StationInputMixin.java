package dev.senses.mixin;

import dev.senses.Stations;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.pockyl.diegesis.impl.client.focus.FocusInput",remap=false)
abstract class StationInputMixin {
    @Inject(method="mouseMoved(DDI)V",at=@At("RETURN"),require=0)
    private void senses$slot(CallbackInfo ci) { Stations.inventoryHover(this); }

    @Inject(method="press(DDIZI)V",at=@At("HEAD"),require=0)
    private void senses$press(double x,double y,int button,boolean shift,int slot,CallbackInfo ci) {
        if (button==0) Stations.press(true);
    }

    @Inject(method="release(DDII)V",at=@At("HEAD"),require=0)
    private void senses$release(double x,double y,int button,int slot,CallbackInfo ci) {
        if (button==0) Stations.press(false);
    }
}
