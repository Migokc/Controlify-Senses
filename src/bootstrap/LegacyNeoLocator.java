package dev.senses.bootstrap;

import java.nio.file.Path;
import java.util.stream.Stream;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.moddiscovery.ModsFolderLocator;

/** NeoForge 20.4 still uses the older locator SPI. */
public final class LegacyNeoLocator extends ModsFolderLocator {
    @Override public String name() { return "Controlify Senses"; }

    @Override public Stream<Path> scanCandidates() {
        return Stream.of(Bundle.select(FMLLoader.getGamePath(),"neoforge",FMLLoader.versionInfo().mcVersion()));
    }
}
