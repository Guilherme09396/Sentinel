"""Browser regression: notification expiry, duplicate suppression, dismissal and layout."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import shutil
root=Path(__file__).resolve().parents[1]/'public'
html=(root/'index.html').read_text().replace('<link rel="stylesheet" href="/style.css">','<style>'+(root/'style.css').read_text()+'</style>').replace('<script type="module" src="/app.js"></script>','')
with sync_playwright() as p:
    b=p.chromium.launch(headless=True,executable_path=shutil.which('chromium'),args=['--no-sandbox','--disable-dev-shm-usage'])
    for width,height in [(360,800),(1280,800)]:
        page=b.new_page(viewport={'width':width,'height':height});errors=[];page.on('pageerror',lambda e:errors.append(str(e)))
        page.set_content(html);page.evaluate("window.fetch=async()=>({ok:false,status:401,json:async()=>({error:'Entre na sua conta.'})})")
        page.clock.install();page.add_script_tag(content=(root/'app.js').read_text());page.wait_for_selector('#login');n=page.locator('#notice');before=page.locator('#login').bounding_box();
        page.evaluate("notice('Acesso concedido.','success')");assert n.is_visible();assert n.get_attribute('data-kind')=='success';assert page.locator('#login').bounding_box()==before
        box=n.bounding_box();assert box['x']>=0 and box['x']+box['width']<=width and box['y']+box['height']<=height
        page.clock.fast_forward(4000);page.evaluate("notice('Acesso concedido.','success')");page.clock.fast_forward(600);assert not n.is_visible()
        page.evaluate("notice('Erro de rede')");assert n.is_visible();page.locator('#notice-dismiss').click();assert not n.is_visible();page.evaluate("notice('Erro de rede')");assert not n.is_visible()
        page.evaluate("notice('Confira o e-mail','info')");page.clock.fast_forward(11900);assert n.is_visible();page.clock.fast_forward(200);assert not n.is_visible()
        page.evaluate("notice('Outra falha')");page.clock.fast_forward(8501);assert not n.is_visible();assert not errors,errors;page.close()
    b.close()
print('Notificações: expiração, repetição, fechamento manual, tipos e ausência de deslocamento de layout OK (mobile/desktop)')
