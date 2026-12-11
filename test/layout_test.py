"""Checks isolated interface/navigation at five screen sizes without accessing camera or server."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import shutil
root=Path(__file__).resolve().parents[1]/'public'
html=(root/'index.html').read_text().replace('<link rel="stylesheet" href="/style.css">','<style>'+(root/'style.css').read_text()+'</style>').replace('<script type="module" src="/app.js"></script>','')
with sync_playwright() as p:
    options={'headless':True,'args':['--no-sandbox','--disable-dev-shm-usage']}
    if shutil.which('chromium'): options['executable_path']=shutil.which('chromium')
    browser=p.chromium.launch(**options)
    for w,h in [(360,800),(390,844),(768,1024),(1280,800),(1920,1080)]:
        page=browser.new_page(viewport={'width':w,'height':h}); errors=[]
        page.on('pageerror',lambda e:errors.append(str(e)))
        page.set_content(html); page.add_script_tag(content=(root/'app.js').read_text())
        def fits(): assert page.evaluate('document.documentElement.scrollWidth <= innerWidth'),w
        assert page.locator('#choose-camera').is_visible(); fits()
        page.click('#choose-camera'); assert page.locator('#setup').is_visible(); fits()
        page.locator('[data-nav=viewer]').click(); assert page.locator('#join-panel').is_visible(); fits()
        # Simulate only active panel visibility to check layout, not a live feed.
        page.evaluate("document.querySelector('#join-panel').hidden=true;document.querySelector('#viewer-active').hidden=false")
        page.click('#fit'); assert page.locator('#fit').get_attribute('aria-pressed')=='true'; fits()
        page.click('#fit'); assert page.locator('#fit').get_attribute('aria-pressed')=='false'
        page.locator('[data-nav=camera]').click()
        page.evaluate("document.querySelector('#setup').hidden=true;document.querySelector('#camera-active').hidden=false;document.querySelector('#invite').value='https://example.com/#room=abcdefghijklmnop&key=abcdefghijklmnopqrstuvwxyz123456'")
        fits();page.click('#dim');assert page.locator('#sleep').is_visible();page.click('#undim');assert not page.locator('#sleep').is_visible()
        assert not errors, errors; print(f'{w}x{h}: layout/navigation/controls OK');page.close()
    browser.close()
