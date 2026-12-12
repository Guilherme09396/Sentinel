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
  page.evaluate('''()=>{show('login',false);show('workspace');for(const x of sections)show(x,x==='watch');page='watch';active={role:'viewer',epoch:1,checkedAt:performance.now()};window.fakePeer={};peers.set(1,fakePeer);window.fakeChannel={readyState:'open',send(x){window.lastRequest=JSON.parse(x)}};attachReplayView(active,fakePeer,fakeChannel);const now=Date.now();fakeChannel.onmessage({data:JSON.stringify({type:'list',now,clips:[{id:1,start:now-60000,end:now-40000},{id:2,start:now-20000,end:now}]})});}''')
  page.wait_for_selector('#replay-panel');assert page.locator('#replay-position option').count()==2
  page.locator('#replay-range').evaluate("e=>{e.value=0;e.dispatchEvent(new Event('input'))}");page.click('#replay-play');assert page.evaluate('lastRequest.id===1');assert page.locator('#replay-play').is_disabled();page.evaluate("fakeChannel.onmessage({data:JSON.stringify({type:'unavailable'})})");assert page.locator('#replay-play').is_enabled();page.evaluate("fakeChannel.onmessage({data:JSON.stringify({type:'clear'})})");assert page.locator('#replay-position option').count()==0
  assert page.evaluate('document.documentElement.scrollWidth<=innerWidth'),width
  page.evaluate('active=null;clearReplayView()');assert page.locator('#replay-panel').is_hidden();assert not errors,errors;page.close()
 b.close()
print('Replay UI: seleção, solicitação, descarte, botões e layout mobile/desktop OK (canal simulado).')
