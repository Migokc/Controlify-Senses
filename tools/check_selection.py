"""Verify dependency resolution on real bundle contents using Forge/NeoForge JarJar."""
from pathlib import Path
import json, hashlib, os, subprocess, sys
from urllib.request import Request, urlopen

os.chdir(Path(__file__).resolve().parents[1])
sys.path.insert(0,str(Path.cwd()))
from build import OUT, VERSION
from packs import release_dir
inputs = json.loads(Path('tools/selection.lock.json').read_text())
for version, pattern in [('0.3.19','*-1.20.1-forge.jar'),('0.3.26','*-1.21.1-forge.jar')]:
    jars = list(release_dir(OUT,'forge',VERSION).joinpath('versions').glob('controlify-senses-'+VERSION+pattern[1:]))
    if version == '0.3.19':
        jars += list(release_dir(OUT,'neoforge',VERSION).joinpath('versions').glob('controlify-senses-'+VERSION+'-*-neoforge.jar'))
        assert len(jars) == len(json.loads(Path('packs.lock.json').read_text()))
    elif not jars:
        continue
    cp = [Path('.work/guava.jar')]
    for name, (url, digest) in inputs.items():
        if 'JarJar' in name and version not in name and '0.4.1' not in name:
            continue
        path = Path('.work')/name
        if not path.exists():
            path.parent.mkdir(exist_ok=True,parents=True)
            print('Downloading', name, flush=True)
            request = Request(url, headers={'User-Agent': 'ControlifySenses-build/' + VERSION})
            with urlopen(request, timeout=90) as response:
                data = response.read()
            if hashlib.sha256(data).hexdigest() != digest:
                raise ValueError(name)
            path.write_bytes(data)
        if hashlib.sha256(path.read_bytes()).hexdigest() != digest:
            raise ValueError(name)
        if not name.startswith('other-'):
            cp.append(path)
    subprocess.run(['java','-cp',os.pathsep.join(map(str,cp)),'tools/CheckSelection.java',*jars],check=True)
