// Run explicitly with Node 24. Only synthetic playback values leave this process.
const fs=require('node:fs'),assert=require('node:assert/strict')
const channel=Function(fs.readFileSync(__dirname+'/together.js','utf8')+';return partyChannel')()
const code=crypto.randomUUID().replaceAll('-','')
const clients=[],received=[],isolated=[],online=new Set()
const samples=[{playing:true,pos:1},{playing:false,pos:2},{playing:false,pos:30}]
async function run(){
 let start,finish
 const connected=new Promise(resolve=>{start=resolve})
 const delivered=new Promise(resolve=>{finish=resolve})
 for(let n=0;n<3;n++){
  clients.push(await channel(n===2?code+'x':code,(m,id)=>{
   if(n===2)isolated.push(m)
   if(n===1){
    received.push(m)
    if(received.length===samples.length)finish()
   }
  },ok=>{
   if(ok)online.add(n);else online.delete(n)
   if(online.size===3)start()
  }))
 }
 await connected
 for(const sample of samples){
  await clients[0].send(sample)
  await new Promise(resolve=>setTimeout(resolve,300))
 }
 await delivered
 await new Promise(resolve=>setTimeout(resolve,900))
 assert.deepEqual(received,samples)
 assert.deepEqual(isolated,[])
 console.log('play, pause, seek and room isolation passed')
}
const timeout=setTimeout(()=>{console.error('Room test timed out');process.exit(1)},25000)
run().catch(e=>{console.error(e);process.exitCode=1}).finally(()=>{clearTimeout(timeout);clients.forEach(c=>c.close())})
