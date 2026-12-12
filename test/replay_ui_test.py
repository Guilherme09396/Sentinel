"""Real Chromium media playback in the shared live stage, simulated authorized data channel."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import shutil
root=Path(__file__).resolve().parents[1]/'public'
html=(root/'index.html').read_text().replace('<link rel="stylesheet" href="/style.css">','<style>'+(root/'style.css').read_text()+'</style>').replace('<script type="module" src="/app.js"></script>','')
with sync_playwright() as p:
 b=p.chromium.launch(headless=True,executable_path=shutil.which('chromium'),args=['--no-sandbox','--disable-dev-shm-usage'])
 for width,height in [(390,844),(1280,800)]:
  page=b.new_page(viewport={'width':width,'height':height});errors=[];page.on('pageerror',lambda e:errors.append(str(e)))
  page.set_content(html);page.evaluate("window.fetch=async()=>({ok:false,status:401,json:async()=>({error:'Entre'})})");page.add_script_tag(content=(root/'app.js').read_text());page.wait_for_selector('#login')
  page.evaluate('''async()=>{const canvas=document.createElement('canvas');canvas.width=640;canvas.height=360;const ctx=canvas.getContext('2d');const stream=canvas.captureStream(10);let n=0;const draw=()=>{ctx.fillStyle='#285b71';ctx.fillRect(0,0,640,360);ctx.fillStyle='white';ctx.fillRect(n++*3%640,30,20,30)};draw();const timer=setInterval(draw,100);const r=new MediaRecorder(stream,{mimeType:'video/webm;codecs=vp8'});const chunks=[];r.ondataavailable=e=>chunks.push(e.data);await new Promise(resolve=>{r.onstop=resolve;r.start();setTimeout(()=>r.stop(),2200)});clearInterval(timer);stream.getTracks().forEach(t=>t.stop());window.fixture=await new Blob(chunks).arrayBuffer();}''')
  page.evaluate('''()=>{show('login',false);show('workspace');for(const x of sections)show(x,x==='watch');page='watch';active={role:'viewer',epoch:1,checkedAt:performance.now()};window.fakePeer={};peers.set(1,fakePeer);window.requests=[];const now=Date.now();const list={type:'list',now,clips:[{id:1,start:now-8000,end:now-5800},{id:2,start:now-5800,end:now-3600},{id:3,start:now-3600,end:now-1400}]};window.fakeChannel={readyState:'open',send(x){const req=JSON.parse(x);requests.push(req);setTimeout(()=>{if(!this.onmessage)return;if(req.type==='list'){this.onmessage({data:JSON.stringify(list)});return;}this.onmessage({data:JSON.stringify({type:'begin',id:req.id,size:fixture.byteLength,mime:'video/webm;codecs=vp8',ttl:100000})});this.onmessage({data:fixture.slice(0)});this.onmessage({data:JSON.stringify({type:'end',id:req.id})});},40);}};attachReplayView(active,fakePeer,fakeChannel);}''')
  page.wait_for_function("replayView.clips.length===3")
  page.locator('#replay-range').evaluate("e=>{e.value=String(Math.ceil(replayView.clips[0].start/1000));e.dispatchEvent(new Event('input'));e.dispatchEvent(new Event('change'))}")
  page.wait_for_function("replayView.current?.clip.id===1 && !replayView.current.el.paused",timeout=8000)
  assert page.locator('#remote-video').is_hidden()
  assert page.evaluate("replayView.current.el.parentElement.id==='watch-frame'")
  page.wait_for_function("replayView.next?.clip.id===2 && replayView.next.ready",timeout=8000)
  page.wait_for_function("replayView.current?.clip.id===2",timeout=8000)
  assert page.evaluate("replayPlayers.filter(e=>!e.hidden).length===1")
  page.click('#replay-live');assert page.locator('#remote-video').is_visible();assert page.evaluate("replayPlayers.every(e=>e.hidden&&!e.getAttribute('src'))")
  assert page.evaluate('document.documentElement.scrollWidth<=innerWidth'),width
  page.evaluate('active=null;clearReplayView()');assert page.locator('#replay-panel').is_hidden();assert not errors,errors;page.close()
 b.close()
print('Replay contínuo: busca temporal, pré-carregamento, reprodução automática 1→2, mesmo player, volta ao vivo e descarte OK em mobile/desktop (canal simulado, mídia real sintética).')
