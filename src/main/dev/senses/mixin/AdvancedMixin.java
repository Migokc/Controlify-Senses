package dev.senses.mixin;

import dev.senses.Advanced;
import dev.isxander.yacl3.api.ConfigCategory;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="dev.isxander.controlify.gui.screen.ControllerConfigScreenFactory",remap=false)
abstract class AdvancedMixin {
    @Redirect(method="createAdvancedCategory",at=@At(value="INVOKE",
        target="Ldev/isxander/yacl3/api/ConfigCategory$Builder;build()Ldev/isxander/yacl3/api/ConfigCategory;"),require=0)
    private ConfigCategory senses$advanced(ConfigCategory.Builder builder) {
        Advanced.add(builder);
        return builder.build();
    }
}
