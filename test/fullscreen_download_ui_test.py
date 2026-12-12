from pathlib import Path
from playwright.sync_api import sync_playwright
import shutil
root=Path(__file__).resolve().parents[1]/'public'
def styled(name):return (root/name).read_text().replace('<link rel="stylesheet" href="/style.css">','<style>'+(root/'style.css').read_text()+'</style>').replace('<script type="module" src="/app.js"></script>','')
with sync_playwright() as p:
 b=p.chromium.launch(headless=True,executable_path=shutil.which('chromium'),args=['--no-sandbox','--disable-dev-shm-usage'])
 for w,h in [(360,800),(1280,800)]:
  page=b.new_page(viewport={'width':w,'height':h});page.set_content(styled('android-guide.html'));link=page.locator('.apk-button');assert link.is_visible();assert link.get_attribute('href')=='https://github.com/Guilherme09396/sentiel/releases/download/sentinel-v0.8.7/Sentinel-Android-v0.8.7.apk';assert page.evaluate('document.documentElement.scrollWidth<=innerWidth')
  page.set_content(styled('index.html'));page.evaluate("window.fetch=async()=>({ok:false,status:401,json:async()=>({error:'Entre'})})");page.add_script_tag(content=(root/'app.js').read_text());page.wait_for_selector('#login');assert page.locator('.apk-link').is_visible();page.evaluate("show('login',false);show('workspace');for(const x of sections)show(x,x==='watch');page='watch';show('replay-panel');show('replay-video');$('watch-frame').classList.add('replay-mode');")
  page.click('#full');page.wait_for_function("document.fullscreenElement===document.querySelector('#watch-stage')");assert page.evaluate("!document.querySelector('#watch-frame').contains(document.querySelector('#replay-panel'))&&document.querySelector('#watch-frame').getBoundingClientRect().bottom<=document.querySelector('#replay-panel').getBoundingClientRect().top+1");page.evaluate('document.exitFullscreen()');page.wait_for_function('!document.fullscreenElement')
  page.evaluate("for(const x of sections)show(x,x==='library');page='library'");page.click('#wall-expand');page.wait_for_function("document.fullscreenElement===document.querySelector('.live-center')");page.click('#wall-expand');page.wait_for_function('!document.fullscreenElement');assert page.evaluate("!document.body.classList.contains('wall-expanded')");page.close()
 b.close()
print('Download guide and native browser fullscreen API: mobile/desktop OK (no real APK download).')
