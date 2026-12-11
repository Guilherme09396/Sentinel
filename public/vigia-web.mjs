// Local inference only. The report callback receives a state and a count, never an image.
export async function createDetector(){
 const {FilesetResolver,ObjectDetector}=await import('/vigia-assets/vision_bundle.mjs');
 const files=await FilesetResolver.forVisionTasks('/vigia-assets/wasm');
 return ObjectDetector.createFromOptions(files,{baseOptions:{modelAssetPath:'/vigia-assets/vigia-person.tflite',delegate:'CPU'},runningMode:'IMAGE',categoryAllowlist:['person'],scoreThreshold:0.5,maxResults:30});
}
export function startWebVigia({video,eligible,report,status=()=>{},load=createDetector,schedule=setTimeout,cancel=clearTimeout,makeCanvas=()=>document.createElement('canvas')}){
 let stopped=false,timer=null,detector=null,lastFrame=-1;
 const closeDetector=()=>{try{detector?.close()}catch{}detector=null;};
 const valid=()=>!stopped&&eligible();
 const stop=()=>{stopped=true;cancel(timer);closeDetector();};
 async function sample(){
  if(!valid()){stop();return;}
  let state='error',count;
  try{
   if(!detector){status('Carregando detector local…');const d=await load();if(!valid()){try{d.close()}catch{}return;}detector=d;}
   if(!valid())return;
   const track=video.srcObject?.getVideoTracks?.()[0];
   if(!track||!track.enabled||track.muted||track.readyState!=='live'||video.readyState<2||!video.videoWidth||!video.videoHeight||video.currentTime===lastFrame)throw Error('Sem quadro atualizado');
   lastFrame=video.currentTime;
   const canvas=makeCanvas(),scale=Math.min(1,320/Math.max(video.videoWidth,video.videoHeight));
   canvas.width=Math.max(1,Math.round(video.videoWidth*scale));canvas.height=Math.max(1,Math.round(video.videoHeight*scale));
   try{const ctx=canvas.getContext('2d',{alpha:false});if(!ctx)throw Error('Canvas indisponível');ctx.drawImage(video,0,0,canvas.width,canvas.height);const result=detector.detect(canvas);if(!Array.isArray(result?.detections))throw Error('Resposta inválida do detector');count=Math.min(30,result.detections.filter(d=>d.categories?.some(c=>c.categoryName==='person'&&c.score>=0.5)).length);state='ok';}finally{canvas.width=0;canvas.height=0;}
  }catch{if(valid())status('Detector ou imagem indisponível · nova tentativa.');}
  if(!valid()){stop();return;}
  try{await report(state==='ok'?{state,count}:{state});if(valid())status(state==='ok'?`Análise local ativa · ${count} pessoa(s) estimada(s)`:'Análise indisponível · confira a câmera.');}catch{if(valid())status('Não foi possível confirmar o relatório.');}
  if(valid())timer=schedule(sample,state==='ok'?4000:8000);else stop();
 }
 timer=schedule(sample,700);return {stop};
}
