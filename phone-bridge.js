const pending=[],replies=new Map()
let waiting=null,seq=0
window.asterTake=send=>{
 if(pending.length)send(pending.shift())
 else waiting=send
}
window.asterAnswer=(n,data)=>{
 const done=replies.get(n)
 if(done)done(data)
 replies.delete(n)
}
function phoneApi(kind,id){
 return new Promise((resolve,reject)=>{
  const n=++seq
  const timer=setTimeout(()=>{replies.delete(n);reject(Error())},40000)
  replies.set(n,data=>{clearTimeout(timer);if(data)resolve(data);else reject(Error())})
  const req={n,kind,id}
  if(waiting){const send=waiting;waiting=null;send(req)}else pending.push(req)
 })
}
