// The bootstrap stays in the installed app. GitHub supplies data and web UI only.
function asterUpdates(base, store, fetcher, cryptoApi){
  const url='https://api.github.com/repositories/1497340918/git/'
  const slot='aster-ota-'+base.version
  const media=['catalog.json','mirrors.json','sources.tsv','bangumi.gz']
  function cached(){
    try{const s=JSON.parse(store.getItem(slot));if(s&&s.files&&s.hash)return s}catch{}
    return {files:{},hash:{}}
  }
  async function get(path,limit){
    const ctrl=new AbortController()
    const timer=setTimeout(()=>ctrl.abort(),12000)
    try{
      const r=await fetcher(url+path,{signal:ctrl.signal,cache:'no-store',credentials:'omit',redirect:'error',headers:{Accept:path.startsWith('blobs/')?'application/vnd.github.raw+json':'application/vnd.github+json'}})
      if(!r.ok)throw Error('network')
      const data=new Uint8Array(await r.arrayBuffer())
      if(!data.length||data.length>limit)throw Error('size')
      return data
    }finally{clearTimeout(timer)}
  }
  async function git(bytes){
    const h=new TextEncoder().encode('blob '+bytes.length+'\0')
    const content=new Uint8Array(bytes.length+h.length)
    content.set(h);content.set(bytes,h.length)
    return Array.from(new Uint8Array(await cryptoApi.subtle.digest('SHA-1',content)),x=>x.toString(16).padStart(2,'0')).join('')
  }
  function links(text){
    const index={},alias=[]
    for(const line of text.split('\n')){
      const [mid,name,href]=line.split('\t')
      if(!/^-?\d+$/.test(mid))continue
      if(name==='alias'){alias.push([mid,href]);continue}
      if(!href?.startsWith('https://'))continue
      const u=new URL(href)
      if((u.hostname==='www.youtube.com'&&['/playlist','/watch'].includes(u.pathname))||['v.qq.com','www.iqiyi.com'].includes(u.hostname))(index[mid]??=[]).push({name,page:href})
    }
    for(const [sid,mid] of alias)if(index[mid])index[sid]=index[mid]
    if(!Object.keys(index).length)throw Error('empty sources')
    return index
  }
  const decoder=new TextDecoder()
  async function convert(name,raw){
    if(name==='bangumi.gz'){
      const stream=new Response(raw).body.pipeThrough(new DecompressionStream('gzip'))
      const d=await new Response(stream).json()
      if(!Array.isArray(d['1'])||!d['1'].length||!Array.isArray(d['4'])||!d['4'].length||!Number.isFinite(d.time))throw Error('index')
      return {anime:d['1'],china:d['4'],time:d.time}
    }
    const text=decoder.decode(raw)
    if(name==='sources.tsv')return {links:links(text)}
    if(name==='mirrors.json'){
      const mirrors=JSON.parse(text)
      if(!mirrors||!Object.values(mirrors).every(a=>Array.isArray(a)&&a.every(u=>typeof u==='string'&&u.startsWith('https://'))))throw Error('mirrors')
      return {mirrors}
    }
    if(name==='catalog.json'){
      const films=JSON.parse(text)
      if(!Array.isArray(films)||!films.length||!films.every(f=>f.title&&f.id&&f.url?.startsWith('https://')))throw Error('catalog')
      return {films}
    }
    if(name==='mobile.html'&&(!text.includes('/*PLAYER*/')||!text.includes('/*DATA*/null')||!text.includes('id="tabs"')))throw Error('template')
    if(name.endsWith('.js')&&!text.includes(name==='viewer.js'?'function mountPlayer':'function watchTogether'))throw Error('script')
    return text
  }
  function compile(files){
    const lib=Object.assign({},base.library,...media.map(name=>files[name]||{}))
    let template=files['mobile.html']||base.template
    if(base.phone){
      template=template.replace(/<link rel="manifest".*?apple-touch-icon".*?>/,'')
      const begin=template.indexOf('async function api('),end=template.indexOf('function recent(',begin)
      if(begin<0||end<0)throw Error('bridge')
      template=template.slice(0,begin)+base.bridge+'\nconst api=phoneApi\n'+template.slice(end)
    }
    const code=(files['together.js']||base.together)+'\n'+(files['viewer.js']||base.viewer)
    const parts=template.match(/<script>([\s\S]*?)<\/script>/)
    if(!parts)throw Error('incomplete')
    const script=parts[1].replace('/*PLAYER*/',()=>code).replace('/*DATA*/null','window.asterLibrary')
    if(!script.includes('window.asterLibrary'))throw Error('data')
    return {lib,script,template:template.replace(parts[0],'')}
  }
  async function check(force=false){
    const current=cached()
    if(!force&&Date.now()-current.checked<900000)return -1
    const remote=JSON.parse(decoder.decode(await get('trees/main',512000)))
    if(remote.truncated||!Array.isArray(remote.tree))throw Error('tree')
    const tree=new Map(remote.tree.filter(f=>f.type==='blob').map(f=>[f.path,f.sha]))
    if(tree.has('updates.json')&&tree.get('updates.json')!==current.release){
      const data=await get('blobs/'+tree.get('updates.json'),4096)
      if(await git(data)!==tree.get('updates.json'))throw Error('release')
      if(JSON.parse(decoder.decode(data)).code<11)return -1
    }
    const next={release:tree.get('updates.json'),hash:{},files:{},checked:Date.now()}
    let changed=0
    for(const [name,original] of Object.entries(base.hash)){
      const sha=tree.get(name)
      if(!sha||!/^([a-f0-9]{40})$/.test(sha))throw Error('missing')
      next.hash[name]=sha
      if(sha===(current.hash[name]||original)){
        if(sha!==original)next.files[name]=current.files[name]
        continue
      }
      changed++
      if(sha===original)continue
      const raw=await get('blobs/'+sha,media.includes(name)?3000000:200000)
      if(await git(raw)!==sha)throw Error('integrity')
      next.files[name]=await convert(name,raw)
    }
    if(changed){
      const candidate=compile(next.files)
      new Function(candidate.script)
    }
    store.setItem(slot,JSON.stringify(next))
    return changed
  }
  return {check,compile,cached,reset:()=>store.removeItem(slot)}
}
function bootAster(base){
  let storage
  try{storage=window.localStorage}catch{storage={getItem:()=>null,setItem:()=>{throw Error('no store')},removeItem:()=>{}}}
  const updates=asterUpdates(base,storage,window.fetch.bind(window),window.crypto)
  function load(files){
    const {template,script,lib}=updates.compile(files)
    const doc=new DOMParser().parseFromString(template,'text/html')
    document.head.replaceChildren(...doc.head.childNodes)
    document.body.replaceChildren(...doc.body.childNodes)
    window.asterLibrary=lib
    const code=document.createElement('script')
    code.textContent='(function(){\n'+script+'\nwindow.asterReady=true})()'
    document.body.append(code)
    if(!window.asterReady)throw Error('invalid UI')
  }
  try{load(updates.cached().files)}catch{updates.reset();load({})}
  const button=document.createElement('button')
  button.textContent='检查更新'
  button.style.cssText='margin-left:auto;margin-right:8px'
  document.querySelector('#refresh')?.before(button)
  let busy=false
  async function run(manual){
    if(busy)return
    busy=true
    if(manual)button.textContent='检查中'
    try{
      const n=await updates.check(manual)
      if(n>0)button.textContent='下次打开生效'
      else if(manual&&button.dataset.pending!=='1')button.textContent='已是最新'
      if(n>0)button.dataset.pending='1'
      if(button.dataset.pending==='1')button.textContent='下次打开生效'
    }catch{if(manual)button.textContent='更新失败，重试'}
    finally{busy=false}
  }
  button.onclick=()=>run(true)
  run(false)
  document.addEventListener('visibilitychange',()=>{if(!document.hidden)run(false)})
}
