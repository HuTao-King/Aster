// Aster's controls remain outside the provider iframe. No redirect or popup permissions.
function mountPlayer(host, title, series, episode, label, choices, episodes, close) {
  const sheet=document.createElement('style')
  sheet.textContent=`
  .av{position:fixed;z-index:50;inset:0;color:#f7f7ff;background:#10101c;display:flex;flex-direction:column;overflow:hidden;padding:env(safe-area-inset-top) 0 env(safe-area-inset-bottom);font:15px system-ui}
  .av *{box-sizing:border-box}.av button{font:600 14px system-ui;background:#242338;color:#f6f4ff;border:0;padding:11px 15px;border-radius:13px;min-height:43px;white-space:nowrap}
  .av button.active{background:#d8ff84;color:#191825}.av header,.av footer,.av nav{display:flex;align-items:center;gap:9px;padding:10px 14px;overflow-x:auto;flex:none}
  .av header strong,.av footer span{flex:1;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
  .av footer{border-bottom:1px solid #2c2b3e}.av footer span,.av p{color:#bdbbd4;font-size:13px}
  .av .stage{position:relative;height:clamp(200px,56.25vw,50vh);background:#000;flex:none}
  .av iframe,.av video{display:block;width:100%;height:100%;border:0;background:black}
  .av .items{padding:10px 15px;overflow:auto;flex:1}.av h3{font-size:18px;margin:6px 0 14px}
  .av .items button{display:block;width:100%;text-align:left;white-space:normal;margin-bottom:7px}
  .av nav{flex-wrap:wrap;max-height:35vh;overflow-y:auto}.av nav p{margin:0;flex-basis:100%}.av nav[hidden]{display:none}.av.big .items,.av.big header{display:none}.av.big .stage{flex:1;min-height:0}
  .av button:focus-visible{outline:2px solid #bbaaff}
  `
  const panel=document.createElement('section')
  panel.className='av'
  panel.innerHTML='<header><button>‹ 返回</button><strong></strong></header><div class="stage"></div><footer><button>换源</button><span></span><button>重试</button><button>全屏</button></footer><nav hidden></nav><div class="items"><h3></h3><div></div></div>'
  host.replaceChildren(sheet,panel)
  const find=s=>panel.querySelector(s)
  const stage=find('.stage'),nav=find('nav'),state=find('footer span'),items=find('.items div')
  const [change,retry,expand]=panel.querySelectorAll('footer button')
  const film=series===0
  let selected=0,last=0,track=null,version=0
  const key='aster-time-'+episode
  if(film)try{last=Number(localStorage.getItem(key))||0}catch{}
  const remember=()=>{
    if(!track||!film||track.ended||track.currentTime<1)return
    last=track.currentTime
    try{localStorage.setItem(key,String(last))}catch{}
  }
  function destroy(){
    version++;remember()
    if(track){track.pause();track.removeAttribute('src');track.load();track=null}
    stage.replaceChildren()
  }
  function exit(){destroy();host.replaceChildren();close()}
  find('header button').onclick=exit
  find('header strong').textContent=title
  function select(index){
    destroy()
    const token=version
    const entry=choices[index]
    selected=index
    for(const [i,b] of [...nav.children].entries())b.classList.toggle('active',i===index&&!choices[index]?.direct)
    if(!entry){state.textContent='暂无内嵌源';nav.hidden=false;return}
    state.textContent=entry.name
    nav.hidden=true
    const fail=()=>{if(token===version){state.textContent='加载失败，请换源';nav.hidden=false}}
    if(film||entry.direct){
      const video=document.createElement('video');track=video
      video.controls=true;video.playsInline=true;video.autoplay=true;video.preload='metadata'
      video.onloadedmetadata=()=>{if(last>0&&last<video.duration-2)video.currentTime=last}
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
      frame.onerror=fail
      frame.src=entry.url;stage.append(frame)
    }
  }
  function render(){
    nav.replaceChildren()
    if(!film){
      choices=choices.filter(x=>x.list)
      if(!Number(episode))choices.unshift({name:"哔哩哔哩（整季）",url:"https://player.bilibili.com/player.html?seasonId="+Number(series)+"&danmaku=0"})
      if(Number(episode)>0)choices.unshift({name:'哔哩哔哩',url:'https://player.bilibili.com/player.html?seasonId='+Number(series)+'&episodeId='+Number(episode)+'&autoplay=1&danmaku=0'})
    }
    find('h3').textContent=label||title
    choices.forEach((src,i)=>{
      const button=document.createElement('button')
      if(src.list)src.url='https://www.youtube.com/embed/videoseries?playsinline=1&list='+encodeURIComponent(src.list)
      button.textContent=src.name;button.onclick=()=>select(i);nav.append(button)
    })
    const note=document.createElement('p')
    note.textContent=choices.length<2?'当前没有其他可内嵌来源。':film?'切换线路时保留播放进度。':'其他平台按整季提供，请在播放列表内选择集数。'
    nav.append(note)
    if(!film){
      const input=document.createElement('input')
      input.type='url';input.placeholder='自己的 HTTPS 视频直链';input.setAttribute('aria-label',input.placeholder)
      input.style.cssText='flex:1;min-width:130px;border:0;background:#242338;color:white;border-radius:12px;padding:12px;font-size:16px'
      const add=document.createElement('button')
      add.textContent='播放'
      add.onclick=()=>{
        let u
        try{u=new URL(input.value)}catch{}
        if(!u||u.protocol!=='https:'||u.username||u.password){note.textContent='请输入有效的 HTTPS 视频直链';return}
        const old=choices.findIndex(x=>x.direct)
        if(old>=0)choices.splice(old,1)
        choices.push({name:'自备视频',direct:true,url:u.href})
        input.value='';select(choices.length-1)
      }
      nav.append(input,add)
    }
    select(0)
  }
  change.onclick=()=>{nav.hidden=!nav.hidden}
  retry.onclick=()=>select(selected)
  expand.onclick=()=>{expand.textContent=panel.classList.toggle('big')?'还原':'全屏'}
  window.asterBack=()=>{if(!nav.hidden)nav.hidden=true;else if(panel.classList.contains('big'))expand.click();else exit()}
  if(matchMedia('(orientation: landscape) and (max-height: 600px)').matches)expand.click()
  if(film){
    const by=document.createElement('p');by.textContent=label;items.append(by);label=title
  }else{
    for(const ep of episodes){
      const b=document.createElement('button');b.textContent=ep[1];b.classList.toggle('active',ep[0]===episode)
      b.onclick=()=>{episode=ep[0];try{localStorage.setItem("last"+series,JSON.stringify(episode))}catch{}label=ep[1];for(const x of items.children)x.classList.toggle('active',x===b);render()}
      items.append(b)
    }
  }
  render()
}
