"""Exercise the viewer's audio UI with synthetic tracks (no microphone required)."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import shutil
root=Path(__file__).resolve().parents[1]/'public'
html=(root/'index.html').read_text().replace('<script type="module" src="/app.js"></script>','')
with sync_playwright() as p:
    browser=p.chromium.launch(headless=True,executable_path=shutil.which('chromium'),args=['--no-sandbox','--disable-dev-shm-usage'])
    page=browser.new_page(viewport={'width':390,'height':844})
    errors=[];page.on('pageerror',lambda e:errors.append(str(e)))
    page.set_content(html);page.evaluate("window.fetch=async()=>({ok:false,status:401,json:async()=>({error:'Entre'})})")
    page.add_script_tag(content=(root/'app.js').read_text());page.wait_for_selector('#login')
    page.evaluate('''()=>{window.testAudio=new AudioContext();window.testDest=testAudio.createMediaStreamDestination();window.testCanvas=document.createElement('canvas');const v=testCanvas.captureStream(1).getVideoTracks()[0];const a=testDest.stream.getAudioTracks()[0];active={role:'viewer',id:'test',ice:[],checkedAt:performance.now()};const peer=makePeer(active,1);const remote=document.querySelector('#remote-video');remote.play=async()=>{};peer.pc.ontrack({track:v});peer.pc.ontrack({track:a});}''')
    assert page.evaluate("document.querySelector('#remote-video').srcObject.getTracks().length")==2
    assert page.locator('#audio-status').text_content().startswith('Áudio ambiente disponível')
    page.evaluate("document.querySelector('#sound').click()")
    assert page.evaluate("!document.querySelector('#remote-video').muted")
    assert page.locator('#audio-status').text_content()=='Áudio ambiente ativado'
    page.evaluate("document.querySelector('#immersive-sound').click()")
    assert page.evaluate("document.querySelector('#remote-video').muted")
    # An explicit audio-only output can be used if the video element is silent.
    page.evaluate("document.querySelector('#audio-fallback').click()")
    page.wait_for_function("document.querySelector('#remote-audio').srcObject?.getAudioTracks().length===1")
    assert page.evaluate("document.querySelector('#remote-video').muted")
    page.evaluate("""async()=>{active.epoch=1;let tick=0;peers.get(1).pc.getStats=async()=>new Map([['v',{type:'inbound-rtp',kind:'video',timestamp:1000+tick*5000,bytesReceived:100000+tick*500000,framesDecoded:10+tick*100,framesDropped:tick++*2}]]);await updateVideoDiagnostics(active);await updateVideoDiagnostics(active);} """)
    assert '20 fps' in page.locator('#stats').text_content()
    assert '800 kb/s' in page.locator('#stats').text_content()
    assert '2 quadros descartados' in page.locator('#stats').text_content()
    page.evaluate('active.checkedAt=performance.now()-16000')
    page.wait_for_function("document.querySelector('#remote-video').srcObject===null")
    assert page.evaluate('peers.size===0')
    assert page.evaluate("document.querySelector('#remote-audio').srcObject===null")
    assert page.locator('#overlay-text').text_content().startswith('Permissão não confirmada')
    assert not errors,errors
    browser.close()
print('Audio UI: video + audio track merge, sound toggle, immersive control, lease timeout OK')
