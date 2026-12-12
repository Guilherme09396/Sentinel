"""Studio layout and Replay availability; no external services or physical cameras."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import shutil
root=Path(__file__).resolve().parents[1]/'public'
html=(root/'index.html').read_text().replace('<link rel="stylesheet" href="/style.css">','<style>'+(root/'style.css').read_text()+'</style>').replace('<script type="module" src="/app.js"></script>','')
setup='''()=>{window.fetch=async (url,opts={})=>{const path=url.split('?')[0];let data={},status=200;if(path==='/api/account')data={uid:'owner',email:'owner@example.com'};else if(path==='/api/library')data={items:[{id:'one',name:'Entrada de casa',owner:true,online:false,viewers:0},{id:'two',name:'Sala',owner:false,online:false,viewers:0}]};else if(path==='/api/join')data={viewer:'v',epoch:1,online:false,name:url.includes('one')?'Entrada de casa':'Sala',iceServers:[]};else if(path==='/api/poll')data={epoch:1,online:false,events:[],pollAfterMs:3000};else if(path==='/api/members')data={items:[]};return {ok:status===200,status,json:async()=>data};};}'''
with sync_playwright() as p:
 b=p.chromium.launch(headless=True,executable_path=shutil.which('chromium'),args=['--no-sandbox','--disable-dev-shm-usage'])
 for w,h in [(360,800),(390,844),(768,1024),(1280,800),(844,390),(1920,1080)]:
  pg=b.new_page(viewport={'width':w,'height':h});pg.set_default_timeout(6000);errors=[];pg.on('pageerror',lambda e:errors.append(str(e)));pg.on('dialog',lambda d:d.accept());pg.set_content(html);pg.evaluate(setup);pg.add_script_tag(content=(root/'app.js').read_text());pg.wait_for_selector('.wall-tile');assert pg.locator('#devices').is_hidden();assert pg.locator('.saved-card:visible').count()==0;assert pg.locator('#wall-pager').is_hidden();assert pg.locator('.wall-tile:visible').count()==2
  assert pg.evaluate('document.documentElement.scrollWidth<=innerWidth')
  if w in (390,1280):pg.screenshot(path=f'/tmp/sentinel087-central-{w}.png',full_page=True)
  pg.click('#manage-jump');pg.wait_for_selector('#devices');assert pg.locator('#library').is_hidden();assert pg.locator('.saved-card:visible').count()==2
  pg.click('#quick-web');pg.wait_for_selector('#capture');assert pg.locator('#web-replay').is_visible();pg.check('#web-replay');assert pg.locator('#web-replay').is_checked()
  pg.locator('[data-nav=library]').click();pg.locator('.wall-screen').first.click();pg.wait_for_selector('#watch');assert pg.locator('#replay-panel').is_visible();assert pg.locator('#replay-range').is_disabled();assert 'Ative Replay' in pg.locator('#replay-status').inner_text()
  # Freeze the mocked poll while exercising the authorised data channel and fullscreen geometry.
  pg.evaluate('''()=>{++generation;clearTimeout(timer);active.checkedAt=performance.now();const peer={};peers.set(active.epoch,peer);const ch={readyState:'open',send(s){if(JSON.parse(s).type==='list')setTimeout(()=>this.onmessage?.({data:JSON.stringify({type:'list',now:Date.now(),clips:[{id:1,start:Date.now()-40000,end:Date.now()-20000}]})}),10);}};attachReplayView(active,peer,ch);}''');pg.wait_for_function("!$('replay-range').disabled");pg.click('#full');pg.wait_for_function("document.fullscreenElement===$('watch-stage')");assert pg.evaluate('''()=>{const a=$('watch-frame').getBoundingClientRect();return ['replay-panel','immersive-controls'].every(id=>{const r=$(id).getBoundingClientRect();return r.top>=a.bottom-1||r.left>=a.right-1})&&a.width>0&&a.height>0&&!$('watch-frame').contains($('replay-panel'))}'''),(w,h)
  if w in (390,1280,844):pg.screenshot(path=f'/tmp/sentinel087-full-{w}.png')
  pg.click('#exit-immersive');pg.wait_for_function('!document.fullscreenElement');pg.evaluate("peers.clear();clearReplayView();active=null");pg.locator('[data-nav=library]').click();pg.locator('.wall-screen').nth(1).click();pg.wait_for_selector('#watch');assert pg.locator('#replay-panel').is_hidden();assert not errors,errors;pg.close();print(f'{w}x{h}: central única, gerenciamento separado, opção web, disponibilidade Replay proprietário/convidado e dock fora do vídeo OK')
 b.close()
