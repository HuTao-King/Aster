// Scriptable native host. Only library lookups go through the bridge.
const view = new WebView()
const page = /*BUNDLE*/""
view.shouldAllowRequest = req => /^(https:|data:|blob:|about:blank)/i.test(req.url)
await view.loadHTML(page, 'https://aster.localhost/')
async function requestData(kind,id) {
  if(/^(sakura|bus)(Search|Show|Episode|Media)$/.test(kind)){
    if(kind==='busMedia'||/(Episode|Media)$/.test(kind)&&!/^\d{1,9}-\d{1,4}-\d{1,6}$/.test(id)||!id||id.length>180||kind.endsWith('Show')&&!/^\d{1,9}$/.test(id))throw Error()
    const paths={sakuraSearch:'https://yhdmm.cc/search?search=',busSearch:'https://m.dm84.tv/s----------.html?wd=',sakuraShow:'https://yhdmm.cc/vod/',busShow:'https://m.dm84.tv/v/',sakuraEpisode:'https://yhdmm.cc/play/',busEpisode:'https://m.dm84.tv/p/',sakuraMedia:'https://yhdmm.cc/yzmplay/'}
    const lookup=new Request(paths[kind]+encodeURIComponent(id)+(/(Show|Episode)$/.test(kind)?'.html':''))
    lookup.timeoutInterval=10
    lookup.onRedirect=()=>null
    const html=await lookup.loadString()
    if(lookup.response.statusCode!==200||html.length>4000000)throw Error()
    return html
  }
  let query
  if (kind==='index' && (id==='1'||id==='4'))
    query='season/index/result?season_type='+id+'&order=0&sort=0&page=1&pagesize=100&type=1'
  else if(kind==='episodes' && /^[1-9][0-9]{0,9}$/.test(id))
    query='view/web/season?season_id='+id
  else throw Error('Unsupported lookup')
  const req = new Request('https://api.bilibili.com/pgc/'+query)
  req.timeoutInterval=12
  req.headers={'User-Agent':'Aster/0.8.4 iPhone'}
  const data=await req.loadJSON()
  if (data.code!==0)throw Error('Unavailable')
  return data
}
let closed=false
async function listen(){
  while(!closed){
    const next=await view.evaluateJavaScript('window.asterTake(completion)',true)
    if(!next || !Number.isSafeInteger(next.n))return
    let data=null
    try { data=await requestData(next.kind,String(next.id)) } catch {}
    if(!closed)await view.evaluateJavaScript('window.asterAnswer('+next.n+','+JSON.stringify(data)+');void 0',false)
  }
}
const shown=view.present(true)
listen().catch(()=>{})
await shown
closed=true
Script.complete()
