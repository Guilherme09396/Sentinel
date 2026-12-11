import {countPeople,assessFrame,lumaGrid} from './vigia-analysis.mjs';
// Local inference only. The report callback receives a state and a count, never an image.
export async function createDetector(){
 const {FilesetResolver,ObjectDetector}=await import('/vigia-assets/vision_bundle.mjs');
 const files=await FilesetResolver.forVisionTasks('/vigia-assets/wasm');
 return ObjectDetector.createFromOptions(files,{baseOptions:{modelAssetPath:'/vigia-assets/vigia-person.tflite',delegate:'CPU'},runningMode:'IMAGE',categoryAllowlist:['person'],scoreThreshold:0.5,maxResults:30});
}
export function startWebVigia({video,eligible,report,status=()=>{},load=createDetector,schedule=setTimeout,cancel=clearTimeout,makeCanvas=()=>document.createElement('canvas'),motionEnabled=false}){
 let stopped=false,timer=null,detector=null,lastFrame=-1,previous=null;
 const closeDetector=()=>{try{detector?.close()}catch{}detector=null;};
 const valid=()=>!stopped&&eligible();
 const stop=()=>{stopped=true;cancel(timer);closeDetector();};
 async function sample(){
  if(!valid()){stop();return;}
  let state='error',count,motion=null;
  try{
   if(!detector){status('Carregando detector local…');const d=await load();if(!valid()){try{d.close()}catch{}return;}detector=d;}
   if(!valid())return;
   const track=video.srcObject?.getVideoTracks?.()[0];
   if(!track||!track.enabled||track.muted||track.readyState!=='live'||video.readyState<2||!video.videoWidth||!video.videoHeight||video.currentTime===lastFrame)throw Error('Sem quadro atualizado');
   lastFrame=video.currentTime;
   const canvas=makeCanvas(),scale=Math.min(1,416/Math.max(video.videoWidth,video.videoHeight));
   canvas.width=Math.max(1,Math.round(video.videoWidth*scale));canvas.height=Math.max(1,Math.round(video.videoHeight*scale));
   try{const ctx=canvas.getContext('2d',{alpha:false});if(!ctx)throw Error('Canvas indisponível');ctx.drawImage(video,0,0,canvas.width,canvas.height);const result=detector.detect(canvas);if(!Array.isArray(result?.detections))throw Error('Resposta inválida do detector');count=countPeople(result.detections);state='ok';if(typeof ctx.getImageData==='function'){const grid=lumaGrid(ctx,canvas.width,canvas.height);const quality=assessFrame(grid,motionEnabled?previous:null,count);previous=motionEnabled?grid:null;if(quality.uncertain){state='uncertain';previous=null;}else if(motionEnabled)motion=quality.motion;}}finally{canvas.width=0;canvas.height=0;}
  }catch{previous=null;if(valid())status('Detector ou imagem indisponível · nova tentativa.');}
  if(!valid()){stop();return;}
  try{await report(state==='ok'?{state,count,...(motion===null?{}:{motion})}:{state});if(valid())status(state==='ok'?`Análise local ativa · ${count} pessoa(s) estimada(s)`:state==='uncertain'?'Pouca luz · melhore a iluminação.':'Análise indisponível · confira a câmera.');}catch{previous=null;if(valid())status('Não foi possível confirmar o relatório.');}
  if(valid())timer=schedule(sample,state==='ok'?4000:8000);else stop();
 }
 timer=schedule(sample,700);return {stop};
}
