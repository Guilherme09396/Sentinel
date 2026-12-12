"""Clean view: explicit reveal, geometry, gestures and media continuity (simulated session)."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import shutil
root=Path(__file__).resolve().parents[1]/'public'
html=(root/'index.html').read_text().replace('<link rel="stylesheet" href="/style.css">','<style>'+(root/'style.css').read_text()+'</style>').replace('<script type="module" src="/app.js"></script>','')
with sync_playwright() as p:
 b=p.chromium.launch(headless=True,executable_path=shutil.which('chromium'),args=['--no-sandbox','--disable-dev-shm-usage'])
 for w,h in [(360,800),(390,844),(844,390),(768,1024),(1280,800),(1920,1080)]:
  pg=b.new_page(viewport={'width':w,'height':h},has_touch=w<900);pg.set_default_timeout(5000);errors=[];pg.on('pageerror',lambda e:errors.append(str(e)));pg.set_content(html);pg.evaluate("window.fetch=async()=>({ok:false,status:401,json:async()=>({error:'Entre'})})");pg.add_script_tag(content=(root/'app.js').read_text());pg.wait_for_selector('#login');pg.evaluate("show('login',false);show('workspace');for(const x of sections)show(x,x==='watch');page='watch';show('replay-panel');$('replay-range').disabled=false;show('overlay',false);window.testStream=new MediaStream();video.srcObject=testStream;")
  pg.click('#full');pg.wait_for_function('document.fullscreenElement===stage');pg.click('#hide-immersive-controls');assert pg.locator('#immersive-controls').is_hidden();assert pg.locator('#replay-panel').is_hidden();assert pg.locator('#live').is_hidden();assert pg.locator('#show-immersive-controls').is_visible()
  assert pg.evaluate("()=>{const a=stage.getBoundingClientRect(),r=frame.getBoundingClientRect(),d=$('show-immersive-dock').getBoundingClientRect(),b=$('show-immersive-controls').getBoundingClientRect();return Math.abs(a.width-r.width)<2&&Math.abs(a.height-r.height-d.height)<2&&r.bottom<=d.top+1&&b.top>=r.bottom-1&&b.height>=44&&d.height<=50&&video.srcObject===testStream}")
  if w<900:pg.locator('#remote-video').tap()
  else:pg.locator('#remote-video').click()
  pg.wait_for_timeout(500);assert pg.locator('#replay-panel').is_hidden();pg.locator('#remote-video').dblclick();pg.wait_for_timeout(450);assert pg.locator('#replay-panel').is_hidden();assert pg.evaluate('zoom===2');pg.evaluate('setZoom(1)');pg.click('#show-immersive-controls');assert pg.locator('#replay-panel').is_visible();assert pg.locator('#immersive-controls').is_visible();assert pg.locator('#show-immersive-controls').is_hidden();assert pg.evaluate('video.srcObject===testStream&&document.fullscreenElement===stage')
  pg.evaluate("frame.classList.add('replay-mode');show('replay-video');video.hidden=true;$('replay-video').dataset.test='preserve';")
  pg.click('#hide-immersive-controls');pg.locator('#replay-video').click();pg.wait_for_timeout(500);assert pg.locator('#replay-panel').is_hidden();pg.click('#show-immersive-controls');assert pg.locator('#replay-panel').is_visible();assert pg.evaluate("frame.classList.contains('replay-mode')&&$('replay-video').dataset.test==='preserve'&&video.srcObject===testStream")
  pg.click('#hide-immersive-controls');pg.keyboard.press('Enter');assert pg.locator('#immersive-controls').is_visible();pg.keyboard.press('c');assert pg.locator('#immersive-controls').is_hidden();pg.evaluate('document.exitFullscreen()');pg.wait_for_function("!stage.classList.contains('clean-view')&&!stage.classList.contains('immersive')");assert pg.locator('#replay-panel').is_visible();assert pg.locator('#show-immersive-controls').is_hidden();assert not errors,errors;pg.close();print(f'{w}x{h}: explicit reveal, no overlay, zoom, replay, keyboard and exit OK',flush=True)
 b.close()
