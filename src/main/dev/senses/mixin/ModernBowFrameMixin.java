package dev.senses.mixin;

import dev.senses.BowInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer",remap=false)
abstract class ModernBowFrameMixin {
    // The 26.3 renderer adds a hand render state before the partial tick.
    @ModifyVariable(method="submitArmWithItem",
            slice=@Slice(from=@At(value="CONSTANT",args="floatValue=35.3",ordinal=0),
                         to=@At(value="CONSTANT",args="floatValue=20.0",ordinal=0)),
            at=@At("LOAD"),index=3,argsOnly=true,require=0,allow=1)
    private float senses$bowFrame(float partial) { return BowInput.frame(partial); }
}
