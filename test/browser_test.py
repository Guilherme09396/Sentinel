"""Real browser WebRTC with synthetic camera and simulated email verification / in-memory storage. Never production."""
from playwright.sync_api import sync_playwright
from pathlib import Path
import subprocess, urllib.request, urllib.error, shutil
root=Path(__file__).resolve().parents[1]
server=subprocess.Popen(['node',str(root/'test/mock-cloud-server.mjs')],stdout=subprocess.PIPE,text=True)
try:
 port=int(server.stdout.readline())
 with sync_playwright() as p:
  b=p.chromium.launch(executable_path=shutil.which('chromium'),headless=True,args=['--no-sandbox','--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--disable-dev-shm-usage'])
  errors=[]
  def route(r):
   request=r.request;u=request.url.replace('https://sentinel.test',f'http://127.0.0.1:{port}',1);headers=request.all_headers();headers.pop('host',None);headers.pop('content-length',None);data=request.post_data_buffer if request.method=='POST' else None
   try: resp=urllib.request.urlopen(urllib.request.Request(u,data=data,headers=headers,method=request.method),timeout=10)
   except urllib.error.HTTPError as e: resp=e
   r.fulfill(status=resp.status,headers=dict(resp.headers),body=resp.read())
  def login(email,cam=False):
   ctx=b.new_context(permissions=['camera','microphone'] if cam else [],service_workers='block',viewport={'width':390,'height':844});ctx.route('https://sentinel.test/**',route);page=ctx.new_page();page.on('pageerror',lambda e:errors.append(str(e)));page.goto('https://sentinel.test/');page.fill('#email',email);page.fill('#password','test-password-123');page.click('#verify');page.wait_for_selector('#workspace');return page
  c=login('owner@example.com',True);v=login('viewer@example.com');w=login('other@example.com');c.locator('[data-nav=capture]').click();c.click('#start');c.wait_for_selector('#local-frame',timeout=15000);c.on('dialog',lambda d:d.dismiss());print('Synthetic capture active')
  # share via owner using same account in another browser, so capture is not stopped.
  owner=login('owner@example.com');owner.wait_for_selector('.wall-tile');owner.click('#manage-jump');owner.locator('.saved-card .secondary').click();owner.fill('#member-email','viewer@example.com');owner.locator('#member-form button').click();owner.wait_for_selector('.member-row');owner.fill('#member-email','other@example.com');owner.locator('#member-form button').click();owner.wait_for_function("document.querySelectorAll('.member-row').length===2");
  for viewer in [v,w]:viewer.evaluate('refresh()');viewer.wait_for_selector('.wall-tile');viewer.locator('.wall-open').first.click()
  for viewer in [v,w]:viewer.wait_for_function("document.querySelector('#remote-video').videoWidth>0 && document.querySelector('#overlay').hidden",timeout=30000)
  print('Two concurrent WebRTC viewers received real synthetic video')
  owner.on('dialog',lambda d:d.accept());owner.locator('.member-row').filter(has_text='viewer@example.com').locator('button').click();v.wait_for_selector('#library',timeout=15000);assert w.locator('#overlay').is_hidden();print('Revocation stopped one viewer, other stayed live')
  c.click('#stop');w.wait_for_selector('#overlay',timeout=15000);c.click('#start');w.wait_for_function("document.querySelector('#remote-video').videoWidth>0 && document.querySelector('#overlay').hidden",timeout=30000);print('Persistent camera and automatic reconnect OK');assert not errors,errors;b.close()
finally:server.terminate();server.wait(timeout=5)
