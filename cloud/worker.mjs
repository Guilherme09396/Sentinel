import {DurableObject} from 'cloudflare:workers';
import {allowedOrigin,parseBody,json,securityHeaders} from './protocol.mjs';
import {Premium} from './premium.mjs';
import {firebaseAuth} from './firebase-auth.mjs';
export class SentinelRegistry extends DurableObject {
 constructor(ctx,env){super(ctx,env);this.env=env;const ice=env.ICE_SERVERS_JSON?JSON.parse(env.ICE_SERVERS_JSON):undefined;this.api=new Premium(ctx.storage.kv,{iceServers:ice});}
 async fetch(request){try{if(!allowedOrigin(request))return json(403,{error:'Origem inválida'});const body=await parseBody(request);const path=new URL(request.url).pathname;
 if(path.startsWith('/api/auth/'))return firebaseAuth(request,body,{key:this.env.FIREBASE_API_KEY,rate:(...args)=>this.ctx.storage.transactionSync(()=>this.api.rate(...args)),issue:(user,req)=>this.ctx.storage.transactionSync(()=>this.api.issue(user,req))});
 return this.ctx.storage.transactionSync(()=>this.api.handle(request,body));}catch(e){if(e.status===400||e.status===413)return json(e.status,{error:e.message});return json(500,{error:'Erro interno do servidor'});}}
}
const assets=new Set(['/index.html','/app.js','/style.css','/android-guide.html','/manifest.webmanifest','/sw.js','/icon-192.png','/icon-512.png','/vigia-web.mjs','/vigia-assets/vision_bundle.mjs','/vigia-assets/vigia-person.tflite','/vigia-assets/wasm/vision_wasm_internal.js','/vigia-assets/wasm/vision_wasm_internal.wasm','/vigia-assets/wasm/vision_wasm_nosimd_internal.js','/vigia-assets/wasm/vision_wasm_nosimd_internal.wasm']);
export default {async fetch(request,env){const u=new URL(request.url);if(u.pathname.startsWith('/api/')){
 if(!allowedOrigin(request))return json(403,{error:'Origem inválida. Abra o mesmo endereço HTTPS.'});
 if(!['GET','POST'].includes(request.method))return json(405,{error:'Método não permitido'});
 try{return await env.REGISTRY.get(env.REGISTRY.idFromName('sentinel-registry-v1')).fetch(request);}catch{return json(503,{error:'Servidor temporariamente indisponível. Tente novamente.'});}
 }
 if(!['GET','HEAD'].includes(request.method))return json(405,{error:'Método não permitido'});
 if(u.pathname==='/')u.pathname='/index.html';else if(u.pathname==='/android-guide')u.pathname='/android-guide.html';
 if(!assets.has(u.pathname))return json(404,{error:'Página não encontrada'});
 const response=await env.ASSETS.fetch(new Request(u,request));const h=new Headers(response.headers);for(const [key,value] of Object.entries(securityHeaders))h.set(key,value);if(u.pathname.startsWith('/vigia-assets/')&&response.ok){h.set('Cache-Control','public, max-age=86400');if(u.pathname.endsWith('.wasm'))h.set('Content-Type','application/wasm');if(u.pathname.endsWith('.mjs')||u.pathname.endsWith('.js'))h.set('Content-Type','text/javascript; charset=utf-8');}if(u.pathname==='/vigia-web.mjs')h.set('Content-Type','text/javascript; charset=utf-8');return new Response(response.body,{status:response.status,headers:h});
}};
