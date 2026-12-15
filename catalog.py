"""Build the offline index from licensed Internet Archive records. No films are bundled."""
import base64, json, subprocess, sys, concurrent.futures
from urllib.parse import quote
from pathlib import Path
films = [
 ('wing_it','飞向太空','Wing It!','喜剧','一只猫想造火箭飞上月球，负责打扫的狗只想让家里恢复整洁。'),
 ('satplus-big-buck-bunny','大兔子','Big Buck Bunny','喜剧','森林里的小动物打破了午后的宁静，温和的大兔子决定给它们一点教训。'),
 ('Sintel','辛特尔','Sintel','奇幻','少女穿过雪原寻找失散的小龙，却在山洞中发现了时间的秘密。'),
 ('CaminandesLlamigos','羊驼与企鹅','Caminandes: Llamigos','喜剧','冰雪覆盖的草原上，羊驼和企鹅盯上了同一颗浆果。'),
 ('hero_20260106','英雄','Hero','冒险','一场突如其来的追逐，让手绘的西部小镇热闹起来。'),
 ('ElephantsDream_628','大象之梦','Elephants Dream','科幻','两个人走进一台无边无际的机器，对眼前的世界有着完全不同的理解。'),
 ('CosmosLaundromatFirstCycle','宇宙洗衣机','Cosmos Laundromat','奇幻','一座孤岛，一只想改变生活的羊，还有一位提着手提箱的陌生人。含自杀主题。'),
 ('sprite-fright','精灵惊魂','Sprite Fright','惊悚','一群露营者闯进精灵的领地。含血腥画面，适合成年观众。')]
def fetch(url,*args):
 return subprocess.check_output(['curl','-fsSL','--proto','=https','--max-time','35','--retry','1',*args,url])
def load(item):
 id,title,en,tag,desc=item
 f=Path('../.build/'+id+'.json')
 data=json.loads(f.read_bytes() if '--cached' in sys.argv and f.exists() else fetch('https://archive.org/metadata/'+id))
 m=data['metadata']
 license=m['licenseurl'].replace('http:','https:')
 assert license in ['https://creativecommons.org/licenses/by/'+s for s in ('3.0/','3.0/us/','4.0/')]
 files=data['files']
 videos=[v for v in files if v['name'].endswith('.mp4') and 'surround' not in v['name']]
 v=min(videos,key=lambda x:(int(x['size']),not x['name'].endswith('.ia.mp4')))
 url='https://archive.org/download/'+id+'/'
 src=url+quote(v['name'])
 probe=fetch(src,'-r','0-2047','--max-filesize','65536')
 assert b'ftyp' in probe[:32]
 thumbs=[x['name'] for x in files if '.thumbs/' in x['name'] and x['name'].endswith('.jpg')]
 pic=fetch(url+quote(thumbs[min(2,len(thumbs)-1)]),'--max-filesize','800000')
 assert pic.startswith(b'\xff\xd8')
 print(id,len(pic),src,flush=True)
 return dict(id=id,title=title,en=en,tag=tag,desc=desc,creator=m['creator'],license=license,url=src,seconds=round(float(v['length'])),cover=base64.b64encode(pic).decode())
if __name__=='__main__':
 with concurrent.futures.ThreadPoolExecutor(3) as pool:
  rows=list(pool.map(load,films))
 Path('catalog.json').write_text(json.dumps(rows,ensure_ascii=False,indent=1))
