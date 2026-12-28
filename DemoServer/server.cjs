const https=require('node:https'),crypto=require('node:crypto'),os=require('node:os'),path=require('node:path');
const roles=['senior','family','admin'];
const routes={senior:['/alert','/status'],family:['/history','/receipt'],admin:['/audit']};
const categories=['OTP','ARREST','POLICE','KYC','TRANSFER','ACCESS'];
const random=()=>crypto.randomBytes(24).toString('hex');
function identity(){
 process.loadEnvFile(path.join(__dirname,'.env'));
 return {pfx:Buffer.from(process.env.PFX,'base64'),passphrase:process.env.PASS};
}
function credentials(){
 const records={},codes={};
 for(const user of roles){
   const salt=random(),code=crypto.randomBytes(6).toString('hex');
   records[user]={salt,digest:crypto.scryptSync(code,salt,32)};
   codes[user]=code;
 }
 return {records,codes};
}
function create(tls,records){
 const sessions=new Map(),limits=new Map(),alerts=[],audit=[];
 function log(user,action){audit.unshift({user,action,time:Date.now()});audit.length=Math.min(audit.length,80)}
 function limited(id,max){
   const now=Date.now();
   if(limits.size>1500)for(const [k,v] of limits)if(v.until<=now)limits.delete(k);
   const item=limits.get(id);
   if(!item||item.until<=now){limits.set(id,{until:now+60000,n:1});return false}
   return ++item.n>max;
 }
 const server=https.createServer({...tls,minVersion:'TLSv1.2'},async(req,res)=>{
   function reply(status,data={}){
     res.writeHead(status,{'Content-Type':'application/json','Cache-Control':'no-store'});
     res.end(JSON.stringify({status,...data}));
   }
   const ip=req.socket.remoteAddress;
   try{
     if(limited(ip,180))return reply(429);
     if(req.method!=='POST')return reply(405);
     if(req.headers['content-type']!=='application/json')return reply(400);
     const size=Number(req.headers['content-length']);
     if(!Number.isInteger(size)||size<2||size>512)return reply(400);
     let raw='';
     for await(const chunk of req)raw+=chunk.toString();
     const body=JSON.parse(raw);
     if(!body||typeof body!=='object'||Array.isArray(body))return reply(400);
     const fields=(...keys)=>Object.keys(body).length===keys.length&&keys.every(k=>typeof body[k]==='string');
     const url=req.url;
     if(url==='/login'){
       if(limited(ip+'login',10))return reply(429);
       if(!fields('user','password')||!roles.includes(body.user)||body.password.length>64)return reply(400);
       const user=body.user,account=records[user];
       if(!crypto.timingSafeEqual(crypto.scryptSync(body.password,account.salt,32),account.digest)){
         log('anonymous','login rejected');return reply(401);
       }
       const token=random();
       for(const [key,s] of sessions)if(s.expires<Date.now())sessions.delete(key);
       sessions.set(token,{user,expires:Date.now()+3600000});
       log(user,'signed in');return reply(200,{token,user});
     }
     if(!/^Bearer [0-9a-f]{48}$/.test(req.headers.authorization||''))return reply(401);
     const token=req.headers.authorization.slice(7);
     const session=sessions.get(token);
     if(!session||session.expires<Date.now())return reply(401);
     const user=session.user;
     if(url==='/logout'&&fields()){sessions.delete(token);log(user,'signed out');return reply(200)}
     if(!routes[user].includes(url)){log(user,'denied 403');return reply(403)}
     if(limited(ip+user+url,url==='/alert'?6:url==='/audit'?10:60)){log(user,'rate limited 429');return reply(429)}
     if(url==='/alert'){
       if(!fields('cue')||!categories.includes(body.cue))return reply(400);
       const row={cue:body.cue,id:crypto.randomUUID(),time:Date.now(),received:false};
       alerts.unshift(row);alerts.length=Math.min(alerts.length,30);
       log(user,'issued warning');return reply(200,{id:row.id});
     }
     if(url==='/receipt'||url==='/status'){
       if(!fields('id'))return reply(400);
       const row=alerts.find(a=>a.id===body.id);
       if(!row)return reply(404);
       if(url==='/receipt'&&!row.received){row.received=true;log(user,'device acknowledged')}
       return reply(200,{received:row.received});
     }
     if(!fields())return reply(400);
     if(url==='/audit'){log(user,'viewed audit');return reply(200,{rows:audit})}
     return reply(200,{rows:alerts});
   }catch{if(!res.headersSent)reply(400)}
 });
 server.requestTimeout=8000;
 return server;
}
module.exports={create,identity,credentials};
async function run(){
 const tls=identity();
 const records={};
 const fs=require('node:fs');
 const rl=require('node:readline/promises').createInterface({input:process.stdin,terminal:true,
   output:new (require('node:stream').Writable)({write(data,encoding,done){done()}})});
 rl.on('SIGINT',()=>process.exit(130));
 try{
  for(const role of roles){
   const name='DEMO_'+role.toUpperCase();
   if(!process.env[name]){
    console.log('Create '+role.toUpperCase()+' demo password (8-64 characters). Input is hidden.');
    for(;;){
     process.stdout.write('Enter password: ');const p=await rl.question('');
     process.stdout.write('\nRepeat: ');const again=await rl.question('');
     process.stdout.write('\n');
     if(p!==again||p.trim().length<8||p.length>64||Object.values(records).some(r=>crypto.timingSafeEqual(crypto.scryptSync(p,r.salt,32),r.digest))){
       console.log('Use a distinct password and repeat exactly.');continue;
     }
     const salt=random();
     process.env[name]=salt+'.'+crypto.scryptSync(p,salt,32).toString('hex');
     fs.appendFileSync(path.join(__dirname,'.env'),'\n'+name+'='+process.env[name]+'\n');break;
    }
   }
   const [salt,hex]=process.env[name].split('.');
   if(!/^[a-f0-9]{48}$/.test(salt)||!/^[a-f0-9]{64}$/.test(hex))throw Error('Invalid configuration');
   records[role]={salt,digest:Buffer.from(hex,'hex')};
  }
   console.log('Setup complete. If no address appears, press Enter once.');
 }finally{rl.close()}
 const server=create(tls,records);
 if(process.env.SCAMSHIELD_DIAGNOSTICS==='1'){
   console.log('Connection check enabled. Try signing in once and watch for a new line.');
   console.log('If nothing appears, connect both devices to a private hotspot and use the new laptop address.');
   server.on('connection',()=>console.log('Connection reached laptop.'));
   server.on('tlsClientError',()=>console.log('TLS failed. Check phone date and time and use the matching Final APK.'));
   server.on('request',(req,res)=>{
     if(req.url!=='/login')return;
     res.once('finish',()=>{
       const hints={200:'Signed in.',401:'Check selected role and password.',429:'Wait one minute before retrying.',400:'Invalid sign-in request.'};
       console.log('Sign-in response',res.statusCode,hints[res.statusCode]||'Unexpected response.');
     });
   });
 }
 server.on('error',e=>{
   console.error('Cannot start server:',e.code);
   if(e.code==='EADDRINUSE')console.error('Port 8790 is busy. Close the previous ScamShield server window and restart this launcher.');
   process.exitCode=1;
 });
 server.listen(8790,'0.0.0.0',()=>{
   console.log('ScamShield Final | Server ready | Leave this window open.');
   for(const [name,list] of Object.entries(os.networkInterfaces()))for(const item of list)
     if(item.family==='IPv4'&&!item.internal&&!/WSL|vEthernet|VirtualBox|VMware/i.test(name))console.log(name+'   '+item.address);
   console.log('Use the laptop Wi-Fi IPv4 on phones, or 10.0.2.2 on the Android Studio emulator.');
   console.log('Ctrl+C ends this session and clears history. Passwords are saved as salted hashes.');
 });
}
if(require.main===module)run().catch(()=>{console.error('Server setup failed. Check .env, Node 24 and the matching APK.');process.exitCode=1});
