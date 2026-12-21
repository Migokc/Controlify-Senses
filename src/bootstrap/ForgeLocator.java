package dev.senses.bootstrap;

import java.nio.file.Path;
import java.util.List;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.moddiscovery.ModsFolderLocator;
import net.minecraftforge.forgespi.locating.IModLocator.ModFileOrException;

/** Register just the selected bundle, before Forge negotiates JarJar dependencies. */
public final class ForgeLocator extends ModsFolderLocator {
    @Override public String name() { return "Controlify Senses"; }

    @Override public List<ModFileOrException> scanMods() {
        String version=FMLLoader.versionInfo().mcVersion();
        Path selected=Bundle.select(FMLLoader.getGamePath(),"forge",version);
        // Forge 47 takes a varargs path, Forge 52 takes a single path.
        return List.of(version.equals("1.20.1") ? createMod(new Path[]{selected}) : createMod(selected));
    }
}
