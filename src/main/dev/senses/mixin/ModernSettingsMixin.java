package dev.senses.mixin;

import dev.senses.Advanced;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="dev.isxander.controlify.impl.gui.screen.ControllerConfigScreenFactory",remap=false)
abstract class ModernSettingsMixin {
    @Redirect(method="generateConfigScreen0",at=@At(value="INVOKE",
        target="Ldev/isxander/yacl3/api/YetAnotherConfigLib$Builder;build()Ldev/isxander/yacl3/api/YetAnotherConfigLib;"),require=0)
    private YetAnotherConfigLib senses$modern(YetAnotherConfigLib.Builder builder) {
        Advanced.tab(builder);
        return builder.build();
    }
}
