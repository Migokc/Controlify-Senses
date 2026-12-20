"""Build the Forge 52.1.22 client port from pinned upstream LTS jars."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
from io import BytesIO
from hashlib import sha256
from urllib.request import urlopen
import os, subprocess, json, tomllib, tempfile
from packs import JARJAR, MODS, NEO, download, bundle, client_pack, pack_meta

SRC = Path('port/forge1211')
LIB = Path('.work/launch/libraries')
FORGE = '52.1.22'
MIXIN = Path('.work/forge121/mixinextras-forge-0.5.0.jar')
MIXIN_HASH = '12eed47509e3733a59135a52edd8a90807332248d292b7f1668afd42407ca01d'


def manifest(configs):
    # JAR manifests wrap long headers at 72 bytes.
    line = 'MixinConfigs: ' + ','.join(configs)
    parts = [line[i:i+70] for i in range(0, len(line), 70)]
    return 'Manifest-Version: 1.0\r\n' + '\r\n '.join(parts) + '\r\n\r\n'


def port(data, classes, cp, tmp):
    src = ZipFile(BytesIO(data))
    toml = tomllib.loads(src.read(NEO).decode())
    mod = toml['mods'][0]
    name = mod['modId']
    version = mod['version'].replace('neoforge','forge')
    configs = [m['config'] for m in toml['mixins']]
    metadata = f'''modLoader="javafml"
loaderVersion="[52,53)"
license="LGPL-3.0-or-later"
[[mods]]
modId="{name}"
displayName="{mod['displayName']} (unofficial Forge port)"
version="{version}"
logoFile="{mod['logoFile']}"
authors="isXander and contributors, Forge adaptation by Controlify Senses"
description="Unofficial Forge client port for Controlify Senses."
displayTest="IGNORE_ALL_VERSION"
'''
    if name == 'controlify':
        metadata += '[modproperties.controlify.rrls]\nforce_load = ["controlify:default_config", "controlify:controller_type", "controlify:default_binds"]\n'
    deps = {'minecraft':'[1.21.1]', 'forge':f'[{FORGE},53)'}
    if name == 'controlify':
        deps['yet_another_config_lib_v3'] = '[3.8,4)'
    for key, allowed in deps.items():
        metadata += f'''[[dependencies.{name}]]
modId="{key}"
mandatory=true
versionRange="{allowed}"
ordering="NONE"
side="CLIENT"
'''
    nested = json.loads(src.read(JARJAR+'metadata.json'))['jars']
    kept = [e for e in nested if e['identifier']['artifact'] not in ('yet-another-config-lib','mixinextras-neoforge')]
    skip = {e['path'] for e in nested if e not in kept}
    skip.update([NEO, MODS, 'pack.mcmeta', 'META-INF/MANIFEST.MF', JARJAR+'metadata.json'])
    changes = {}
    rewrite = []
    for entry in src.namelist():
        if not entry.endswith('.class'):
            continue
        if (classes/entry).exists():
            changes[entry] = classes/entry
        elif b'net/neoforged/' in src.read(entry) or b'/AbstractContainerScreenMixin' in src.read(entry) or entry.endswith(('/screenop/impl/elements/AbstractWidgetMixin.class', '/virtualmouse/snapping/AbstractRecipeBookScreenMixin.class')):
            path = tmp / ('rewrite'+str(len(rewrite))+'.class')
            path.write_bytes(src.read(entry))
            rewrite.append(path)
            changes[entry] = path
    subprocess.run(['java','-cp',str(classes)+os.pathsep+cp,'Port',*rewrite],check=True)
    result = BytesIO()
    with ZipFile(result, 'w', ZIP_DEFLATED) as out:
        out.writestr('META-INF/MANIFEST.MF',manifest(configs))
        out.writestr(MODS,metadata)
        out.writestr('pack.mcmeta',pack_meta([34,0]))
        if name == 'controlify':
            path = JARJAR + MIXIN.name
            kept.append(dict(identifier=dict(group='io.github.llamalad7',artifact='mixinextras-forge'),
                             version=dict(range='[0.5.0,0.6)',artifactVersion='0.5.0'),path=path,isObfuscated=False))
            out.write(MIXIN,path)
        out.writestr(JARJAR+'metadata.json', json.dumps(dict(jars=kept),indent=2))
        for entry in src.namelist():
            if entry in skip or entry.endswith('/'):
                continue
            body = changes[entry].read_bytes() if entry in changes else src.read(entry)
            if entry == 'yacl.mixins.json':
                config = json.loads(body)
                config['minVersion'] = '0.8'
                config.pop('refmap',None)
                body = json.dumps(config,indent=2).encode()
            if entry.endswith('.class') and b'net/neoforged/' in body:
                raise ValueError('Unresolved NeoForge reference '+entry)
            out.writestr(entry,body)
        out.writestr('META-INF/forge-port.txt','Unofficial Controlify Senses Forge port, 2026-12-20. LGPL-3.0-or-later.\n'
                     'Replaced loader metadata, dependencies, pack metadata and Forge API bindings.\n'
                     'Changed classes:\n'+'\n'.join(sorted(changes)))
        for f in [*SRC.glob('*.java'),SRC/'libraries.json',SRC/'README.md',Path('forge1211.py'),Path('packs.py'),Path('packs.lock.json')]:
            out.write(f,'META-INF/port-source/'+f.as_posix())
        for lic in ('LGPL-3.0.txt','GPL-3.0.txt'):
            out.write('licenses/'+lic,'META-INF/'+lic)
    return result.getvalue()


def check(path, digest, url=None):
    if not path.exists():
        if not url:
            raise ValueError(f'Missing {path}. See port/forge1211/README.md for Forge setup.')
        path.parent.mkdir(parents=True, exist_ok=True)
        with urlopen(url,timeout=90) as response:
            data = response.read()
        if sha256(data).hexdigest() != digest:
            raise ValueError(url)
        path.write_bytes(data)
    if sha256(path.read_bytes()).hexdigest() != digest:
        raise ValueError('Incorrect build input '+str(path))
    return path


def build_port(out, version):
    jars = [Path('.work/annotations.jar'), Path('.work/guava.jar')]
    for relative, digest in json.loads((SRC/'libraries.json').read_text()).items():
        url = 'https://libraries.minecraft.net/'+relative if relative.startswith('com/mojang/') else None
        jars.append(check(LIB/relative,digest,url))
    check(MIXIN,MIXIN_HASH,'https://repo.maven.apache.org/maven2/io/github/llamalad7/mixinextras-forge/0.5.0/'+MIXIN.name)
    p = next(p for p in json.loads(Path('packs.lock.json').read_text()) if p['minecraft']=='1.21.1')
    p.update(loader='forge',loaderVersion=FORGE,port='forge1211.py')
    sources = [download(f) for f in p['files']]
    with tempfile.TemporaryDirectory(dir='build') as folder:
        tmp=Path(folder)
        classes=tmp/'classes'
        for i, data in enumerate(sources):
            file=tmp/f'{i}.jar'
            file.write_bytes(data)
            jars.append(file)
        cp=os.pathsep.join(map(str,jars))
        subprocess.run(['javac','--release','21','-proc:none','-cp',cp,'-d',classes,*SRC.glob('*.java')],check=True)
        deps=[port(data,classes,cp,tmp) for data in sources]
    jar=bundle(out,version,p,deps)
    client_pack(out,version,p,jar)
    print('Built',jar)


if __name__ == '__main__':
    from build import OUT, VERSION
    build_port(OUT, VERSION)
