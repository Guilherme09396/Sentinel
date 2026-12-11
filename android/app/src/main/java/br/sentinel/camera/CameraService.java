package br.sentinel.camera;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import android.util.Log;
import org.webrtc.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Explicitly started foreground camera. All signalling/peer mutation is serialized. */
public final class CameraService extends Service {
    public static volatile boolean running=false;
    public static volatile String status="Inativo", invite="";
    private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
    private volatile boolean closing=false;
    private PowerManager.WakeLock wake;
    private PeerConnectionFactory factory;
    private EglBase egl;
    private SurfaceTextureHelper texture;
    private VideoCapturer capturer;
    private VideoSource source;
    private VideoTrack track;
    private PeerConnection peer;
    private final List<IceCandidate> pending=new ArrayList<>();
    private List<PeerConnection.IceServer> ice=new ArrayList<>();
    private boolean remoteReady=false;
    private String base,id,auth,camName;
    private int epoch, height, failures;
    private long lastOfferAttempt;
    private int peerGeneration;
    private static final String TAG="SentinelCamera";
    private boolean front;
    private static final String CHANNEL="sentinel_capture";
    private final Handler main=new Handler(Looper.getMainLooper());
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int startId){
        if(i!=null&&"STOP".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        if(i==null){stopSelf();return START_NOT_STICKY;}if(running)return START_NOT_STICKY;
        base=i.getStringExtra("server");camName=i.getStringExtra("name");height=i.getIntExtra("height",720);front=i.getBooleanExtra("front",false);
        if(base==null||!base.startsWith("https://")){stopSelf();return START_NOT_STICKY;}
        NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Monitoramento ativo",NotificationManager.IMPORTANCE_LOW));
        running=true;status="Preparando câmera…";invite="";
        try{if(Build.VERSION.SDK_INT>=29)startForeground(1,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA);else startForeground(1,notification());wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Sentinel:CameraCapture");wake.setReferenceCounted(false);wake.acquire();}catch(Exception e){status="Falha ao iniciar serviço de câmera.";stopSelf();return START_NOT_STICKY;}
        worker.execute(()->{try{if(closing)return;initCapture();if(closing)return;createRoom();schedulePoll(0);}catch(Exception e){Log.e(TAG,"Falha na inicialização",e);fail("Falha ao iniciar câmera ou servidor: "+message(e));}});return START_NOT_STICKY;
    }
    Notification notification(){PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,CameraService.class).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);return new Notification.Builder(this,CHANNEL).setSmallIcon(br.sentinel.camera.R.drawable.ic_sentinel).setContentTitle("Sentinel · câmera em monitoramento").setContentText(status).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE).addAction(new Notification.Action.Builder(null,"Encerrar",stop).build()).build();}
    void setStatus(String s){if(closing||s.equals(status))return;status=s;main.post(()->{if(!closing&&running)getSystemService(NotificationManager.class).notify(1,notification());});}
    void fail(String s){if(closing)return;status=s;main.post(()->stopSelf());}
    String message(Exception e){return e instanceof java.net.UnknownHostException?"Servidor não localizado. Confira o endereço HTTPS e a internet.":e instanceof HttpError?e.getMessage():e.getClass().getSimpleName();}
    void initCapture() throws Exception {
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(this).createInitializationOptions());egl=EglBase.create();
        factory=PeerConnectionFactory.builder().setVideoEncoderFactory(new SoftwareVideoEncoderFactory()).setVideoDecoderFactory(new DefaultVideoDecoderFactory(egl.getEglBaseContext())).createPeerConnectionFactory();
        CameraEnumerator en=Camera2Enumerator.isSupported(this)?new Camera2Enumerator(this):new Camera1Enumerator(false);CameraVideoCapturer chosen=null;
        CameraVideoCapturer.CameraEventsHandler events=new CameraVideoCapturer.CameraEventsHandler(){public void onCameraError(String e){fail("Erro na câmera. Reinicie o monitoramento.");}public void onCameraDisconnected(){fail("Câmera desconectada.");}public void onCameraFreezed(String e){fail("Captura interrompida. Reinicie o monitoramento.");}public void onCameraOpening(String n){}public void onFirstFrameAvailable(){}public void onCameraClosed(){}};
        for(String n:en.getDeviceNames())if(en.isFrontFacing(n)==front){chosen=en.createCapturer(n,events);if(chosen!=null)break;}
        if(chosen==null)throw new IOException("Câmera indisponível");capturer=chosen;source=factory.createVideoSource(false);texture=SurfaceTextureHelper.create("SentinelCapture",egl.getEglBaseContext());capturer.initialize(texture,this,source.getCapturerObserver());capturer.startCapture((height*16/9+1)&~1,height,24);track=factory.createVideoTrack("sentinel-video",source);
    }
    void createRoom() throws Exception {
        SharedPreferences prefs=getSharedPreferences("sentinel_links",MODE_PRIVATE);
        String savedId=prefs.getString(base+".id",null),owner=prefs.getString(base+".owner",null);
        JSONObject payload=new JSONObject().put("name",camName);
        JSONObject r=savedId!=null&&owner!=null?request("resume","POST",payload,owner,savedId):request("create","POST",payload,null,null);
        id=r.getString("id");auth=r.getString("camera");ice=parseIce(r.getJSONArray("iceServers"));
        if(!prefs.edit().putString(base+".id",id).putString(base+".owner",r.getString("owner")).commit())throw new IOException("Vínculo não salvo");
        invite=base+"/#room="+id+"&key="+r.getString("invite");setStatus("Câmera ativa · aguardando monitor");
    }
    List<PeerConnection.IceServer> parseIce(JSONArray a) throws JSONException {List<PeerConnection.IceServer> list=new ArrayList<>();for(int j=0;j<a.length();j++){JSONObject o=a.getJSONObject(j);Object raw=o.get("urls");List<String> urls=new ArrayList<>();if(raw instanceof JSONArray){JSONArray arr=(JSONArray)raw;for(int k=0;k<arr.length();k++)urls.add(arr.getString(k));}else urls.add(String.valueOf(raw));list.add(PeerConnection.IceServer.builder(urls).setUsername(o.optString("username","")).setPassword(o.optString("credential","")).createIceServer());}return list;}
    void schedulePoll(long delay){if(!closing)try{worker.schedule(this::poll,delay,TimeUnit.MILLISECONDS);}catch(RejectedExecutionException ignored){}}
    void poll(){
        if(closing)return;
        long delay=6000;
        try{
            JSONObject r=request("poll","GET",null,auth,id);
            delay=Math.max(3000,Math.min(6000,r.optLong("pollAfterMs",3000)));
            if(closing)return;
            boolean viewer=r.optBoolean("viewerConnected",false);
            int serverEpoch=r.getInt("epoch");
            if(!viewer){if(peer!=null)closePeer();epoch=serverEpoch;lastOfferAttempt=0;setStatus("Câmera ativa · aguardando monitor");}
            JSONArray events=r.getJSONArray("events");
            for(int j=0;j<events.length();j++){
                try{event(events.getJSONObject(j));}catch(Exception ex){Log.e(TAG,"Falha ao processar sinal WebRTC",ex);closePeer();setStatus("Falha na negociação: "+message(ex));}
            }
            // The server drains events on poll. Recover even if a joined event was lost.
            if(viewer&&(peer==null||epoch!=serverEpoch)&&(lastOfferAttempt==0||android.os.SystemClock.elapsedRealtime()-lastOfferAttempt>=12000)){
                makeOffer(serverEpoch);
            }
            failures=0;
        }catch(HttpError e){
            if(e.code==403||e.code==404){fail("Sessão interrompida. Ative novamente com o mesmo vínculo.");return;}
            failures++;Log.w(TAG,"Sinalização HTTP "+e.code);setStatus("Sinalização instável · HTTP "+e.code+" · tentando recuperar");
        }catch(Exception e){failures++;Log.e(TAG,"Falha de sinalização",e);setStatus("Sinalização instável · "+message(e));}
        schedulePoll(Math.min(15000,delay+failures*1000L));
    }
    void event(JSONObject ev) throws Exception {int e=ev.getInt("epoch");if(e<epoch)return;String type=ev.getString("type");if(type.equals("left")){closePeer();epoch=e;setStatus("Câmera ativa · aguardando monitor");return;}if(type.equals("joined")){makeOffer(e);return;}if(e!=epoch||peer==null)return;JSONObject data=ev.getJSONObject("data");if(type.equals("answer")){PeerConnection p=peer;p.setRemoteDescription(new Sdp(){@Override public void onSetSuccess(){queue(()->{if(peer!=p)return;remoteReady=true;Log.i(TAG,"Resposta do monitor recebida");for(IceCandidate c:pending)p.addIceCandidate(c);pending.clear();});}@Override public void onSetFailure(String error){queue(()->{if(peer==p){closePeer();setStatus("Falha na resposta · tentando recuperar");}});}},new SessionDescription(SessionDescription.Type.ANSWER,data.getString("sdp")));}else if(type.equals("ice")){IceCandidate c=new IceCandidate(data.optString("sdpMid",""),data.optInt("sdpMLineIndex",0),data.getString("candidate"));if(remoteReady)peer.addIceCandidate(c);else pending.add(c);}}
    void queue(Runnable r){if(!closing)try{worker.execute(()->{if(!closing)try{r.run();}catch(RuntimeException ex){Log.e(TAG,"Falha em callback WebRTC",ex);setStatus("Falha na negociação: "+message(ex));}});}catch(RejectedExecutionException ignored){}}
    void makeOffer(int e){lastOfferAttempt=android.os.SystemClock.elapsedRealtime();setStatus("Monitor detectado · preparando vídeo…");Log.i(TAG,"Monitor detectado; iniciando negociação WebRTC");closePeer();epoch=e;final int generation=peerGeneration;PeerConnection.RTCConfiguration cfg=new PeerConnection.RTCConfiguration(ice);cfg.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;PeerConnection p=factory.createPeerConnection(cfg,new PeerConnection.Observer(){public void onSignalingChange(PeerConnection.SignalingState s){}public void onIceConnectionChange(PeerConnection.IceConnectionState s){queue(()->{if(epoch!=e||peerGeneration!=generation||peer==null)return;switch(s){case CONNECTED:case COMPLETED:setStatus("Monitor conectado · ao vivo");break;case FAILED:setStatus("Falha de mídia · tentando recuperar");closePeer();break;case DISCONNECTED:setStatus("Conexão de mídia interrompida · aguardando rede");break;default:break;}});}public void onIceConnectionReceivingChange(boolean b){}public void onIceGatheringChange(PeerConnection.IceGatheringState s){}public void onIceCandidate(IceCandidate c){queue(()->{if(epoch!=e||peerGeneration!=generation||peer==null)return;try{signal("ice",new JSONObject().put("candidate",c.sdp).put("sdpMid",c.sdpMid).put("sdpMLineIndex",c.sdpMLineIndex),e);}catch(Exception ex){setStatus("Falha ao negociar rede");}});}public void onIceCandidatesRemoved(IceCandidate[] c){}public void onAddStream(MediaStream s){}public void onRemoveStream(MediaStream s){}public void onDataChannel(DataChannel d){}public void onRenegotiationNeeded(){}});if(p==null){setStatus("Falha ao criar conexão de mídia");return;}peer=p;if(p.addTrack(track,Collections.singletonList("sentinel-stream"))==null){closePeer();setStatus("Falha ao adicionar vídeo · tentando recuperar");return;}setStatus("Conectando monitor…");p.createOffer(new Sdp(){@Override public void onCreateSuccess(SessionDescription d){queue(()->{if(peer!=p)return;p.setLocalDescription(new Sdp(){@Override public void onSetSuccess(){queue(()->{if(peer!=p)return;try{signal("offer",new JSONObject().put("type","offer").put("sdp",d.description),e);Log.i(TAG,"Oferta de vídeo enviada");}catch(Exception ex){Log.e(TAG,"Falha no envio da oferta",ex);closePeer();setStatus("Falha no envio da oferta · tentando recuperar");}});}@Override public void onSetFailure(String err){queue(()->{if(peer==p){closePeer();setStatus("Falha na oferta local · tentando recuperar");}});}},d);});}@Override public void onCreateFailure(String error){queue(()->{if(peer==p){closePeer();setStatus("Falha na oferta de vídeo · tentando recuperar");}});}},new MediaConstraints());}
    void signal(String type,JSONObject data,int e) throws Exception {if(closing||epoch!=e)return;request("signal","POST",new JSONObject().put("type",type).put("data",data).put("epoch",e),auth,id);}
    static class Sdp implements SdpObserver {public void onCreateSuccess(SessionDescription d){}public void onSetSuccess(){}public void onCreateFailure(String e){}public void onSetFailure(String e){}}
    static class HttpError extends IOException {final int code;HttpError(int c,String m){super(m);code=c;}}
    JSONObject request(String path,String method,JSONObject body,String token,String room) throws Exception {URL u=new URL(base+"/api/"+path+(room==null?"":"?id="+URLEncoder.encode(room,"UTF-8")));HttpURLConnection c=(HttpURLConnection)u.openConnection();try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(6000);c.setReadTimeout(6000);c.setRequestMethod(method);c.setRequestProperty("Accept","application/json");if(token!=null)c.setRequestProperty("Authorization","Bearer "+token);if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}}int code=c.getResponseCode();if(code<200||code>=300)throw new HttpError(code,"HTTP "+code);try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>2_000_000)throw new IOException("Resposta muito grande");}return new JSONObject(out.toString("UTF-8"));}}finally{c.disconnect();}}
    void closePeer(){peerGeneration++;PeerConnection old=peer;peer=null;remoteReady=false;pending.clear();if(old!=null){try{old.close();}catch(RuntimeException e){Log.e(TAG,"Falha ao fechar conexão",e);}try{old.dispose();}catch(RuntimeException e){Log.e(TAG,"Falha ao liberar conexão",e);}}}
    @Override public void onTaskRemoved(Intent rootIntent){stopSelf();super.onTaskRemoved(rootIntent);}
    @Override public void onDestroy(){closing=true;invite="";if(!status.startsWith("Falha")&&!status.startsWith("Erro")&&!status.startsWith("Sessão")&&!status.startsWith("Câmera desconectada")&&!status.startsWith("Captura interrompida"))status="Monitoramento encerrado";stopForeground(STOP_FOREGROUND_REMOVE);worker.execute(()->{try{closePeer();if(capturer!=null){try{capturer.stopCapture();}catch(Exception ignored){}capturer.dispose();}if(track!=null)track.dispose();if(source!=null)source.dispose();if(texture!=null)texture.dispose();if(factory!=null)factory.dispose();if(egl!=null)egl.release();if(auth!=null&&id!=null)try{request("leave","POST",new JSONObject(),auth,id);}catch(Exception ignored){}}finally{if(wake!=null&&wake.isHeld())wake.release();running=false;}});worker.shutdown();super.onDestroy();}
}
