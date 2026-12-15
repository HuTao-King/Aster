"""Build a byte-exact signed APK from unchanged ZIP blocks and new bytes."""
import hashlib,json,struct,zipfile
from pathlib import Path
from xml.etree import ElementTree
root=Path(__file__).resolve().parent
def sha(b):return hashlib.sha256(b).hexdigest()
def blocks(path,raw):
    with zipfile.ZipFile(path) as archive:
        for info in archive.infolist():
            start=info.header_offset
            n,m=struct.unpack_from('<HH',raw,start+26)
            start+=30+n+m
            if info.compress_size>=128:
                yield start,info.compress_size
def patch(base,target):
    old=base.read_bytes()
    new=target.read_bytes()
    prev={sha(old[i:i+n]):i for i,n in blocks(base,old)}
    out=bytearray(b'AST1'+hashlib.sha256(old).digest()+hashlib.sha256(new).digest()+struct.pack('>I',len(new)))
    cursor=0
    for i,n in sorted(blocks(target,new)):
        origin=prev.get(sha(new[i:i+n]))
        if origin is None:continue
        if i>cursor:out+=struct.pack('>i',cursor-i)+new[cursor:i]
        out+=struct.pack('>iI',n,origin)
        cursor=i+n
    if cursor<len(new):out+=struct.pack('>i',cursor-len(new))+new[cursor:]
    return out
def build(base,target):
    a=ElementTree.parse(root/'AndroidManifest.xml').getroot().attrib
    field='{http://schemas.android.com/apk/res/android}version'
    meta=dict(code=int(a[field+'Code']),name=a[field+'Name'],sha256=sha(target.read_bytes()),size=target.stat().st_size)
    if base.exists() and base.read_bytes()!=target.read_bytes():
        data=patch(base,target)
        (root/'Aster.delta').write_bytes(data)
        meta.update(base=sha(base.read_bytes()),delta=sha(data),bytes=len(data))
    elif (root/'updates.json').exists() and json.loads((root/'updates.json').read_text()).get('sha256')==meta['sha256']:
        return
    (root/'updates.json').write_text(json.dumps(meta,indent=2)+'\n')
    print('Full',meta['size'],'delta',meta.get('bytes','none'))
if __name__=='__main__':
    import sys
    build(Path(sys.argv[1]),Path(sys.argv[2]))
