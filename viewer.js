function animeKey(s){
 return String(s||'').normalize('NFKC').toLowerCase().replace(/[\s·・：:._\-()（）《》!！]/g,'')
}
async function readDirectory(kind,id){
 if(typeof api==='function')return api(kind,id)
 const r=await fetch('/api/'+kind+'/'+encodeURIComponent(id))
 if(!r.ok)throw Error()
 return r.json()
}
function sameAnime(a,b){
 const names=s=>s.split(/[／/]/).map(animeKey).filter(n=>n.length>=2)
 return animeKey(a)===animeKey(b)||names(a).some(n=>names(b).includes(n))
}
function siteResults(key,html,query){
 const site=asterDirectories[key],found=new Map(),q=animeKey(query)
 if(!q)return []
 for(const [,attrs,text] of html.matchAll(/<a\s+([^>]{1,2400})>\s*([^<]{0,180})/gi)){
  const href=attrs.match(/(?:^|\s)href=["']([^"']+)["']/i)?.[1]||''
  const path=href.startsWith(site.origin+'/')?href.slice(site.origin.length):href
  if(!path.startsWith(site.show))continue
  const id=path.slice(site.show.length).match(/^(\d{1,9})\.html$/)?.[1]
  const name=(attrs.match(/(?:^|\s)title=["']([^"']+)["']/i)?.[1]||text).replace(/&amp;/g,'&').trim()
  if(id&&animeKey(name).includes(q)&&!found.has(id))found.set(id,{id,name,key})
 }
 return [...found.values()].sort((a,b)=>Number(animeKey(b.name)===q)-Number(animeKey(a.name)===q))
}
function siteEpisodes(key,html,id){
 const site=asterDirectories[key],nums=new Set()
 for(const [,href,label] of html.matchAll(/<a\s+[^>]{0,1200}?\bhref=["']([^"']+)["'][^>]{0,800}>\s*(?:(?:第|EP\.?)\s*)?(\d{1,5})\s*[集话話回]?\s*<\/a>/gi)){
  const path=href.startsWith(site.origin+'/')?href.slice(site.origin.length):href
  const prefix=site.play+id+'-'
  if(path.startsWith(prefix)&&/^\d{1,4}-\d{1,6}\.html$/.test(path.slice(prefix.length))&&+label>0)nums.add(+label)
 }
 return [...nums].sort((a,b)=>b-a).map(n=>[n,'第 '+n+' 集'])
}
function onlineLookup(host,query,close,local){
 const panel=document.createElement('section')
 panel.style.cssText='position:fixed;inset:0;z-index:60;background:#141114;color:#fff7f4;overflow:auto;font:15px system-ui;padding:calc(16px + env(safe-area-inset-top)) 16px 40px'
 const btn=(parent,name,action)=>{
  const b=document.createElement('button');b.textContent=name
  b.style.cssText='color:#fff7f4;background:#2b2329;border:none;border-radius:13px;min-height:44px;text-align:left;padding:12px 15px;font:600 15px system-ui'
  b.onclick=action;parent.append(b);return b
 }
 const header=document.createElement('div');header.style.cssText='display:flex;gap:16px;align-items:center'
 panel.append(header)
 const back=btn(header,'‹ 返回',()=>window.asterBack())
 const title=document.createElement('strong');header.append(title)
 const results=document.createElement('div'),detail=document.createElement('div')
 panel.append(results,detail)
 const hitsBySite={},pendingSearch={}
 let generation=0
 const display=()=>{
  host.replaceChildren(panel);title.textContent=query;results.hidden=false;detail.hidden=true
  window.asterBack=()=>{generation++;host.replaceChildren();close()}
 }
 display()
 async function open(hit){
  const seq=++generation
  title.textContent=hit.name;results.hidden=true;detail.hidden=false;detail.textContent='正在读取选集…'
  window.asterBack=()=>{generation++;display()}
  try{
   const html=hit.episodes?'':await readDirectory(hit.key+'Show',hit.id).catch(()=>'')
   if(seq!==generation)return
   const primary=hit.episodes?Array.from({length:hit.episodes},(_,i)=>[hit.episodes-i,'第 '+(hit.episodes-i)+' 集']):siteEpisodes(hit.key,html,hit.id)
   const cache={[hit.key]:{id:hit.id,html}}
   const other=hit.key==='bus'?'sakura':'bus'
   if(hit.episodes){cache[hit.key].lines=hit.lines;cache[other]={id:hit.other};window.asterBack=()=>{generation++;host.replaceChildren();close()}}
   if(!local&&pendingSearch[other])await pendingSearch[other]
   if(seq!==generation)return
   const matches=(hitsBySite[other]||[]).filter(x=>sameAnime(hit.name,x.name))
   const eps=primary.slice()
   if(matches.length===1){
    const id=matches[0].id
    cache[other]={id}
    try{
     const second=await readDirectory(other+'Show',id)
     if(seq!==generation)return
     if(second){
      cache[other].html=second
      const seen=new Set(primary.map(row=>row[0]))
      eps.push(...siteEpisodes(other,second,id).filter(row=>!seen.has(row[0])))
      eps.sort((a,b)=>b[0]-a[0])
     }
    }catch{}
   }
   if(!eps.length)throw Error()
   detail.replaceChildren()
   const grid=document.createElement('div')
   grid.style.cssText='margin-top:16px;display:grid;grid-template-columns:repeat(auto-fill,minmax(98px,1fr));gap:8px'
   detail.append(grid)
   for(const [n,label] of eps)btn(grid,label,()=>{
    const backToResults=window.asterBack
    const showAgain=()=>{host.replaceChildren(panel);window.asterBack=backToResults}
    const pick={preferred:asterDirectories[primary.some(row=>row[0]===n)?hit.key:other].name,cache}
    mountPlayer(host,hit.name,-(Number(hit.id)*2+(hit.key==='bus'?1:0)+2),n,label,[pick],eps,showAgain)
   })
  }catch{if(seq===generation){detail.textContent='暂时没有可用选集  ';btn(detail,'重试',()=>open(hit))}}
 }
 for(const [key,site] of Object.entries(asterDirectories)){
  if(local){open(local);return}
  const h=document.createElement('h3');h.textContent=site.name;h.style.color='#ffab98';results.append(h)
  const list=document.createElement('div');list.style.cssText='display:grid;gap:8px';results.append(list)
  async function load(){
   list.textContent='搜索中…'
   try{
    const rows=siteResults(key,await readDirectory(key+'Search',query.trim()),query)
    if(!rows.length&&query.includes(' ')){
      const compact=query.replace(/\s+/g,'')
      if(compact)rows.push(...siteResults(key,await readDirectory(key+'Search',compact),compact))
    }
    hitsBySite[key]=rows
    list.replaceChildren()
    if(!rows.length)list.textContent='未找到匹配的番剧'
    for(const hit of rows)btn(list,hit.name,()=>open(hit))
   }catch{list.textContent='连接失败';btn(list,'重新搜索',load)}
  }
  pendingSearch[key]=load()
 }
}
// Only read links from the site. Never attach third-party markup to the app.
const asterDirectories={
 sakura:{name:'樱花动漫',origin:'https://yhdmm.cc',search:'/search?search=',show:'/vod/',play:'/play/',seeds:{'名侦探柯南':'1280','吞噬星空':'1815'}},
 bus:{name:'动漫巴士',origin:'https://m.dm84.tv',search:'/s----------.html?wd=',show:'/v/',play:'/p/',seeds:{'名侦探柯南':'91','吞噬星空':'35'}}
}
function directoryLinks(site,html,title,id,number){
 const found=new Set()
 const normal=s=>s.replace(/&amp;/g,'&').replace(/\s/g,'').toLowerCase()
 const anchors=/<a\s+([^>]{1,2400})>\s*([^<]{0,180})/gi
 for(const [,attrs,text] of html.matchAll(anchors)){
  const href=attrs.match(/(?:^|\s)href=["']([^"']+)["']/i)?.[1]
  if(!href)continue
  const path=href.startsWith(site.origin+'/')?href.slice(site.origin.length):href
  if(!id){
   if(!path.startsWith(site.show))continue
   const key=path.slice(site.show.length).match(/^(\d{1,9})\.html$/)?.[1]
   const label=attrs.match(/(?:^|\s)title=["']([^"']+)["']/i)?.[1]||text
   if(key&&sameAnime(normal(label),normal(title)))found.add(key)
  }else if(path.startsWith(site.play+id+'-')&&/^\d{1,4}-\d{1,6}\.html$/.test(path.slice((site.play+id+'-').length))){
   const n=text.trim().match(/^(?:(?:第|EP\.?)\s*)?(\d{1,5})\s*[集话話回]?$/i)?.[1]
   if(n&&Number(n)===number)found.add(site.origin+path)
  }
 }
 return [...found]
}
async function directoryTarget(key,title,episode,label,read,cache){
 const site=asterDirectories[key]
 const search={suffix:'未匹配'}
 const n=episode?Number(label.match(/^第\s*(\d{1,5})\s*[集话]/)?.[1]):1
 let id=cache.id||Object.prototype.hasOwnProperty.call(site.seeds,title)&&site.seeds[title]
 if(!id){
  const hits=directoryLinks(site,await read(key+'Search',title.split(/[／/]/)[0]),title)
  if(hits.length!==1)return search
  id=hits[0]
 }
 cache.id=id
 const show={suffix:'无对应集数'}
 if(!n)return show
 if(key==='bus'&&cache.lines){
  const urls=cache.lines.map(line=>site.origin+site.play+id+'-'+line+'-'+n+'.html')
  return {url:urls[0],urls,suffix:'第 '+n+' 集'}
 }
 try{
  if(!cache.html)cache.html=await read(key+'Show',id)
  const urls=directoryLinks(site,cache.html,title,id,n)
  if(urls.length)return {url:urls[0],suffix:'第 '+n+' 集',urls}
 }catch{}
 return show
}
// Parse data only. Never mount a search, season or episode page.
function mediaOnly(value){
 const u=new URL(value)
 if(u.protocol!=='https:'||u.username||u.password||u.port||
   !/^(?:[a-z0-9-]+\.)+(?:ppqrrs\.com|dious\.cc)$/.test(u.hostname)||
   !/\.(?:mp4|m3u8)$/i.test(u.pathname))throw Error('unsupported media')
 return {direct:true,url:u.href}
}
async function resolveLine(key,page,read){
 const site=asterDirectories[key],prefix=site.origin+site.play
 if(!page.startsWith(prefix))throw Error()
 const id=page.slice(prefix.length).match(/^(\d{1,9}-\d{1,4}-\d{1,6})\.html$/)?.[1]
 if(!id)throw Error()
 const html=await read(key+'Episode',id)
 for(const [tag] of html.matchAll(/<iframe\s+[^>]{1,4096}>/gi)){
  const src=tag.match(/\ssrc=["'](https:\/\/[^"']+)["']/i)?.[1]
  if(!src)continue
  const u=new URL(src.replace(/&amp;/g,'&'))
  if(u.username||u.password||u.port)continue
  if(key==='bus'&&u.hostname==='hhjx.hhplayer.com'&&u.pathname==='/'&&/^[a-f0-9]{32,4096}$/i.test(u.searchParams.get('url')||'')){
   return {url:u.origin+'/?url='+u.searchParams.get('url'),embed:true}
  }
  if(key!=='sakura'||!/\sid=["']playPath["']/i.test(tag))continue
  if(u.hostname==='www.shankubf.com'&&u.pathname==='/m3u8/')return mediaOnly(u.searchParams.get('url'))
  if(u.origin===site.origin&&u.pathname==='/yzmplay/'+id){
   const data=await read('sakuraMedia',id)
   return mediaOnly(data.match(/"url"\s*:\s*"(https:\/\/[^"]+)"/)?.[1])
  }
 }
 throw Error('no compatible player')
}
function asterOptions(title,series,episode,choices){
 const base='https://player.bilibili.com/player.html?seasonId='+Number(series)
 const first=choices.find(c=>c.first)?.first
 const eid=Number(episode)||Number(first)||0
 const out=[{name:'哔哩哔哩',url:base+(eid?'&episodeId='+eid:'')+'&autoplay=1&danmaku=0'}]
 const add=v=>{if(!out.some(x=>x.url===v.url))out.push(v)}
 for(const v of choices){
  if(v.list&&/^[a-zA-Z0-9_-]{20,100}$/.test(v.list))add({name:v.name,url:'https://www.youtube.com/embed/videoseries?playsinline=1&list='+v.list})
  if(!v.page)continue
  try{
   const u=new URL(v.page),path=u.pathname
   if(u.protocol!=='https:'||u.username||u.password||u.port)continue
   if(u.hostname==='www.youtube.com'){
    const id=u.searchParams.get('v'),list=u.searchParams.get('list')
    if(path==='/watch'&&/^[\w-]{11}$/.test(id||''))add({name:v.name,url:'https://www.youtube.com/embed/'+id+'?playsinline=1'})
    if(path==='/playlist'&&/^[\w-]{20,100}$/.test(list||''))add({name:v.name+'（整季）',url:'https://www.youtube.com/embed/videoseries?playsinline=1&list='+list})
   }
  }catch{}
 }
 for(const [key,site] of Object.entries(asterDirectories)){
  add({name:site.name,directory:key,url:'directory:'+key})
 }
 return out
}
function customVideo(value){
 const u=new URL(value)
 if(u.protocol!=='https:'||u.username||u.password)throw Error()
 const id=u.searchParams.get('v')||u.pathname.split('/').pop()
 if(['www.youtube.com','m.youtube.com','youtu.be'].includes(u.hostname)&&/^[\w-]{11}$/.test(id))
  return {name:'YouTube',url:'https://www.youtube.com/embed/'+id+'?playsinline=1'}
 if(u.hostname==='v.qq.com'&&/^[a-z0-9]{11}\.html$/i.test(id))
  return {name:'腾讯视频',url:'https://v.qq.com/txp/iframe/player.html?vid='+id.slice(0,-5)}
 const y=u.pathname.match(/\/id_([A-Za-z0-9=]+)\.html/)
 if(u.hostname==='v.youku.com'&&y)return {name:'优酷',url:'https://player.youku.com/embed/'+y[1]}
 return {name:'自备视频',direct:true,url:u.href}
}
// Aster's controls remain outside the provider iframe. No redirect or popup permissions.
function mountPlayer(host, title, series, episode, label, choices, episodes, close) {
  if(series===-1)return onlineLookup(host,title,close,choices[0])
  const sheet=document.createElement('style')
  sheet.textContent=`
  .av{position:fixed;z-index:50;inset:0;color:#fff7f4;background:#141114;display:flex;flex-direction:column;overflow:hidden;padding:env(safe-area-inset-top) 0 env(safe-area-inset-bottom);font:15px system-ui}
  .av *{box-sizing:border-box}.av button{font:600 14px system-ui;background:#2b2329;color:#fff7f4;border:0;padding:11px 15px;border-radius:13px;min-height:43px;white-space:nowrap}
  .av button.active{background:#ff9d89;color:#2a1318}.av header,.av footer,.av nav{display:flex;align-items:center;gap:9px;padding:10px 14px;overflow-x:auto;flex:none}
  .av header strong,.av footer span{flex:1;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
  .av footer{border-bottom:1px solid #3b2c34}.av footer span,.av p{color:#d1bdc1;font-size:13px}
  .av .clock:not([hidden]){display:flex;align-items:center;gap:8px;justify-content:center;padding:8px;flex:none}
  .av .clock input{width:68px;font-size:16px;background:#2b2329;color:white;border:none;border-radius:10px;padding:10px}
  .av .clock button{background:#ff9d89;color:#2a1318}
  .av .stage{position:relative;height:clamp(200px,56.25vw,50vh);background:#000;flex:none}
  .av iframe,.av video{display:block;width:100%;height:100%;border:0;background:black}
  .av .items{padding:10px 15px;overflow:auto;flex:1}.av h3{font-size:18px;margin:6px 0 14px}
  .av .items button{display:block;width:100%;text-align:left;white-space:normal;margin-bottom:7px}
  .av nav{flex-wrap:wrap;max-height:35vh;overflow-y:auto}.av nav p{margin:0;flex-basis:100%}.av nav[hidden]{display:none}.av.big .items,.av.big header{display:none}.av.big .stage{flex:1;min-height:0}
  .av .party{padding:10px 14px;background:#211b20;overflow:auto;max-height:31vh;flex:none}
  .av .party div:not([hidden]){display:flex;align-items:center;gap:6px}
  .av .party input{flex:1;min-width:0;border:1px solid #66444b;border-radius:10px;color:white;background:#181417;padding:10px 8px;font:16px monospace}
  .av .party button{padding:10px}.av .party .entry button:first-child,.av .count{background:#ff9d89;color:#161422}
  .av .party p{margin:8px 0 4px}.av header button:last-child{color:#ff9d89}
  .av .stage{overflow:hidden;background:#060609}
  .av button{min-height:44px;transition:background-color .15s ease-out}
  .av footer{gap:4px;padding:8px}.av footer button{padding:10px 8px}.av footer button:first-child{color:#241117;background:#ff9888}
  .av nav{padding:14px;gap:8px;background:#211b21}.av nav button.search{color:#ffc196;border:1px solid #694437}
  .av .items button{line-height:1.5;margin-bottom:8px;padding:13px 16px}
  .av header{padding:12px}.av header strong{font-size:16px}
  .av header button:last-child{background:#49262b}
  .av .party input,.av nav input{margin:0}
  @media(prefers-reduced-motion:reduce){.av button{transition:none}}
  @media(max-width:520px){.av footer{flex-wrap:wrap;justify-content:space-between}.av footer span{order:-1;flex:0 0 100%;text-align:center}}
  .av button:focus-visible{outline:2px solid #ffb39d}
  `
  const panel=document.createElement('section')
  panel.className='av'
  panel.innerHTML='<header><button>‹ 返回</button><strong></strong></header><div class="stage"></div><footer><button>换源</button><span></span><button>重试</button><button>全屏</button><button class="jump" hidden>跳转</button></footer><form class="clock" hidden><input type="number" inputmode="numeric" min="0" max="9999" name="minutes" aria-label="分钟" required>分<input type="number" inputmode="numeric" min="0" max="59" name="seconds" aria-label="秒" required>秒<button type="submit">跳到这里</button></form><nav hidden></nav><div class="items"><h3></h3><div></div></div>'
  host.asterEpisodes=null
  host.replaceChildren(sheet,panel)
  const find=s=>panel.querySelector(s)
  const stage=find('.stage'),nav=find('nav'),state=find('footer span'),items=find('.items div')
  const [change,retry,expand]=panel.querySelectorAll('footer button')
  const film=series===0
  const initial=choices.slice()
  let timeout,hls,cleanupVideo
  let selected=0,last=0,track=null,version=0
  const key='aster-time-'+episode
  if(film)try{last=Number(localStorage.getItem(key))||0}catch{}
  if(film&&window.asterStart>0)last=window.asterStart/1000
  let stopParty=()=>{}
  const remember=()=>{
    if(!track||!film||track.ended||track.currentTime<1)return
    last=track.currentTime
    try{localStorage.setItem(key,String(last))}catch{}
  }
  function destroy(){
    window.asterFrameFailed=null;cleanupVideo?.();cleanupVideo=null
    find('.clock').hidden=true;find('.jump').hidden=true
    clearTimeout(timeout);version++;remember()
    if(hls){hls.destroy();hls=null}
    if(track){track.onerror=null;track.pause();track.removeAttribute('src');track.load();track=null}
    stage.replaceChildren()
  }
  function exit(){host.asterEpisodes=null;stopParty();destroy();host.replaceChildren();close()}
  find('header button').onclick=exit
  find('header strong').textContent=title
  const directories={sakura:{},bus:{}}
  if(series<0&&initial[0]?.cache)Object.assign(directories,initial[0].cache)
  let activeDirectory=null,activeLine=0,lineCount=0
  const another=document.createElement('button')
  another.textContent='换线';another.hidden=true
  change.after(another)
  another.onclick=()=>select(selected,(activeLine+1)%lineCount)
  const recentLine={}
  const sourceLabel=(name,n)=>name+' 线路 '+(n+1)
  async function select(index,line=0,attempt=0,target=null,allowAlternate=true){
    destroy()
    if(target!==null)last=target
    const token=version
    let entry=choices[index]
    selected=index;another.hidden=true;lineCount=0
    nav.querySelectorAll(".route").forEach(b=>b.remove())
    for(const [i,b] of [...nav.querySelectorAll('button.source')].entries())b.classList.toggle('active',i===index)
    if(!entry){state.textContent='暂无内嵌源';nav.hidden=false;return}
    state.textContent=entry.name
    if(!film&&!entry.search&&!entry.custom&&!entry.directory)try{localStorage.setItem('preferred-'+series,entry.name)}catch{}
    window.asterFrameFailed=null
    nav.hidden=true
    let failed=false
    const fail=(message)=>{if(token===version&&!failed){
      failed=true
      clearTimeout(timeout)
      if(allowAlternate&&entry.directory&&lineCount<=1&&series<0){
        const alt=choices.findIndex(x=>x.directory&&x.directory!==entry.directory&&directories[x.directory]?.id)
        if(alt>=0){select(alt,0,0,null,false);return}
      }
      if(allowAlternate&&entry.directory&&lineCount>1){
        select(index,(line+1)%lineCount,0,null,false);return
      }
      if(film&&index<choices.length-1){select(index+1);return}
      state.textContent=typeof message==='string'?message:'播放失败，请换线';nav.hidden=false
    }}
    activeDirectory=entry.directory;activeLine=line
    if(entry.directory){
      state.textContent='正在匹配'+entry.name
      const read=readDirectory
      let result
      try{result=await directoryTarget(entry.directory,title,episode,label,read,directories[entry.directory])}
      catch{fail('读取片源失败，请重试');return}
      if(token!==version)return
      if(!Number(episode)&&result.urls?.length)find('h3').textContent=title+'  '+result.suffix
      if(!result.urls?.length){fail('未匹配到本集，请换源');return}
      if(!result.urls?.[line])line=activeLine=0
      state.textContent=entry.name+' '+result.suffix
      const route=result.urls[line]
      lineCount=result.urls.length
      another.hidden=lineCount<2
      recentLine[entry.directory]=line
      if(result.urls?.length>1){
        const source=nav.querySelectorAll('button.source')[index]
        source?.classList.remove('active')
        const group=document.createElement('div');group.className='route'
        const label=document.createElement('strong');label.textContent=entry.name;label.style.cssText='align-self:center;white-space:nowrap;margin-right:6px'
        group.append(label)
        group.style.cssText='display:flex;gap:6px;flex-basis:100%;overflow:auto'
        result.urls.forEach((url,i)=>{
          const b=document.createElement('button');b.textContent='线路 '+(i+1);b.setAttribute('aria-pressed',String(line===i))
          b.classList.toggle('active',line===i);b.onclick=()=>select(index,i,0,null,false);group.append(b)
        })
        nav.insertBefore(group,nav.querySelector("p"))
      }
      state.textContent=entry.name+' 正在读取线路 '+(line+1)
      try{
        const resolved=await resolveLine(entry.directory,route,read)
        if(token!==version)return
        entry={...entry,...resolved,name:lineCount>1?sourceLabel(entry.name,line):entry.name}
        state.textContent=entry.name
      }catch{fail('线路不可用，请换线');return}
    }
    timeout=setTimeout(()=>{if(token===version&&!stage.querySelector('video,iframe')?.dataset.loaded){state.textContent='可换源重试';nav.hidden=false}},11000)
    if(film||entry.direct){
      const video=document.createElement('video');track=video
      video.controls=true;video.playsInline=true;video.autoplay=true;video.preload='metadata'
      const resumeAt=last
      let pending=resumeAt||null,restoring=resumeAt>0,recovering=false,stallTimer,wasPlaying=true
      const current=()=>token===version&&track===video
      const resetTimers=()=>{clearTimeout(timeout);clearTimeout(stallTimer)}
      const position=()=>pending??(Number.isFinite(video.currentTime)?video.currentTime:0)
      const recover=()=>{
        if(!current()||recovering)return
        resetTimers()
        if(!entry.directory||attempt>=1){fail('暂时无法播放，请换线');return}
        recovering=true
        const target=position()
        state.textContent='正在恢复播放'
        select(index,line,attempt+1,target,allowAlternate)
      }
      function buffering(){
        if(!current())return
        resetTimers()
        state.textContent=video.seeking?'正在跳转':'正在缓冲'
        stallTimer=setTimeout(()=>{
          if(!current()||video.ended||video.readyState>=3)return
          if(hls){hls.stopLoad();hls.startLoad(position())}
          if(current())stallTimer=setTimeout(()=>{if(current()&&!video.ended&&video.readyState<3)recover()},15000)
        },12000)
      }
      video.onplaying=()=>{
        if(!current())return
        wasPlaying=true
        state.textContent=entry.name;video.dataset.loaded="1";resetTimers()
      }
      video.onloadedmetadata=()=>{
        if(!current())return
        const d=video.duration
        if(restoring&&Number.isFinite(d)&&d>0){
          restoring=false
          if(resumeAt<d-0.25)video.currentTime=resumeAt
          else pending=null
        }
      }
      video.onwaiting=buffering
      video.onseeking=()=>{
        if(!current())return
        if(!restoring)pending=video.currentTime
        buffering()
      }
      video.onseeked=()=>{
        if(!current())return
        if(video.readyState>=3){resetTimers();state.textContent=video.paused?'点击播放':entry.name}
        if(wasPlaying&&video.paused&&!video.ended)video.play().catch(()=>{})
      }
      video.onpause=()=>{if(current()&&!video.seeking&&!video.error)wasPlaying=false}
      video.oncanplay=()=>{
        if(!current())return
        resetTimers()
        state.textContent=video.paused?'点击播放':entry.name
      }
      video.ontimeupdate=()=>{
        if(!current()||video.seeking||video.error||video.readyState<2)return
        if(pending!==null&&Math.abs(video.currentTime-pending)<3)pending=null
        if(!film)last=position()
        else remember()
      }
      video.onended=()=>{if(!current())return;resetTimers();last=0;pending=null;if(film)try{localStorage.removeItem(key)}catch{}}
      video.onerror=recover
      const jump=find('.jump')
      jump.hidden=false
      jump.onclick=()=>{
        const form=find('.clock')
        form.hidden=!form.hidden
        if(!form.hidden){
          const n=Math.floor(position())
          form.minutes.value=Math.floor(n/60);form.seconds.value=n%60
          form.minutes.focus();form.minutes.select()
        }
      }
      find('.clock').onsubmit=e=>{
        e.preventDefault()
        const form=e.currentTarget,seconds=Number(form.minutes.value)*60+Number(form.seconds.value)
        if(!current()||!Number.isFinite(video.duration)||video.duration<=0){state.textContent='等待视频加载';return}
        if(seconds>=video.duration){state.textContent='超过视频时长';return}
        form.hidden=true;pending=last=seconds;wasPlaying=true
        video.currentTime=seconds
        video.play().catch(()=>{})
      }
      cleanupVideo=()=>{resetTimers();if(!film&&!video.ended)last=position()}
      buffering()
      stage.append(video)
      if(entry.directory&&/\.m3u8(?:\?|$)/i.test(entry.url)&&window.Hls?.isSupported()&&!/iPhone|iPad|iPod/.test(navigator.userAgent)){
        const engine=hls=new window.Hls({enableWorker:false,startPosition:resumeAt||-1,maxBufferLength:24,backBufferLength:30})
        engine.on(window.Hls.Events.ERROR,(_,info)=>{if(info.fatal&&current())recover()})
        engine.attachMedia(video)
        engine.loadSource(entry.url)
      }else video.src=entry.url
    }else{
      if(!/^https:\/\/(?:player\.bilibili\.com\/player\.html\?|www\.youtube\.com\/embed\/|player\.youku\.com\/embed\/|v\.qq\.com\/txp\/iframe\/player\.html\?|hhjx\.hhplayer\.com\/\?url=)/.test(entry.url)){fail('不支持网页播放');return}
      const frame=document.createElement('iframe')
      frame.title=entry.name
      frame.setAttribute('sandbox','allow-scripts allow-same-origin allow-presentation')
      frame.setAttribute('allow','autoplay; encrypted-media; picture-in-picture')
      frame.referrerPolicy='strict-origin-when-cross-origin'
      frame.onload=()=>{if(token===version){frame.dataset.loaded='1';clearTimeout(timeout)}};frame.onerror=fail
      window.asterFrameFailed=url=>{if(token===version&&url===entry.url)fail('平台加载失败，请换线')}
      frame.src=entry.url;stage.append(frame)

    }
  }
  function render(usePreference=false){
    nav.replaceChildren()
    if(!film){
      choices=asterOptions(title,series,episode,initial).filter(x=>series>=0||x.directory)
    }
    find('h3').textContent=label||title
    choices.forEach((src,i)=>{
      const button=document.createElement('button')
      if(src.list)src.url='https://www.youtube.com/embed/videoseries?playsinline=1&list='+encodeURIComponent(src.list)
      button.className='source';button.textContent=src.name;button.onclick=()=>select(i,recentLine[src.directory]||0,0,null,false);nav.append(button)
    })
    const note=document.createElement('p')
    note.textContent=choices.length<2?'当前没有其他可内嵌来源。':film?'切换线路时保留播放进度。':''
    note.hidden=!note.textContent;nav.append(note)
    if(!film){
      const input=document.createElement('input')
      input.type='url';input.placeholder='视频直链或分享链接';input.setAttribute('aria-label',input.placeholder)
      input.style.cssText='flex:1;min-width:130px;border:0;background:#2b2329;color:white;border-radius:12px;padding:12px;font-size:16px'
      const add=document.createElement('button')
      add.textContent='使用链接'
      add.onclick=()=>{
        let item
        try{item=customVideo(input.value.trim())}catch{note.hidden=false;note.textContent='请填写 HTTPS 视频地址';return}
        choices=choices.filter(x=>!x.custom)
        choices.push({...item,custom:true})
        input.value='';select(choices.length-1)
      }
      nav.append(input,add)
    }
    let preferred=0
    if(!film&&usePreference)try{
      const wanted=initial.find(x=>x.preferred)?.preferred||(!Number(episode)&&localStorage.getItem('preferred-'+series))
      preferred=Math.max(0,choices.findIndex(x=>x.name===wanted))
    }catch{}
    if(activeDirectory)preferred=Math.max(0,choices.findIndex(x=>x.directory===activeDirectory))
    if(series<0&&activeDirectory){
      const hasEpisode=key=>directories[key].lines||directories[key].html&&directoryLinks(asterDirectories[key],directories[key].html,title,directories[key].id,episode).length
      if(!hasEpisode(activeDirectory)){
        const other=choices.findIndex(x=>hasEpisode(x.directory))
        if(other>=0)preferred=other
      }
    }
    select(preferred,recentLine[choices[preferred]?.directory]||0)
    if(!film&&!Number(episode)&&!choices[preferred]?.directory)nav.hidden=false
  }
  change.onclick=()=>{nav.hidden=!nav.hidden}
  retry.onclick=()=>select(selected,activeLine,0,null,false)
  expand.onclick=()=>{expand.textContent=panel.classList.toggle('big')?'还原':'全屏'}
  window.asterBack=()=>{if(!nav.hidden)nav.hidden=true;else if(panel.classList.contains('big'))expand.click();else exit()}
  if(matchMedia('(orientation: landscape) and (max-height: 600px)').matches&&!(window.asterStart>=0))expand.click()
  if(film){
    const by=document.createElement('p');by.textContent=label;items.append(by);label=title
  }else{
    const populate=rows=>{
    if(!panel.isConnected||items.childElementCount)return
    for(const ep of rows){
      const b=document.createElement('button');b.textContent=ep[1];b.classList.toggle('active',ep[0]===episode)
      b.onclick=()=>{destroy();last=0;episode=ep[0];try{localStorage.setItem("last"+series,JSON.stringify(episode))}catch{}label=ep[1];for(const x of items.children)x.classList.toggle('active',x===b);render()}
      items.append(b)
    }
    }
    populate(episodes)
    if(!episodes.length)host.asterEpisodes=populate
  }
  render(true)
  stopParty=watchTogether(panel,()=>String(series)+'/'+episode,()=>track,window.asterStart>=0)
  if(window.asterStart>=0&&panel.classList.contains('big'))expand.click()
}
