"""Compile against the small union of the supported FML discovery signatures.
Only dev/senses/bootstrap classes are included in the distribution.
"""
from pathlib import Path
import subprocess


def compile_locators(work):
    sources = list(Path('src/bootstrap').glob('*.java'))

    def stub(package, name, body):
        path = work / package.replace('.', '/') / (name + '.java')
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(f'package {package}; import java.nio.file.Path; import java.util.*; public {body}')
        sources.append(path)

    for prefix, spi in [('net.minecraftforge', 'forgespi'), ('net.neoforged', 'neoforgespi')]:
        loading = prefix + '.fml.loading'
        locating = prefix + '.' + spi + '.locating'
        stub(loading, 'VersionInfo', 'record VersionInfo(String mcVersion) {}')
        stub(loading, 'FMLLoader', '''class FMLLoader {
            public static native Path getGamePath();
            public static native VersionInfo versionInfo();
        }''')
        stub(locating, 'IModLocator', '''interface IModLocator {
            record ModFileOrException() {}
            List<ModFileOrException> scanMods();
            String name();
        }''')
        stub(loading + '.moddiscovery', 'ModsFolderLocator', f'''class ModsFolderLocator implements {locating}.IModLocator {{
            public native String name();
            public native java.util.stream.Stream<Path> scanCandidates();
            public native List<ModFileOrException> scanMods();
            protected native ModFileOrException createMod(Path path);
            protected native ModFileOrException createMod(Path... paths);
        }}''')

    neo = 'net.neoforged.neoforgespi'
    api = neo + '.locating'
    stub(neo, 'ILaunchContext', '''interface ILaunchContext {
        Path gameDirectory();
        net.neoforged.fml.loading.VersionInfo getVersions();
    }''')
    stub(api, 'IModFileCandidateLocator', '''interface IModFileCandidateLocator {
        void findCandidates(net.neoforged.neoforgespi.ILaunchContext context, IDiscoveryPipeline pipeline);
    }''')
    stub(api, 'IDiscoveryPipeline', '''interface IDiscoveryPipeline {
        Optional<?> addPath(Path file, ModFileDiscoveryAttributes attrs, IncompatibleFileReporting report);
    }''')
    stub(api, 'ModFileDiscoveryAttributes', 'class ModFileDiscoveryAttributes { public static ModFileDiscoveryAttributes DEFAULT; }')
    stub(api, 'IncompatibleFileReporting', 'enum IncompatibleFileReporting { ERROR }')
    subprocess.run(['javac', '-proc:none', '--release', '17', '-d', work, *sources], check=True)
