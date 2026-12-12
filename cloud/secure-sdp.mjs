// Accept only DTLS-SRTP audio/video, never clear RTP or SDES keying.
// This is a signaling policy, not independent peer identity verification.
export function secureMediaDescription(data, type, allowReplay=false){
  if(!data || data.type!==type || typeof data.sdp!=="string" || data.sdp.length>32768)return false;
  const lines=data.sdp.split(/\r?\n/).filter(Boolean);
  if(lines[0]!=="v=0" || lines.some(x=>/^a=(crypto|key-mgmt):|^k=/i.test(x)))return false;
  const fingerprint=x=>/^a=fingerprint:sha-256 (?:[0-9a-f]{2}:){31}[0-9a-f]{2}$/i.test(x);
  let sessionFingerprint=false, media=null, active=0, application=0;
  function check(){return !media || media.disabled || (media.secure && (media.fingerprint||sessionFingerprint));}
  for(const line of lines){
    if(line.startsWith("m=")){
      if(!check())return false;
      const m=/^m=(audio|video) (\d+) (UDP|TCP)\/TLS\/RTP\/SAVPF(?: |$)/.exec(line);
      if(!m){
        const dc=/^m=application (\d+) UDP\/DTLS\/SCTP webrtc-datachannel$/.exec(line);
        if(!allowReplay||!dc||++application>1)return false;
        media={disabled:Number(dc[1])===0,secure:true,fingerprint:false};continue;
      }
      media={disabled:Number(m[2])===0,secure:true,fingerprint:false};if(!media.disabled)active++;
    }else if(line.startsWith("a=fingerprint:")){
      if(!fingerprint(line))return false;
      if(media)media.fingerprint=true;else sessionFingerprint=true;
    }
  }
  return active>0&&check();
}
