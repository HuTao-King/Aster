"""Discover open animation on Internet Archive. Python 3.9+ and curl, no account."""
import argparse, base64, concurrent.futures, json, os, re, subprocess, tempfile
from pathlib import Path
from urllib.parse import quote, urlencode
from html import unescape

HERE=Path(__file__).resolve().parent
QUERY='mediatype:movies AND licenseurl:(*creativecommons.org*) AND creator:(Blender OR "Pablo Vazquez" OR "Pablo Vázquez" OR "Morevna Project") AND (title:(animation OR movie OR spring OR caminandes OR charge OR morevna OR sintel OR steel OR cosmos OR sprite OR "wing it" OR agent OR coffee OR "Glass Half" OR "Rascal" OR "Elephants Dream" OR "Big Buck Bunny" OR "Pepper Carrot") OR subject:animation)'
# Match the studio credit as well as the title. Archive metadata is uploader-provided.
CREDIT=re.compile(r'(?:blender (?:animation studio|foundation|studio|institute|institution)|pablo v[aá]zquez|morevna project)(?: / [^<>]+|, David Revoy)?',re.I)
LICENSE=re.compile(r'https?://creativecommons\.org/licenses/(by|by-sa)/(3\.0|4\.0)/(?:us/)?')
# Aliases are for localization and duplicate detection, not a list of playback URLs.
ALIASES=[
 ('caminandes 1|llama drama','羊驼历险记 1','喜剧'),('caminandes 2|gran dillama','羊驼历险记 2','喜剧'),
 ('llamigos|caminandes 3','羊驼与企鹅','喜剧'),('tears of steel','钢铁之泪','科幻'),
 ('spring','春天','奇幻'),('glass','半杯水','喜剧'),('morevna.*(?:episode|ep) 3','玛丽娅·莫列夫娜 第3集','冒险'),
 ('morevna.*(?:episode|ep) 4','玛丽娅·莫列夫娜 第4集','冒险'),('pepper.*carrot.*episode 3','佩珀与卡萝特 第3集','奇幻'),
 ('pepper.*carrot.*episode 4','佩珀与卡萝特 第4集','奇幻'),('pepper.*carrot.*episode 6','佩珀与卡萝特 第6集','奇幻'),('big buck bunny','大兔子','喜剧'),
 ('sintel','辛特尔','奇幻'),('sprite fright','精灵惊魂','惊悚'),('wing it','飞向太空','喜剧'),
 ('hero','英雄','冒险'),('cosmos laundromat','宇宙洗衣机','奇幻'),('elephants dream','大象之梦','科幻')]
def clean(s):
 return ' '.join(re.sub('<[^>]*>',' ',unescape(str(s))).split())
def identity(title):
 norm=re.sub('[^a-z0-9]+',' ',title.lower()).strip()
 for pattern,cn,tag in ALIASES:
  if re.search(r'\b(?:'+pattern+r')\b',norm):return cn,tag
 return clean(title)[:96],'动画'
def allowed(m):
 return (CREDIT.fullmatch(str(m.get('creator',''))) and LICENSE.fullmatch(str(m.get('licenseurl','')))
         and not re.search(r'trailer|tutorial|teaser|making of|behind the scenes|podcast|dvd|demo|interview|what.s new|showreel|soundtrack|timelapse',str(m.get('title','')),re.I))
def fetch(url,limit,*args):
 return subprocess.check_output(['curl','-fsSL','--proto','=https','--max-time','24','--connect-timeout','8',
  '--retry','1','--max-redirs','6','--max-filesize',str(limit),'-A','Aster/0.2.1 (open animation catalog)',*args,url],timeout=55)
def search(page):
 params={'q':QUERY,'fl[]':'identifier,title,creator,licenseurl','rows':100,'page':page,'sort[]':'identifier asc','output':'json'}
 return json.loads(fetch('https://archive.org/advancedsearch.php?'+urlencode(params),1000000))['response']['docs']
def load(item):
 key=item['identifier']
 if not re.fullmatch('[A-Za-z0-9_.-]{2,150}',key) or key.startswith('.'):raise ValueError('invalid ID')
 data=json.loads(fetch('https://archive.org/metadata/'+key,3000000))
 m=data['metadata']
 if not allowed(m) or m.get('identifier')!=key or m.get('access-restricted-item') in ('true',True):raise ValueError('metadata')
 title,tag=identity(m['title'])
 files=data['files']
 videos=[]
 for v in files:
  name=v.get('name','')
  if not name.lower().endswith('.mp4') or '/' in name or re.search('trailer|teaser|surround|x265|hevc|sample',name,re.I):continue
  try:
   size=int(v['size']); seconds=round(float(v['length']))
   if size>0 and 45<=seconds<=7200:videos.append((seconds,size,name))
  except (KeyError,TypeError,ValueError):continue
 if not videos:raise ValueError('no compatible MP4')
 longest=max(v[0] for v in videos)
 url='https://archive.org/download/'+key+'/'
 for seconds,size,name in sorted(videos,key=lambda v:(v[1],not v[2].endswith('.ia.mp4')))[:8]:
  if seconds<longest*.92:continue
  src=url+quote(name,safe='')
  try:
   if b'ftyp' in fetch(src,65536,'-r','0-2047')[:32]:break
  except subprocess.SubprocessError:pass
 else:raise ValueError('no verified MP4')
 thumbs=[x['name'] for x in files if '.thumbs/' in x['name'] and x['name'].endswith('.jpg')]
 pic=b''
 for name in ([thumbs[min(2,len(thumbs)-1)]] if thumbs else [])+['__ia_thumb.jpg']:
  try:pic=fetch(url+quote(name),100000)
  except subprocess.SubprocessError:continue
  if pic.startswith(b'\xff\xd8'):break
 else:raise ValueError('no JPEG')
 return dict(id=key,title=title,en=clean(m['title'])[:120],tag=tag,desc=clean(m.get('description',''))[:220],
             creator=m['creator'],license=m['licenseurl'].replace('http:','https:'),url=src,seconds=seconds,
             cover=base64.b64encode(pic).decode())
def first(group):
 for item in group:
  try:return load(item)
  except (ValueError,KeyError,TypeError,subprocess.SubprocessError) as e:print('跳过',item['identifier'],type(e).__name__,flush=True)
def write(path,rows):
 data=json.dumps(rows,ensure_ascii=False,indent=1).encode()
 if len(data)>2900000:raise ValueError('目录超过手机读取上限，原文件未更改')
 with tempfile.NamedTemporaryFile(dir=path.parent,delete=False) as f:f.write(data)
 os.replace(f.name,path)
def main():
 ap=argparse.ArgumentParser()
 ap.add_argument('--limit',type=int,default=16,choices=range(1,41),metavar='1-40')
 ap.add_argument('--page',type=int,default=1)
 ap.add_argument('--output',type=Path,default=HERE/'catalog.json')
 args=ap.parse_args()
 rows=json.loads(args.output.read_text()) if args.output.exists() else []
 ids={x['id'] for x in rows}; titles={x['title'].casefold() for x in rows}
 groups={}
 docs=search(args.page)
 for x in docs:
  if not allowed(x) or x.get('identifier') in ids:continue
  key=identity(x['title'])[0].casefold()
  if key not in titles:groups.setdefault(key,[]).append(x)
 print('索引',len(docs),'条，去重后候选',len(groups),flush=True)
 original=len(rows)
 with concurrent.futures.ThreadPoolExecutor(2) as pool:
  for row in pool.map(first,list(groups.values())[:args.limit]):
   if not row or row['id'] in ids or row['title'].casefold() in titles:continue
   if len(json.dumps(rows+[row],ensure_ascii=False,indent=1).encode())>2900000 or len(rows)>=60:
    print('片单已满，请使用 --output 指定新文件');break
   rows.append(row);ids.add(row['id']);titles.add(row['title'].casefold())
   print('+',row['title'],row['id'],row['seconds'],flush=True)
 if len(rows)>original:
  rows[original:]=sorted(rows[original:],key=lambda f:f['title'])
  write(args.output,rows)
 print('新增',len(rows)-original,'部，合计',len(rows),'部')
if __name__=='__main__':main()
