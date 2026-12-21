"""Pack version-specific bundles into a service-layer mod locator for each loader."""
import hashlib, io, json, os, struct, subprocess, sys, tempfile, zlib
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED, ZIP_STORED
from collections import defaultdict
from build import OUT, VERSION
from packs import release_dir
from tools.compile_bootstrap import compile_locators

SERVICES = {
    'forge': {'net.minecraftforge.forgespi.locating.IModLocator': 'ForgeLocator'},
    'neoforge': {'net.neoforged.neoforgespi.locating.IModLocator': 'LegacyNeoLocator',
                 'net.neoforged.neoforgespi.locating.IModFileCandidateLocator': 'NeoLocator'},
}


def integer(n):
    return struct.pack(">I", n)

def parts(data, nested=False):
    # Retain original ZIP headers, data descriptors and directory, including timestamps.
    with ZipFile(io.BytesIO(data)) as archive:
        cursor = 0
        for e in sorted(archive.infolist(), key=lambda f: f.header_offset):
            if e.compress_size < 60:
                continue
            name, extra = struct.unpack_from("<HH", data, e.header_offset+26)
            start = e.header_offset + 30 + name + extra
            end = start + e.compress_size
            yield 0, data[cursor:start]
            packed = data[start:end]
            cursor = end
            if e.filename.endswith(".jar") and e.compress_type == ZIP_STORED:
                yield from parts(packed, True)
            elif (nested and e.compress_type == ZIP_DEFLATED
                    and e.filename.endswith((".class", ".json", ".jar"))):
                # Only use this optimization for entries we can reproduce exactly.
                raw = archive.read(e)
                if zlib.compress(raw, 6, wbits=-15) != packed:
                    yield 1, packed
                elif e.filename.endswith(".jar") and "yet-another-config" in e.filename:
                    yield 3, list(parts(raw, True))
                else:
                    yield 2, raw
            else:
                yield 1, packed
        yield 0, data[cursor:]

def blocks(recipe):
    for code, data in recipe:
        if code in (1, 2):
            yield data
        elif code == 3:
            yield from blocks(data)

def encode(recipe, locations):
    for code, data in recipe:
        yield bytes([code])
        if code == 0:
            yield integer(len(data)) + data
        elif code == 3:
            yield from encode(data, locations)
        else:
            yield locations[data]
    yield bytes([4])

def build(loader, work, partial=False):
    folder = release_dir(OUT, loader, VERSION)
    targets = [x['minecraft'] for x in json.loads(Path('packs.lock.json').read_text()) if x['loader']==loader]
    if loader=='forge' and not partial:
        targets.append('1.21.1')
    originals = {}
    masks = defaultdict(int)
    for index, target in enumerate(targets):
        path = folder / 'versions' / f'controlify-senses-{VERSION}-{target}-{loader}.jar'
        if not path.exists():
            raise FileNotFoundError(f'{path} missing. Run python build.py build and python forge1211.py first.')
        data = path.read_bytes()
        with ZipFile(io.BytesIO(data)) as jar:
            profile = json.loads(jar.read('META-INF/senses-inputs.json'))
            assert (profile['minecraft'], profile['loader']) == (target, loader)
        recipe = list(parts(data))
        originals[target] = (len(data), hashlib.sha256(data).digest(), recipe)
        for chunk in blocks(recipe):
            masks[chunk] |= 1 << index
    locations = {}
    groups = defaultdict(bytearray)
    for chunk, mask in masks.items():
        group = groups[mask]
        locations[chunk] = struct.pack(">III", mask, len(group), len(chunk))
        group.extend(chunk)

    dest = work / f'controlify-senses-{VERSION}-{loader}.jar'
    with ZipFile(dest, 'w', ZIP_DEFLATED) as jar:
        jar.writestr('META-INF/MANIFEST.MF', 'Manifest-Version: 1.0\r\n'
                    'Automatic-Module-Name: dev.senses.bootstrap\r\n'
                    f'Implementation-Version: {VERSION}\r\n\r\n')
        for service, provider in SERVICES[loader].items():
            jar.writestr('META-INF/services/'+service, 'dev.senses.bootstrap.'+provider+'\n')
        for name in ['Bundle', *SERVICES[loader].values()]:
            file = 'dev/senses/bootstrap/'+name+'.class'
            jar.write(work/file, file)
        jar.write('NOTICE.md', 'META-INF/NOTICE.md')
        jar.write('src/pack.png', 'pack.png')
        for path in Path('licenses').glob('*.txt'):
            jar.write(path, 'META-INF/'+path.name)
        jar.writestr('META-INF/senses/targets.txt', '\n'.join(originals))
        for target, (size, digest, recipe) in originals.items():
            jar.writestr('META-INF/senses/targets/'+target, digest+integer(size)+b''.join(encode(recipe,locations)))
        for mask, group in groups.items():
            jar.writestr('META-INF/senses/pool/'+str(mask), group)
    print(dest.name, dest.stat().st_size, "bytes,",len(groups),"groups,",len(originals),"targets",flush=True)
    # Use the actual packaged code and resources, outside the compile-only stub class path.
    checks = work / 'checks'
    checks.mkdir(exist_ok=True)
    subprocess.run(['javac', '--release', '17', '-proc:none', '-cp', dest, '-d', checks,
                    'tools/CheckBundle.java'], check=True)
    bundles = [folder / 'versions' / f'controlify-senses-{VERSION}-{mc}-{loader}.jar' for mc in originals]
    subprocess.run(['java', '-Xmx192m', '-cp', os.pathsep.join(map(str,[dest,checks])),
                    'dev.senses.bootstrap.CheckBundle', work, loader, *bundles], check=True)
    return dest


def publish(jar, target):
    # Windows preserves the private build directory's ACL on rename. Stage a fresh
    # file beside the destination so the launcher can read the verified jar.
    with tempfile.NamedTemporaryFile(dir=target.parent, delete=False) as staging:
        staged = Path(staging.name)
        staging.write(jar.read_bytes())
    try:
        staged.replace(target)
    finally:
        staged.unlink(missing_ok=True)


if __name__ == '__main__':
    with tempfile.TemporaryDirectory(dir='build') as folder:
        work = Path(folder)
        compile_locators(work)
        partial = '--partial' in sys.argv
        jars = {loader: build(loader, work, partial) for loader in SERVICES}
        if not partial:
            for loader, jar in jars.items():
                target = release_dir(OUT, loader, VERSION) / jar.name
                publish(jar, target)
                print('Ready:', target)
