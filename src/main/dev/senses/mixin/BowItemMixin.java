package dev.senses.mixin;

import dev.senses.BowDraw;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets="net.minecraft.world.item.BowItem",remap=false)
abstract class BowItemMixin {
    @ModifyVariable(method={"releaseUsing","m_5551_"},at=@At(value="STORE",ordinal=0),ordinal=0,require=1)
    private float senses$power(float original,ItemStack stack,Level world,LivingEntity shooter,int remaining) {
        return BowDraw.release(shooter,stack,original);
    }
}
