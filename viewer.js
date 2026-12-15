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
   if(key&&normal(label)===normal(title))found.add(key)
  }else if(path.startsWith(site.play+id+'-')&&/^\d{1,4}-\d{1,6}\.html$/.test(path.slice((site.play+id+'-').length))){
   const n=text.trim().match(/^(?:第\s*)?(\d{1,5})\s*[集话]?$/)?.[1]
   if(n&&Number(n)===number)found.add(site.origin+path)
  }
 }
 return [...found]
}
async function directoryTarget(key,title,episode,label,read,cache){
 const site=asterDirectories[key]
 const search={url:site.origin+site.search+encodeURIComponent(title),suffix:'搜片'}
 const n=episode?Number(label.match(/^第\s*(\d{1,5})\s*[集话]/)?.[1]):1
 let id=cache.id||Object.prototype.hasOwnProperty.call(site.seeds,title)&&site.seeds[title]
 if(!id){
  const hits=directoryLinks(site,await read(key+'Search',title),title)
  if(hits.length!==1)return search
  id=hits[0]
 }
 cache.id=id
 const show={url:site.origin+site.show+id+'.html',suffix:'选集'}
 if(!n)return show
 try{
  if(!cache.html)cache.html=await read(key+'Show',id)
  const urls=directoryLinks(site,cache.html,title,id,n)
  if(urls.length)return {url:urls[0],suffix:'第 '+n+' 集',urls}
 }catch{}
 return show
}
// Keep direct players, exact official show pages and title searches distinct.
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
   if(u.hostname==='v.qq.com'&&/^\/detail\/\w\/[\w-]+\.html$/.test(path))add({name:'腾讯视频选集',page:true,url:'https://v.qq.com/x/cover/'+path.split('/').pop()})
   if(u.hostname==='www.iqiyi.com'&&/^\/[av]_[\w-]+\.html$/.test(path))add({name:'爱奇艺选集',page:true,url:'https://m.iqiyi.com'+path})
  }catch{}
 }
 for(const [key,site] of Object.entries(asterDirectories)){
  add({name:site.name,directory:key,page:true,url:site.origin+site.search+encodeURIComponent(title)})
 }
 const q=encodeURIComponent(title.replace(/[（(][^()（）]*[)）]/g,'').trim()||title)
 add({name:'爱奇艺搜片',page:true,search:true,url:'https://m.iqiyi.com/search.html?key='+q})
 add({name:'腾讯视频搜片',page:true,search:true,url:'https://m.v.qq.com/hippysearch/#/result?query='+q+'&queryFrom=102&keyWord='+q})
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
  const sheet=document.createElement('style')
  sheet.textContent=`
  .av{position:fixed;z-index:50;inset:0;color:#fff7f4;background:#141114;display:flex;flex-direction:column;overflow:hidden;padding:env(safe-area-inset-top) 0 env(safe-area-inset-bottom);font:15px system-ui}
  .av *{box-sizing:border-box}.av button{font:600 14px system-ui;background:#2b2329;color:#fff7f4;border:0;padding:11px 15px;border-radius:13px;min-height:43px;white-space:nowrap}
  .av button.active{background:#ff9d89;color:#2a1318}.av header,.av footer,.av nav{display:flex;align-items:center;gap:9px;padding:10px 14px;overflow-x:auto;flex:none}
  .av header strong,.av footer span{flex:1;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
  .av footer{border-bottom:1px solid #3b2c34}.av footer span,.av p{color:#d1bdc1;font-size:13px}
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
  .av.site:not(.big) .stage{height:clamp(185px,46vh,540px)}
  .av.site:not(.big):has(nav:not([hidden])) .stage{height:30vh}
  .av .stage{overflow:hidden;background:#060609}
  .av button{min-height:44px;transition:background-color .15s ease-out}
  .av footer{gap:6px;padding:10px}.av footer button{padding:10px 12px}.av footer button:first-child{color:#241117;background:#ff9888}
  .av nav{padding:14px;gap:8px;background:#211b21}.av nav button.search{color:#ffc196;border:1px solid #694437}
  .av .items button{line-height:1.5;margin-bottom:8px;padding:13px 16px}
  .av header{padding:12px}.av header strong{font-size:16px}
  .av header button:last-child{background:#49262b}
  .av .party input,.av nav input{margin:0}
  @media(prefers-reduced-motion:reduce){.av button{transition:none}}
  .av button:focus-visible{outline:2px solid #ffb39d}
  `
  const panel=document.createElement('section')
  panel.className='av'
  panel.innerHTML='<header><button>‹ 返回</button><strong></strong></header><div class="stage"></div><footer><button>换源</button><span></span><button>重试</button><button>全屏</button></footer><nav hidden></nav><div class="items"><h3></h3><div></div></div>'
  host.replaceChildren(sheet,panel)
  const find=s=>panel.querySelector(s)
  const stage=find('.stage'),nav=find('nav'),state=find('footer span'),items=find('.items div')
  const [change,retry,expand]=panel.querySelectorAll('footer button')
  const film=series===0
  const initial=choices.slice()
  let timeout,frameObserver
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
    clearTimeout(timeout);version++;remember()
    if(track){track.pause();track.removeAttribute('src');track.load();track=null}
    frameObserver?.disconnect();stage.replaceChildren()
  }
  function exit(){stopParty();destroy();host.replaceChildren();close()}
  find('header button').onclick=exit
  find('header strong').textContent=title
  const directories={sakura:{},bus:{}}
  let activeDirectory=null,activeLine=0
  async function select(index,line=0){
    destroy()
    const token=version
    let entry=choices[index]
    selected=index
    nav.querySelectorAll(".route").forEach(b=>b.remove())
    for(const [i,b] of [...nav.children].entries())b.classList.toggle('active',i===index&&!choices[index]?.direct)
    if(!entry){state.textContent='暂无内嵌源';nav.hidden=false;return}
    panel.classList.toggle('site',!!entry.page)
    state.textContent=entry.name
    if(!film&&!entry.search&&!entry.custom&&!entry.directory)try{localStorage.setItem('preferred-'+series,entry.name)}catch{}
    nav.hidden=true
    const fail=()=>{if(token===version){
      clearTimeout(timeout)
      if(film&&index<choices.length-1){select(index+1);return}
      state.textContent='加载失败';nav.hidden=false
    }}
    activeDirectory=entry.directory;activeLine=line
    if(entry.directory){
      state.textContent='正在匹配'+entry.name
      const read=async(kind,id)=>{
        if(typeof api==='function')return api(kind,id)
        const r=await fetch('/api/'+kind+'/'+encodeURIComponent(id))
        if(!r.ok)throw Error()
        return r.json()
      }
      let result
      try{result=await directoryTarget(entry.directory,title,episode,label,read,directories[entry.directory])}
      catch{result={url:entry.url,suffix:'搜片'}}
      if(token!==version)return
      if(!result.urls?.[line])line=activeLine=0
      state.textContent=entry.name+' '+result.suffix
      entry={...entry,url:result.urls?.[line]||result.url}
      if(result.urls?.length>1){
        const group=document.createElement('div');group.className='route'
        group.style.cssText='display:flex;gap:6px;flex-basis:100%;overflow:auto'
        result.urls.forEach((url,i)=>{
          const b=document.createElement('button');b.textContent=entry.name+' '+(i+1)
          b.classList.toggle('active',line===i);b.onclick=()=>select(index,i);group.append(b)
        })
        nav.insertBefore(group,nav.querySelector("p"))
      }
    }
    timeout=setTimeout(()=>{if(token===version&&!stage.querySelector('video,iframe')?.dataset.loaded){state.textContent='可换源重试';nav.hidden=false}},11000)
    if(film||entry.direct){
      const video=document.createElement('video');track=video
      video.controls=true;video.playsInline=true;video.autoplay=true;video.preload='metadata'
      video.onloadedmetadata=()=>{video.dataset.loaded="1";clearTimeout(timeout);if(last>0&&last<video.duration-2)video.currentTime=last}
      video.ontimeupdate=remember
      video.onended=()=>{last=0;try{localStorage.removeItem(key)}catch{}}
      video.onerror=fail
      video.src=entry.url;stage.append(video)
    }else{
      const frame=document.createElement('iframe')
      frame.title=entry.name
      frame.setAttribute('sandbox','allow-scripts allow-same-origin allow-presentation')
      frame.setAttribute('allow','autoplay; encrypted-media; picture-in-picture')
      frame.referrerPolicy='strict-origin-when-cross-origin'
      frame.onload=()=>{if(token===version){frame.dataset.loaded='1';clearTimeout(timeout)}};frame.onerror=fail
      frame.src=entry.url;stage.append(frame)
      if(entry.page&&!/Android|iPhone|iPad|Mobile/i.test(navigator.userAgent)&&window.ResizeObserver){
        frameObserver=new ResizeObserver(()=>{
          const scale=Math.min(1,stage.clientWidth/1152)
          if(scale>0)frame.style.cssText='transform-origin:top left;transform:scale('+scale+');width:'+100/scale+'%;height:'+100/scale+'%'
        })
        frameObserver.observe(stage)
      }
    }
  }
  function render(usePreference=false){
    nav.replaceChildren()
    if(!film){
      choices=asterOptions(title,series,episode,initial)
    }
    find('h3').textContent=label||title
    choices.forEach((src,i)=>{
      const button=document.createElement('button')
      if(src.list)src.url='https://www.youtube.com/embed/videoseries?playsinline=1&list='+encodeURIComponent(src.list)
      button.className=src.search?'search':src.page?'page':'';button.textContent=src.name;button.onclick=()=>select(i);nav.append(button)
    })
    const note=document.createElement('p')
    note.textContent=choices.length<2?'当前没有其他可内嵌来源。':film?'切换线路时保留播放进度。':'选集与搜片需在平台内选集，播放权限以平台为准。'
    nav.append(note)
    if(!film){
      const input=document.createElement('input')
      input.type='url';input.placeholder='视频直链或分享链接';input.setAttribute('aria-label',input.placeholder)
      input.style.cssText='flex:1;min-width:130px;border:0;background:#2b2329;color:white;border-radius:12px;padding:12px;font-size:16px'
      const add=document.createElement('button')
      add.textContent='使用链接'
      add.onclick=()=>{
        let item
        try{item=customVideo(input.value.trim())}catch{note.textContent='请填写 HTTPS 视频地址';return}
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
    select(preferred,activeDirectory?activeLine:0)
    if(!film&&!Number(episode)&&!choices[preferred]?.page)nav.hidden=false
  }
  change.onclick=()=>{nav.hidden=!nav.hidden}
  retry.onclick=()=>select(selected,activeLine)
  expand.onclick=()=>{expand.textContent=panel.classList.toggle('big')?'还原':'全屏'}
  window.asterBack=()=>{if(!nav.hidden)nav.hidden=true;else if(panel.classList.contains('big'))expand.click();else exit()}
  if(matchMedia('(orientation: landscape) and (max-height: 600px)').matches&&!(window.asterStart>=0))expand.click()
  if(film){
    const by=document.createElement('p');by.textContent=label;items.append(by);label=title
  }else{
    for(const ep of episodes){
      const b=document.createElement('button');b.textContent=ep[1];b.classList.toggle('active',ep[0]===episode)
      b.onclick=()=>{episode=ep[0];try{localStorage.setItem("last"+series,JSON.stringify(episode))}catch{}label=ep[1];for(const x of items.children)x.classList.toggle('active',x===b);render()}
      items.append(b)
    }
  }
  render(true)
  stopParty=watchTogether(panel,()=>String(series)+'/'+episode,()=>track,window.asterStart>=0)
  if(window.asterStart>=0&&panel.classList.contains('big'))expand.click()
}
