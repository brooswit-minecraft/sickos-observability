import zipfile, pathlib, json, hashlib, collections, io
import sys
lock,libs,out,*roots=map(pathlib.Path,sys.argv[1:])
manifest=json.loads(lock.read_text()); coords={};deps=sorted(libs.glob("*.jar"))
assert {j.name for j in deps}==set(manifest),"dependency closure mismatch"
for j in deps:
 info=manifest[j.name];assert hashlib.sha256(j.read_bytes()).hexdigest()==info["sha256"],j.name+" checksum mismatch"
 coords[j.name]=tuple(info["coordinate"].split(":"))
def put(z,name,data):
 info=zipfile.ZipInfo(name,(1980,1,1,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;info.external_attr=0o644<<16;z.writestr(info,data)
# Two official runtime instrumentation JARs accidentally use identical module names.
# Merge ONLY these distinct package trees, preserving services and license metadata.
runtime=[j for j in deps if j.name.startswith('opentelemetry-runtime-telemetry-java')]
def merge_runtime():
 b=io.BytesIO(); entries={}; service=collections.defaultdict(set)
 for j in runtime:
  with zipfile.ZipFile(j) as z:
   for n in z.namelist():
    if n.endswith('/') or n.endswith('module-info.class') or n in ('META-INF/MANIFEST.MF','META-INF/INDEX.LIST'):continue
    value=z.read(n)
    if n.startswith('META-INF/services/'):
     service[n].update(x.strip() for x in value.decode().splitlines() if x.strip() and not x.strip().startswith('#'));continue
    if n in entries and entries[n]!=value:
     assert not n.endswith('.class'),n
     n='META-INF/licenses/'+j.stem+'/'+n
    entries[n]=value
 for n,v in service.items():entries[n]=('\n'.join(sorted(v))+'\n').encode()
 entries['META-INF/MANIFEST.MF']=b'Manifest-Version: 1.0\r\nAutomatic-Module-Name: io.opentelemetry.instrumentation.runtime_telemetry\r\nFMLModType: GAMELIBRARY\r\nMulti-Release: true\r\n\r\n'
 with zipfile.ZipFile(b,'w',zipfile.ZIP_DEFLATED) as z:
  for n,data in sorted(entries.items()):put(z,n,data)
 return b.getvalue()
out.parent.mkdir(parents=True,exist_ok=True)
meta=[]
def embed(z,g,a,v,name,data):
 path='META-INF/jarjar/'+name
 put(z,path,data)
 meta.append({'identifier':{'group':g,'artifact':a},'version':{'range':'['+v+']','artifactVersion':v},'path':path,'isObfuscated':False})
with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as z:
 entries={}
 for r in roots:
  for p in r.rglob('*'):
   if p.is_file():
    n=str(p.relative_to(r));assert n not in entries,n;entries[n]=p
 for n,p in sorted(entries.items()):put(z,n,p.read_bytes())
 for j in deps:
  if j in runtime:continue
  embed(z,*coords[j.name],j.name,j.read_bytes())
 embed(z,'local.sickos','runtime-telemetry-module','2.17.0-alpha','runtime-telemetry-module-2.17.0-alpha.jar',merge_runtime())
 put(z,'META-INF/jarjar/metadata.json',json.dumps({'jars':meta},indent=2).encode())
 put(z,'META-INF/MANIFEST.MF',b'Manifest-Version: 1.0\r\nAutomatic-Module-Name: io.github.brooswitminecraft.observability\r\n\r\n')
 put(z,'META-INF/neoforge.mods.toml',b'''modLoader="javafml"
loaderVersion="[4,)"
license="Apache-2.0"
[[mods]]
modId="sickosobservability"
version="0.1.0"
displayName="Sickos Observability"
description="Optional configurable observability, off by default. No content or networking channels."
''')

print(out,hashlib.sha256(out.read_bytes()).hexdigest(),len(meta),'embedded libraries/modules')
