// SPDX-License-Identifier: LGPL-3.0-or-later
// Retain the upstream internal class name to preserve links from PlatformClientUtil.
package dev.isxander.controlify.platform.client.neoforge;

import dev.isxander.controlify.ControlifyBootstrap;
import dev.isxander.controlify.platform.client.*;
import dev.isxander.controlify.platform.client.events.*;
import dev.isxander.controlify.platform.client.resource.ControlifyReloadListener;
import dev.isxander.controlify.platform.neoforge.VanillaKeyMappingHolder;
import java.util.*;
import java.util.function.Function;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.*;
import net.minecraftforge.client.event.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.event.GameShuttingDownEvent;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.ModList;

public final class NeoforgePlatformClientImpl implements PlatformClientUtilImpl {
    public void registerClientTickStarted(TickEvent callback) {
        MinecraftForge.EVENT_BUS.addListener((ClientTickEvent.Pre e) -> callback.onTick(Minecraft.getInstance()));
    }
    public void registerClientTickEnded(TickEvent callback) {
        MinecraftForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> callback.onTick(Minecraft.getInstance()));
    }
    public void registerClientStopping(LifecycleEvent callback) {
        MinecraftForge.EVENT_BUS.addListener((GameShuttingDownEvent e) -> callback.onLifecycle(Minecraft.getInstance()));
    }
    public void registerClientDisconnected(DisconnectedEvent callback) {
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> callback.onDisconnected(Minecraft.getInstance()));
    }
    public void registerAssetReloadListener(ControlifyReloadListener listener) {
        ControlifyBootstrap.modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener(listener));
    }
    public void registerBuiltinResourcePack(ResourceLocation id, Component name) {
        ControlifyBootstrap.modBus.addListener((AddPackFindersEvent event) -> {
            if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
            var file = ModList.get().getModFileById(id.getNamespace()).getFile();
            var path = file.findResource("resourcepacks", id.getPath());
            event.addRepositorySource(accept -> {
                var location = new PackLocationInfo(id.toString(), name, PackSource.BUILT_IN, Optional.empty());
                var pack = Pack.readMetaAndCreate(location, new PathPackResources.PathResourcesSupplier(path),
                        PackType.CLIENT_RESOURCES, new PackSelectionConfig(false, Pack.Position.TOP, false));
                if (pack != null) accept.accept(pack);
            });
        });
    }
    public void addHudLayer(ResourceLocation id, HudRenderLayer layer) {
        ControlifyBootstrap.modBus.addListener((AddGuiOverlayLayersEvent e) -> e.getLayeredDraw().add(id, layer::render));
    }
    public void registerPostScreenRender(ScreenRenderEvent callback) {
        MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Render.Post e) ->
            callback.onRender(e.getScreen(), e.getGuiGraphics(), e.getMouseX(), e.getMouseY(), e.getPartialTick()));
    }
    private Collection<KeyMapping> modded;
    public Collection<KeyMapping> getModdedKeyMappings() {
        if (modded == null) {
            Options options = Minecraft.getInstance().options;
            var vanilla = Arrays.asList(((VanillaKeyMappingHolder) options).controlify$getVanillaKeys());
            modded = Arrays.stream(options.keyMappings).filter(key -> !vanilla.contains(key)).toList();
        }
        return modded;
    }
    // The 3.0.1 LTS NeoForge client doesn't implement the optional server handshake.
    public <I,O> void setupClientsideHandshake(ResourceLocation id, StreamCodec<FriendlyByteBuf,I> client,
            StreamCodec<FriendlyByteBuf,O> server, Function<I,O> handler) {}
    public CreativeTabHelper createCreativeTabHelper(CreativeModeInventoryScreen screen) {
        return new NeoforgeCreativeTabHelper(screen);
    }
}
