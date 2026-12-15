const manifest={name:"Aster",short_name:"Aster",start_url:"/",scope:"/",display:"standalone",background_color:"#141114",theme_color:"#141114",icons:[{src:"/icon.png?v=8",type:"image/png",sizes:"256x256"}]}
function bytes(data){return Uint8Array.from(atob(data),v=>v.charCodeAt(0))}
export default {
 async fetch(request){
  const path=new URL(request.url).pathname
  if(!['HEAD','GET'].includes(request.method))return new Response(null,{status:405})
  function serve(type,body,age=0){
   return new Response(request.method==='HEAD'?null:body,{headers:{'Content-Type':type,'Cache-Control':'private, max-age='+age,'X-Content-Type-Options':'nosniff','Referrer-Policy':'strict-origin-when-cross-origin'}})
  }
  if(path==='/manifest.webmanifest')return serve('application/manifest+json',JSON.stringify(manifest),600)
  if(path==='/icon.png'||path==='/apple-touch-icon.png'||path==='/favicon.ico')return serve('image/png',bytes(icon),86400)
  if(path==='/'||path==='/index.html'){
   const etag='"'+revision+'"'
   if(request.headers.get('If-None-Match')===etag)return new Response(null,{status:304,headers:{ETag:etag,'Cache-Control':'private, max-age=120'}})
   const html=new Response(bytes(page)).body.pipeThrough(new DecompressionStream('gzip'))
   const response=serve('text/html; charset=utf-8',html,120)
   response.headers.set('ETag',etag);return response
  }
  const match=path.match(/^\/api\/((?:sakura|bus)(?:Search|Show|Episode|Media))\/([^/]{1,1700})$/)
  if(match){
   try{
    const kind=match[1],value=decodeURIComponent(match[2]),show=kind.endsWith('Show')
    if(kind==='busMedia'||/(Episode|Media)$/.test(kind)&&!/^\d{1,9}-\d{1,4}-\d{1,6}$/.test(value)||!value||value.length>180||show&&!/^\d{1,9}$/.test(value))throw Error()
    const sites={sakuraSearch:'https://yhdmm.cc/search?search=',busSearch:'https://m.dm84.tv/s----------.html?wd=',sakuraShow:'https://yhdmm.cc/vod/',busShow:'https://m.dm84.tv/v/',sakuraEpisode:'https://yhdmm.cc/play/',busEpisode:'https://m.dm84.tv/p/',sakuraMedia:'https://yhdmm.cc/yzmplay/'}
    const url=sites[kind]+encodeURIComponent(value)+(show||kind.endsWith('Episode')?'.html':'')
    const r=await fetch(url,{redirect:'error',signal:AbortSignal.timeout(10000)})
    if(!r.ok||Number(r.headers.get('content-length'))>4000000)throw Error()
    const html=await r.text()
    if(html.length>4000000)throw Error()
    return serve('application/json',JSON.stringify(html),120)
   }catch{return new Response(null,{status:502})}
  }
  let endpoint
  if(/^\/api\/index\/[14]$/.test(path))endpoint='season/index/result?season_type='+path.slice(-1)+'&order=0&sort=0&page=1&pagesize=100&type=1'
  else if(/^\/api\/episodes\/[1-9]\d{0,9}$/.test(path))endpoint='view/web/season?season_id='+path.split('/').pop()
  else return new Response(null,{status:404})
  try{
   const ctrl=new AbortController(),timer=setTimeout(()=>ctrl.abort(),12000)
   try{
    const r=await fetch('https://api.bilibili.com/pgc/'+endpoint,{redirect:'error',headers:{Accept:'application/json','User-Agent':'Aster/0.8.2'},signal:ctrl.signal})
    if(!r.ok)throw Error()
    const payload=await r.json()
    if(payload.code!==0)throw Error()
    return serve('application/json',JSON.stringify(payload),90)
   }finally{clearTimeout(timer)}
  }catch{return new Response('{}',{status:502})}
 }
}
