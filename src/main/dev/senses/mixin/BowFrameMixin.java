package dev.senses.mixin;

import dev.senses.BowInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="net.minecraft.client.renderer.ItemInHandRenderer",remap=false)
abstract class BowFrameMixin {
    // Restrict interpolation to the bow pose, between its 35.3 degree
    // rotation and the division by 20. Leave arm swing and other items alone.
    @ModifyVariable(method={"renderArmWithItem","m_109371_","submitArmWithItem"},
            slice=@Slice(from=@At(value="CONSTANT",args="floatValue=35.3",ordinal=0),
                         to=@At(value="CONSTANT",args="floatValue=20.0",ordinal=0)),
            at=@At("LOAD"),index=2,argsOnly=true,require=0,allow=1)
    private float senses$bowFrame(float partial) { return BowInput.frame(partial); }
}
