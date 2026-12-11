import test from 'node:test';import assert from 'node:assert/strict';import {firebaseAuth} from '../cloud/firebase-auth.mjs';
const origin='https://sentinel.example',email='a@example.com',password='long-password-123';
function setup({verified=true,disabled=false,mismatch=false,allow=true,key='test-key-123456789012345',fail=false}={}){const calls=[];let issued=null;const request=(action,cross=false)=>new Request(origin+'/api/auth/'+action,{method:'POST',headers:{Origin:cross?'https://evil.example':origin}});const run=(action,body={email,password},cross=false)=>firebaseAuth(request(action,cross),body,{key,rate:()=>allow,issue:u=>{issued=u;return Response.json({ok:true})},fetcher:async(url,opts)=>{const name=new URL(url).pathname.split(':').pop(),data=JSON.parse(opts.body);calls.push({name,data});if(fail)throw new Error('offline');return Response.json(name==='lookup'?{users:[{localId:'uid',email:mismatch?'b@example.com':email,emailVerified:verified,disabled}]}:name==='sendOobCode'?{}:{idToken:'provider-token',localId:'uid'});}});return {run,calls,get issued(){return issued}}}
test('Firebase verified login creates session using provider identity only',async()=>{const s=setup();assert.equal((await s.run('login',{email,password,id:'forged'})).status,200);assert.equal(s.issued.id,'firebase:uid');assert.deepEqual(s.calls.map(c=>c.name),['signInWithPassword','lookup']);});
test('Firebase refuses unverified, disabled and mismatched accounts',async()=>{for(const opts of [{verified:false},{disabled:true},{mismatch:true}]){const s=setup(opts);assert.ok([401,403].includes((await s.run('login',{email,password,emailVerified:true})).status));assert.equal(s.issued,null)}});
test('Firebase signup and resend send verification but never create session',async()=>{for(const a of ['signup','resend']){const s=setup({verified:false});assert.equal((await s.run(a)).status,200);assert.equal(s.calls.at(-1).data.requestType,'VERIFY_EMAIL');assert.equal(s.issued,null)}});
test('Firebase reset sends recovery email without issuing a session',async()=>{const s=setup();assert.equal((await s.run('reset',{email})).status,200);assert.deepEqual(s.calls[0].data,{requestType:'PASSWORD_RESET',email});assert.equal(s.issued,null)});
test('Firebase blocks cross origin, missing config, abuse and obsolete OTP',async()=>{const s=setup();assert.equal((await s.run('login',{email,password},true)).status,403);assert.equal((await s.run('signup',{email,password:'short'})).status,400);assert.equal((await s.run('verify')).status,404);assert.equal((await setup({allow:false}).run('login')).status,429);assert.equal((await setup({key:''}).run('login')).status,503);assert.equal((await setup({fail:true}).run('login')).status,503);assert.equal(s.calls.length,0)});

test('Runtime fetch retains global receiver and does not leak secrets in diagnostics',async()=>{
 const original=globalThis.fetch;
 try{
  globalThis.fetch=async function(url){assert.equal(this,globalThis);return Response.json(url.includes('accounts:lookup')?{users:[{localId:'uid',email,emailVerified:true}]}:{idToken:'private-token',localId:'uid'});};
  const request=new Request(origin+'/api/auth/login',{method:'POST',headers:{Origin:origin}});
  const params={key:'test-key-123456789012345',rate:()=>true,issue:()=>Response.json({ok:true})};
  assert.equal((await firebaseAuth(request,{email,password},params)).status,200);
  const failure=await firebaseAuth(request,{email,password},{...params,issue:()=>{throw Error('private-token '+password)}});
  assert.equal(failure.status,503);const msg=await failure.text();assert.match(msg,/AUTH-SESSION/);assert.ok(!msg.includes(password)&&!msg.includes('private-token'));
 }finally{globalThis.fetch=original;}
});
test('Provider errors distinguish configuration, upstream outage and bad credentials',async()=>{
 const request=new Request(origin+'/api/auth/login',{method:'POST',headers:{Origin:origin}});
 for(const [status,message,expected,code] of [[400,'OPERATION_NOT_ALLOWED',503,'AUTH-CONFIG'],[403,'blocked',503,'AUTH-PROVIDER'],[500,'internal',503,'AUTH-PROVIDER'],[400,'INVALID_LOGIN_CREDENTIALS',401,'E-mail ou senha'],[400,'TOO_MANY_ATTEMPTS_TRY_LATER',429,'Muitas tentativas']]){
  const result=await firebaseAuth(request,{email,password},{key:'test-key-123456789012345',rate:()=>true,issue:()=>{throw Error('must not issue')},fetcher:async()=>Response.json({error:{message}},{status})});assert.equal(result.status,expected);assert.ok((await result.text()).includes(code));
 }
});


test('Firebase uses manual redirects compatible with older Workers, for all auth operations',async()=>{
 for(const action of ['signup','login','reset','resend']){
  const request=new Request(origin+'/api/auth/'+action,{method:'POST',headers:{Origin:origin}});
  const calls=[];
  const r=await firebaseAuth(request,{email,password},{key:'test-key-123456789012345',rate:()=>true,issue:()=>Response.json({ok:true}),fetcher:async(url,opts)=>{
   assert.equal(opts.redirect,'manual');assert.equal(new URL(url).origin,'https://identitytoolkit.googleapis.com');calls.push(url);
   return Response.json(url.includes('accounts:lookup')?{users:[{localId:'uid',email,emailVerified:action==='login'}]}:{idToken:'provider-token',localId:'uid'});
  }});
  assert.equal(r.status,200);assert.ok(calls.length>0);
 }
});
test('Firebase refuses upstream redirects without sending credentials to the destination',async()=>{
 const request=new Request(origin+'/api/auth/signup',{method:'POST',headers:{Origin:origin}});
 for(const status of [301,302,303,307,308]){
  let calls=0;
  const result=await firebaseAuth(request,{email,password},{key:'test-key-123456789012345',rate:()=>true,issue:()=>{throw Error('must not issue')},fetcher:async(url,opts)=>{
   assert.equal(opts.redirect,'manual');calls++;return new Response(null,{status,headers:{Location:'https://evil.example'}});
  }});
  assert.equal(calls,1);assert.equal(result.status,503);assert.match(await result.text(),/AUTH-SIGNUP/);
 }
});
