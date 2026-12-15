const fs=require('node:fs'),assert=require('node:assert/strict')
const options=Function(fs.readFileSync('viewer.js','utf8')+';return asterOptions')()
const script=JSON.parse(fs.readFileSync('../Aster.scriptable','utf8')).script
const html=JSON.parse(script.split('\n')[2].split('const page = ')[1])
const lib=JSON.parse(html.split('\nbootAster(')[1].split(')</script>')[0]).library
let matched=0,first=0
for(const [sid,title] of lib.anime.concat(lib.china)){
 const mapped=lib.links[-sid]||[]
 const entries=options(title,sid,0,[...mapped,{first:lib.first[sid]}])
 assert.equal(entries.filter(x=>x.search||x.page).length,0)
 if(entries[0].url.includes('episodeId='))first++
 if(mapped.length){
   assert(entries.filter(x=>!x.search&&!x.directory).length>1, title)
   matched++
 }
}
assert(options('测试',1,33,[{first:22},{name:'invalid',page:'https://v.qq.com.example.org/detail/a/b.html'}])[0].url.includes('episodeId=33'))
assert.equal(options('测试',1,0,[{page:'https://v.qq.com.example.org/detail/a/b.html'}]).length,3)
console.log({matched,first,posters:Object.keys(lib.covers).length})
const {asterDirectories,directoryLinks,directoryTarget}=Function(fs.readFileSync('viewer.js','utf8')+';return {asterDirectories,directoryLinks,directoryTarget}')()
async function directoryTests(){
 const show='<a href="https://yhdmm.cc/vod/123.html" title="示例">示例</a>'
 const list='<a href="/play/123-1-9.html">第03集</a><a href="/play/123-4-10.html">3</a>'
 const lookup=async k=>k.endsWith('Search')?show:list
 const result=await directoryTarget('sakura','示例',32,'第 3 话',lookup,{})
 assert.deepEqual(result.urls,['https://yhdmm.cc/play/123-1-9.html','https://yhdmm.cc/play/123-4-10.html'])
 assert.equal((await directoryTarget('sakura','示例',10,'第 10 集',lookup,{})).suffix,'无对应集数')
 assert.equal((await directoryTarget('sakura','示例',9,'SP',lookup,{})).suffix,'无对应集数')
 assert.equal((await directoryTarget('sakura','示例',0,'',async()=>show+show.replace('123','456'),{})).suffix,'未匹配')
 assert.equal(directoryLinks(asterDirectories.bus,'<a href="https://bad.example/p/91-1-1.html">1</a>','', '91',1).length,0)
 assert.equal((await directoryTarget('bus','名侦探柯南',7,'第 7 集  标题',async()=>'<a href="/p/91-2-4.html">7</a>',{})).url,'https://m.dm84.tv/p/91-2-4.html')
 console.log('Directory checks passed')
}
directoryTests().catch(err=>{console.error(err);process.exitCode=1})
const resolveLine=Function(fs.readFileSync('viewer.js','utf8')+';return resolveLine')()
async function playerTests(){
 const url='https://yhdmm.cc/play/1-0-0.html'
 const page=src=>async()=>'<iframe id="playPath" src="'+src+'"></iframe>'
 const embed='https://www.shankubf.com/m3u8/?url='
 const video='https://v6.ppqrrs.com/demo/index.m3u8'
 assert.deepEqual(await resolveLine('sakura',url,page(embed+video)),{url:video,direct:true})
 for(const src of ['https://advert.example/',embed+video+'.html',embed+'https://localhost/a.m3u8',embed+'https://v6.ppqrrs.com.evil.example/a.m3u8']){
   await assert.rejects(resolveLine('sakura',url,page(src)))
 }
 await assert.rejects(resolveLine('sakura',url,async()=>'<script>alert(1)</script>'))
 await assert.rejects(resolveLine('bus','https://m.dm84.tv/p/12-1-3.html',page('https://hhjx.hhplayer.com.example/?url=aa')))
 console.log('Player isolation passed')
}
playerTests().catch(err=>{console.error(err);process.exitCode=1})
const {siteResults,siteEpisodes,animeKey}=Function(fs.readFileSync('viewer.js','utf8')+';return {siteResults,siteEpisodes,animeKey}')()
assert.equal(animeKey('名侦探 柯南！'),animeKey('名侦探柯南'))
const hits=siteResults('sakura','<a href="/vod/1.html">番剧第二季</a><a href="/vod/2.html" title="番剧">海报</a><a href="/vod/2.html">番剧</a><a href="https://bad.example/vod/8.html">番剧</a><a href="/vod/3.html">推荐</a>','番剧')
assert.deepEqual(hits.map(r=>r.id),['2','1'])
assert.deepEqual(siteEpisodes('bus','<a href="/p/7-1-1.html">1</a><a href="/p/7-2-1.html">1</a><a href="/p/7-1-3.html">第 3 话</a><a href="/p/77-1-4.html">4</a>','7'),[[3,'第 3 集'],[1,'第 1 集']])
console.log('Online search and episode checks passed')
const sameAnime=Function(fs.readFileSync('viewer.js','utf8')+';return sameAnime')()
assert(sameAnime('缘之空','缘之空/缘の空'))
assert(!sameAnime('缘之空','缘之空 第二季'))
assert(!sameAnime('名侦探柯南','名侦探柯南：剧场版'))
assert.deepEqual(siteEpisodes('bus','<a href="/p/92-1-42.html">EP. 3</a><a href="/p/92-1-40.html">第2話</a>','92'),[[3,'第 3 集'],[2,'第 2 集']])
