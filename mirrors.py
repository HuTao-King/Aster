"""Validate Internet Archive replica URLs. Only request the first 2048 bytes."""
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
import json,subprocess,re
from urllib.parse import urlsplit
here=Path(__file__).resolve().parent
def get(url,*args):
 return subprocess.check_output(['curl','-fsS','--proto','=https','--connect-timeout','6','--max-time','18',*args,url])
def inspect(row):
 key=row['id'];found=[]
 try:
  metadata=json.loads(get('https://archive.org/metadata/'+key,'--max-filesize','3000000'))
  folder=metadata['dir']
  if not re.fullmatch(r'/\d+/items/'+re.escape(key),folder):return key,[]
  for server in metadata.get('workable_servers',[]):
   if not re.fullmatch(r'(?:ia|dn)\d+\.[a-z]+\.archive\.org',server):continue
   url='https://'+server+folder+'/'+urlsplit(row['url']).path.split('/')[-1]
   try:
    probe=get(url,'--max-filesize','65536','-r','0-2047')
    if b'ftyp' in probe[:32]:found.append(url)
   except subprocess.SubprocessError:pass
 except (ValueError,KeyError,subprocess.SubprocessError):pass
 print(key,len(found),flush=True)
 return key,found
if __name__=='__main__':
 with ThreadPoolExecutor(3) as pool:
  results=dict(pool.map(inspect,json.loads((here/'catalog.json').read_text())))
 if any(results.values()):(here/'mirrors.json').write_text(json.dumps(results,indent=1))
