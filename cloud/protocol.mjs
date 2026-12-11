// Cloud Edition — API compatible with Sentinel 0.4 clients.
const encoder = new TextEncoder();
const token = (n=24) => btoa(String.fromCharCode(...crypto.getRandomValues(new Uint8Array(n)))).replace(/\+/g,'-').replace(/\//g,'_').replace(/=+$/,'');
const same = (a,b) => {if(typeof a!=='string'||typeof b!=='string'||a.length!==b.length)return false;let diff=0;for(let i=0;i<a.length;i++)diff|=a.charCodeAt(i)^b.charCodeAt(i);return diff===0;};
const validId = s => typeof s==='string' && /^[A-Za-z0-9_-]{16}$/.test(s);
const validToken = s => typeof s==='string' && /^[A-Za-z0-9_-]{32}$/.test(s);
export const securityHeaders = {
 'Strict-Transport-Security':'max-age=31536000','X-Content-Type-Options':'nosniff','Referrer-Policy':'no-referrer','X-Frame-Options':'DENY',
 'Permissions-Policy':'camera=(self), microphone=(self), display-capture=()',
 'Content-Security-Policy':"default-src 'self'; script-src 'self' 'wasm-unsafe-eval'; style-src 'self'; img-src 'self' data: blob:; media-src 'self' blob:; connect-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'",
 'Cache-Control':'no-store'
};
export function json(status,data,extra={}){return new Response(JSON.stringify(data),{status,headers:{...securityHeaders,'Content-Type':'application/json; charset=utf-8',...extra}});}
export function allowedOrigin(request){const origin=request.headers.get('Origin');return (!origin||origin===new URL(request.url).origin)&&request.headers.get('Sec-Fetch-Site')!=='cross-site';}
export async function parseBody(request){if(request.method!=='POST')return {};const reader=request.body?.getReader();if(!reader)return {};let size=0;const chunks=[];try{while(true){const {done,value}=await reader.read();if(done)break;size+=value.byteLength;if(size>131072){await reader.cancel();throw Object.assign(new Error('Mensagem muito grande'),{status:413});}chunks.push(value);}const all=new Uint8Array(size);let offset=0;for(const chunk of chunks){all.set(chunk,offset);offset+=chunk.length;}const v=JSON.parse(new TextDecoder().decode(all)||'{}');if(!v||typeof v!=='object'||Array.isArray(v))throw new Error();return v;}catch(e){throw Object.assign(new Error(e.status===413?'Mensagem muito grande':'JSON inválido'),{status:e.status===413?413:400});}}
const cameraName = (v,fallback='Minha câmera') => typeof v==='string'&&v.trim()?v.trim().slice(0,60):fallback;
const roomKey=id=>'room:'+id;
const libKey=id=>'library:'+id;
const monitorCookie=req=>(req.headers.get('Cookie')||'').split(';').map(s=>s.trim()).find(s=>s.startsWith('sentinel_monitor='))?.slice(17);
const ONLINE_MS=22000, VIEWER_MS=30000;
const online=(r,t)=>!!r.camera&&r.cameraSeen>0&&t-r.cameraSeen<=ONLINE_MS;
function offline(r,clearLease=false){if(r.cameraSeen){r.lastSeen=r.cameraSeen;r.cameraSeen=0;r.epoch++;r.toCamera=[];r.toViewer=r.viewer?[{type:'offline',epoch:r.epoch}]:[];}if(clearLease)r.camera=null;}
function activate(r,t){r.cameraSeen=t;r.lastSeen=t;r.epoch++;r.toViewer=[];r.toCamera=r.viewer?[{type:'joined',epoch:r.epoch}]:[];}
function expire(r,t){let changed=false;if(r.cameraSeen&&t-r.cameraSeen>ONLINE_MS){offline(r);changed=true;}if(r.viewer&&t-r.viewerSeen>VIEWER_MS){r.viewer=null;r.viewerMonitor=null;r.epoch++;r.toCamera=online(r,t)?[{type:'left',epoch:r.epoch}]:[];r.toViewer=[];changed=true;}return changed;}
export class Protocol {
 constructor(kv,{now=Date.now,iceServers=[{urls:'stun:stun.l.google.com:19302'}]}={}){this.kv=kv;this.now=now;this.ice=iceServers;this.limits=new Map();}
 getRoom(id){return validId(id)?this.kv.get(roomKey(id)):undefined;}
 saveRoom(r){this.kv.put(roomKey(r.id),r);}
 handle(req,body){
  const t=this.now(),url=new URL(req.url),path=url.pathname,method=req.method,kv=this.kv;
  if(!allowedOrigin(req))return json(403,{error:'Origem inválida. Abra o mesmo endereço HTTPS do Sentinel.'});
  if(path==='/api/health'&&method==='GET')return json(200,{ok:true,version:'0.5.1',storage:'durable'});
  let monitor=monitorCookie(req);if(!validToken(monitor))monitor=null;
  if(path==='/api/library'&&['GET','POST'].includes(method)){
   let ids=monitor?kv.get(libKey(monitor)):undefined;let cookie={};
   if(method==='POST'){
    if(!req.headers.get('Origin'))return json(403,{error:'Origem necessária para alterar a biblioteca.'});
    if(body.action==='remove'){
     if(ids){ids=ids.filter(id=>id!==body.id);kv.put(libKey(monitor),ids);}
    }else if(body.action==='add'){
     const incoming=Array.isArray(body.items)?body.items:[];if(incoming.length>100)return json(400,{error:'Muitas câmeras.'});
     const valid=incoming.filter(item=>item&&same(item.key,this.getRoom(item.id)?.invite)).map(item=>item.id);
     if(!valid.length)return json(403,{error:'Nenhum convite válido.'});
     if(!ids){const count=kv.get('monitorCount')||0;if(count>=10000)return json(429,{error:'Limite de monitores.'});monitor=token();ids=[];kv.put('monitorCount',count+1);}
     ids=[...new Set([...ids.filter(id=>this.getRoom(id)),...valid])];if(ids.length>100)return json(400,{error:'Limite de câmeras por monitor.'});kv.put(libKey(monitor),ids);
     cookie={'Set-Cookie':`sentinel_monitor=${monitor}; Path=/; HttpOnly; SameSite=Strict; Max-Age=31536000${url.protocol==='https:'?'; Secure':''}`};
    }else return json(400,{error:'Operação inválida.'});
   }
   return json(200,{registered:!!ids,items:(ids||[]).map(id=>this.getRoom(id)).filter(Boolean).map(r=>({id:r.id,key:r.invite,name:r.name}))},cookie);
  }
  if(path==='/api/create'&&method==='POST'){
   for(const [key,x] of this.limits)if(t-x.start>60000)this.limits.delete(key);
   const ip=req.headers.get('CF-Connecting-IP')||'unknown';let l=this.limits.get(ip);if(!l){if(this.limits.size>=10000)return json(429,{error:'Tente novamente mais tarde.'});l={start:t,count:0};this.limits.set(ip,l);}
   const count=kv.get('roomCount')||0;if(++l.count>12||count>=100)return json(429,{error:'Limite de câmeras. Tente mais tarde.'});
   const r={id:token(12),owner:token(),invite:token(),name:cameraName(body.name),camera:token(),cameraSeen:0,lastSeen:t,viewer:null,viewerMonitor:null,viewerSeen:0,epoch:0,toCamera:[],toViewer:[]};activate(r,t);this.saveRoom(r);kv.put('roomCount',count+1);
   return json(201,{id:r.id,owner:r.owner,camera:r.camera,invite:r.invite,name:r.name,iceServers:this.ice});
  }
  const r=this.getRoom(url.searchParams.get('id'));if(!r)return json(404,{error:'Câmera não encontrada ou vínculo removido.'});
  const auth=(req.headers.get('Authorization')||'').replace(/^Bearer /,'');
  // Do not let unauthorised traffic write state or refresh leases.
  if(![r.owner,r.invite,r.camera,r.viewer].some(x=>same(auth,x)))return json(403,{error:'Acesso não autorizado'});
  if(expire(r,t))this.saveRoom(r);
  if(path==='/api/status'&&method==='GET'){
   if(!same(auth,r.invite)&&!same(auth,r.owner))return json(403,{error:'Acesso não autorizado'});
   return json(200,{name:r.name,online:online(r,t),lastSeen:r.cameraSeen||r.lastSeen||null});
  }
  if(path==='/api/resume'&&method==='POST'){
   if(!same(auth,r.owner))return json(403,{error:'Acesso não autorizado'});
   r.camera=token();r.name=cameraName(body.name,r.name);activate(r,t);this.saveRoom(r);return json(200,{id:r.id,owner:r.owner,camera:r.camera,invite:r.invite,name:r.name,iceServers:this.ice});
  }
  if(path==='/api/revoke'&&method==='POST'){
   if(!same(auth,r.owner))return json(403,{error:'Acesso não autorizado'});
   kv.delete(roomKey(r.id));kv.put('roomCount',Math.max(0,(kv.get('roomCount')||1)-1));return json(200,{ok:true});
  }
  if(path==='/api/join'&&method==='POST'){
   if(!same(auth,r.invite))return json(403,{error:'Convite inválido'});
   const known=monitor&&(kv.get(libKey(monitor))||[]).includes(r.id)?monitor:null;
   if(r.viewer&&!same(body.resume,r.viewer)&&!same(known,r.viewerMonitor))return json(409,{error:'Já existe um monitor conectado.'});
   r.viewer=token();r.viewerMonitor=known;r.viewerSeen=t;r.epoch++;r.toViewer=[];r.toCamera=online(r,t)?[{type:'joined',epoch:r.epoch}]:[];this.saveRoom(r);
   return json(200,{viewer:r.viewer,epoch:r.epoch,name:r.name,online:online(r,t),iceServers:this.ice});
  }
  const role=same(auth,r.camera)?'camera':same(auth,r.viewer)?'viewer':null;if(!role)return json(403,{error:'Acesso não autorizado'});
  if(path==='/api/poll'&&method==='GET'){
   if(role==='camera'){if(!online(r,t))activate(r,t);r.cameraSeen=t;}else r.viewerSeen=t;
   const key=role==='camera'?'toCamera':'toViewer',events=r[key];r[key]=[];this.saveRoom(r);
   return json(200,{events,epoch:r.epoch,online:online(r,t),viewerConnected:!!r.viewer,pollAfterMs:role==='camera'&&!r.viewer?6000:3000});
  }
  if(path==='/api/signal'&&method==='POST'){
   if(!online(r,t)||!r.viewer||body.epoch!==r.epoch)return json(409,{error:'Conexão alterada'});
   const allowed=role==='camera'?['offer','ice']:['answer','ice'];if(!allowed.includes(body.type))return json(400,{error:'Sinal inválido'});
   if(!body.data||typeof body.data!=='object'||Array.isArray(body.data)||encoder.encode(JSON.stringify(body.data)).length>32768)return json(400,{error:'Sinal inválido ou muito grande'});
   const q=role==='camera'?r.toViewer:r.toCamera;if(q.length>=128||encoder.encode(JSON.stringify(q)).length>131072)return json(429,{error:'Fila cheia'});
   q.push({type:body.type,data:body.data,epoch:r.epoch});this.saveRoom(r);return json(200,{ok:true});
  }
  if(path==='/api/leave'&&method==='POST'){
   if(role==='camera')offline(r,true);else{r.viewer=null;r.viewerMonitor=null;r.epoch++;r.toViewer=[];r.toCamera=online(r,t)?[{type:'left',epoch:r.epoch}]:[];}
   this.saveRoom(r);return json(200,{ok:true});
  }
  return json(404,{error:'Rota não encontrada'});
 }
}
