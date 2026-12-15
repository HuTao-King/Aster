const fs=require('node:fs'),assert=require('node:assert/strict')
const options=Function(fs.readFileSync('viewer.js','utf8')+';return asterOptions')()
const script=JSON.parse(fs.readFileSync('../Aster.scriptable','utf8')).script
const html=JSON.parse(script.split('\n')[2].split('const page = ')[1])
const lib=JSON.parse(html.split('\nbootAster(')[1].split(')</script>')[0]).library
let matched=0,first=0
for(const [sid,title] of lib.anime.concat(lib.china)){
 const mapped=lib.links[-sid]||[]
 const entries=options(title,sid,0,[...mapped,{first:lib.first[sid]}])
 assert.equal(entries.filter(x=>x.search).length,2)
 if(entries[0].url.includes('episodeId='))first++
 if(mapped.length){
   assert(entries.filter(x=>!x.search).length>1, title)
   matched++
 }
}
assert(options('测试',1,33,[{first:22},{name:'invalid',page:'https://v.qq.com.example.org/detail/a/b.html'}])[0].url.includes('episodeId=33'))
assert.equal(options('测试',1,0,[{page:'https://v.qq.com.example.org/detail/a/b.html'}]).length,3)
console.log({matched,first,posters:Object.keys(lib.covers).length})
