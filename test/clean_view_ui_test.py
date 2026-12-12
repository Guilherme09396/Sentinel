"""Clean view: real browser fullscreen layout and pointer interaction, simulated session."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import shutil
root=Path(__file__).resolve().parents[1]/'public'
html=(root/'index.html').read_text().replace('<link rel="stylesheet" href="/style.css">','<style>'+(root/'style.css').read_text()+'</style>').replace('<script type="module" src="/app.js"></script>','')
with sync_playwright() as p:
 b=p.chromium.launch(headless=True,executable_path=shutil.which('chromium'),args=['--no-sandbox','--disable-dev-shm-usage'])
 for w,h in [(360,800),(390,844),(844,390),(768,1024),(1280,800),(1920,1080)]:
  pg=b.new_page(viewport={'width':w,'height':h},has_touch=w<900);pg.set_default_timeout(5000);errors=[];pg.on('pageerror',lambda e:errors.append(str(e)));pg.set_content(html);pg.evaluate("window.fetch=async()=>({ok:false,status:401,json:async()=>({error:'Entre'})})");pg.add_script_tag(content=(root/'app.js').read_text());pg.wait_for_selector('#login');pg.evaluate("show('login',false);show('workspace');for(const x of sections)show(x,x==='watch');page='watch';show('replay-panel');$('replay-range').disabled=false;show('overlay',false);window.testStream=new MediaStream();video.srcObject=testStream;")
  pg.click('#full');pg.wait_for_function("document.fullscreenElement===stage");pg.click('#hide-immersive-controls');assert pg.locator('#immersive-controls').is_hidden();assert pg.locator('#replay-panel').is_hidden();assert pg.locator('#live').is_hidden();assert pg.evaluate("()=>{const a=stage.getBoundingClientRect(),r=frame.getBoundingClientRect();return Math.abs(a.width-r.width)<2&&Math.abs(a.height-r.height)<2&&video.srcObject===testStream}")
  # Mouse double click retains zoom and keeps clean mode; single tap restores.
  pg.locator('#remote-video').dblclick();pg.wait_for_timeout(450);assert pg.locator('#replay-panel').is_hidden();assert pg.evaluate('zoom===2');pg.evaluate('setZoom(1)');
  if w<900:pg.locator('#remote-video').tap()
  else:pg.locator('#remote-video').click()
  pg.wait_for_selector('#replay-panel');assert pg.locator('#immersive-controls').is_visible();assert pg.evaluate("video.srcObject===testStream&&document.fullscreenElement===stage")
  # The same geometry and reveal behaviour apply while showing recorded video.
  pg.evaluate("frame.classList.add('replay-mode');show('replay-video');video.hidden=true;$('replay-video').dataset.test='preserve';")
  pg.click('#hide-immersive-controls');assert pg.locator('#replay-panel').is_hidden();pg.locator('#replay-video').click();pg.wait_for_selector('#replay-panel');assert pg.evaluate("frame.classList.contains('replay-mode')&&$('replay-video').dataset.test==='preserve'&&video.srcObject===testStream")
  pg.click('#hide-immersive-controls');pg.keyboard.press('Enter');pg.wait_for_selector('#immersive-controls');pg.keyboard.press('c');assert pg.locator('#immersive-controls').is_hidden();pg.evaluate('document.exitFullscreen()');pg.wait_for_function("!stage.classList.contains('clean-view')&&!stage.classList.contains('immersive')");assert pg.locator('#replay-panel').is_visible();assert not errors,errors;pg.close();print(f'{w}x{h}: full video area, tap restore, zoom, replay state, keyboard and exit OK')
 b.close()
