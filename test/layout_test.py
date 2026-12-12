"""Chromium UI checks with mocked API, no real camera or OTP."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import shutil
root=Path(__file__).resolve().parents[1]/'public'
html=(root/'index.html').read_text().replace('<link rel="stylesheet" href="/style.css">','<style>'+(root/'style.css').read_text()+'</style>').replace('<script type="module" src="/app.js"></script>','')
setup="""()=>{window.logged=false;window.mockOnline=false;window.calls=[];window.fetch=async(url,opts)=>{calls.push(url);let data={},status=200;const u=url.split('?')[0];if(u==='/api/account'){if(!logged){status=401;data={error:'Entre na sua conta.'}}else data={email:'a@example.com',uid:'a'}}else if(u==='/api/auth/send')data={ok:true};else if(u==='/api/auth/login'){logged=true;data={email:'a@example.com',uid:'a'}}else if(u==='/api/library')data={items:[{id:'camera',name:'Entrada',owner:true,online:mockOnline,viewers:0,lastSeen:Date.now()}]};else if(u==='/api/pair')data={code:'ABCD2345',expiresIn:300};else if(u==='/api/activity')data={active:[{email:'b@example.com',lastSeen:Date.now()}],history:[{email:'b@example.com',kind:'join',at:Date.now()}]};else if(u==='/api/members')data={items:[{id:'b',email:'b@example.com'}]};else if(u==='/api/join')data={viewer:'test',epoch:1,online:false,name:'Entrada',iceServers:[]};else if(u==='/api/poll')data={epoch:1,online:false,events:[],pollAfterMs:3000};else if(u==='/api/logout')logged=false;return {ok:status===200,status,json:async()=>data}};}"""
with sync_playwright() as p:
    browser=p.chromium.launch(headless=True,executable_path=shutil.which('chromium'),args=['--no-sandbox','--disable-dev-shm-usage'])
    for w,h in [(360,800),(390,844),(768,1024),(1280,800),(1920,1080)]:
        page=browser.new_page(viewport={'width':w,'height':h}); errors=[];page.on('pageerror',lambda e:errors.append(str(e)))
        page.set_content(html);page.evaluate(setup);page.add_script_tag(content=(root/'app.js').read_text());page.wait_for_selector('#login')
        def fits(): assert page.evaluate('document.documentElement.scrollWidth <= innerWidth'),w
        fits();page.fill('#email','a@example.com');page.fill('#password','test-password-123');page.click('#verify');page.wait_for_selector('.wall-tile');fits();assert page.locator('#offline').inner_text()=='1'
        page.click('#manage-jump');page.wait_for_selector('.saved-card');page.evaluate('mockOnline=true');page.click('#refresh');page.wait_for_function("document.querySelector('#online').textContent==='1'");page.fill('#search','naoexiste');assert page.locator('.saved-card').count()==0;page.fill('#search','');
        page.locator('[data-nav=pair]').click();page.click('#pair-generate');page.wait_for_selector('#pair-result');assert page.input_value('#pair-code')=='ABCD-2345';fits()
        page.locator('[data-nav=library]').click();page.click('#manage-jump');page.locator('.saved-card .secondary').click();page.wait_for_selector('.member-row');page.click('#activity-refresh');page.wait_for_selector('.activity-row');assert page.locator('#activity-list').inner_text().find('b@example.com')>=0;fits();page.locator('[data-nav=library]').click();page.locator('.wall-open').first.click();page.wait_for_selector('#watch');assert page.locator('#overlay-title').inner_text()=='Indisponível';page.locator('#zoom').evaluate("el=>{el.value=3;el.dispatchEvent(new Event('input'))}");assert page.locator('#zoom-value').inner_text()=='3,0×';page.click('#zoom-reset');assert page.locator('#zoom-value').inner_text()=='1,0×';fits();
        # Simulated decoded video dimensions, exercising orientation change without a camera.
        page.evaluate("""()=>{const v=document.querySelector('#remote-video');window.fakeDimensions=[480,854];Object.defineProperties(v,{videoWidth:{get:()=>fakeDimensions[0]},videoHeight:{get:()=>fakeDimensions[1]}});v.dispatchEvent(new Event('resize'));}""")
        assert page.locator('#watch-frame').evaluate("e=>e.classList.contains('portrait-feed')")
        page.check('#auto-landscape');page.evaluate("fakeDimensions=[854,480];document.querySelector('#remote-video').dispatchEvent(new Event('resize'))")
        assert page.locator('#watch-frame').evaluate("e=>e.classList.contains('landscape-feed')")
        if w<=900:
            assert page.locator('#watch-frame').evaluate("e=>e.classList.contains('immersive')")
            bounds=page.locator('#watch-frame').bounding_box();assert bounds['width']<=w+1 and 0<bounds['height']<h and page.evaluate("document.querySelector('#watch-frame').getBoundingClientRect().bottom<=document.querySelector('#immersive-controls').getBoundingClientRect().top+1"),bounds
            page.click('#exit-immersive');assert not page.locator('#watch-frame').evaluate("e=>e.classList.contains('immersive')")
            page.evaluate("document.querySelector('#remote-video').dispatchEvent(new Event('resize'))");assert not page.locator('#watch-frame').evaluate("e=>e.classList.contains('immersive')")
            page.evaluate("fakeDimensions=[480,854];document.querySelector('#remote-video').dispatchEvent(new Event('resize'))");assert page.locator('#watch-frame').evaluate("e=>e.classList.contains('portrait-feed')")
            page.evaluate("fakeDimensions=[854,480];document.querySelector('#remote-video').dispatchEvent(new Event('resize'))");assert page.locator('#watch-frame').evaluate("e=>e.classList.contains('immersive')");page.click('#exit-immersive')
        else: assert not page.locator('#watch-frame').evaluate("e=>e.classList.contains('immersive')")
        fits();page.on('dialog',lambda d:d.accept());page.locator('[data-nav=library]').click();page.wait_for_selector('.wall-tile');page.click('#logout');page.wait_for_selector('#login');assert not errors,errors;print(f'{w}x{h}: login, layout, filters, pairing, permissions, offline watch, zoom, logout OK');page.close()
    browser.close()
