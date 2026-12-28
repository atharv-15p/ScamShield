const test=require('node:test'),assert=require('node:assert/strict'),https=require('node:https');
const {once}=require('node:events');
const {create,credentials,identity}=require('./server.cjs');
const cert=new (require('node:crypto').X509Certificate)(require('node:fs').readFileSync(require('node:path').join(__dirname,'../ScamShield/app/src/main/assets/review.cer')));
test('senior to family receipt and admin audit over TLS',async t=>{
 const {records,codes}=credentials();
 const s=create(identity(),records);s.listen(0,'127.0.0.1');await once(s,'listening');t.after(()=>s.close());
 function send(url,body={},token=''){
   return new Promise((resolve,reject)=>{
     const payload=JSON.stringify(body);
     const q=https.request({ca:cert.toString(),servername:'shield.invalid',hostname:'127.0.0.1',port:s.address().port,path:'/'+url,method:'POST',
       headers:{'content-type':'application/json','content-length':Buffer.byteLength(payload),authorization:'Bearer '+token}},res=>{
       let data='';res.on('data',x=>data+=x);res.on('end',()=>{assert.equal(JSON.parse(data).status,res.statusCode);resolve(JSON.parse(data))});
     });q.on('error',reject);q.end(payload);
   });
 }
 async function login(user){return (await send('login',{user,password:codes[user]})).token}
 assert.equal((await send('history')).status,401);
 assert.equal((await send('login',{user:'admin',password:'wrong'})).status,401);
 const senior=await login('senior'),family=await login('family'),admin=await login('admin');
 assert.equal((await send('alert',{cue:'OTP',text:'private'},senior)).status,400);
 assert.equal((await send('alert',{cue:'OTHER'},senior)).status,400);
 assert.equal((await send('audit',{},family)).status,403);
 assert.equal((await send('history',{},admin)).status,403);
 assert.equal((await send('alert',{cue:'OTP'},family)).status,403);
 const start=Date.now();
 const alert=await send('alert',{cue:'OTP'},senior);
 const history=await send('history',{},family);
 assert.deepEqual(Object.keys(history.rows[0]),['cue','id','time','received']);
 assert.equal(history.rows[0].cue,'OTP');
 const id=alert.id;
 assert.equal((await send('receipt',{id},family)).received,true);
 assert.equal((await send('status',{id},senior)).received,true);
 console.log('Loopback family receipt (ms, excludes audio):',Date.now()-start);
 const audit=await send('audit',{},admin);
 assert(audit.rows.some(r=>r.user==='senior'&&r.action==='issued warning'));
 assert(audit.rows.some(r=>r.user==='family'&&r.action==='device acknowledged'));
 for(const val of [...Object.values(codes),admin,senior,family])assert(!JSON.stringify(audit).includes(val));
 for(let i=0;i<9;i++)assert.equal((await send('audit',{},admin)).status,200);
 assert.equal((await send('audit',{},admin)).status,429);
 console.log('Family audit 403 | admin audit 200 | excessive requests 429');
 assert.equal((await send('logout',{},admin)).status,200);
 assert.equal((await send('audit',{},admin)).status,401);
});
