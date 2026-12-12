"""Chromium MediaRecorder and replay lifecycle, synthetic camera and real video decode.
Short segments accelerate the test; production stays 20s. No cloud or physical camera."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import shutil
root=Path(__file__).resolve().parents[1]/'public'
with sync_playwright() as p:
    browser=p.chromium.launch(headless=True,executable_path=shutil.which('chromium'),args=['--no-sandbox','--disable-dev-shm-usage'])
    page=browser.new_page(viewport={'width':390,'height':844});errors=[];page.on('pageerror',lambda e:errors.append(str(e)))
    # Import through an inline module (synthetic media only).
    page.set_content('<video id="preview" muted playsinline></video>')
    js=(root/'replay.mjs').read_text().replace('SLICE=20000','SLICE=1500')
    page.evaluate("async code=>{window.mod=await import(URL.createObjectURL(new Blob([code],{type:'text/javascript'})));}",js)
    page.evaluate('''()=>{const canvas=document.createElement('canvas');canvas.width=320;canvas.height=180;const ctx=canvas.getContext('2d');let f=0;const draw=()=>{ctx.fillStyle=f++%2?'#c12':'#284';ctx.fillRect(0,0,320,180);ctx.fillStyle='white';ctx.fillRect(f%320,20,20,20);};draw();window.drawTimer=setInterval(draw,100);window.streamTest=canvas.captureStream(10);window.allowed=true;window.runner=mod.recordReplay(streamTest.getVideoTracks()[0],()=>allowed,()=>{});}''')
    page.wait_for_function('runner.ring.list().length>=1',timeout=10000)
    info=page.evaluate('''async()=>{const c=runner.ring.get(1);const video=document.getElementById('preview');video.src=URL.createObjectURL(new Blob([c.data],{type:c.mime}));await video.play();return {w:video.videoWidth,h:video.videoHeight,bytes:c.data.byteLength};}''')
    assert info['w']==320 and info['h']==180 and info['bytes']>0,info
    page.evaluate('''()=>{runner.stop();allowed=false;clearInterval(drawTimer);streamTest.getTracks().forEach(t=>t.stop());const v=document.getElementById('preview');v.pause();URL.revokeObjectURL(v.src);v.removeAttribute('src');v.load();}''')
    assert page.evaluate('runner.ring.bytes===0 && runner.ring.list().length===0')
    assert not errors,errors
    browser.close()
print('Replay: Chromium codifica e decodifica um trecho real de mídia sintética; limpeza confirmada.')
