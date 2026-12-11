from playwright.sync_api import sync_playwright
with sync_playwright() as p:
 b=p.chromium.launch(headless=True,args=['--no-sandbox','--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--disable-dev-shm-usage'])
 a=b.new_context(permissions=['camera','microphone'],viewport={'width':390,'height':844}); c=a.new_page(); d=b.new_context(viewport={'width':1280,'height':800},accept_downloads=True); v=d.new_page(); errs=[]
 for page in [c,v]: page.on('pageerror',lambda e:errs.append(str(e)))
 c.goto('http://127.0.0.1:8787'); c.click('#choose-camera'); c.check('#capture-audio'); c.click('#start-camera'); c.wait_for_selector('#camera-active',timeout=15000); link=c.locator('#invite').input_value(); assert link
 v.goto(link); v.wait_for_selector('.saved-card'); v.click('.saved-card .primary'); v.wait_for_function("document.querySelector('#remote-video').videoWidth > 0 && document.querySelector('#viewer-status').textContent.includes('ao vivo')",timeout=30000)
 print('WebRTC live:',v.locator('#remote-video').evaluate('(v)=>[v.videoWidth,v.videoHeight,v.srcObject.getAudioTracks().length]')); 
 with v.expect_download() as shot: v.click('#snapshot')
 print('snapshot:',shot.value.suggested_filename)
 v.click('#record'); v.wait_for_timeout(1800)
 with v.expect_download() as vid: v.click('#record')
 print('recording:',vid.value.suggested_filename)
 v.click('#retry'); v.wait_for_function("document.querySelector('#remote-video').videoWidth > 0 && document.querySelector('#viewer-status').textContent.includes('ao vivo')",timeout=30000); print('reconnect OK')
 for page in [c,v]: assert page.evaluate('document.documentElement.scrollWidth <= innerWidth')
 c.click('#stop-camera'); v.wait_for_selector('#offline-overlay',timeout=12000); c.click('#start-camera'); c.wait_for_selector('#camera-active'); assert c.locator('#invite').input_value()==link; v.wait_for_function("document.querySelector('#remote-video').videoWidth > 0 && document.querySelector('#viewer-status').textContent.includes('ao vivo')",timeout=30000); v.click('#leave'); v.wait_for_selector('.saved-card'); v.reload(); v.wait_for_selector('.saved-card'); print('persistent pairing and reconnect OK'); assert not errs,errs
 b.close()
