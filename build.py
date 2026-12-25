"""Small multi-loader build. Only annotations and JNA are compile dependencies."""
from pathlib import Path
from hashlib import sha256
from urllib.request import Request, urlopen
from zipfile import ZipFile, ZIP_DEFLATED
import json, os, subprocess, sys, tempfile
from packs import adapter_jar, package, release_dir

ROOT = Path(__file__).resolve().parent
os.chdir(ROOT)
CACHE = Path('.work')
OUT = Path('dist')
VERSION = '0.5.7'
PROJECT_NOTICES = ('META-INF/NOTICE.md', 'META-INF/LGPL-3.0.txt', 'META-INF/GPL-3.0.txt')
INPUTS = {
    'opus.zip': ('https://repo.maven.apache.org/maven2/org/lwjgl/lwjgl-opus/3.4.3/lwjgl-opus-3.4.3-natives-windows.jar', 'fc0e9d025c768912326799f0c3735cfd17ee0626507dbbb0e72bb6131e2baecc'),
    'guava.jar': ('https://repo.maven.apache.org/maven2/com/google/guava/guava/32.1.2-jre/guava-32.1.2-jre.jar', 'bc65dea7cfd9e4dacf8419d8af0e741655857d27885bb35d943d7187fc3a8fce'),
    'annotations.jar': ('https://repo.maven.apache.org/maven2/org/jetbrains/annotations/24.1.0/annotations-24.1.0.jar', '27a770dc7ce50500918bb8c3c0660c98290630ec796b5e3cf6b90f403b3033c6'),
    'yacl.jar': ('https://cdn.modrinth.com/data/1eAoo2KR/versions/sCWgXDYQ/yet_another_config_lib_v3-3.6.6%2B1.20.1-forge.jar', 'bd05da3d9df29b914165583f1c6dfd918a138996447ff32c0418329824027a8f'),
    'distmarker.jar': ('https://maven.neoforged.net/releases/net/neoforged/mergetool/2.0.3/mergetool-2.0.3-api.jar', 'e13e61c0437d6db17e7b3581ff261292015dcd9e11683f5a365b4b9a5c192283'),
    'forge-fml.jar': ('https://maven.minecraftforge.net/net/minecraftforge/javafmllanguage/1.20.1-47.4.10/javafmllanguage-1.20.1-47.4.10.jar', 'd3f6fb3c6e0a569ff475c1f5757406e5aa1ea956fd0c289bba361402b76e4232'),
    'neo-fml.jar': ('https://maven.neoforged.net/releases/net/neoforged/fancymodloader/loader/4.0.42/loader-4.0.42.jar', '182fcee7ed6e2be4c815bd08d2c766d355c58ab1e227b6ffd84ed26a0f71b6d6'),
    'jna.jar': ('https://repo.maven.apache.org/maven2/net/java/dev/jna/jna/5.12.1/jna-5.12.1.jar', '91a814ac4f40d60dee91d842e1a8ad874c62197984403d0e3c30d39e55cf53b3'),
    'mixin.jar': ('https://maven.fabricmc.net/net/fabricmc/sponge-mixin/0.15.2+mixin.0.8.7/sponge-mixin-0.15.2+mixin.0.8.7.jar', '1d45cfe3ae4a2eab38dc74276803748cf799088986260d6d912e50ddb35d15c5'),
    'sdl.zip': ('https://github.com/libsdl-org/SDL/releases/download/release-3.4.22/SDL3-3.4.22-win32-x64.zip', '274a51d063f1e66dc4a529af80e52e5f9de382be3f045b84f0560d76b277f417')
}


def dependencies():
    CACHE.mkdir(exist_ok=True)
    for name, (url, digest) in INPUTS.items():
        path = CACHE / name
        if not path.exists():
            with urlopen(Request(url, headers={'User-Agent': 'ControlifySenses-build/0.1'}), timeout=90) as response:
                data = response.read()
            if sha256(data).hexdigest() != digest:
                raise ValueError('Download checksum mismatch for ' + name)
            path.write_bytes(data)
        if sha256(path.read_bytes()).hexdigest() != digest:
            raise ValueError('Cached checksum mismatch for ' + name)
    return os.pathsep.join(str(CACHE / name) for name in INPUTS if name.endswith('.jar'))


def compile_java(folder, sources, cp):
    # Compile-only type for YACL labels. Only dev.senses classes ship.
    component = Path(folder) / 'Component.java'
    component.write_text('package net.minecraft.network.chat; public interface Component {}')
    stubs = [component]
    for package, name, kind in [('net.minecraft.nbt','CompoundTag','class'),
                                ('com.pockyl.handson_delight.client','ToolStroke','enum'),
                                ('net.minecraft.client.resources.sounds','SoundInstance','interface'),
                                ('net.minecraft.world.item','Item','class'),
                                ('net.minecraft.world.item','ItemStack','class'),
                                ('net.minecraft.world.entity','LivingEntity','class'),
                                ('net.minecraft.world.level','Level','class'),
                                ('net.neoforged.bus.api','IEventBus','interface')]:
        stub = Path(folder) / (name+'.java')
        stub.write_text(f'package {package}; public {kind} {name} {{}}')
        stubs.append(stub)
    for package, name, body in [
        ('org.joml','Vector3f','class Vector3f { public float x,y,z; public Vector3f(float x,float y,float z) {} }'),
        ('com.pockyl.diegesis.api.client','StationView','''interface StationView {
            java.util.Optional<org.joml.Vector3f> cursorOn(float y);
            void sendAction(String action,net.minecraft.nbt.CompoundTag data);
        }'''),
        ('com.pockyl.handson_letsdo.station','Swings','''final class Swings {
            public native boolean report(float x,float y); public native void reset();
        }''')]:
        stub = Path(folder) / (name+'.java')
        stub.write_text(f'package {package}; public {body}')
        stubs.append(stub)
    # Optional Alchemy classes are present only when its cauldron mixin applies.
    for name, methods in [('Stir', 'public native float tipX(); public native float tipZ(); public native void hold(boolean on, float x, float z, boolean known);'),
                          ('Juice', 'public native int shownColor();')]:
        stub = Path(folder) / (name+'.java')
        stub.write_text(f'package dev.vitral.diegesiscauldron.client; public final class {name} {{{methods}}}')
        stubs.append(stub)
    subprocess.run(['javac', '--release', '17', '-proc:none', '-encoding', 'UTF-8',
                    '-classpath', cp, '-d', folder, *stubs, *sources], check=True)


def build(loader, cp):
    if Path('LICENSE').read_bytes() != Path('licenses/LGPL-3.0.txt').read_bytes():
        raise ValueError('The packaged LGPL text must match LICENSE')
    neo = loader == 'neoforge'
    api = 'net.neoforged.neoforge' if neo else 'net.minecraftforge'
    annotation = 'net.neoforged.fml.common.Mod' if neo else 'net.minecraftforge.fml.common.Mod'
    jar = adapter_jar(OUT, loader, VERSION)
    jar.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir='build') as tmp:
        temp = Path(tmp)
        entry = temp / 'ControlifySenses.java'
        params = 'net.neoforged.bus.api.IEventBus bus' if neo else ''
        arg = 'bus' if neo else 'null'
        entry.write_text(f'package dev.senses;\n@{annotation}("controlify_senses")\npublic final class ControlifySenses {{ public ControlifySenses({params}) {{ BowNetwork.register({arg}); }} }}\n')
        event = temp / 'PlaybackMixin.java'
        event.write_text(Path('src/PlaybackMixin.java.in').read_text().replace('@API@', api))
        compile_java(temp, [entry, event, *Path('src/main').rglob('*.java')], cp)
        with ZipFile(jar, 'w', ZIP_DEFLATED) as z, ZipFile(CACHE/'sdl.zip') as runtime:
            z.writestr('META-INF/MANIFEST.MF', 'Manifest-Version: 1.0\r\n' +
                       ('' if neo else 'MixinConfigs: senses.mixins.json\r\n') + '\r\n')
            # Compile-only station APIs can also live under dev/. Never ship
            # their classes alongside the actual optional mod.
            for f in sorted((temp/'dev'/'senses').rglob('*.class')):
                z.write(f, f.relative_to(temp))
            z.writestr('dev/senses/SDL3.dll', runtime.read('SDL3.dll'))
            z.writestr('META-INF/SDL-LICENSE.txt', runtime.read('LICENSE.txt'))
            with ZipFile(CACHE / 'opus.zip') as opus:
                z.writestr('dev/senses/opus.dll', opus.read('windows/x64/org/lwjgl/opus/opus.dll'))
            z.write('licenses/Opus.txt','META-INF/Opus.txt')
            z.write('licenses/MPL-2.0.txt','META-INF/MPL-2.0.txt')
            z.write('src/main/dev/senses/BluetoothReport.java','META-INF/source/dev/senses/BluetoothReport.java')
            z.write('NOTICE.md','META-INF/NOTICE.md')
            z.write('LICENSE', 'META-INF/LGPL-3.0.txt')
            z.write('licenses/GPL-3.0.txt', 'META-INF/GPL-3.0.txt')
            z.write('src/pack.png', 'pack.png')
            # The loose adapter spans the old and new pack metadata schemas.
            first = 22 if neo else 15
            z.writestr('pack.mcmeta', json.dumps({'pack': {
                'description': 'Controlify Senses resources', 'pack_format': first,
                'supported_formats': [first, 104], 'min_format': [first, 0], 'max_format': [104, 0]
            }}))
            z.write('src/senses.mixins.json', 'senses.mixins.json')
            metadata = Path('src/mods.toml.in').read_text().replace('@VERSION@', VERSION)
            metadata = metadata.replace('@REQUIRED@', 'type="required"' if neo else 'mandatory=true')
            metadata = metadata.replace('@MIN@', '1.20.5' if neo else '1.20.1')
            if neo:
                metadata += '\n[[mixins]]\nconfig="senses.mixins.json"\n'
                legacy = metadata.replace('type="required"', 'mandatory=true').replace('[1.20.5,26.5)', '[1.20.3,1.20.5)')
                z.writestr('META-INF/mods.toml', legacy)
            z.writestr('META-INF/' + ('neoforge.' if neo else '') + 'mods.toml', metadata)
    # Dedicated servers only need the common bow hook and loader metadata.
    server = release_dir(OUT, loader, VERSION) / 'server' / jar.name
    server.parent.mkdir(exist_ok=True)
    with ZipFile(jar) as client, ZipFile(server,'w',ZIP_DEFLATED) as z:
        for name in client.namelist():
            if name.startswith(('dev/senses/Access','dev/senses/BowDraw','dev/senses/BowNetwork',
                                'dev/senses/ControlifySenses','dev/senses/mixin/BowItemMixin')) or name in (
                    'META-INF/MANIFEST.MF','META-INF/mods.toml','META-INF/neoforge.mods.toml',
                    'pack.mcmeta','pack.png', *PROJECT_NOTICES):
                z.writestr(name,client.read(name))
        mixins=json.loads(client.read('senses.mixins.json'))
        del mixins['client']
        z.writestr('senses.mixins.json',json.dumps(mixins))
    print('Built', jar, 'and', server)
    return jar


def main(command):
    OUT.mkdir(exist_ok=True)
    Path('build').mkdir(exist_ok=True)
    cp = dependencies()
    if command == 'build':
        for loader in ('forge', 'neoforge'):
            build(loader, cp)
        package(OUT, VERSION)
    elif command in ('test', 'probe', 'bluetooth-test', 'grip-test', 'landing-test'):
        with tempfile.TemporaryDirectory(dir='build') as tmp:
            compile_java(tmp, [*Path('src/main').rglob('*.java'), *Path('src/test').rglob('*.java')], cp)
            with ZipFile(CACHE/'opus.zip') as opus:
                (Path(tmp)/'dev/senses/opus.dll').write_bytes(opus.read('windows/x64/org/lwjgl/opus/opus.dll'))
            main_class = 'Checks' if command == 'test' else 'Probe'
            subprocess.run(['java', '-ea', '-cp', tmp + os.pathsep + cp + os.pathsep +
                            str(adapter_jar(OUT, 'forge', VERSION)), 'dev.senses.' + main_class, command], check=True)
    else:
        raise SystemExit('Usage: python build.py build|test|probe|bluetooth-test|grip-test|landing-test')


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) == 2 else 'build')
