import {test} from 'node:test';import assert from 'node:assert/strict';import {Premium} from '../cloud/premium.mjs';
const secureSdp=(label='test')=>['v=0','o=- 1 1 IN IP4 127.0.0.1','s='+label,'t=0 0','a=fingerprint:sha-256 '+Array(32).fill('AB').join(':'),'m=video 9 UDP/TLS/RTP/SAVPF 96','a=setup:actpass','a=rtpmap:96 VP8/90000',''].join('\r\n');
class KV{m=new Map();get(k){return structuredClone(this.m.get(k))}put(k,v){this.m.set(k,structuredClone(v))}delete(k){this.m.delete(k)}}
function setup(){const kv=new KV(),clock={t:100000};let p=new Premium(kv,{now:()=>clock.t,iceServers:[]});const origin='https://sentinel.example';const req=(path,{body,cookie,auth,id,ip,cross=false}={})=>new Request(origin+'/api/'+path+(id?'?id='+id:''),{method:body===undefined?'GET':'POST',headers:{Origin:cross?'https://other.example':origin,...(ip?{'CF-Connecting-IP':ip}:{}),...(cookie?{Cookie:cookie}:{}),...(auth?{Authorization:'Bearer '+auth}:{})}});const call=async(path,o={})=>{const r=p.handle(req(path,o),o.body);return {status:r.status,data:await r.json()}};const login=async(uid)=>{const r=p.issue({id:uid,email:uid+'@example.com',email_confirmed_at:'yes'},req('auth/verify'));assert.equal(r.status,200);assert.match(r.headers.get('set-cookie'),/Secure; HttpOnly; SameSite=Strict/);return r.headers.get('set-cookie').split(';')[0]};return {clock,kv,call,login,restart:()=>{p=new Premium(kv,{now:()=>clock.t,iceServers:[]})},get p(){return p},req};}
async function camera(s,cookie){const {data:{code}}=await s.call('pair',{cookie,body:{}});const r=await s.call('create',{body:{pair:code,name:'Entrada'}});assert.equal(r.status,201);return {...r.data,code}}
async function grant(s,cookie,id,uid){return s.call('members',{id,cookie,body:{action:'add',email:uid+'@example.com'}})}
async function join(s,cookie,id){return s.call('join',{id,cookie,body:{}})}
test('premium: verified login, secure cookie, origin checks and legacy access denied',async()=>{const s=setup();assert.equal(s.p.issue({id:'a',email:'a@example.com'},s.req('auth/verify')).status,403);assert.equal((await s.call('library')).status,401);assert.equal((await s.call('create',{body:{name:'Legacy'}})).status,401);const a=await s.login('a');assert.equal((await s.call('pair',{cookie:a,body:{},cross:true})).status,403);assert.equal((await s.call('account',{cookie:a})).data.email,'a@example.com');await s.call('logout',{cookie:a,body:{}});assert.equal((await s.call('account',{cookie:a})).status,401)});
test('premium: one-time pairing, expiry, account isolation, persistent link',async()=>{const s=setup(),a=await s.login('a'),b=await s.login('b');const d=await camera(s,a);assert.equal((await s.call('create',{body:{pair:d.code}})).status,403);assert.equal((await s.call('status',{id:d.id,cookie:b})).status,403);assert.equal((await s.call('status',{id:d.id,auth:d.owner})).status,403);assert.equal((await s.call('library',{cookie:b})).data.items.length,0);await s.call('leave',{id:d.id,auth:d.camera,body:{}});s.restart();assert.equal((await s.call('library',{cookie:a})).data.items[0].online,false);const r=await s.call('resume',{id:d.id,auth:d.owner,body:{}});assert.equal(r.data.id,d.id);assert.notEqual(r.data.camera,d.camera);assert.equal((await s.call('poll',{id:d.id,auth:d.camera})).status,403);const {data:{code}}=await s.call('pair',{cookie:a,body:{}});s.clock.t+=300001;assert.equal((await s.call('create',{body:{pair:code}})).status,403)});
test('premium: three independent viewers, cross-viewer isolation, revoke and reconnect',async()=>{const s=setup(),a=await s.login('a'),b=await s.login('b'),c=await s.login('c'),x=await s.login('x');const d=await camera(s,a);for(const u of ['b','c','x'])assert.equal((await grant(s,a,d.id,u)).status,200);const v1=(await join(s,a,d.id)).data,v2=(await join(s,b,d.id)).data,v3=(await join(s,c,d.id)).data;assert.equal((await join(s,x,d.id)).status,409);const poll=await s.call('poll',{id:d.id,auth:d.camera});assert.equal(poll.data.viewerCount,3);assert.deepEqual(poll.data.epochs,[v1.epoch,v2.epoch,v3.epoch]);for(const v of [v1,v2,v3])assert.equal((await s.call('signal',{id:d.id,auth:d.camera,body:{epoch:v.epoch,type:'offer',data:{type:'offer',sdp:secureSdp('offer'+v.epoch)}}})).status,200);assert.equal((await s.call('poll',{id:d.id,auth:v2.viewer,cookie:c})).status,403);assert.equal((await s.call('poll',{id:d.id,auth:v2.viewer})).status,403);const v2poll=await s.call('poll',{id:d.id,auth:v2.viewer,cookie:b});assert.equal(v2poll.data.events[0].data.sdp,secureSdp('offer'+v2.epoch));assert.equal((await s.call('signal',{id:d.id,auth:v2.viewer,cookie:b,body:{type:'answer',epoch:v1.epoch,data:{sdp:'x'}}})).status,409);assert.equal((await s.call('signal',{id:d.id,auth:v2.viewer,cookie:b,body:{type:'answer',epoch:v2.epoch,data:{type:'answer',sdp:secureSdp('answer')}}})).status,200);assert.equal((await s.call('poll',{id:d.id,auth:d.camera})).data.events[0].epoch,v2.epoch);assert.equal((await s.call('members',{id:d.id,cookie:b,body:{action:'remove',uid:'c'}})).status,403);assert.equal((await s.call('members',{id:d.id,cookie:a,body:{action:'remove',uid:'b'}})).status,200);assert.equal((await s.call('poll',{id:d.id,auth:v2.viewer,cookie:b})).status,403);assert.equal((await join(s,b,d.id)).status,403);assert.equal((await s.call('library',{cookie:b})).data.items.length,0);const p=await s.call('poll',{id:d.id,auth:d.camera});assert.ok(p.data.events.some(e=>e.type==='left'&&e.epoch===v2.epoch));assert.equal(p.data.viewerCount,2);assert.equal((await join(s,x,d.id)).status,200);await s.call('leave',{id:d.id,auth:d.camera,body:{}});const off=await s.call('poll',{id:d.id,auth:v1.viewer,cookie:a});assert.equal(off.data.online,false);const r=await s.call('resume',{id:d.id,auth:d.owner,body:{}});const resumed=await s.call('poll',{id:d.id,auth:r.data.camera});assert.equal(resumed.data.viewerCount,3);assert.ok(resumed.data.epochs.every(e=>e>v3.epoch));});
test('premium: session logout cuts viewer, expired camera heartbeat and session, pair logout',async()=>{const s=setup(),a=await s.login('a'),b=await s.login('b');const d=await camera(s,a);await grant(s,a,d.id,'b');const v=(await join(s,b,d.id)).data;await s.call('logout',{cookie:b,body:{}});assert.equal((await s.call('poll',{id:d.id,auth:d.camera})).data.viewerCount,0);assert.equal((await s.call('poll',{id:d.id,auth:v.viewer,cookie:b})).status,403);s.clock.t+=22001;assert.equal((await s.call('status',{id:d.id,cookie:a})).data.online,false);assert.equal((await s.call('poll',{id:d.id,auth:d.camera})).data.online,true);const {data:{code}}=await s.call('pair',{cookie:a,body:{}});await s.call('logout',{cookie:a,body:{}});assert.equal((await s.call('create',{body:{pair:code}})).status,403);const a2=await s.login('a');s.clock.t+=43200001;assert.equal((await s.call('account',{cookie:a2})).status,401)});
test('premium: web capture token cannot be reused without owning session, logout cuts capture',async()=>{const s=setup(),a=await s.login('a'),b=await s.login('b');const d=(await s.call('create',{cookie:a,body:{}})).data;assert.equal((await s.call('poll',{id:d.id,auth:d.camera})).status,403);assert.equal((await s.call('poll',{id:d.id,auth:d.camera,cookie:b})).status,403);assert.equal((await s.call('poll',{id:d.id,auth:d.camera,cookie:a})).status,200);const a2=await s.login('a');await s.call('logout',{cookie:a,body:{}});assert.equal((await s.call('status',{id:d.id,cookie:a2})).data.online,false);assert.equal((await s.call('poll',{id:d.id,auth:d.camera,cookie:a})).status,403)});

test('vision: short unambiguous code, formatted input, regenerated code revoked, device keys unchanged',async()=>{const s=setup(),a=await s.login('a');const old=(await s.call('pair',{cookie:a,body:{}})).data.code;const code=(await s.call('pair',{cookie:a,body:{}})).data.code;assert.match(code,/^[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{8}$/);assert.notEqual(old,code);assert.equal((await s.call('create',{body:{pair:old}})).status,403);const formatted=code.slice(0,4).toLowerCase()+'-'+code.slice(4).toLowerCase();const d=await s.call('create',{body:{pair:formatted}});assert.equal(d.status,201);assert.equal(d.data.owner.length,32);assert.equal(d.data.camera.length,32);assert.equal((await s.call('create',{body:{pair:code}})).status,403);assert.equal((await s.call('library',{cookie:a})).data.items[0].id,d.data.id);});
test('vision: throttles guessing by IP and globally, existing camera resumes without code',async()=>{const s=setup(),a=await s.login('a'),d=await camera(s,a);for(let n=0;n<15;n++)assert.equal((await s.call('create',{ip:'192.0.2.1',body:{pair:'AAAAAAAA'}})).status,403);assert.equal((await s.call('create',{ip:'192.0.2.1',body:{pair:'AAAAAAAA'}})).status,429);for(let n=0;n<284;n++)assert.equal((await s.call('create',{ip:'198.51.100.'+n,body:{pair:'AAAAAAAA'}})).status,403);assert.equal((await s.call('create',{ip:'203.0.113.1',body:{pair:'AAAAAAAA'}})).status,429);assert.equal((await s.call('resume',{id:d.id,auth:d.owner,body:{}})).status,200);s.clock.t+=300001;assert.equal((await s.call('create',{ip:'192.0.2.1',body:{pair:'AAAAAAAA'}})).status,403);});

test('unified: web camera can grant and revoke access while capture and other viewers stay active',async()=>{const s=setup(),a=await s.login('a'),b=await s.login('b'),c=await s.login('c');const d=(await s.call('create',{cookie:a,body:{name:'Web'}})).data;const own=(await join(s,a,d.id)).data;assert.equal((await grant(s,b,d.id,'c')).status,403);assert.equal((await grant(s,a,d.id,'b')).status,200);const shared=(await join(s,b,d.id)).data;assert.equal((await s.call('poll',{id:d.id,cookie:a,auth:d.camera})).data.viewerCount,2);assert.equal((await s.call('members',{id:d.id,cookie:a,body:{action:'remove',uid:'b'}})).status,200);assert.equal((await s.call('poll',{id:d.id,cookie:b,auth:shared.viewer})).status,403);assert.equal((await s.call('poll',{id:d.id,cookie:a,auth:own.viewer})).data.online,true);const r=await s.call('poll',{id:d.id,cookie:a,auth:d.camera});assert.equal(r.data.viewerCount,1);assert.equal(r.data.online,true);assert.ok(r.data.epochs.includes(own.epoch));});

 test('private media: reject plaintext, SDES, mismatched type and missing fingerprint; allow encrypted audio + video',async()=>{const s=setup(),a=await s.login('a'),d=await camera(s,a),v=(await join(s,a,d.id)).data;const signal=(data)=>s.call('signal',{id:d.id,auth:d.camera,body:{epoch:v.epoch,type:'offer',data}});const good=secureSdp()+'m=audio 9 UDP/TLS/RTP/SAVPF 111\r\na=rtpmap:111 opus/48000/2\r\n';for(const bad of [good.replace('UDP/TLS/RTP/SAVPF','RTP/AVP'),good+'a=crypto:1 AES_CM_128_HMAC_SHA1_80 inline:fake\r\n',good.replace(/a=fingerprint:[^\r]+\r\n/,''),good.replace('sha-256','sha-1')])assert.equal((await signal({type:'offer',sdp:bad})).status,400);assert.equal((await signal({type:'answer',sdp:good})).status,400);assert.equal((await signal({type:'offer',sdp:good})).status,200);assert.equal((await s.call('poll',{id:d.id,cookie:a,auth:v.viewer})).data.events.length,1);});
 test('private media: revoked viewer cannot send signals or renew a lease; other viewer stays',async()=>{const s=setup(),a=await s.login('a'),b=await s.login('b'),d=await camera(s,a);await grant(s,a,d.id,'b');const own=(await join(s,a,d.id)).data,guest=(await join(s,b,d.id)).data;await s.call('members',{id:d.id,cookie:a,body:{action:'remove',uid:'b'}});assert.equal((await s.call('signal',{id:d.id,cookie:b,auth:guest.viewer,body:{epoch:guest.epoch,type:'answer',data:{type:'answer',sdp:secureSdp()}}})).status,403);assert.equal((await s.call('poll',{id:d.id,cookie:b,auth:guest.viewer})).status,403);assert.deepEqual((await s.call('poll',{id:d.id,auth:d.camera})).data.epochs,[own.epoch]);});

test('live center: four rooms have independent viewer credentials and revocation',async()=>{
 const s=setup(),a=await s.login('a'),b=await s.login('b'),x=await s.login('x'),rooms=[];
 for(let n=0;n<4;n++){const d=await camera(s,a);assert.equal((await grant(s,a,d.id,'b')).status,200);rooms.push({d,v:(await join(s,b,d.id)).data});}
 assert.equal(new Set(rooms.map(r=>r.v.viewer)).size,4);
 for(const {d,v} of rooms){assert.equal((await s.call('poll',{id:d.id,cookie:b,auth:v.viewer})).status,200);assert.equal((await s.call('poll',{id:d.id,cookie:x,auth:v.viewer})).status,403);assert.equal((await join(s,x,d.id)).status,403);}
 for(let i=0;i<4;i++)for(let j=0;j<4;j++)if(i!==j)assert.equal((await s.call('poll',{id:rooms[i].d.id,cookie:b,auth:rooms[j].v.viewer})).status,403);
 const first=rooms[0];await s.call('members',{id:first.d.id,cookie:a,body:{action:'remove',uid:'b'}});assert.equal((await s.call('poll',{id:first.d.id,cookie:b,auth:first.v.viewer})).status,403);for(const {d,v} of rooms.slice(1))assert.equal((await s.call('poll',{id:d.id,cookie:b,auth:v.viewer})).status,200);
});

test('studio: faster idle camera discovery preserves authorized polling and revocation',async()=>{const s=setup(),a=await s.login('a'),b=await s.login('b'),d=await camera(s,a);assert.equal((await s.call('poll',{id:d.id,auth:d.camera})).data.pollAfterMs,4000);await grant(s,a,d.id,'b');const v=(await join(s,b,d.id)).data;const p=await s.call('poll',{id:d.id,auth:d.camera});assert.equal(p.data.pollAfterMs,3000);assert.ok(p.data.events.some(e=>e.type==='joined'));assert.equal((await s.call('poll',{id:d.id,cookie:b,auth:v.viewer})).data.pollAfterMs,3000);await s.call('members',{id:d.id,cookie:a,body:{action:'remove',uid:'b'}});assert.equal((await s.call('poll',{id:d.id,cookie:b,auth:v.viewer})).status,403);assert.equal((await s.call('poll',{id:d.id,auth:d.camera})).data.pollAfterMs,4000)});

test('efficiency: activity is owner-only, includes no tokens, audit is bounded and revocation recorded',async()=>{
 const s=setup(),a=await s.login('a'),b=await s.login('b'),d=await camera(s,a);
 await grant(s,a,d.id,'b');const v=(await join(s,b,d.id)).data;
 for(const args of [{cookie:b},{auth:d.camera},{auth:d.owner},{}])assert.equal((await s.call('activity',{id:d.id,...args})).status,403);
 let activity=(await s.call('activity',{id:d.id,cookie:a})).data;
 assert.equal(activity.active.length,1);assert.equal(activity.history[0].kind,'join');assert.ok(!JSON.stringify(activity).includes(v.viewer));assert.ok(!JSON.stringify(activity).includes(d.camera));
 await s.call('members',{id:d.id,cookie:a,body:{action:'remove',uid:'b'}});
 activity=(await s.call('activity',{id:d.id,cookie:a})).data;assert.equal(activity.active.length,0);assert.equal(activity.history[0].kind,'leave');
 for(let i=0;i<28;i++){const j=await join(s,a,d.id);assert.equal(j.status,200);await s.call('leave',{id:d.id,cookie:a,auth:j.data.viewer,body:{}});}
 activity=(await s.call('activity',{id:d.id,cookie:a})).data;assert.equal(activity.history.length,50);assert.equal(activity.active.length,0);
});

 test('fast connect: atomic resume at spectator limit, no unauthorized takeover',async()=>{const s=setup(),a=await s.login('a'),b=await s.login('b'),d=await camera(s,a);await grant(s,a,d.id,'b');const v=(await join(s,a,d.id)).data;const b1=(await join(s,b,d.id)).data;const b2=(await join(s,b,d.id)).data;assert.equal((await s.call('join',{id:d.id,cookie:b,body:{resume:v.viewer}})).status,409);const r=await s.call('join',{id:d.id,cookie:a,body:{resume:v.viewer}});assert.equal(r.status,200);assert.notEqual(r.data.viewer,v.viewer);assert.equal((await s.call('poll',{id:d.id,cookie:a,auth:v.viewer})).status,403);const p=await s.call('poll',{id:d.id,auth:d.camera});assert.equal(p.data.viewerCount,3);assert.deepEqual(new Set(p.data.epochs),new Set([b1.epoch,b2.epoch,r.data.epoch]));assert.ok(p.data.events.some(e=>e.type==='joined'&&e.epoch===r.data.epoch));});

test('vigia: explicit device opt-in, owner-only control, fresh camera report and count alerts',async()=>{
 const s=setup(),a=await s.login('a'),b=await s.login('b');const code=(await s.call('pair',{cookie:a,body:{}})).data.code;const d=(await s.call('create',{body:{pair:code,guardCapable:true}})).data;await grant(s,a,d.id,'b');
 const ctrl=(cookie,body)=>s.call('guard',{id:d.id,cookie,body});
 assert.equal((await ctrl(b,{armed:true,expected:2})).status,403);assert.equal((await ctrl(a,{armed:true,expected:9})).status,400);assert.equal((await ctrl(a,{armed:true,expected:2})).status,200);
 const poll=()=>s.call('poll',{id:d.id,auth:d.camera});const cmd=(await poll()).data.guard;assert.ok(cmd.armed);assert.ok(cmd.epoch);
 const report=(body,auth=d.camera)=>s.call('guard-report',{id:d.id,auth,body:{epoch:cmd.epoch,...body}});
 assert.equal((await report({state:'ok',count:3},d.owner)).status,403);assert.equal((await report({state:'ok',count:3,photo:'no'})).status,400);
 assert.equal((await report({state:'ok',count:3})).status,200);assert.equal((await report({state:'ok',count:3})).status,429);
 s.clock.t+=4000;await poll();assert.equal((await report({state:'ok',count:3})).status,200);
 let info=(await s.call('status',{id:d.id,cookie:a})).data;assert.equal(info.guard.state,'ok');assert.deepEqual(info.guardEvents,[{at:s.clock.t,count:3,expected:2}]);
 const shared=(await s.call('status',{id:d.id,cookie:b})).data;assert.equal(shared.guard,undefined);assert.equal(shared.guardEvents,undefined);
 s.clock.t+=4000;await poll();await report({state:'ok',count:4});assert.equal((await s.call('status',{id:d.id,cookie:a})).data.guardEvents.length,1);
 await ctrl(a,{armed:false});assert.equal((await report({state:'ok',count:3})).status,409);assert.equal((await poll()).data.guard.armed,false);
});
test('vigia: no stale or false healthy state, offline resets arm, old reports rejected',async()=>{
 const s=setup(),a=await s.login('a'),d=await camera(s,a);const ctrl=body=>s.call('guard',{id:d.id,cookie:a,body});assert.equal((await ctrl({armed:true,expected:0})).status,400);
 const fresh=(await s.call('resume',{id:d.id,auth:d.owner,body:{guardCapable:true}})).data;assert.equal((await ctrl({armed:true,expected:0})).status,200);
 const poll=()=>s.call('poll',{id:d.id,auth:fresh.camera});const cmd=(await poll()).data.guard;const report=body=>s.call('guard-report',{id:d.id,auth:fresh.camera,body:{epoch:cmd.epoch,...body}});
 assert.equal((await report({state:'error'})).status,200);assert.equal((await s.call('status',{id:d.id,cookie:a})).data.guard.state,'error');
 s.clock.t+=4000;await poll();await report({state:'ok',count:1});s.clock.t+=4000;await poll();await report({state:'thermal'});s.clock.t+=4000;await poll();await report({state:'ok',count:1});assert.equal((await s.call('status',{id:d.id,cookie:a})).data.guardEvents.length,0);
 for(let i=0;i<6;i++){s.clock.t+=4000;await poll()}assert.equal((await s.call('status',{id:d.id,cookie:a})).data.guard.state,'waiting');
 s.clock.t+=23000;assert.equal((await s.call('status',{id:d.id,cookie:a})).data.guard.state,'offline');assert.equal((await poll()).data.guard.armed,false);assert.equal((await report({state:'ok',count:1})).status,409);
 assert.equal((await ctrl({armed:true,expected:2})).status,200);assert.notEqual((await poll()).data.guard.epoch,cmd.epoch);assert.equal((await report({state:'ok',count:4})).status,409);
});

test('vigia web: explicit consent, authenticated reports, no guest control, stop and resume',async()=>{
 const s=setup(),a=await s.login('a'),b=await s.login('b');
 let d=(await s.call('create',{cookie:a,body:{name:'Web',guardCapable:true}})).data;
 await grant(s,a,d.id,'b');const ctrl=(body,cookie=a)=>s.call('guard',{id:d.id,cookie,body});const poll=()=>s.call('poll',{id:d.id,cookie:a,auth:d.camera});
 assert.equal((await ctrl({armed:true,expected:2},b)).status,403);assert.equal((await poll()).data.guard.armed,false);assert.equal((await ctrl({armed:true,expected:2})).status,200);
 const {epoch}=(await poll()).data.guard;const report=(body,cookie=a)=>s.call('guard-report',{id:d.id,cookie,auth:d.camera,body:{epoch,...body}});
 assert.equal((await report({state:'ok',count:3},b)).status,403);assert.equal((await report({state:'ok',count:3,image:'no'})).status,400);assert.equal((await report({state:'ok',count:3})).status,200);
 s.clock.t+=4000;await poll();assert.equal((await report({state:'ok',count:3})).status,200);assert.equal((await s.call('status',{id:d.id,cookie:a})).data.guardEvents.length,1);assert.equal((await s.call('status',{id:d.id,cookie:b})).data.guard,undefined);
 await ctrl({armed:false});assert.equal((await report({state:'ok',count:3})).status,409);assert.equal((await poll()).data.guard.armed,false);
 await s.call('leave',{id:d.id,cookie:a,auth:d.camera,body:{}});assert.equal((await s.call('status',{id:d.id,cookie:a})).data.online,false);
 d=(await s.call('resume',{id:d.id,cookie:a,body:{guardCapable:false}})).data;assert.equal((await ctrl({armed:true,expected:2})).status,400);
 d=(await s.call('resume',{id:d.id,cookie:a,body:{guardCapable:true}})).data;assert.equal((await ctrl({armed:true,expected:2})).status,200);assert.notEqual((await poll()).data.guard.epoch,epoch);
 await s.call('logout',{cookie:a,body:{}});assert.equal((await report({state:'ok',count:3})).status,403);
});

test('replay: owner-only DTLS/SCTP channel on web camera, guest signaling blocked',async()=>{
 const s=setup(),a=await s.login('a'),b=await s.login('b'),d=(await s.call('create',{cookie:a,body:{name:'Web'}})).data;await grant(s,a,d.id,'b');const own=(await join(s,a,d.id)).data,guest=(await join(s,b,d.id)).data;
 const poll=await s.call('poll',{id:d.id,auth:d.camera,cookie:a});assert.deepEqual(poll.data.ownerEpochs,[own.epoch]);
 const dc=secureSdp()+'m=application 9 UDP/DTLS/SCTP webrtc-datachannel\r\na=sctp-port:5000\r\n';
 const offer=(v,sdp)=>s.call('signal',{id:d.id,cookie:a,auth:d.camera,body:{epoch:v.epoch,type:'offer',data:{type:'offer',sdp}}});
 assert.equal((await offer(own,dc)).status,200);assert.equal((await offer(guest,dc)).status,400);assert.equal((await offer(own,dc.replace('UDP/DTLS/SCTP','UDP/SCTP'))).status,400);
 assert.equal((await s.call('signal',{id:d.id,cookie:b,auth:guest.viewer,body:{epoch:guest.epoch,type:'answer',data:{type:'answer',sdp:dc}}})).status,400);
});

// Regression v0.8.4: an Android offer includes audio, video and a Replay data channel.
// The native camera must not require a web session cookie to negotiate the owner's channel.
test('native replay + audio + armed Vigia: owner offer and answer reach their peers',async()=>{
 const s=setup(),a=await s.login('a'),b=await s.login('b'),d=await camera(s,a);
 const n=(await s.call('resume',{id:d.id,auth:d.owner,body:{guardCapable:true}})).data;
 assert.equal((await s.call('guard',{id:n.id,cookie:a,body:{armed:true,expected:2,motionEnabled:true}})).status,200);
 await grant(s,a,n.id,'b');const own=(await join(s,a,n.id)).data,guest=(await join(s,b,n.id)).data;
 const poll=()=>s.call('poll',{id:n.id,auth:n.camera});const state=(await poll()).data;
 assert.equal(state.guard.armed,true);assert.deepEqual(state.ownerEpochs,[own.epoch]);
 const fp='a=fingerprint:sha-256 '+Array(32).fill('AB').join(':')+'\r\n';
 const av=['v=0','o=- 1 1 IN IP4 127.0.0.1','s=-','t=0 0','m=video 9 UDP/TLS/RTP/SAVPF 96','a=rtpmap:96 VP8/90000',''].join('\r\n')+fp+'m=audio 9 UDP/TLS/RTP/SAVPF 111\r\na=rtpmap:111 opus/48000/2\r\n'+fp;
 const sdp=av+'m=application 9 UDP/DTLS/SCTP webrtc-datachannel\r\na=sctp-port:5000\r\n'+fp;
 const offer=(v,description,auth=n.camera)=>s.call('signal',{id:n.id,auth,body:{epoch:v.epoch,type:'offer',data:{type:'offer',sdp:description}}});
 const answer=(v,cookie,description)=>s.call('signal',{id:n.id,auth:v.viewer,cookie,body:{epoch:v.epoch,type:'answer',data:{type:'answer',sdp:description}}});
 assert.equal((await offer(own,sdp)).status,200);
 assert.equal((await s.call('poll',{id:n.id,auth:own.viewer,cookie:a})).data.events[0].data.sdp,sdp);
 assert.equal((await answer(own,a,sdp)).status,200);
 assert.ok((await poll()).data.events.some(e=>e.epoch===own.epoch&&e.type==='answer'&&e.data.sdp===sdp));
 // Vigia reports may continue while the three-media offer is negotiated.
 assert.equal((await s.call('guard-report',{id:n.id,auth:n.camera,body:{epoch:state.guard.epoch,state:'ok',count:2}})).status,200);
 // No new rights for guests or unauthenticated viewers.
 assert.equal((await offer(guest,sdp)).status,400);assert.equal((await answer(guest,b,sdp)).status,400);
 assert.equal((await offer(guest,av)).status,200);assert.equal((await answer(guest,b,av)).status,200);
 assert.equal((await offer(own,sdp.replace('UDP/DTLS/SCTP','UDP/SCTP'))).status,400);
 assert.equal((await offer(own,sdp.slice(0,-fp.length))).status,400);
 assert.equal((await offer(own,sdp,d.camera)).status,403);
 assert.equal((await answer(own,b,sdp)).status,403);
 await s.call('logout',{cookie:a,body:{}});
 assert.equal((await answer(own,a,sdp)).status,403);
 assert.equal((await offer(own,sdp)).status,409);
});
