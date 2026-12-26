package dev.senses.mixin;

import dev.senses.TriggerGate;
import java.util.function.DoubleSupplier;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="dev.isxander.controlify.impl.input.pipeline.InputDomainExpansionStage",remap=false)
abstract class ModernTriggerMixin {
    private static final String EVENT="onEvent(Ldev/isxander/controlify/impl/input/signal/PhysicalSignal;Ldev/isxander/controlify/api/utils/event/EventSink;)V";
    private static final String READ="Ljava/util/function/DoubleSupplier;getAsDouble()D";

    @Redirect(method=EVENT,at=@At(value="INVOKE",target=READ,ordinal=0),require=0)
    private double senses$press(DoubleSupplier original,@Coerce Object event,@Coerce Object sink) {
        return TriggerGate.threshold(this,event,true,original.getAsDouble());
    }

    @Redirect(method=EVENT,at=@At(value="INVOKE",target=READ,ordinal=1),require=0)
    private double senses$release(DoubleSupplier original,@Coerce Object event,@Coerce Object sink) {
        return TriggerGate.threshold(this,event,false,original.getAsDouble());
    }
}
