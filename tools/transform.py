"""Run from project root with python tools/transform.py forge|neoforge GAME.jar LOADER.jar [SOUND_PHYSICS.jar [CONTROLIFY.jar YACL.jar]].
Place ASM 9.9.1 core, tree, analysis, commons, and util jars in .work first. JDK 25.
For Forge 1.20.1 supply a client mapped to SRG names. For 1.21.1 use NeoForm output.
"""
import os, subprocess, sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from build import OUT, VERSION
from packs import adapter_jar

loader, *targets = sys.argv[1:]
folder = Path('build/transform')
services = folder / 'META-INF/services'
services.mkdir(parents=True, exist_ok=True)
for name, suffix in [('IMixinService',''),('IGlobalPropertyService','$Properties')]:
    (services/('org.spongepowered.asm.service.'+name)).write_text('TransformCheck'+suffix+'\n')
cp = os.pathsep.join(map(str, [folder, '.work/mixin.jar', *Path('.work').glob('asm*-9.9.1.jar'), *Path('.work').glob('*bus-*.jar'),
                               *Path('.work/launch/libraries/org/joml/joml').glob('*/joml-*.jar'),
                               adapter_jar(OUT,loader,VERSION), *targets]))
# Only the transformer itself needs to compile. Keep instance jars off javac's writable zip filesystem.
compiler_cp=os.pathsep.join(map(str,['.work/mixin.jar',*Path('.work').glob('asm*-9.9.1.jar')]))
subprocess.run(['javac','-proc:none','-cp',compiler_cp,'-d',folder,'tools/TransformCheck.java'], check=True)
subprocess.run(['java','-cp',cp,'TransformCheck',loader, *(['spr'] if len(targets)>2 else [])],check=True)
