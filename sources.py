"""Generate source links from bangumi-data (CC BY 4.0). Never include player tokens."""
from pathlib import Path
from urllib.parse import urlsplit
import json,re,subprocess,sys
HERE=Path(__file__).resolve().parent
PROVIDERS={'qq':'腾讯视频','iqiyi':'爱奇艺','youku':'优酷','acfun':'AcFun','mgtv':'芒果TV','gamer':'巴哈姆特','muse_tw':'木棉花','muse_hk':'木棉花香港','ani_one':'Ani-One 中文','ani_one_asia':'Ani-One Asia','youtube':'YouTube','netflix':'Netflix','viu':'Viu','crunchyroll':'Crunchyroll'}
HOSTS={'v.qq.com','www.iqiyi.com','list.youku.com','www.acfun.cn','www.mgtv.com','acg.gamer.com.tw','www.youtube.com','www.netflix.com','www.viu.com','www.crunchyroll.com'}
def make(data):
 choices={}
 for item in data['items']:
  ids={str(s['id']) for s in item['sites'] if s['site']=='bilibili' and str(s.get('id','')).isdigit()}
  if not ids:continue
  links={}
  for site in item['sites']:
   provider=site['site']
   if provider not in PROVIDERS:continue
   url=site.get('url') or data['siteMeta'][provider]['urlTemplate'].replace('{{id}}',str(site.get('id','')))
   parsed=urlsplit(url)
   if parsed.scheme!='https' or parsed.netloc not in HOSTS or re.search(r'\s',url):continue
   if provider in ('ani_one','ani_one_asia','muse_tw','muse_hk','youtube') and not site.get('url') and len(str(site.get('id','')))<20:continue
   links[url]=PROVIDERS[provider]
  for mid in ids:
   if links:choices.setdefault(mid,[]).append(links)
 return {k:v[0] for k,v in choices.items() if len(v)==1}
if __name__=='__main__':
 raw=Path(sys.argv[1]).read_bytes() if len(sys.argv)>1 else subprocess.check_output(['curl','-fsSL','--proto','=https','--max-filesize','40000000','--max-time','60','https://unpkg.com/bangumi-data/dist/data.json'])
 choices=make(json.loads(raw))
 lines=[f'{mid}\t{name}\t{url}' for mid,group in choices.items() for url,name in group.items()]
 if len(sys.argv)>2:
  mapping={}
  for page in Path(sys.argv[2]).glob('*.json'):
   for entry in json.loads(page.read_bytes())['data']['list']:
    mid=str(entry.get('media_id',''))
    if mid in choices:mapping[entry['season_id']]=mid
  lines.extend(f"-{sid}\talias\t{mid}" for sid,mid in sorted(mapping.items()))
 if not lines:raise ValueError('empty mapping')
 (HERE/'sources.tsv').write_text('\n'.join(lines)+'\n',encoding='utf-8')
 print(len(choices),len(lines))
