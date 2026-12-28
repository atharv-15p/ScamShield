const fs=require('node:fs'),path=require('node:path'),crypto=require('node:crypto');
const {execFileSync}=require('node:child_process');
process.chdir(__dirname);
const cert='../ScamShield/app/src/main/assets/review.cer';
if(fs.existsSync('.env')){
 if(!fs.existsSync(cert))throw Error('Restore the matching certificate and server identity.');
 process.exit(0);
}
const secret=crypto.randomBytes(32).toString('hex');
const file=path.join(__dirname,crypto.randomUUID()+'.p12');
function tool(...args){
 return execFileSync('keytool',[...args,'-keystore',file,'-storepass:env','KEY_PASS','-storetype','PKCS12'],{env:{...process.env,KEY_PASS:secret}});
}
try{
 tool('-genkeypair','-keyalg','RSA','-keysize','2048','-alias','shield','-validity','730','-dname','CN=shield.invalid','-ext','SAN=dns:shield.invalid');
 fs.writeFileSync(cert,tool('-exportcert','-alias','shield'));
 fs.writeFileSync('.env','PASS='+secret+'\nPFX='+fs.readFileSync(file).toString('base64')+'\n',{flag:'wx',mode:0o600});
}finally{fs.rmSync(file,{force:true})}
