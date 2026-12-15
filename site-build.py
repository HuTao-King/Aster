from pathlib import Path
import base64,gzip,json,hashlib
root=Path(__file__).resolve().parent
def encode(data):
 return json.dumps(base64.b64encode(data).decode())
html=(root.parent/'Aster-iPhone/index.html').read_bytes()
target=root.parent/'aster-web/worker/index.js'
target.write_text((root/'aster-worker.mjs').read_text()+'\nconst revision='+json.dumps(hashlib.sha256(html).hexdigest())+',icon='+encode((root/'aster-icon.png').read_bytes())+',page='+encode(gzip.compress(html,mtime=0))+'\n')
