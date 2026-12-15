"""Build a compact searchable snapshot of the two public Bilibili animation indexes."""
import gzip,json,subprocess,time,sys,os
from pathlib import Path
HERE=Path(__file__).resolve().parent
def page(kind,n):
 cache=os.getenv("ASTER_TEMP_INDEX")
 f=Path(cache)/f"{kind}-{n}.json" if cache else None
 if f and f.exists() and 0<=time.time()-f.stat().st_mtime<900:
  data=json.loads(f.read_bytes())['data']
  if data.get('num')==n and len(data.get('list',[]))==min(100,data['total']-100*(n-1)):return data
 for attempt in range(3):
  try:return request(kind,n,f)
  except (KeyError,ValueError,subprocess.SubprocessError) as e:
   print(kind,n,str(e)[:80],flush=True)
   if attempt==2:raise
   time.sleep(3*(attempt+1))
def request(kind,n,f):
 url=f'https://api.bilibili.com/pgc/season/index/result?season_type={kind}&order=0&sort=0&page={n}&pagesize=100&type=1'
 raw=subprocess.check_output(['curl','-fsSL','--max-time','20','--proto','=https',url])
 obj=json.loads(raw)
 if obj.get('code')!=0:raise RuntimeError(obj.get('message'))
 data=obj['data']
 if data['num']!=n or len(data['list'])!=min(100,data['total']-100*(n-1)):raise ValueError('Incomplete index page')
 if f:f.write_bytes(raw)
 return data
def collect(kind):
 rows={};n=1
 while True:
  data=page(kind,n)
  for v in data['list']:
   key=int(v['season_id'])
   if key<1 or not v.get('title'):raise ValueError('Invalid record')
   rows[key]=[key,v['title'],v.get('index_show',''),v.get('badge',''),v.get('cover','').replace('http:','https:'),v.get('subTitle','')]
  if n%10==0 or not data['has_next']:print(kind,n,len(rows),data['total'],flush=True)
  if not data['has_next']:break
  n+=1
  if n>150:raise RuntimeError('unexpected pagination')
  time.sleep(1.15)
 if len(rows)!=data['total']:raise RuntimeError('index changed during scan; keeping previous snapshot')
 return list(rows.values())
def main():
 result={}
 for kind in (1,4):
  result[str(kind)]=collect(kind)
  time.sleep(1.2)
 result['time']=int(time.time()*1000)
 dest=HERE/'bangumi.gz'
 tmp=dest.with_suffix('.tmp')
 tmp.write_bytes(gzip.compress(json.dumps(result,ensure_ascii=False,separators=(',',':')).encode()))
 tmp.replace(dest)
 print('saved',dest.stat().st_size)
if __name__=='__main__':main()
