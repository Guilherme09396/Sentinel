"""Check the server accepts actual browser WebRTC SDP with video + audio transceivers.
No camera, microphone, or media transport is used; this checks negotiation format only.
"""
from pathlib import Path
import json, subprocess, shutil
from playwright.sync_api import sync_playwright
root=Path(__file__).resolve().parents[1]
with sync_playwright() as p:
    b=p.chromium.launch(headless=True,executable_path=shutil.which('chromium'),args=['--no-sandbox','--disable-dev-shm-usage'])
    page=b.new_page()
    descriptions=page.evaluate('''async()=>{const a=new RTCPeerConnection({iceServers:[]}),b=new RTCPeerConnection({iceServers:[]});try{a.addTransceiver('video',{direction:'sendonly'});a.addTransceiver('audio',{direction:'sendonly'});const offer=await a.createOffer();await a.setLocalDescription(offer);await b.setRemoteDescription(offer);const answer=await b.createAnswer();await b.setLocalDescription(answer);return [offer.toJSON?offer.toJSON():{type:offer.type,sdp:offer.sdp},answer.toJSON?answer.toJSON():{type:answer.type,sdp:answer.sdp}]}finally{a.close();b.close()}}''')
    b.close()
assert all('m=audio ' in d['sdp'] and 'm=video ' in d['sdp'] for d in descriptions)
code="import {secureMediaDescription} from './cloud/secure-sdp.mjs'; import fs from 'node:fs';const d=JSON.parse(fs.readFileSync(0,'utf8'));if(!d.every(x=>secureMediaDescription(x,x.type)))process.exit(1);console.log('Chromium offer + answer (audio/video): DTLS-SRTP policy accepted');"
subprocess.run(['node','--input-type=module','-e',code],input=json.dumps(descriptions),text=True,cwd=root,check=True)
