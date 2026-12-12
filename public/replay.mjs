// Volatile, video-only history. Never write clips to a database, filesystem or API.
export const HOUR=3600000, MAX_BYTES=128*1024*1024, CLIP_MAX=2*1024*1024, SLICE=20000, LABEL='sentinel-replay-v1';
const origin=Date.now()-performance.now();
const clockNow=()=>Math.max(Date.now(),origin+performance.now());
export class ReplayRing {
 constructor({clock=clockNow,limit=MAX_BYTES}={}){this.clock=clock;this.limit=limit;this.clips=[];this.bytes=0;this.seq=0;}
 prune(){const now=this.clock();while(this.clips.length&&(this.clips[0].start<=now-HOUR||this.bytes>this.limit)){const expired=this.clips.shift();this.bytes-=expired.data.byteLength;expired.data.fill(0);}}
 add(start,end,data,mime){if(!(data instanceof Uint8Array)||!data.byteLength||data.byteLength>CLIP_MAX||start<=this.clock()-HOUR||end<=start||end-start>SLICE+5000||this.clips.at(-1)?.start>start){data?.fill?.(0);return;}this.clips.push({id:++this.seq,start,end,data,mime});this.bytes+=data.byteLength;this.prune();}
 list(){this.prune();return this.clips.map(({id,start,end})=>({id,start,end}));}
 get(id){this.prune();return this.clips.find(c=>c.id===id);}
 clear(){for(const clip of this.clips)clip.data.fill(0);this.clips=[];this.bytes=0;}
}
export function recordReplay(track,eligible,status,{video=null,live=()=>false}={}){
 const ring=new ReplayRing();let stopped=false,rec=null,timer=null,start=0;let failed=false;let sampleTimer=null,canvas=null,sampleStream=null;
 const mime=['video/webm;codecs=vp8','video/webm','video/mp4'].find(t=>globalThis.MediaRecorder?.isTypeSupported(t));
 function stop(){stopped=true;clearTimeout(timer);clearTimeout(sampleTimer);sampleStream?.getTracks().forEach(t=>t.stop());if(canvas){canvas.width=0;canvas.height=0;}if(rec&&rec.state!=='inactive')try{rec.stop()}catch{};ring.clear();}
 function next(){if(stopped||!eligible()||track.readyState!=='live'){stop();return;}try{const r=rec=new MediaRecorder(new MediaStream([sampleStream?.getVideoTracks()[0]||track]),{mimeType:mime,videoBitsPerSecond:200000});start=ring.clock();const begun=start;const chunks=[];let bytes=0;let valid=true;r.ondataavailable=e=>{if(!stopped&&valid&&eligible()&&e.data.size){bytes+=e.data.size;if(bytes<=CLIP_MAX)chunks.push(e.data);else{valid=false;chunks.length=0;}}};r.onerror=()=>{failed=true;valid=false;status('Replay indisponível · falha do gravador.');stop()};r.onstop=async()=>{if(stopped||!eligible()){chunks.length=0;stop();return;}const ended=ring.clock();if(valid&&chunks.length){try{const data=new Uint8Array(await new Blob(chunks).arrayBuffer());if(!stopped&&eligible())ring.add(begun,ended,data,r.mimeType||mime);else data.fill(0);}catch{}}chunks.length=0;if(stopped||!eligible()){stop();return;}ring.prune();status(`Replay ativo · ${ring.list().length} trechos · ${(ring.bytes/1048576).toFixed(1)} MB em memória`);next();};r.start(1000);timer=setTimeout(()=>{if(r.state!=='inactive')r.stop()},SLICE);}catch{failed=true;status('Replay indisponível neste navegador.');stop();}}
 function sample(){if(stopped||!eligible()){stop();return;}try{if(video.readyState>=2&&video.videoWidth&&video.videoHeight&&track.enabled&&!track.muted){const ratio=Math.min(canvas.width/video.videoWidth,canvas.height/video.videoHeight,1);const w=Math.max(2,Math.round(video.videoWidth*ratio)),h=Math.max(2,Math.round(video.videoHeight*ratio));const ctx=canvas.getContext('2d',{alpha:false});ctx.fillStyle='#000';ctx.fillRect(0,0,canvas.width,canvas.height);ctx.drawImage(video,(canvas.width-w)/2,(canvas.height-h)/2,w,h);if(!rec)next();}sampleTimer=setTimeout(sample,live()?200:125);}catch{failed=true;status('Replay indisponível · falha na captura econômica.');stop();}}
 if(!mime){failed=true;status('Replay indisponível neste navegador.');stop()}else if(video){try{canvas=document.createElement('canvas');canvas.width=320;canvas.height=240;sampleStream=canvas.captureStream(8);sample();}catch{failed=true;status('Replay indisponível · captura econômica incompatível.');stop();}}else next();
 return {ring,stop,get failed(){return failed},get stopped(){return stopped}};
}
// Only one short clip per request; no unbounded send queue. Authorization is rechecked on every chunk.
export function serveReplay(channel,{eligible,ring}){
 let busy=false,lastList=0,lastClip=0;
 const json=o=>channel.send(JSON.stringify(o));
 channel.onmessage=async ev=>{if(!eligible()||channel.readyState!=='open'||typeof ev.data!=='string'||ev.data.length>256)return;let req;try{req=JSON.parse(ev.data)}catch{return}if(!req||typeof req!=='object'||busy)return;const r=ring();if(!r){json({type:'unavailable'});return;}if(req.type==='list'){if(Date.now()-lastList<350)return;lastList=Date.now();json({type:'list',clips:r.list(),now:r.clock()});return;}if(req.type!=='clip'||!Number.isSafeInteger(req.id))return;if(Date.now()-lastClip<350){json({type:'unavailable'});return;}lastClip=Date.now();const clip=r.get(req.id);if(!clip){json({type:'unavailable'});return;}busy=true;const deadline=Math.min(r.clock()+15000,clip.start+HOUR);const allowed=()=>eligible()&&channel.readyState==='open'&&r.clock()<deadline&&ring()===r&&r.get(req.id)===clip;
 try{if(!allowed())throw Error();json({type:'begin',id:clip.id,size:clip.data.byteLength,mime:clip.mime,ttl:clip.start+HOUR-r.clock()});for(let offset=0;offset<clip.data.byteLength;offset+=16384){while(channel.bufferedAmount>65536&&allowed())await new Promise(resolve=>setTimeout(resolve,30));if(!allowed())throw Error();const buf=clip.data.slice(offset,offset+16384).buffer;if(!allowed())throw Error();channel.send(buf);await new Promise(resolve=>setTimeout(resolve,35));}if(!allowed())throw Error();json({type:'end',id:clip.id});}catch{if(channel.readyState==='open')try{json({type:'unavailable'})}catch{}}finally{busy=false;}
 };
}
