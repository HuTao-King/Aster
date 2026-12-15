// Scriptable native host. Only library lookups go through the bridge.
const view = new WebView()
const page = /*BUNDLE*/""
view.shouldAllowRequest = req => /^(https:|data:|blob:|about:blank)/i.test(req.url)
await view.loadHTML(page, 'https://aster.localhost/')
async function requestData(kind,id) {
  let query
  if (kind==='index' && (id==='1'||id==='4'))
    query='season/index/result?season_type='+id+'&order=0&sort=0&page=1&pagesize=100&type=1'
  else if(kind==='episodes' && /^[1-9][0-9]{0,9}$/.test(id))
    query='view/web/season?season_id='+id
  else throw Error('Unsupported lookup')
  const req = new Request('https://api.bilibili.com/pgc/'+query)
  req.timeoutInterval=12
  req.headers={'User-Agent':'Aster/0.8.0 iPhone'}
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
