// SPDX-License-Identifier: LGPL-3.0-or-later
package dev.isxander.controlify;

import dev.isxander.controlify.gui.screen.ModConfigOpenerScreen;
import dev.isxander.controlify.server.ControlifyServer;
import net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import java.util.function.Supplier;

@Mod("controlify")
public final class ControlifyBootstrap {
    public static IEventBus modBus;

    public ControlifyBootstrap(FMLJavaModLoadingContext context) {
        modBus = context.getModEventBus();
        ControlifyServer.getInstance().onInitialize();
        context.registerExtensionPoint(ConfigScreenFactory.class,
                () -> new ConfigScreenFactory(parent -> new ModConfigOpenerScreen(parent)));
        Controlify.instance().preInitialiseControlify();
    }

    public static <T> Supplier<T> register(Registry<T> registry, ResourceLocation id, Supplier<? extends T> factory) {
        DeferredRegister<T> entries = DeferredRegister.create(registry.key(), id.getNamespace());
        Supplier<T> result = entries.<T>register(id.getPath(), factory);
        entries.register(modBus);
        return result;
    }
}
