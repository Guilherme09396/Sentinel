import {json,allowedOrigin} from './protocol.mjs';
import {resetGuard,guardInfo,configureGuard,guardCommand,reportGuard} from './guard.mjs';
import {secureMediaDescription} from './secure-sdp.mjs';
const token=(n=24)=>btoa(String.fromCharCode(...crypto.getRandomValues(new Uint8Array(n)))).replace(/\+/g,'-').replace(/\//g,'_').replace(/=+$/,'');
// 32 unambiguous symbols; 8 characters = 40 random bits.
const PAIR_ALPHABET='23456789ABCDEFGHJKLMNPQRSTUVWXYZ';
const pairCode=()=>Array.from(crypto.getRandomValues(new Uint8Array(8)),b=>PAIR_ALPHABET[b&31]).join('');
const normalizePair=s=>typeof s==='string'&&s.length<=16?s.trim().replace(/[ -]/g,'').toUpperCase():'';
const validPair=s=>/^[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{8}$/.test(s);
const valid=(s,n=32)=>typeof s==='string'&&s.length===n&&/^[\w-]+$/.test(s);
const email=s=>typeof s==='string'?s.trim().toLowerCase():'';
const goodEmail=s=>s.length<=254&&/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(s);
const err=(s,error)=>json(s,{error});
const cookie=(v,age)=>`__Host-sentinel=${v}; Path=/; Secure; HttpOnly; SameSite=Strict; Max-Age=${age}`;
const sessionToken=req=>(req.headers.get('Cookie')||'').split(';').map(s=>s.trim()).find(s=>s.startsWith('__Host-sentinel='))?.slice(16);
const MAX_VIEWERS=3, ONLINE=22000, LEASE=30000, TTL=43200000;
const nameOf=(s,f='Minha câmera')=>typeof s==='string'&&s.trim()?s.trim().slice(0,60):f;
export class Premium {
 constructor(kv,{now=Date.now,iceServers=[{urls:'stun:stun.l.google.com:19302'}]}={}){this.kv=kv;this.now=now;this.ice=iceServers;}
 get(k){return this.kv.get('p6:'+k)} put(k,v){this.kv.put('p6:'+k,v)} del(k){this.kv.delete('p6:'+k)}
 rate(key,max,window){const t=this.now();let r=this.get('limit:'+key);if(!r||t-r.start>=window)r={start:t,n:0};r.n++;this.put('limit:'+key,r);return r.n<=max;}
 issue(user,req){const em=email(user.email);if(!user.id||!goodEmail(em)||!user.email_confirmed_at)return err(403,'Confirme seu e-mail.');const old=this.get('user:'+user.id);if(old&&old.email!==em&&this.get('email:'+old.email)===user.id)this.del('email:'+old.email);this.put('user:'+user.id,{id:user.id,email:em});this.put('email:'+em,user.id);const prev=sessionToken(req);if(valid(prev))this.del('session:'+prev);const s=token();this.put('session:'+s,{uid:user.id,expires:this.now()+TTL});return json(200,{email:em,uid:user.id},{'Set-Cookie':cookie(s,TTL/1000)});}
 auth(req){const s=sessionToken(req);return this.session(s)?{...this.session(s),sid:s}:null;}
 session(s){if(!valid(s))return null;const a=this.get('session:'+s);if(!a||a.expires<=this.now()){if(a)this.del('session:'+s);return null;}return a;}
 room(id){return valid(id,16)?this.get('room:'+id):null;}
 save(r){this.put('room:'+r.id,r);}
 index(uid,id,add){const ids=this.get('index:'+uid)||[];this.put('index:'+uid,add?[...new Set([...ids,id])]:ids.filter(x=>x!==id));}
 access(r,uid){return !!uid&&(r.uid===uid||r.members.includes(uid));}
 online(r){return !!r.camera&&r.seen>0&&this.now()-r.seen<=ONLINE;}
 clearViewer(r,k){const v=r.viewers[k];if(!v)return;delete r.viewers[k];this.audit(r,'leave',v.uid);r.toCamera=r.toCamera.filter(x=>x.epoch!==v.epoch);if(this.online(r))r.toCamera.push({type:'left',epoch:v.epoch});}
 offline(r,clear){resetGuard(r,!!r.guard?.capable);r.lastSeen=r.seen||r.lastSeen;r.seen=0;r.toCamera=[];if(clear)r.camera=null;for(const v of Object.values(r.viewers)){v.epoch=++r.seq;v.events=[{type:'offline',epoch:v.epoch}];}}
 activate(r){r.seen=this.now();r.lastSeen=r.seen;r.toCamera=[];for(const v of Object.values(r.viewers)){v.epoch=++r.seq;v.events=[];r.toCamera.push({type:'joined',epoch:v.epoch});}}
 clean(r){let changed=false;if(r.camera&&r.webSid&&!this.session(r.webSid)){this.offline(r,true);changed=true;}if(r.seen&&!this.online(r)){this.offline(r,false);changed=true;}for(const [k,v] of Object.entries(r.viewers)){const s=this.session(v.sid);if(!s||s.uid!==v.uid||!this.access(r,v.uid)||this.now()-v.seen>LEASE){this.clearViewer(r,k);changed=true;}}if(changed)this.save(r);}
 audit(r,kind,uid){r.audit=[{kind,uid,at:this.now()},...(r.audit||[])].slice(0,50);}
 info(r,uid){return {id:r.id,name:r.name,owner:r.uid===uid,online:this.online(r),lastSeen:r.seen||r.lastSeen,viewers:Object.keys(r.viewers).length,...(r.uid===uid?{guard:guardInfo(r,this.now(),this.online(r)),guardEvents:r.guardEvents||[]}: {})};}
 create(uid,body,webSid=null){if(!this.rate('create:'+uid,10,60000))return err(429,'Aguarde antes de cadastrar outra câmera.');if((this.get('index:'+uid)||[]).length>=50)return err(429,'Limite de câmeras.');const r={id:token(12),uid,webSid,owner:token(),camera:token(),name:nameOf(body.name),seen:this.now(),lastSeen:this.now(),members:[],viewers:{},seq:0,toCamera:[]};resetGuard(r,!webSid&&body.guardCapable===true);this.save(r);this.index(uid,r.id,true);return json(201,this.device(r));}
 device(r){return {id:r.id,owner:r.owner,camera:r.camera,name:r.name,iceServers:this.ice};}
 handle(req,body={}){const url=new URL(req.url),path=url.pathname.slice(5),method=req.method,post=method==='POST',a=this.auth(req),uid=a?.uid,auth=(req.headers.get('Authorization')||'').replace(/^Bearer /,'');
 if(!allowedOrigin(req)||(a&&post&&req.headers.get('Origin')!==url.origin))return err(403,'Origem inválida');if(!['GET','POST'].includes(method))return err(405,'Método inválido');
 if(path==='health'&&!post)return json(200,{ok:true,version:'0.8.0'});
 if(path==='account'&&!post)return a?json(200,{email:this.get('user:'+uid)?.email,uid}):err(401,'Entre na sua conta.');
 if(path==='logout'&&post){if(a)this.del('session:'+a.sid);return json(200,{ok:true},{'Set-Cookie':cookie('',0)});}
 if(path==='pair'&&post){if(!a)return err(401,'Entre na sua conta.');if(!this.rate('pair:'+uid,12,60000))return err(429,'Tente mais tarde.');const old=this.get('pairActive:'+uid);if(old&&this.get('pair:'+old)?.uid===uid)this.del('pair:'+old);let code;for(let i=0;i<8;i++){const candidate=pairCode();const existing=this.get('pair:'+candidate);if(!existing||existing.expires<=this.now()){code=candidate;break;}}if(!code)return err(503,'Não foi possível gerar o código. Tente novamente.');this.put('pair:'+code,{uid,sid:a.sid,expires:this.now()+300000});this.put('pairActive:'+uid,code);return json(200,{code,expiresIn:300});}
 if(path==='create'&&post){if(a)return this.create(uid,body,a.sid);const code=normalizePair(body.pair);if(!validPair(code))return err(401,'Informe o código de vínculo de 8 caracteres.');const ip=req.headers.get('CF-Connecting-IP')||'local';if(!this.rate('pair-redeem-ip:'+ip,15,300000)||!this.rate('pair-redeem-global',300,300000))return err(429,'Muitas tentativas de vínculo. Aguarde cinco minutos.');const p=this.get('pair:'+code);if(!p||p.expires<=this.now()||!this.session(p.sid)||this.get('pairActive:'+p.uid)!==code)return err(403,'Código inválido ou expirado.');const response=this.create(p.uid,body);if(response.ok){this.del('pair:'+code);this.del('pairActive:'+p.uid);}return response;}
 if(path==='library'&&!post){if(!a)return err(401,'Entre na sua conta.');const items=(this.get('index:'+uid)||[]).map(x=>this.room(x)).filter(r=>r&&this.access(r,uid)).map(r=>{this.clean(r);return this.info(r,uid)});return json(200,{items});}
 const r=this.room(url.searchParams.get('id'));if(!r)return err(404,'Câmera não encontrada.');const owner=uid===r.uid,member=this.access(r,uid),device=valid(auth)&&auth===r.owner,camera=valid(auth)&&auth===r.camera&&(!r.webSid||r.webSid===a?.sid);let v=a&&member&&valid(auth)&&r.viewers[auth]?.sid===a.sid?r.viewers[auth]:null;
 if(!owner&&!member&&!device&&!camera&&!v)return err(403,'Acesso não autorizado.');this.clean(r);v=a&&member&&valid(auth)&&r.viewers[auth]?.sid===a.sid?r.viewers[auth]:null;
 if(path==='guard'&&post&&owner){if(body.armed===true&&!this.online(r))return err(409,'A câmera precisa estar disponível.');if(!configureGuard(r,body,this.now(),token(12)))return err(400,'Ative a permissão Vigia no APK e escolha de 0 a 8 pessoas.');this.save(r);return json(200,{guard:guardInfo(r,this.now(),this.online(r))});}
 if(path==='guard-report'&&post&&camera&&auth===r.camera&&this.online(r)){const code=reportGuard(r,body,this.now());if(code!==200)return err(code,'Relatório Vigia não aceito.');this.save(r);return json(200,{ok:true});}
 if(path==='status'&&!post&&member)return json(200,this.info(r,uid));
 if(path==='activity'&&!post&&owner)return json(200,{active:Object.values(r.viewers).map(w=>({email:this.get('user:'+w.uid)?.email||'Conta indisponível',since:w.joinedAt||null,lastSeen:w.seen})),history:(r.audit||[]).map(e=>({kind:e.kind,at:e.at,email:this.get('user:'+e.uid)?.email||'Conta indisponível'}))});
 if(path==='members'&&!post&&owner)return json(200,{items:r.members.map(id=>({id,email:this.get('user:'+id)?.email||'Conta indisponível'}))});
 if(path==='members'&&post&&owner){if(body.action==='add'){const em=email(body.email),target=goodEmail(em)?this.get('email:'+em):null;if(!target||this.get('user:'+target)?.email!==em)return err(404,'A pessoa precisa entrar no Sentinel com esse e-mail primeiro.');if(target===r.uid)return err(400,'Você já é proprietário.');if(r.members.length>=20&&!r.members.includes(target))return err(429,'Limite de compartilhamentos.');if((this.get('index:'+target)||[]).length>=100)return err(429,'Limite de câmeras da conta convidada.');r.members=[...new Set([...r.members,target])];this.index(target,r.id,true);}else if(body.action==='remove'){if(!r.members.includes(body.uid))return err(404,'Acesso não encontrado.');r.members=r.members.filter(x=>x!==body.uid);this.index(body.uid,r.id,false);for(const [k,w] of Object.entries(r.viewers))if(w.uid===body.uid)this.clearViewer(r,k);}else return err(400,'Operação inválida.');this.save(r);return json(200,{ok:true});}
 if(path==='resume'&&post&&(device||owner)){resetGuard(r,!owner&&body.guardCapable===true);r.webSid=owner?a.sid:null;r.camera=token();r.name=nameOf(body.name,r.name);this.activate(r);this.save(r);return json(200,this.device(r));}
 if(path==='revoke'&&post&&(owner||device)){for(const id of [r.uid,...r.members])this.index(id,r.id,false);this.del('room:'+r.id);return json(200,{ok:true});}
 if(path==='join'&&post&&member){if(!this.rate('join:'+uid,30,60000))return err(429,'Aguarde antes de reconectar.');const prior=valid(body.resume)?r.viewers[body.resume]:null;if(prior&&prior.sid===a.sid)this.clearViewer(r,body.resume);if(Object.keys(r.viewers).length>=MAX_VIEWERS)return err(409,'Limite de 3 espectadores simultâneos.');const key=token(),e=++r.seq;r.viewers[key]={uid,sid:a.sid,seen:this.now(),joinedAt:this.now(),epoch:e,events:[]};this.audit(r,'join',uid);if(this.online(r))r.toCamera.push({type:'joined',epoch:e});this.save(r);return json(200,{viewer:key,epoch:e,name:r.name,online:this.online(r),iceServers:this.ice});}
 if((!camera||auth!==r.camera)&&!v)return err(403,'Sessão não autorizada.');
 if(path==='poll'&&!post){if(camera){if(!this.online(r))this.activate(r);r.seen=this.now();const events=r.toCamera;r.toCamera=[];this.save(r);return json(200,{events,online:true,viewerConnected:Object.keys(r.viewers).length>0,epochs:Object.values(r.viewers).map(w=>w.epoch),viewerCount:Object.keys(r.viewers).length,guard:guardCommand(r),pollAfterMs:Object.keys(r.viewers).length?3000:4000});}v.seen=this.now();const events=v.events;v.events=[];this.save(r);return json(200,{events,epoch:v.epoch,online:this.online(r),pollAfterMs:3000});}
 if(path==='signal'&&post){const target=camera?Object.values(r.viewers).find(w=>w.epoch===body.epoch):v;if(!this.online(r)||!target||target.epoch!==body.epoch)return err(409,'Conexão alterada.');if(!(camera?['offer','ice']:['answer','ice']).includes(body.type)||!body.data||typeof body.data!=='object'||Array.isArray(body.data)||JSON.stringify(body.data).length>32768)return err(400,'Sinal inválido.');if((body.type==='offer'||body.type==='answer')&&!secureMediaDescription(body.data,body.type))return err(400,'A transmissão exige criptografia DTLS-SRTP.');const q=camera?target.events:r.toCamera;if(q.length>=128||JSON.stringify(q).length>131072)return err(429,'Fila cheia.');q.push({type:body.type,data:body.data,epoch:body.epoch});this.save(r);return json(200,{ok:true});}
 if(path==='leave'&&post){if(camera)this.offline(r,true);else this.clearViewer(r,auth);this.save(r);return json(200,{ok:true});}
 return err(403,'Operação não autorizada.');
 }
}
