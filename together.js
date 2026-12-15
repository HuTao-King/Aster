// MQTT 3.1.1 over TLS. Only non-retained, encrypted control packets.
async function partyChannel(code, receive, status){
  const encoder=new TextEncoder(), decode=new TextDecoder()
  const bytes=s=>encoder.encode(s)
  const digest=async s=>new Uint8Array(await crypto.subtle.digest('SHA-256',bytes(s)))
  const hex=b=>Array.from(b,v=>v.toString(16).padStart(2,'0')).join('')
  const key=await crypto.subtle.importKey('raw',await digest('key/'+code),'AES-GCM',false,['encrypt','decrypt'])
  const topic='aster/v1/'+hex(await digest('room/'+code))
  const id=hex(crypto.getRandomValues(new Uint8Array(9)))
  let socket,retry,timeout,stopped=false,ready=false,seq=0,attempt=0
  const seen=new Map()
  const str=s=>[s.length>>8,s.length&255,...bytes(s)]
  function packet(type,body){
    if(!socket||socket.readyState!==1)return
    const header=[type]
    let n=body.length
    do{const v=n%128;n=Math.floor(n/128);header.push(n?v|128:v)}while(n)
    socket.send(new Uint8Array([...header,...body]))
  }
  async function send(data){
    if(!ready)return
    const iv=crypto.getRandomValues(new Uint8Array(12))
    const raw=bytes(JSON.stringify({id,seq:++seq,time:Date.now(),data}))
    const encrypted=await crypto.subtle.encrypt({name:'AES-GCM',iv},key,raw)
    if(ready)packet(48,[...str(topic),...iv,...new Uint8Array(encrypted)])
  }
  async function read(buf){
    if(buf.length<2||buf.length>2048)return
    if(buf[0]===32){
      if(buf[3]!==0)return socket.close()
      packet(130,[0,1,...str(topic),0]);return
    }
    if(buf[0]===144){
      if(buf[4]!==0)return socket.close()
      ready=true;attempt=0;clearTimeout(timeout);status(true);return
    }
    if(buf[0]!==48)return
    let i=1
    while(i<5&&(buf[i++]&128)){}
    if(buf[i]*256+buf[i+1]!==topic.length)return
    i+=2
    if(decode.decode(buf.slice(i,i+topic.length))!==topic)return
    i+=topic.length
    const plain=await crypto.subtle.decrypt({name:'AES-GCM',iv:buf.slice(i,i+12)},key,buf.slice(i+12))
    const m=JSON.parse(decode.decode(plain))
    if(stopped||m.id===id||!Number.isSafeInteger(m.seq)||m.seq<=(seen.get(m.id)||0)||Math.abs(Date.now()-m.time)>60000)return
    seen.set(m.id,m.seq)
    receive(m.data,m.id,m.time)
  }
  function open(){
    const s=socket=new WebSocket('wss://broker.emqx.io:8084/mqtt','mqtt')
    s.binaryType='arraybuffer'
    timeout=setTimeout(()=>s.close(),10000)
    s.onopen=()=>packet(16,[...str('MQTT'),4,2,0,30,...str('ast'+id)])
    s.onmessage=e=>{if(s===socket&&!stopped)read(new Uint8Array(e.data)).catch(()=>{})}
    s.onclose=()=>{
      clearTimeout(timeout);ready=false
      if(stopped)return
      status(false)
      retry=setTimeout(open,Math.min(15000,1500*2**attempt++))
    }
  }
  open()
  return {send,close(){stopped=true;ready=false;clearTimeout(timeout);clearTimeout(retry);socket.close()}}
}

function watchTogether(panel,media,getVideo,openNow){
  const $=s=>panel.querySelector(s)
  const trigger=document.createElement('button')
  trigger.textContent='一起看'
  $('header').append(trigger)
  const box=document.createElement('section')
  box.className='party';box.hidden=!openNow
  box.innerHTML='<div class="entry"><button>创建房间</button><input aria-label="房间码" placeholder="粘贴房间码" autocomplete="off" autocapitalize="none"><button>加入</button></div><div class="joined" hidden><input readonly aria-label="我的房间码"><button>复制</button><button>退出</button></div><p role="status"></p><button class="count" hidden>发起倒计时</button>'
  $('.items').before(box)
  const entry=$('.entry'),joined=$('.joined'),input=$('.entry input'),room=$('.joined input'),msg=$('.party p'),count=$('.count')
  const [create,join]=entry.querySelectorAll('button'),[copy,leave]=joined.querySelectorAll('button')
  let host=false,channel=null,online=false,timer,epoch=0,leader='',latest=null,notice='',until=0,wrong=0,delay=0
  const peers=new Map()
  const video=()=>getVideo()
  function update(){
    const now=Date.now()
    for(const [id,t] of peers)if(now-t>14000)peers.delete(id)
    if(leader&&!peers.has(leader)){leader='';latest=null}
    const linked=host?peers.size>0:!!leader
    count.hidden=!(online&&host&&!video())
    const countdown=until-now
    const text=entry.hidden?
      (!online?'正在连接房间…':wrong>now&&!linked?'片名、集数或播放方式不同，请双方核对':
       countdown>0?'准备播放  '+Math.ceil(countdown/1000):countdown>-1800?'现在点播放':
       !linked?(host?'等待好友加入':'等待房主上线'):
       (host?'房主  /  '+(peers.size+1)+' 人':'已连接房主')+(video()?(host?'  /  由你控制':notice||'  /  跟随播放'):'  /  倒计时后手动播放')):
      (video()?'双方打开同一部影片，由房主控制进度。':'内嵌平台只支持倒计时，双方需手动点播放。')
    msg.textContent=text
    trigger.textContent=entry.hidden?(online?'房间 '+(peers.size+1):'连接中'):'一起看'
  }
  function apply(){
    const v=video()
    if(!v||host||!online||!latest||v.readyState<1||document.hidden)return
    const {pos,playing,rate}=latest
    if(!Number.isFinite(pos)||pos<0||!Number.isFinite(rate)||rate<0.25||rate>4)return
    const target=pos+(playing?Math.min(1,Math.max(0,(Date.now()-latest.sent)/1000))*rate:0)
    if(Math.abs(v.currentTime-target)>(playing?1.1:0.35))v.currentTime=Math.min(target,v.duration||target)
    if(v.playbackRate!==rate)v.playbackRate=rate
    if(!playing){v.pause();notice=''}
    else if(v.paused&&!v.ended)v.play().then(()=>notice='').catch(()=>{notice='  /  请点播放';box.hidden=false})
    else notice=''
  }
  function broadcast(){
    if(!online||!channel)return
    const v=video()
    const data={media:media(),direct:!!v,host,until}
    if(host&&v&&v.readyState>=1)Object.assign(data,{pos:v.currentTime,playing:!v.paused&&!v.ended&&v.readyState>=3,rate:v.playbackRate})
    channel.send(data).catch(()=>{})
  }
  function stop(){
    epoch++;clearInterval(timer);clearTimeout(delay);channel?.close();channel=null;peers.clear()
    latest=null;leader='';host=online=false;until=wrong=0;notice='';input.value=room.value='';entry.hidden=false;joined.hidden=true;update()
  }
  async function start(isHost){
    if(!window.crypto?.subtle){msg.textContent='此环境不支持加密房间，请用 HTTPS 或新版客户端';return}
    const code=isHost?Array.from(crypto.getRandomValues(new Uint8Array(16)),n=>n.toString(16).padStart(2,'0')).join(''):input.value.trim().toLowerCase()
    if(!/^[0-9a-f]{32}$/.test(code)){msg.textContent='请粘贴完整的房间码';return}
    stop();host=isHost;room.value=code;entry.hidden=true;joined.hidden=false;update()
    const gen=epoch
    try{
      const conn=await partyChannel(code,(m,id,sent)=>{
        if(gen!==epoch||!m)return
        if(m.media!==media()||m.direct!==!!video()){wrong=Date.now()+7000;peers.delete(id);update();return}
        const fresh=!peers.has(id)
        peers.set(id,Date.now())
        if(!host&&m.host&&(!leader||leader===id)){
          leader=id;latest={...m,sent}
          if(m.until>until&&m.until<Date.now()+9000){until=m.until;box.hidden=false}
          apply()
        }
        if(fresh)broadcast()
        update()
      },ok=>{if(gen!==epoch)return;online=ok;if(!ok){peers.clear();latest=null;leader=''}update();broadcast()})
      if(gen!==epoch){conn.close();return}
      channel=conn
      let ticks=0
      timer=setInterval(()=>{if(++ticks%10===0)broadcast();update()},300)
    }catch{stop();msg.textContent='连接失败，请重试'}
  }
  trigger.onclick=()=>{box.hidden=!box.hidden;update()}
  create.onclick=()=>start(true);join.onclick=()=>start(false);leave.onclick=stop
  copy.onclick=async()=>{room.select();try{await navigator.clipboard.writeText(room.value);copy.textContent='已复制'}catch{copy.textContent=document.execCommand('copy')?'已复制':'长按复制'}setTimeout(()=>copy.textContent='复制',1800)}
  count.onclick=()=>{until=Date.now()+5000;broadcast();update()}
  const events=['play','playing','pause','seeked','ended','ratechange','waiting','loadedmetadata']
  const changed=e=>{
    if(!online||video()!==e.target)return
    clearTimeout(delay);delay=setTimeout(()=>host?broadcast():apply(),100)
  }
  events.forEach(name=>panel.addEventListener(name,changed,true))
  document.addEventListener('visibilitychange',broadcast)
  update()
  return ()=>{stop();document.removeEventListener('visibilitychange',broadcast);events.forEach(name=>panel.removeEventListener(name,changed,true))}
}
