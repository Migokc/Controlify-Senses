package dev.senses.bootstrap;

import java.nio.file.Path;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforgespi.ILaunchContext;
import net.neoforged.neoforgespi.locating.*;

/** NeoForge 20.6 and later discover candidates before the JarJar resolver runs. */
public final class NeoLocator implements IModFileCandidateLocator {
    @Override public void findCandidates(ILaunchContext context, IDiscoveryPipeline pipeline) {
        String version;
        Path game;
        try {
            version=FMLLoader.versionInfo().mcVersion();
            game=FMLLoader.getGamePath();
        } catch (NoSuchMethodError modern) {
            // FancyModLoader 10 supplies these through the launch context.
            version=context.getVersions().mcVersion();
            game=context.gameDirectory();
        }
        Path selected=Bundle.select(game,"neoforge",version);
        pipeline.addPath(selected,ModFileDiscoveryAttributes.DEFAULT,IncompatibleFileReporting.ERROR);
    }
}
