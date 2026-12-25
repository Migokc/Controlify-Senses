package dev.senses.mixin;

import dev.senses.Stations;
import dev.senses.BoardMotion;
import com.pockyl.handson_delight.client.ToolStroke;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.pockyl.diegesis.api.client.StationView;
import net.minecraft.world.item.Item;

@Pseudo
@Mixin(targets="com.pockyl.handson_delight.client.BoardBehavior",remap=false)
abstract class BoardMixin {
    @Shadow private float chopAge;
    @Shadow private float strokeAge;
    @Shadow private int strokeMark;
    @Shadow private Item knife;
    @Shadow private Item shownTool;
    @Shadow private ToolStroke stroke;
    @Shadow private void chop(StationView view) { throw new AssertionError(); }
    @Unique private final BoardMotion senses$motion=new BoardMotion();
    @Unique private Item senses$visible;

    // The board assigns strokeMark only when it starts a real tool animation.
    // Ignore misses, hidden tools and clicks during an existing stroke.
    @Inject(method="startStroke",at=@At(value="FIELD",opcode=181,shift=At.Shift.AFTER,
        target="Lcom/pockyl/handson_delight/client/BoardBehavior;strokeMark:I"),require=0)
    private void senses$bark(StationView view,java.util.Optional<?> over,CallbackInfo ci) {
        if (strokeMark>=0 && stroke.name().equals("STRIP")) Stations.strip(view);
    }

    // Only intercept tool strokes. Keep the native handlers for placing, taking and assembling.
    @Redirect(method={"onEvent","onItemClick"},at=@At(value="INVOKE",
        target="Lcom/pockyl/handson_delight/client/BoardBehavior;chop(Lcom/pockyl/diegesis/api/client/StationView;)V"),require=0)
    private void senses$manualStroke(@Coerce Object board,StationView view) {
        if (!Stations.gyroEnabled()) chop(view);
    }

    @Inject(method="onClose",at=@At("HEAD"),require=0)
    private void senses$drop(CallbackInfo ci) { senses$visible=null; senses$motion.reset(); }

    // moveKnife delegates other strokes to moveTool. Both return before positioning
    // a hidden tool, and the tracked-hand path bypasses both positioning calls.
    @Inject(method="moveKnife",at=@At("HEAD"),require=0)
    private void senses$begin(CallbackInfo ci) { senses$visible=null; }

    @ModifyArg(method="moveKnife",at=@At(value="INVOKE",target="Lcom/pockyl/diegesis/api/client/NodeView;moveTo(FFFF)V"),index=1,require=0)
    private float senses$knifeHeight(float height) {
        senses$visible=knife;
        return Float.isNaN(chopAge) ? senses$motion.height(knife,height) : height;
    }

    // Offset the tool pivot once. Keep the item's local pose and recipe animation intact.
    @ModifyArg(method="moveTool",at=@At(value="INVOKE",target="Lcom/pockyl/diegesis/api/client/NodeView;moveTo(FFFF)V",ordinal=0),index=1,require=0)
    private float senses$toolHeight(float height) {
        senses$visible=shownTool;
        return Float.isNaN(strokeAge) ? senses$motion.height(shownTool,height) : height;
    }

    @Inject(method="moveKnife",at=@At("RETURN"),require=0)
    private void senses$cut(StationView view,float dt,CallbackInfo ci) {
        if (senses$visible!=null && dt==0) return;
        Stations.Motion delta=senses$visible==null ? null : Stations.gyro(view,dt,false);
        if (senses$motion.update(senses$visible,stroke.name(),delta,Float.isNaN(chopAge) && Float.isNaN(strokeAge)))
            chop(view);
    }
}
