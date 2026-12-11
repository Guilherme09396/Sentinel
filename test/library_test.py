"""Isolated Chromium UI: mocked API and browser storage; no camera capture."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import shutil
root=Path(__file__).resolve().parents[1]/'public'
html=(root/'index.html').read_text().replace('<link rel="stylesheet" href="/style.css">','<style>'+(root/'style.css').read_text()+'</style>').replace('<script type="module" src="/app.js"></script>','')
script=(root/'app.js').read_text().replace('location.origin',"'https://sentinel.test'").replace('location.hash','window.mockHash').replace('location.href','window.mockHref').replace("history.replaceState(null,'',location.pathname+location.search)","window.mockHash=''")
invite='https://sentinel.test/#room=abcdefghijklmnop&key=abcdefghijklmnopqrstuvwxyz123456'
setup="""({store,remote,link})=>{window.mockStore=store;window.mockRemote=remote;window.mockHash=link?link.slice(link.indexOf('#')):'';window.mockHref=link||'https://sentinel.test/';Object.defineProperty(window,'localStorage',{value:{getItem:k=>mockStore[k]??null,setItem:(k,v)=>mockStore[k]=v}});window.mockOnline=false;window.mockCalls=[];window.mockEpoch=1;window.fetch=async(url,opts)=>{mockCalls.push(url);let data={name:'Entrada',online:mockOnline,lastSeen:Date.now()};if(url==='/api/library'){if(opts?.method==='POST'){const body=JSON.parse(opts.body);if(body.action==='add'){for(const item of body.items){mockRemote=mockRemote.filter(x=>x.id!==item.id);mockRemote.push(item);}}else if(body.action==='remove')mockRemote=mockRemote.filter(x=>x.id!==body.id);}data={items:mockRemote,registered:mockRemote.length>0};}if(url.includes('/join?'))data={...data,viewer:'v',epoch:mockEpoch,iceServers:[]};if(url.includes('/poll?'))data={...data,epoch:mockEpoch,events:[]};return {ok:true,json:async()=>data};};}"""
with sync_playwright() as p:
    args={'headless':True,'args':['--no-sandbox','--disable-dev-shm-usage']}
    if shutil.which('chromium'):args['executable_path']=shutil.which('chromium')
    b=p.chromium.launch(**args);ctx=b.new_context(viewport={'width':360,'height':800});errs=[]
    def open_page(store,remote,link=''):
        page=ctx.new_page();page.on('pageerror',lambda e:errs.append(str(e)));page.set_content(html);page.evaluate(setup,{'store':store,'remote':remote,'link':link});page.add_script_tag(content=script);return page
    page=open_page({},[],invite)
    page.wait_for_selector('.saved-card');assert not any('/join?' in x for x in page.evaluate('mockCalls'));page.click('.saved-card .primary');page.wait_for_selector('#offline-overlay');assert page.locator('#viewer-status').inner_text()=='Câmera indisponível'
    assert page.evaluate("JSON.parse(localStorage.getItem('sentinel.saved.v1')).length")==1
    assert page.evaluate('mockRemote.length')==1
    assert page.evaluate('mockHash')==''
    page.evaluate('mockOnline=true;mockEpoch++');page.wait_for_function("document.querySelector('#offline-overlay').hidden")
    page.evaluate('mockOnline=false;mockEpoch++');page.wait_for_selector('#offline-overlay');assert page.locator('#viewer-status').inner_text()=='Câmera indisponível'
    page.click('#leave');page.wait_for_selector('.saved-card');assert page.locator('.saved-card h3').inner_text()=='Entrada'
    assert page.evaluate('document.documentElement.scrollWidth <= innerWidth')
    remote=page.evaluate('mockRemote');page.close()
    page=open_page({},remote);page.wait_for_selector('.saved-card');assert page.locator('.saved-card h3').inner_text()=='Entrada'
    assert page.evaluate("JSON.parse(localStorage.getItem('sentinel.saved.v1')).length")==1
    page.evaluate('mockOnline=true');page.click('#refresh-list');page.wait_for_function("document.querySelector('.device-status').textContent==='Disponível'")
    page.on('dialog',lambda d:d.accept());page.click('.saved-card .secondary');page.wait_for_function("document.querySelectorAll('.saved-card').length===0");assert page.evaluate('mockRemote.length')==0;assert not errs,errs
    print('UI: convite direto salva automaticamente; indisponibilidade/retorno, saída, recuperação remota sem cache e remoção OK (API e armazenamento simulados).');b.close()
