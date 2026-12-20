// SPDX-License-Identifier: LGPL-3.0-or-later
package dev.isxander.yacl3.platform;

import dev.isxander.yacl3.gui.image.YACLImageReloadListener;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("yet_another_config_lib_v3")
public final class PlatformEntrypoint {
    public PlatformEntrypoint(FMLJavaModLoadingContext context) {
        YACLConfig.HANDLER.load();
        context.getModEventBus().addListener((RegisterClientReloadListenersEvent event) ->
            event.registerReloadListener(new YACLImageReloadListener()));
    }
}
