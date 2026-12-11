"""Simulated UI only; no real camera, model or Firebase."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import shutil
root=Path(__file__).resolve().parents[1]/'public'
html=(root/'index.html').read_text().replace('<link rel="stylesheet" href="/style.css">','<style>'+(root/'style.css').read_text()+'</style>').replace('<script type="module" src="/app.js"></script>','')
with sync_playwright() as p:
    b=p.chromium.launch(headless=True,executable_path=shutil.which('chromium'),args=['--no-sandbox','--disable-dev-shm-usage'])
    for width,height in [(360,800),(390,844),(768,1024),(1280,800),(1920,1080)]:
        page=b.new_page(viewport={'width':width,'height':height});errors=[];page.on('pageerror',lambda e:errors.append(str(e)))
        page.set_content(html)
        page.evaluate('''()=>{window.fixture={id:'camera1',name:'Sala',owner:true,online:true,viewers:0,guard:{capable:true,armed:false,expected:2,state:'off'},guardEvents:[]}; window.fetch=async(url,opts)=>{let data={};if(url.includes('/account'))data={email:'owner@example.com',uid:'owner'};else if(url.includes('/library'))data={items:[fixture,{id:'shared',name:'Compartilhada',owner:false,online:false,viewers:0}]};else if(url.includes('/guard')){let body=JSON.parse(opts.body);fixture.guard={capable:true,armed:body.armed,expected:body.expected,state:body.armed?'waiting':'off'};data={guard:fixture.guard}}else if(url.includes('/join')){if(window.allowWatch)data={viewer:'test',epoch:1,name:'Sala',online:false,iceServers:[]};else return {ok:false,status:409,json:async()=>({error:'Teste sem mídia'})};}else if(url.includes('/poll'))data={epoch:1,online:false,events:[],pollAfterMs:3000};return {ok:true,status:200,json:async()=>data}}}''')
        page.add_script_tag(content=(root/'app.js').read_text());page.wait_for_selector('#workspace');page.wait_for_function("document.querySelector('#vigia-camera').value==='camera1'")
        assert page.locator('#vigia-camera option').count()==1
        page.click('#wall-toggle');page.locator('[data-nav=vigia]').click()
        assert page.locator('#vigia-arm').is_enabled()
        page.select_option('#vigia-expected','2');page.check('#vigia-motion');page.click('#vigia-arm');page.wait_for_function("document.querySelector('#vigia-state').textContent==='Aguardando análise'")
        assert page.locator('#vigia-disarm').is_enabled();assert page.locator('#vigia-motion').is_disabled();assert page.locator('#vigia-expected').is_disabled()
        page.evaluate("fixture.guard.state='ok';fixture.guard.count=3;fixture.guardEvents=[{at:Date.now(),count:3,expected:2}];refresh()")
        page.wait_for_function("document.querySelector('#vigia-state').textContent==='Análise local ativa'")
        assert '3 detectadas' in page.locator('#vigia-events').inner_text()
        assert 'Vigia: presença' in page.locator('#notice-message').inner_text()
        page.click('#notice-dismiss');assert page.locator('#notice').is_hidden()
        page.click('#vigia-disarm');page.wait_for_function("document.querySelector('#vigia-state').textContent==='Desativado'")
        assert page.locator('#vigia-arm').is_enabled();assert page.locator('#vigia-events').locator('.vigia-event').count()==1
        assert page.locator('.live-center #wall-grid').count()==1
        if width in (390,1280):page.screenshot(path=f'/tmp/sentinel082-{width}.png',full_page=True)
        assert page.evaluate('document.documentElement.scrollWidth<=innerWidth'),width
        page.evaluate('window.allowWatch=true');page.locator('#vigia-events .guard-event-meta button').click();page.wait_for_selector('#watch');assert page.locator('#watch-title').inner_text()=='Sala';assert not errors,errors;page.close()
    b.close()
print('Vigia: seleção, controle, alerta, histórico, acesso e layout (5 resoluções, API simulada) OK')
