import {DurableObject} from 'cloudflare:workers';
import {allowedOrigin,parseBody,json,securityHeaders} from './protocol.mjs';
import {Premium} from './premium.mjs';
import {pushConfig,sendPush} from './push.mjs';
import {firebaseAuth} from './firebase-auth.mjs';
export class SentinelRegistry extends DurableObject {
 constructor(ctx,env){super(ctx,env);this.env=env;const ice=env.ICE_SERVERS_JSON?JSON.parse(env.ICE_SERVERS_JSON):undefined;this.push=pushConfig(env);this.api=new Premium(ctx.storage.kv,{iceServers:ice,pushPublicKey:this.push?.publicKey,onPush:subs=>this.pendingPush.push(...subs)});}
 async fetch(request){try{if(!allowedOrigin(request))return json(403,{error:'Origem inválida'});const body=await parseBody(request);const path=new URL(request.url).pathname;
 if(path.startsWith('/api/auth/'))return firebaseAuth(request,body,{key:this.env.FIREBASE_API_KEY,rate:(...args)=>this.ctx.storage.transactionSync(()=>this.api.rate(...args)),issue:(user,req)=>this.ctx.storage.transactionSync(()=>this.api.issue(user,req))});
 this.pendingPush=[];const response=this.ctx.storage.transactionSync(()=>{this.pendingPush=[];return this.api.handle(request,body)});const pending=this.pendingPush;this.pendingPush=[];const sendAll=()=>Promise.allSettled(pending.map(async s=>{const ok=this.ctx.storage.transactionSync(()=>this.api.session(s.sid)?.uid===s.uid&&this.api.get('push-owner:'+s.endpoint)?.sid===s.sid);if(!ok)return 403;const code=await sendPush(this.push,s.endpoint);if(code===404||code===410)this.ctx.storage.transactionSync(()=>{if(this.api.get('push-owner:'+s.endpoint)?.sid===s.sid){this.api.del('push-owner:'+s.endpoint);this.api.put('push:'+s.uid,(this.api.get('push:'+s.uid)||[]).filter(x=>x.endpoint!==s.endpoint));}});return code;}));if(pending.length){if(path==='/api/push-subscription'&&body.action==='test'){const results=await sendAll(),r=results[0];return r?.status==='fulfilled'&&r.value>=200&&r.value<300?json(200,{ok:true,accepted:true}):json(502,{error:'O serviço push não aceitou o teste. Reative as notificações e confira a configuração.'});}this.ctx.waitUntil(sendAll());}return response;}catch(e){if(e.status===400||e.status===413)return json(e.status,{error:e.message});return json(500,{error:'Erro interno do servidor'});}}
}
const assets=new Set(['/index.html','/app.js','/style.css','/android-guide.html','/manifest.webmanifest','/sw.js','/icon-192.png','/icon-512.png','/replay.mjs','/vigia-web.mjs','/vigia-analysis.mjs','/vigia-assets/vision_bundle.mjs','/vigia-assets/vigia-person.tflite','/vigia-assets/wasm/vision_wasm_internal.js','/vigia-assets/wasm/vision_wasm_internal.wasm','/vigia-assets/wasm/vision_wasm_nosimd_internal.js','/vigia-assets/wasm/vision_wasm_nosimd_internal.wasm']);
export default {async fetch(request,env){const u=new URL(request.url);if(u.pathname.startsWith('/api/')){
 if(!allowedOrigin(request))return json(403,{error:'Origem inválida. Abra o mesmo endereço HTTPS.'});
 if(!['GET','POST'].includes(request.method))return json(405,{error:'Método não permitido'});
 try{return await env.REGISTRY.get(env.REGISTRY.idFromName('sentinel-registry-v1')).fetch(request);}catch{return json(503,{error:'Servidor temporariamente indisponível. Tente novamente.'});}
 }
 if(!['GET','HEAD'].includes(request.method))return json(405,{error:'Método não permitido'});
 if(u.pathname==='/')u.pathname='/index.html';else if(u.pathname==='/android-guide')u.pathname='/android-guide.html';
 if(!assets.has(u.pathname))return json(404,{error:'Página não encontrada'});
 const response=await env.ASSETS.fetch(new Request(u,request));const h=new Headers(response.headers);for(const [key,value] of Object.entries(securityHeaders))h.set(key,value);if(u.pathname.startsWith('/vigia-assets/')&&response.ok){h.set('Cache-Control','public, max-age=86400');if(u.pathname.endsWith('.wasm'))h.set('Content-Type','application/wasm');if(u.pathname.endsWith('.mjs')||u.pathname.endsWith('.js'))h.set('Content-Type','text/javascript; charset=utf-8');}if(u.pathname.endsWith('.mjs'))h.set('Content-Type','text/javascript; charset=utf-8');return new Response(response.body,{status:response.status,headers:h});
}};
