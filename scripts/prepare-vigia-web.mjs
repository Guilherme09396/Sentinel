// Run at build/deploy time, never in the browser. The runtime is served by Sentinel itself.
import {mkdir,readFile,writeFile,copyFile,stat} from 'node:fs/promises';
import {fileURLToPath} from 'node:url';
const root=fileURLToPath(new URL('../',import.meta.url));
const pkg=root+'node_modules/@mediapipe/tasks-vision/';
const out=root+'public/vigia-assets/';
const files=['vision_bundle.mjs','wasm/vision_wasm_internal.js','wasm/vision_wasm_internal.wasm','wasm/vision_wasm_nosimd_internal.js','wasm/vision_wasm_nosimd_internal.wasm'];
const version=JSON.parse(await readFile(pkg+'package.json','utf8')).version;
if(version!=='0.10.21')throw Error('Versão inesperada do MediaPipe. Execute npm install.');
await mkdir(out+'wasm',{recursive:true});
for(const f of files){const s=await stat(pkg+f);if(!s.size||s.size>25*1024*1024)throw Error('Asset inválido: '+f);await copyFile(pkg+f,out+f);}
const model=out+'vigia-person.tflite';
const isModel=b=>b.length>100000&&b.length<25*1024*1024&&b.subarray(4,8).toString()==='TFL3';
let cached;try{cached=await readFile(model)}catch{}
if(!cached||!isModel(cached)){
 const url='https://storage.googleapis.com/mediapipe-models/object_detector/efficientdet_lite0/float32/1/efficientdet_lite0.tflite';
 const r=await fetch(url,{redirect:'error',signal:AbortSignal.timeout(120000)});
 if(!r.ok)throw Error('Falha ao baixar modelo Vigia: HTTP '+r.status);
 const b=Buffer.from(await r.arrayBuffer());if(!isModel(b))throw Error('Modelo TFLite inválido.');
 await writeFile(model,b);
}
console.log('Vigia web: runtime e modelo preparados para hospedagem local.');
