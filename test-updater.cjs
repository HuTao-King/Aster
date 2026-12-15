const fs=require('node:fs'),assert=require('node:assert/strict'),vm=require('node:vm'),hash=require('node:crypto').createHash
const updater=Function(fs.readFileSync('updater.js','utf8')+';return asterUpdates')()
const path=require('node:path')
const bundle=JSON.parse(fs.readFileSync(path.join('..','Aster.scriptable'),'utf8'))
const script=JSON.parse(bundle.script.split('\n')[2].split('const page = ')[1])
const getBase=html=>JSON.parse(html.split('\nbootAster(')[1].split(')</script>')[0])
const git=data=>hash('sha1').update('blob '+data.length+'\0').update(data).digest('hex')
async function test(base){
 let slot=null,body=null,requests=0
 const store={getItem:()=>slot,setItem:(k,v)=>slot=v,removeItem:()=>slot=null}
 const tree=Object.keys(base.hash).map(path=>({type:'blob',path,sha:git(fs.readFileSync(path))}))
 const fetcher=async url=>{
   if(url.endsWith('/trees/main'))return Response.json({tree})
   requests++;return new Response(body)
 }
 const u=updater(base,store,fetcher,crypto)
 new vm.Script('(function(){'+u.compile({}).script+'})()')
 assert.equal(await u.check(),0)
 assert.equal(await u.check(),-1)
 assert.equal(requests,0)
 const viewer=tree.find(f=>f.path==='viewer.js'),original=viewer.sha
 body=Buffer.from(fs.readFileSync('viewer.js')+'\n// changed')
 viewer.sha=git(body)
 assert.equal(await u.check(true),1)
 assert(u.compile(u.cached().files).script.includes('// changed'))
 assert.equal(await u.check(true),0);assert.equal(requests,1)
 const good=slot
 viewer.sha='0'.repeat(40)
 await assert.rejects(u.check(true));assert.equal(slot,good)
 body=Buffer.from('function mountPlayer( {'); viewer.sha=git(body)
 await assert.rejects(u.check(true));assert.equal(slot,good)
 viewer.sha=original
 assert.equal(await u.check(true),1)
 assert.equal(u.cached().files['viewer.js'],undefined)
 const db=tree.find(f=>f.path==='bangumi.gz')
 body=Buffer.from(fs.readFileSync('bangumi.gz'));body[4]^=1;db.sha=git(body)
 assert.equal(await u.check(true),1)
 assert.equal(u.cached().files['bangumi.gz'].anime.length,base.library.anime.length)
 console.log(base.phone?'iPhone':'Web','no-op, single update, cache, corruption, syntax error, revert and gzip passed')
}
test(getBase(script)).then(()=>test(getBase(fs.readFileSync('../Aster-iPhone/index.html','utf8')))).catch(e=>{console.error(e.message.slice(0,140));process.exitCode=1})
