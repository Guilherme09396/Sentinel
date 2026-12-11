import http from 'node:http';
import https from 'node:https';
import {randomBytes,timingSafeEqual} from 'node:crypto';
import {readFile} from 'node:fs/promises';
import {readFileSync,writeFileSync,renameSync,mkdirSync} from 'node:fs';
import {dirname} from 'node:path';
import {fileURLToPath} from 'node:url';
const root = fileURLToPath(new URL('./public/',import.meta.url));
const token = (n=24)=>randomBytes(n).toString('base64url');
const same = (a,b)=>typeof a==='string'&&typeof b==='string'&&Buffer.byteLength(a)===Buffer.byteLength(b)&&timingSafeEqual(Buffer.from(a),Buffer.from(b));
const files = {'/':'index.html','/android-guide':'android-guide.html','/app.js':'app.js','/style.css':'style.css','/manifest.webmanifest':'manifest.webmanifest','/sw.js':'sw.js','/icon-192.png':'icon-192.png','/icon-512.png':'icon-512.png'};
const mime={html:'text/html; charset=utf-8',js:'text/javascript; charset=utf-8',css:'text/css; charset=utf-8',webmanifest:'application/manifest+json',png:'image/png'};
export function makeServer({tls,iceServers,publicOrigin,dataFile,offlineMs=15000,now=Date.now}={}){
 const configuredOrigin=publicOrigin?.trim();
 let allowedOrigin;
 if(configuredOrigin){
  const u=new URL(configuredOrigin);
  if(!['http:','https:'].includes(u.protocol)||u.username||u.password||u.pathname!=='/'||u.search||u.hash)throw new Error('PUBLIC_ORIGIN deve conter somente o endereço HTTP(S) do Sentinel.');
  allowedOrigin=u.origin;
 }
 const rooms=new Map(), limits=new Map(), libraries=new Map();
 const libraryFile=dataFile?dataFile+'.monitors.json':null;
 if(libraryFile){try{for(const [key,ids] of JSON.parse(readFileSync(libraryFile,'utf8')))libraries.set(key,new Set(ids));}catch(e){if(e.code!=='ENOENT')throw e;}}
 function persistLibraries(){if(!libraryFile)return;mkdirSync(dirname(libraryFile),{recursive:true,mode:0o700});const tmp=libraryFile+'.tmp';writeFileSync(tmp,JSON.stringify([...libraries].map(([key,ids])=>[key,[...ids]])),{mode:0o600});renameSync(tmp,libraryFile);}
 function monitorCookie(req){return (req.headers.cookie||'').split(';').map(v=>v.trim()).find(v=>v.startsWith('sentinel_monitor='))?.slice(17);}
 const ice=iceServers??[{urls:'stun:stun.l.google.com:19302'}];
 const runtime=(r)=>({...r,camera:null,cameraSeen:0,viewer:null,viewerMonitor:null,viewerSeen:0,epoch:0,toCamera:[],toViewer:[]});
 if(dataFile){try{for(const r of JSON.parse(readFileSync(dataFile,'utf8')))rooms.set(r.id,runtime(r));}catch(e){if(e.code!=='ENOENT')throw e;}}
 function persist(){if(!dataFile)return;mkdirSync(dirname(dataFile),{recursive:true,mode:0o700});const tmp=dataFile+'.tmp';writeFileSync(tmp,JSON.stringify([...rooms.values()].map(({id,owner,invite,name,lastSeen})=>({id,owner,invite,name,lastSeen}))),{mode:0o600});renameSync(tmp,dataFile);}
 const online=r=>!!r.camera&&r.cameraSeen>0&&now()-r.cameraSeen<=offlineMs;
 function offline(r,clearLease=false){if(r.cameraSeen){r.lastSeen=r.cameraSeen;r.cameraSeen=0;r.epoch++;r.toCamera=[];r.toViewer=r.viewer?[{type:'offline',epoch:r.epoch}]:[];}if(clearLease)r.camera=null;}
 function activate(r){r.cameraSeen=now();r.lastSeen=r.cameraSeen;r.epoch++;r.toViewer=[];r.toCamera=r.viewer?[{type:'joined',epoch:r.epoch}]:[];}
 const expire=()=>{const t=now();for(const r of rooms.values()){if(r.cameraSeen&&t-r.cameraSeen>offlineMs){offline(r);persist();}if(r.viewer&&t-r.viewerSeen>20000){r.viewer=null;r.viewerMonitor=null;r.epoch++;r.toCamera=online(r)?[{type:'left',epoch:r.epoch}]:[];r.toViewer=[];}}for(const [key,x] of limits)if(t-x.start>60000)limits.delete(key);};
 const timer=setInterval(expire,3000);timer.unref();
 const handler=async(req,res)=>{
  res.setHeader('X-Content-Type-Options','nosniff');res.setHeader('Referrer-Policy','no-referrer');res.setHeader('X-Frame-Options','DENY');res.setHeader('Permissions-Policy','camera=(self), microphone=(self), display-capture=()');res.setHeader('Content-Security-Policy',"default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data: blob:; media-src 'self' blob:; connect-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'");res.setHeader('Cache-Control','no-store');
  const send=(code,data)=>{res.writeHead(code,{'Content-Type':'application/json; charset=utf-8'});res.end(JSON.stringify(data));};
  try{
   const url=new URL(req.url,'http://localhost');const path=url.pathname;
   if(!path.startsWith('/api/')){if(req.method!=='GET'||!files[path])return send(404,{error:'Página não encontrada'});const file=files[path];const data=await readFile(root+file);res.writeHead(200,{'Content-Type':mime[file.split('.').pop()]});return res.end(data);}
   if(req.headers.origin){const expected=allowedOrigin??`${tls?'https':'http'}://${req.headers.host}`;if(req.headers.origin!==expected)return send(403,{error:'Origem inválida. Confira PUBLIC_ORIGIN no servidor: use o mesmo endereço HTTPS aberto no celular.'});}
   if(req.headers['sec-fetch-site']==='cross-site')return send(403,{error:'Origem inválida'});
   let body={};if(req.method==='POST'){let size=0;const parts=[];for await(const chunk of req){size+=chunk.length;if(size>131072)return send(413,{error:'Mensagem muito grande'});parts.push(chunk);}try{body=JSON.parse(Buffer.concat(parts).toString()||'{}');}catch{return send(400,{error:'JSON inválido'});}}
   expire();
   if(path==='/api/library'&&['GET','POST'].includes(req.method)){
    let key=monitorCookie(req), ids=libraries.get(key);
    if(req.method==='POST'){
     if(!req.headers.origin)return send(403,{error:'Origem necessária para alterar a biblioteca.'});
     if(body.action==='remove'){
      if(ids){ids.delete(String(body.id));persistLibraries();}
     }else if(body.action==='add'){
      const incoming=Array.isArray(body.items)?body.items:[];
      if(incoming.length>100)return send(400,{error:'Muitas câmeras.'});
      const valid=incoming.filter(item=>item&&same(item.key,rooms.get(item.id)?.invite));
      if(!valid.length)return send(403,{error:'Nenhum convite válido.'});
      if(!ids){if(libraries.size>=10000)return send(429,{error:'Limite de monitores.'});key=token();ids=new Set();libraries.set(key,ids);}
      for(const item of valid)ids.add(item.id);
      persistLibraries();
      const secure=(allowedOrigin?.startsWith('https:')||!!tls)?'; Secure':'';
      res.setHeader('Set-Cookie',`sentinel_monitor=${key}; Path=/; HttpOnly; SameSite=Strict; Max-Age=31536000${secure}`);
     }else return send(400,{error:'Operação inválida.'});
    }
    return send(200,{registered:!!ids,items:[...(ids||[])].map(id=>rooms.get(id)).filter(Boolean).map(r=>({id:r.id,key:r.invite,name:r.name}))});
   }
   if(path==='/api/create'&&req.method==='POST'){
    const key=req.socket.remoteAddress??'unknown';let l=limits.get(key);if(!l||now()-l.start>60000){l={start:now(),count:0};limits.set(key,l);}if(++l.count>12||rooms.size>=100)return send(429,{error:'Limite de câmeras. Tente mais tarde.'});
    const id=token(12),owner=token(),invite=token();const r=runtime({id,owner,invite,name:String(body.name||'Minha câmera').slice(0,60),lastSeen:now()});r.camera=token();activate(r);rooms.set(id,r);persist();return send(201,{id,owner,camera:r.camera,invite,name:r.name,iceServers:ice});
   }
   const r=rooms.get(url.searchParams.get('id'));if(!r)return send(404,{error:'Câmera não encontrada ou vínculo removido.'});
   const auth=(req.headers.authorization||'').replace(/^Bearer /,'');
   if(path==='/api/status'&&req.method==='GET'){
    if(!same(auth,r.invite)&&!same(auth,r.owner))return send(403,{error:'Acesso não autorizado'});
    return send(200,{name:r.name,online:online(r),lastSeen:r.cameraSeen||r.lastSeen||null});
   }
   if(path==='/api/resume'&&req.method==='POST'){
    if(!same(auth,r.owner))return send(403,{error:'Acesso não autorizado'});
    r.camera=token();r.name=String(body.name||r.name).slice(0,60);activate(r);persist();return send(200,{id:r.id,owner:r.owner,camera:r.camera,invite:r.invite,name:r.name,iceServers:ice});
   }
   if(path==='/api/revoke'&&req.method==='POST'){
    if(!same(auth,r.owner))return send(403,{error:'Acesso não autorizado'});rooms.delete(r.id);persist();for(const ids of libraries.values())ids.delete(r.id);persistLibraries();return send(200,{ok:true});
   }
   if(path==='/api/join'&&req.method==='POST'){
    if(!same(auth,r.invite))return send(403,{error:'Convite inválido'});
    const monitor=monitorCookie(req);const known=libraries.get(monitor)?.has(r.id)?monitor:null;
    if(r.viewer&&!same(body.resume,r.viewer)&&!same(known,r.viewerMonitor))return send(409,{error:'Já existe um monitor conectado.'});
    r.viewer=token();r.viewerMonitor=known;r.viewerSeen=now();r.epoch++;r.toViewer=[];r.toCamera=online(r)?[{type:'joined',epoch:r.epoch}]:[];return send(200,{viewer:r.viewer,epoch:r.epoch,name:r.name,online:online(r),iceServers:ice});
   }
   const role=same(auth,r.camera)?'camera':same(auth,r.viewer)?'viewer':null;if(!role)return send(403,{error:'Acesso não autorizado'});
   if(path==='/api/poll'&&req.method==='GET'){
    if(role==='camera'){if(!online(r)){activate(r);persist();}r.cameraSeen=now();}else r.viewerSeen=now();
    const key=role==='camera'?'toCamera':'toViewer';const events=r[key];r[key]=[];return send(200,{events,epoch:r.epoch,online:online(r),viewerConnected:!!r.viewer});
   }
   if(path==='/api/signal'&&req.method==='POST'){
    if(!online(r)||!r.viewer||body.epoch!==r.epoch)return send(409,{error:'Conexão alterada'});
    const allowed=role==='camera'?['offer','ice']:['answer','ice'];if(!allowed.includes(body.type))return send(400,{error:'Sinal inválido'});
    const q=role==='camera'?r.toViewer:r.toCamera;if(q.length>=128)return send(429,{error:'Fila cheia'});q.push({type:body.type,data:body.data,epoch:r.epoch});return send(200,{ok:true});
   }
   if(path==='/api/leave'&&req.method==='POST'){if(role==='camera'){offline(r,true);persist();}else{r.viewer=null;r.viewerMonitor=null;r.epoch++;r.toViewer=[];r.toCamera=online(r)?[{type:'left',epoch:r.epoch}]:[];}return send(200,{ok:true});}
   return send(404,{error:'Rota não encontrada'});
  }catch(e){if(!res.headersSent)send(500,{error:'Erro interno'});else res.end();}
 };
 const server=tls?https.createServer(tls,handler):http.createServer(handler);server.on('close',()=>clearInterval(timer));return server;
}
if(process.argv[1]&&fileURLToPath(import.meta.url)===process.argv[1]){
 const tls=process.env.TLS_KEY&&process.env.TLS_CERT?{key:await readFile(process.env.TLS_KEY),cert:await readFile(process.env.TLS_CERT)}:undefined;
 const server=makeServer({tls,iceServers:process.env.ICE_SERVERS_JSON?JSON.parse(process.env.ICE_SERVERS_JSON):undefined,publicOrigin:process.env.PUBLIC_ORIGIN,dataFile:process.env.SENTINEL_DATA_FILE||fileURLToPath(new URL('./data/cameras.json',import.meta.url))});const port=Number(process.env.PORT||8787);server.listen(port,process.env.HOST||'127.0.0.1',()=>{console.log(`Sentinel: ${tls?'https':'http'}://localhost:${port}`);console.log(`PUBLIC_ORIGIN: ${process.env.PUBLIC_ORIGIN?.trim()||'(não configurada; acesso direto)'}`);});
}
