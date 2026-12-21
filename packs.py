"""Build replaceable JarJar dependencies and single-file Modrinth client packs."""
from hashlib import sha512
from io import BytesIO
from pathlib import Path
from urllib.request import Request, urlopen
from zipfile import ZipFile, ZIP_DEFLATED, ZIP_STORED
import json
import tomllib

JARJAR = 'META-INF/jarjar/'
YACL = 'yet_another_config_lib_v3'
MODS = 'META-INF/mods.toml'
NEO = 'META-INF/neoforge.mods.toml'


def release_dir(out, loader, version):
    return out / {'forge': 'Forge', 'neoforge': 'NeoForge'}[loader] / version


def adapter_jar(out, loader, version):
    return release_dir(out, loader, version) / 'standalone' / f'controlify-senses-{loader}-{version}.jar'


def download(file):
    path = Path('.work/verify') / Path(file['path']).name
    path.parent.mkdir(parents=True, exist_ok=True)
    url = file['downloads'][0]
    if not url.startswith('https://cdn.modrinth.com/'):
        raise ValueError(url)
    if path.exists():
        data = path.read_bytes()
    else:
        with urlopen(Request(url, headers={'User-Agent': 'ControlifySenses-build/0.4'}), timeout=120) as response:
            data = response.read()
    if len(data) != file['fileSize'] or sha512(data).hexdigest() != file['hashes']['sha512']:
        raise ValueError('Bad dependency: ' + str(path))
    if not path.exists():
        path.write_bytes(data)
    return data


def pack_meta(fmt):
    pack = dict(description='Controlify Senses resources')
    if fmt[0] < 65:
        pack.update(pack_format=fmt[0])
    else:
        pack.update(min_format=fmt, max_format=fmt)
    return json.dumps(dict(pack=pack))


def bundle(out, version, profile, inputs):
    mc, loader = profile['minecraft'], profile['loader']
    base = adapter_jar(out, loader, version)
    jar = release_dir(out, loader, version) / 'versions' / f'controlify-senses-{version}-{mc}-{loader}.jar'
    jar.parent.mkdir(parents=True, exist_ok=True)
    descriptor = NEO if loader == 'neoforge' and mc != '1.20.4' else MODS
    required = 'type="required"' if descriptor == NEO else 'mandatory=true'
    entries = []
    with ZipFile(base) as src, ZipFile(jar, 'w', ZIP_DEFLATED) as z:
        for name in src.namelist():
            if name not in (NEO, MODS, 'pack.mcmeta'):
                z.writestr(name, src.read(name))
        z.writestr('pack.mcmeta', pack_meta(profile['resourceFormat']))
        metadata = src.read(descriptor).decode()
        old = tomllib.loads(metadata)['dependencies']['controlify_senses'][0]['versionRange']
        metadata = metadata.replace(old, f'[{mc}]')
        for data, mod in zip(inputs, ['controlify', YACL], strict=True):
            with ZipFile(BytesIO(data)) as dep:
                info = tomllib.loads(dep.read(descriptor).decode())['mods'][0]
                if info['modId'] != mod:
                    raise ValueError(info)
            release = info['version'].split('+')[0]
            if mod == YACL:
                minimum = '.'.join(release.split('.')[:2])
            else:
                minimum = release
            allowed = f'[{minimum},{int(release.split(".")[0])+1})'
            # Controlify LTS carries its own older YACL. Require our pinned
            # baseline for nested candidates. Loose mod IDs are checked by FML.
            nested_range = f'[{release},4)' if mod == YACL else allowed
            path = JARJAR + mod + '.jar'
            entries.append(dict(identifier=dict(group='dev.isxander', artifact='yet-another-config-lib' if mod == YACL else mod),
                                version=dict(range=nested_range, artifactVersion=info["version"]),
                                path=path, isObfuscated=False))
            z.writestr(path, data, ZIP_STORED)
            metadata += f'''
[[dependencies.controlify_senses]]
modId="{mod}"
{required}
versionRange="{allowed}"
ordering="NONE"
side="CLIENT"
'''
        z.writestr(descriptor, metadata)
        z.writestr(JARJAR+'metadata.json', json.dumps(dict(jars=entries), indent=2))
        z.writestr('META-INF/senses-inputs.json', json.dumps(profile, indent=2))
    with ZipFile(jar) as z:
        assert z.testzip() is None
        assert json.loads(z.read('pack.mcmeta'))['pack']['description']
        assert [z.read(j['path']) for j in entries] == inputs
        manifest = tomllib.loads(z.read(descriptor).decode())
        assert z.read(manifest['mods'][0]['logoFile']) == Path('src/pack.png').read_bytes()
        assert manifest['license'] == 'LGPL-3.0-or-later'
        assert z.read('META-INF/LGPL-3.0.txt') == Path('LICENSE').read_bytes()
        assert z.read('META-INF/GPL-3.0.txt') == Path('licenses/GPL-3.0.txt').read_bytes()
        dependencies = manifest['dependencies']['controlify_senses']
        assert len(dependencies) == 3
        assert next(d for d in dependencies if d['modId']=='minecraft')['versionRange'] == f'[{mc}]'
    return jar


def client_pack(out, version, profile, jar):
    mc, loader = profile['minecraft'], profile['loader']
    index = dict(formatVersion=1, game='minecraft', name='Controlify Senses (unofficial)',
                 versionId=version+'+'+mc+'-'+loader, files=[],
                 dependencies={'minecraft': mc, loader: profile['loaderVersion']})
    pack = release_dir(out, loader, version) / 'modrinth' / f'Controlify-Senses-{mc}-{loader}.mrpack'
    pack.parent.mkdir(parents=True, exist_ok=True)
    with ZipFile(pack, 'w', ZIP_DEFLATED) as z:
        z.writestr('modrinth.index.json', json.dumps(index, indent=2))
        z.write(jar, 'client-overrides/mods/'+jar.name, ZIP_STORED)
        for path in [Path('NOTICE.md'), *Path('licenses').glob('*.txt')]:
            z.write(path, 'client-overrides/Controlify-Senses/'+path.as_posix())
    with ZipFile(pack) as z:
        assert z.testzip() is None
        assert json.loads(z.read('modrinth.index.json')) == index
        assert z.read('client-overrides/mods/'+jar.name) == jar.read_bytes()


def package(out, version):
    profiles = json.loads(Path('packs.lock.json').read_text(encoding='utf8'))
    for profile in profiles:
        jar = bundle(out, version, profile, list(map(download, profile['files'])))
        client_pack(out, version, profile, jar)
    print('Built and checked', len(profiles), 'bundles and client packs')
