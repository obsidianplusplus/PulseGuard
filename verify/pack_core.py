"""After gradle coreClasses, create the optional startup component from compiled code and pinned ASM 9.9.1."""
from pathlib import Path
from zipfile import ZipFile,ZipInfo,ZIP_DEFLATED
import hashlib,os
ROOT=Path(__file__).resolve().parents[1]
gradle=Path(os.environ.get('GRADLE_USER_HOME',Path.home()/'.gradle'))
artifacts=gradle/'caches/modules-2/files-2.1/org.ow2.asm'
libs={'asm':'6f3828a215c920059a5efa2fb55c233d6c54ec5cadca99ce1b1bdd10077c7ddd',
      'asm-tree':'0f3555096b720b820bbacab0b515589bee0200bee099bda14c561738ae837ba1',
      'asm-analysis':'6260bffc8ec008dd1b713702c7994e2c94d188a3da5bef9e87278a16df6a7522'}
old='org/objectweb/asm'
new='io/pulseguard/asm'
assert len(old)==len(new)
entries={'META-INF/MANIFEST.MF':b'Manifest-Version: 1.0\r\nPremain-Class: io.pulseguard.core.Startup\r\nCan-Redefine-Classes: false\r\nCan-Retransform-Classes: false\r\n\r\n'}
def add(name,b):
    # Rename equal-length UTF-8 class and descriptor references in the pinned inputs.
    # The plugin and server never resolve our private ASM version.
    path=name.replace(old,new)
    assert path not in entries
    if name.endswith('.class'):
        assert b[:4]==bytes.fromhex('cafebabe')
        b=b.replace(old.encode(),new.encode()).replace(old.replace('/','.').encode(),new.replace('/','.').encode())
    entries[path]=b
for module,digest in libs.items():
    f=next((p for p in (artifacts/module/'9.9.1').glob('*/'+module+'-9.9.1.jar') if hashlib.sha256(p.read_bytes()).hexdigest()==digest),None)
    if not f:raise SystemExit("Missing or unverified Gradle dependency "+module)
    with ZipFile(f) as z:
        for name in z.namelist():
            if name.startswith(old+'/') and name.endswith('.class'):add(name,z.read(name))
for base in [ROOT/'build/classes/java/core',ROOT/'src/core/resources']:
    for p in sorted(base.rglob('*')):
        if p.is_file():add(p.relative_to(base).as_posix(),p.read_bytes())
assert 'io/pulseguard/core/Startup.class' in entries and 'META-INF/pulseguard-v7.sha256' in entries
out=ROOT/'build/libs/PulseGuard-Core-7.0.0.jar'
out.parent.mkdir(parents=True,exist_ok=True)
with ZipFile(out,'w') as z:
    for path,data in entries.items():z.writestr(ZipInfo(path),data,compress_type=ZIP_DEFLATED,compresslevel=9)
print(out.name,hashlib.sha256(out.read_bytes()).hexdigest())
