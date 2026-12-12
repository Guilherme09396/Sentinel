package br.sentinel.camera;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import android.util.Log;
import android.view.OrientationEventListener;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CameraCharacteristics;
import org.webrtc.*;
import org.webrtc.audio.JavaAudioDeviceModule;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Explicitly started foreground camera. All signalling/peer mutation is serialized. */
public final class CameraService extends Service {
    public static volatile boolean running=false, audioActive=false;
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
    private AudioSource audioSource;
    private AudioTrack audioTrack;
    private boolean captureAudio, mediaEnabled;
    private boolean vigiaAllowed;
    private volatile NativeReplay replay;
    public static volatile boolean replayOptIn=false;
    private Set<Integer> replayOwners=Collections.emptySet();
    private volatile VigiaDetector vigia;
    private volatile boolean vigiaThermal;
    public static volatile boolean vigiaOptIn=false;
    private volatile boolean microphoneError=false, microphoneRecording=false;
    private volatile long lastSampleAt=0;
    private volatile int microphonePeak=0;
    // Only an aggregate peak is retained locally; no PCM is saved or logged.
    void inspectAudio(org.webrtc.audio.JavaAudioDeviceModule.AudioSamples samples){
        long now=SystemClock.elapsedRealtime();if(now-lastSampleAt<500||closing)return;
        if(samples.getAudioFormat()!=android.media.AudioFormat.ENCODING_PCM_16BIT)return;
        byte[] data=samples.getData();int peak=0;
        for(int i=0;i+1<data.length;i+=2){int value=(short)((data[i]&255)|(data[i+1]<<8));peak=Math.max(peak,Math.abs(value));}
        microphonePeak=peak;lastSampleAt=now;
    }
    String microphoneStatus(){
        if(!captureAudio)return "sem áudio";
        if(microphoneError)return "falha no microfone";
        if(!microphoneRecording)return "microfone aguardando conexão";
        if(SystemClock.elapsedRealtime()-lastSampleAt>3000||lastSampleAt==0)return "microfone iniciado · aguardando amostras";
        return microphonePeak>=32?"microfone capturando som":"microfone sem som detectável";
    }
    // Independent of the network worker: stop sending media if authorization becomes stale.
    private final Object mediaLock=new Object();
    private final AuthorizationLease authorization=new AuthorizationLease(15000);
    private final Runnable privacyWatch=new Runnable(){public void run(){synchronized(mediaLock){if(closing)return;if(!authorization.valid(SystemClock.elapsedRealtime()))setMediaEnabled(false);NativeReplay rr=replay;if(rr!=null)rr.tick();}main.postDelayed(this,1000);}};
    private void setMediaEnabled(boolean enabled){if(mediaEnabled==enabled)return;mediaEnabled=enabled;if(track!=null)track.setEnabled(enabled);if(audioTrack!=null)audioTrack.setEnabled(enabled);}
    private void clearAuthorization(){synchronized(mediaLock){authorization.clear();setMediaEnabled(false);}}
    private void confirmAuthorization(long requestStarted,boolean hasViewers){synchronized(mediaLock){if(closing)return;authorization.confirm(requestStarted);setMediaEnabled(hasViewers&&authorization.valid(SystemClock.elapsedRealtime()));}}
    private static class Peer { PeerConnection pc; RtpSender videoSender; int budget, budgetFps; boolean ready, connected; DataChannel replayChannel; boolean sendingReplay, replayCleared; long lastReplayRequest; long started=android.os.SystemClock.elapsedRealtime(); final List<IceCandidate> pending=new ArrayList<>(); }
    private final Map<Integer,Peer> peers=new HashMap<>();
    private String pair;
    private List<PeerConnection.IceServer> ice=new ArrayList<>();
    
    private String base,id,auth,camName;
    private int height, failures, captureHeight, captureFps;
    private boolean captureRunning=false;

    private static final String TAG="SentinelCamera";
    private boolean front;
    private volatile int physicalOrientation=-1;
    private OrientationEventListener orientationListener;
    private void startOrientation(){
        orientationListener=new OrientationEventListener(this,SensorManager.SENSOR_DELAY_NORMAL){
            @Override public void onOrientationChanged(int degrees){
                if(degrees==ORIENTATION_UNKNOWN)return;
                physicalOrientation=FrameOrientation.stableQuadrant(physicalOrientation,degrees);
            }
        };
        if(orientationListener.canDetectOrientation())orientationListener.enable();
    }
    private int sensorOrientation(CameraEnumerator en,String name){
        try{
            if(en instanceof Camera2Enumerator){
                Integer angle=getSystemService(CameraManager.class).getCameraCharacteristics(name).get(CameraCharacteristics.SENSOR_ORIENTATION);
                return angle==null?-1:angle;
            }
            // Camera1Enumerator exposes the camera index in the device name.
            java.util.regex.Matcher m=java.util.regex.Pattern.compile("^Camera (\\d+),").matcher(name);
            if(m.find()){
                android.hardware.Camera.CameraInfo info=new android.hardware.Camera.CameraInfo();
                android.hardware.Camera.getCameraInfo(Integer.parseInt(m.group(1)),info);
                return info.orientation;
            }
        }catch(Exception e){Log.w(TAG,"Orientação do sensor indisponível",e);}
        return -1;
    }
    private CapturerObserver orientedObserver(CapturerObserver target,int sensor,boolean facingFront){
        return new CapturerObserver(){
            @Override public void onCapturerStarted(boolean ok){target.onCapturerStarted(ok);}
            @Override public void onCapturerStopped(){target.onCapturerStopped();}
            @Override public void onFrameCaptured(VideoFrame frame){
                int rotation=FrameOrientation.rotation(sensor,physicalOrientation,facingFront,frame.getRotation());
                if(rotation==frame.getRotation()){target.onFrameCaptured(frame);}else{
                // Forward the existing buffer with corrected metadata; do not duplicate pixels.
                frame.getBuffer().retain();
                VideoFrame adjusted=new VideoFrame(frame.getBuffer(),rotation,frame.getTimestampNs());
                try{target.onFrameCaptured(adjusted);}finally{adjusted.release();}}
                // Forward live video first. Auxiliary consumers must never retain camera textures.
                VigiaDetector g=vigia;if(g!=null&&!vigiaThermal)g.frame(frame,rotation);NativeReplay rr=replay;if(rr!=null)rr.frame(frame,rotation);
            }
        };
    }
    private static final String CHANNEL="sentinel_capture";
    private final Handler main=new Handler(Looper.getMainLooper());
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int startId){
        if(i!=null&&"STOP".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        if(i==null){stopSelf();return START_NOT_STICKY;}if(running)return START_NOT_STICKY;
        base=BuildConfig.SERVER_ORIGIN;pair=i.getStringExtra("pair");camName=i.getStringExtra("name");height=i.getIntExtra("height",480);front=i.getBooleanExtra("front",false);captureAudio=i.getBooleanExtra("audio",false);vigiaAllowed=i.getBooleanExtra("vigia",false);vigiaOptIn=vigiaAllowed;if(vigiaAllowed)vigia=new VigiaDetector(this);replayOptIn=i.getBooleanExtra("replay",false);if(replayOptIn)replay=new NativeReplay();
        if(captureAudio&&checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){status="Falha: microfone não autorizado.";stopSelf();return START_NOT_STICKY;}audioActive=captureAudio;
        if(base==null||!base.startsWith("https://")){stopSelf();return START_NOT_STICKY;}
        NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Monitoramento ativo",NotificationManager.IMPORTANCE_LOW));
        running=true;status="Preparando câmera…";invite="";
        try{if(Build.VERSION.SDK_INT>=30)startForeground(1,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA|(captureAudio?ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE:0));else if(Build.VERSION.SDK_INT>=29)startForeground(1,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA);else startForeground(1,notification());wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Sentinel:CameraCapture");wake.setReferenceCounted(false);wake.acquire();}catch(Exception e){status="Falha ao iniciar serviço de câmera.";stopSelf();return START_NOT_STICKY;}
        main.post(privacyWatch);
        try{startOrientation();}catch(RuntimeException e){Log.w(TAG,"Sensor de orientação indisponível",e);}
        worker.execute(()->{try{if(closing)return;initCapture();if(closing)return;setStatus("Conectando dispositivo à sua conta…");createRoom();schedulePoll(0);}catch(Exception e){Log.e(TAG,"Falha na inicialização",e);fail("Falha ao iniciar câmera ou servidor: "+message(e));}});return START_NOT_STICKY;
    }
    Notification notification(){PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,CameraService.class).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);return new Notification.Builder(this,CHANNEL).setSmallIcon(br.sentinel.camera.R.drawable.ic_sentinel).setContentTitle(captureAudio?"Sentinel · câmera e microfone ativos":"Sentinel · câmera em monitoramento").setContentText(status).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE).addAction(new Notification.Action.Builder(null,"Encerrar",stop).build()).build();}
    void setStatus(String s){if(closing||s.equals(status))return;status=s;main.post(()->{if(!closing&&running)getSystemService(NotificationManager.class).notify(1,notification());});}
    void fail(String s){if(closing)return;status=s;main.post(()->stopSelf());}
    String message(Exception e){return e instanceof java.net.UnknownHostException?"Servidor não localizado. Confira o endereço HTTPS e a internet.":e instanceof HttpError?e.getMessage():e.getClass().getSimpleName();}
    void audioFailure(String stage){if(!captureAudio||closing)return;microphoneError=true;Log.w(TAG,"Falha de microfone: "+stage);setStatus("Microfone indisponível · verifique permissões e reinicie a captura");}
    void initCapture() throws Exception {
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(this).createInitializationOptions());egl=EglBase.create();
        JavaAudioDeviceModule.Builder audioBuilder=JavaAudioDeviceModule.builder(this)
            .setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
            .setUseHardwareAcousticEchoCanceler(false).setUseHardwareNoiseSuppressor(false)
            .setAudioRecordStateCallback(new JavaAudioDeviceModule.AudioRecordStateCallback(){
                public void onWebRtcAudioRecordStart(){microphoneRecording=true;microphoneError=false;}
                public void onWebRtcAudioRecordStop(){microphoneRecording=false;lastSampleAt=0;microphonePeak=0;}
            })
            .setAudioRecordErrorCallback(new JavaAudioDeviceModule.AudioRecordErrorCallback(){
                public void onWebRtcAudioRecordInitError(String error){audioFailure("init");}
                public void onWebRtcAudioRecordStartError(JavaAudioDeviceModule.AudioRecordStartErrorCode code,String error){audioFailure("start");}
                public void onWebRtcAudioRecordError(String error){audioFailure("record");}
            });
        if(captureAudio)audioBuilder.setSamplesReadyCallback(this::inspectAudio);
        JavaAudioDeviceModule adm=audioBuilder.createAudioDeviceModule();
        adm.setMicrophoneMute(!captureAudio);
        try{factory=PeerConnectionFactory.builder().setAudioDeviceModule(adm).setVideoEncoderFactory(new DefaultVideoEncoderFactory(egl.getEglBaseContext(),true,false)).setVideoDecoderFactory(new DefaultVideoDecoderFactory(egl.getEglBaseContext())).createPeerConnectionFactory();}finally{adm.release();}
        CameraEnumerator en=Camera2Enumerator.isSupported(this)?new Camera2Enumerator(this):new Camera1Enumerator(false);CameraVideoCapturer chosen=null;String chosenName=null;
        CameraVideoCapturer.CameraEventsHandler events=new CameraVideoCapturer.CameraEventsHandler(){public void onCameraError(String e){fail("Erro na câmera. Reinicie o monitoramento.");}public void onCameraDisconnected(){fail("Câmera desconectada.");}public void onCameraFreezed(String e){fail("Captura interrompida. Reinicie o monitoramento.");}public void onCameraOpening(String n){}public void onFirstFrameAvailable(){}public void onCameraClosed(){}};
        for(String n:en.getDeviceNames())if(en.isFrontFacing(n)==front){chosen=en.createCapturer(n,events);if(chosen!=null){chosenName=n;break;}}
        if(chosen==null)throw new IOException("Câmera indisponível");capturer=chosen;source=factory.createVideoSource(false);texture=SurfaceTextureHelper.create("SentinelCapture",egl.getEglBaseContext());capturer.initialize(texture,this,orientedObserver(source.getCapturerObserver(),sensorOrientation(en,chosenName),front));synchronized(mediaLock){track=factory.createVideoTrack("sentinel-video",source);track.setEnabled(false);if(captureAudio){MediaConstraints audioConstraints=new MediaConstraints();
            audioConstraints.mandatory.add(new MediaConstraints.KeyValuePair("googEchoCancellation","false"));
            audioConstraints.mandatory.add(new MediaConstraints.KeyValuePair("googNoiseSuppression","false"));
            audioConstraints.mandatory.add(new MediaConstraints.KeyValuePair("googAutoGainControl","false"));
            audioSource=factory.createAudioSource(audioConstraints);audioTrack=factory.createAudioTrack("sentinel-audio",audioSource);audioTrack.setEnabled(false);}}
    }
    // Only the serialized worker may start or stop the physical camera.
    // The foreground service and authenticated heartbeat remain alive in standby.
    void updateCapture(boolean needed) throws Exception {
        if(!needed || closing){
            if(captureRunning){capturer.stopCapture();captureRunning=false;}
            return;
        }
        int thermal=Build.VERSION.SDK_INT>=29?getSystemService(PowerManager.class).getCurrentThermalStatus():0;
        PowerPolicy.Profile profile=PowerPolicy.profile(height,thermal,captureRunning && captureFps==12);
        if(!captureRunning){
            capturer.startCapture(profile.width(),profile.height(),profile.fps());
            captureRunning=true;
        }else if(captureHeight!=profile.height() || captureFps!=profile.fps()){
            capturer.changeCaptureFormat(profile.width(),profile.height(),profile.fps());
        }
        captureHeight=profile.height();captureFps=profile.fps();
    }
    void applyBudget(Peer p,int viewers){
        if(!p.ready||p.videoSender==null)return;
        int cap=PowerPolicy.bitrate(captureHeight,viewers);
        if(p.budget==cap&&p.budgetFps==captureFps)return;
        try{
            RtpParameters params=p.videoSender.getParameters();
            if(params.encodings.isEmpty())return;
            params.degradationPreference=RtpParameters.DegradationPreference.MAINTAIN_FRAMERATE;
            for(RtpParameters.Encoding enc:params.encodings){enc.maxBitrateBps=cap;enc.maxFramerate=captureFps;}
            if(p.videoSender.setParameters(params)){p.budget=cap;p.budgetFps=captureFps;}
        }catch(RuntimeException ex){Log.w(TAG,"Limite de vídeo não suportado pelo dispositivo");}
    }
    void pauseCapture(){replayOwners=Collections.emptySet();NativeReplay rr=replay;if(rr!=null)rr.suspend();VigiaDetector g=vigia;if(g!=null)g.disarm();try{updateCapture(false);}catch(Exception e){Log.w(TAG,"Falha ao suspender captura",e);fail("Captura interrompida. Reinicie o monitoramento.");}}
    void createRoom() throws Exception {
        JSONObject stored=DeviceStore.read(this,base);
        JSONObject payload=new JSONObject().put("name",camName).put("guardCapable",vigiaAllowed);
        JSONObject r=stored!=null?request("resume","POST",payload,stored.getString("owner"),stored.getString("id")):request("create","POST",payload.put("pair",pair==null?"":pair),null,null);
        pair=null;id=r.getString("id");auth=r.getString("camera");ice=parseIce(r.getJSONArray("iceServers"));
        DeviceStore.write(this,base,id,r.getString("owner"));
        setStatus("Câmera ativa · aguardando monitor");
    }
    List<PeerConnection.IceServer> parseIce(JSONArray a) throws JSONException {List<PeerConnection.IceServer> list=new ArrayList<>();for(int j=0;j<a.length();j++){JSONObject o=a.getJSONObject(j);Object raw=o.get("urls");List<String> urls=new ArrayList<>();if(raw instanceof JSONArray){JSONArray arr=(JSONArray)raw;for(int k=0;k<arr.length();k++)urls.add(arr.getString(k));}else urls.add(String.valueOf(raw));list.add(PeerConnection.IceServer.builder(urls).setUsername(o.optString("username","")).setPassword(o.optString("credential","")).createIceServer());}return list;}
    void schedulePoll(long delay){if(!closing)try{worker.schedule(this::poll,delay,TimeUnit.MILLISECONDS);}catch(RejectedExecutionException ignored){}}
    void poll(){
        if(closing)return;
        long delay=6000;
        try{
            long requestedAt=SystemClock.elapsedRealtime();
            JSONObject r=request("poll","GET",null,auth,id);
            delay=Math.max(3000,Math.min(6000,r.optLong("pollAfterMs",4000)));
            if(closing)return;
            JSONArray epochs=r.getJSONArray("epochs");Set<Integer> live=new HashSet<>();for(int j=0;j<epochs.length();j++)live.add(epochs.getInt(j));
            Set<Integer> owners=new HashSet<>();JSONArray own=r.optJSONArray("ownerEpochs");if(own!=null)for(int j=0;j<own.length();j++){int e=own.getInt(j);if(live.contains(e))owners.add(e);}replayOwners=owners;
            for(int e:new ArrayList<>(peers.keySet()))if(!live.contains(e))closePeer(e);
            // Close revoked peers first. Do not wake the sensor for an expired response.
            boolean needed=!live.isEmpty() && SystemClock.elapsedRealtime()-requestedAt<15000;
            VigiaDetector g=vigia;boolean guardOn=false;JSONObject guard=r.optJSONObject("guard");
            if(g!=null){String epoch=guard!=null&&guard.optBoolean("armed",false)?guard.optString("epoch",""):"";g.setCommand(epoch.isEmpty()?null:epoch,requestedAt,guard!=null&&guard.optBoolean("motionEnabled",false));guardOn=g.armed();}
            int thermal=Build.VERSION.SDK_INT>=29?getSystemService(PowerManager.class).getCurrentThermalStatus():0;
            vigiaThermal=thermal>=PowerManager.THERMAL_STATUS_SEVERE;
            if(guardOn&&vigiaThermal)g.thermal();
            if(!needed)clearAuthorization();
            NativeReplay rr=replay;if(rr!=null){rr.authorize(requestedAt,vigiaThermal);rr.setLive(needed);for(Peer p:peers.values())if(p.replayChannel!=null){if(!rr.allowed()&&!p.replayCleared){try{p.replayCleared=replayJson(p,new JSONObject().put("type","clear"));}catch(Exception ignored){}}else if(rr.allowed())p.replayCleared=false;}}
            updateCapture(needed||(guardOn&&!vigiaThermal)||(rr!=null&&rr.allowed()));
            confirmAuthorization(requestedAt,needed);
            if(!needed && !live.isEmpty()){closeAll();schedulePoll(1000);return;}
            JSONArray events=r.getJSONArray("events");for(int j=0;j<events.length();j++){JSONObject ev=events.getJSONObject(j);try{event(ev);}catch(Exception ex){Log.e(TAG,"Falha ao processar sinal",ex);closePeer(ev.optInt("epoch",-1));}}
            for(int e:live){Peer p=peers.get(e);if(p!=null&&!p.ready&&android.os.SystemClock.elapsedRealtime()-p.started>24000){closePeer(e);p=null;}if(p==null)makeOffer(e);else applyBudget(p,live.size());}
            if(g!=null&&guardOn){VigiaDetector.Report report=g.take();if(report!=null){try{JSONObject payload=new JSONObject().put("epoch",report.epoch).put("state",report.state);if("ok".equals(report.state)){payload.put("count",report.count);if(report.motion!=null)payload.put("motion",report.motion);}request("guard-report","POST",payload,auth,id);}catch(Exception e){Log.w(TAG,"Relatório Vigia não confirmado");}}}
            setStatus(live.isEmpty()?(guardOn?(vigiaThermal?"Vigia pausado · aquecimento":"Vigia armado · consulte o estado da análise no painel") : (rr!=null&&rr.allowed()?"Replay ativo · histórico temporário em RAM":rr!=null&&rr.failed()?"Replay indisponível · codificador incompatível":"Em espera econômica · câmera física suspensa")):"Câmera ativa · "+captureHeight+"p / "+captureFps+" fps · "+microphoneStatus()+" · "+live.size()+" espectador(es) autorizado(s)");
            // Faster only during the first 20 seconds of an unresolved negotiation.
            for(Peer p:peers.values())if(!p.connected && SystemClock.elapsedRealtime()-p.started<20000){delay=1000;break;}
            failures=0;
        }catch(HttpError e){
            delay=6000;clearAuthorization();closeAll();pauseCapture();
            if(e.code==403||e.code==404){fail("Sessão interrompida. Ative novamente com o mesmo vínculo.");return;}
            failures++;Log.w(TAG,"Sinalização HTTP "+e.code);setStatus("Sinalização instável · HTTP "+e.code+" · tentando recuperar");
        }catch(Exception e){delay=6000;clearAuthorization();closeAll();pauseCapture();failures++;Log.e(TAG,"Falha de sinalização",e);setStatus("Sinalização instável · "+message(e));}
        schedulePoll(Math.min(15000,delay+failures*1000L));
    }
    void event(JSONObject ev) throws Exception {int e=ev.getInt("epoch");String type=ev.getString("type");if(type.equals("left")){closePeer(e);return;}if(type.equals("joined")){if(!peers.containsKey(e))makeOffer(e);return;}Peer p=peers.get(e);if(p==null)return;JSONObject data=ev.getJSONObject("data");if(type.equals("answer")){p.pc.setRemoteDescription(new Sdp(){@Override public void onSetSuccess(){queue(()->{if(peers.get(e)!=p)return;p.ready=true;applyBudget(p,peers.size());for(IceCandidate c:p.pending)p.pc.addIceCandidate(c);p.pending.clear();});}@Override public void onSetFailure(String error){queue(()->{if(peers.get(e)==p)closePeer(e);});}},new SessionDescription(SessionDescription.Type.ANSWER,data.getString("sdp")));}else if(type.equals("ice")){IceCandidate c=new IceCandidate(data.optString("sdpMid",""),data.optInt("sdpMLineIndex",0),data.getString("candidate"));if(p.ready)p.pc.addIceCandidate(c);else if(p.pending.size()<128)p.pending.add(c);}}
    void queue(Runnable r){if(!closing)try{worker.execute(()->{if(!closing)try{r.run();}catch(RuntimeException ex){Log.e(TAG,"Falha em callback WebRTC",ex);}});}catch(RejectedExecutionException ignored){}}
    void makeOffer(int e){synchronized(mediaLock){if(!authorization.valid(SystemClock.elapsedRealtime())||!mediaEnabled)return;}closePeer(e);final Peer slot=new Peer();PeerConnection.RTCConfiguration cfg=new PeerConnection.RTCConfiguration(ice);cfg.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;
        PeerConnection p=factory.createPeerConnection(cfg,new PeerConnection.Observer(){public void onSignalingChange(PeerConnection.SignalingState s){}public void onIceConnectionChange(PeerConnection.IceConnectionState s){queue(()->{if(peers.get(e)!=slot)return;slot.connected=s==PeerConnection.IceConnectionState.CONNECTED||s==PeerConnection.IceConnectionState.COMPLETED;if(s==PeerConnection.IceConnectionState.FAILED)closePeer(e);});}public void onIceConnectionReceivingChange(boolean b){}public void onIceGatheringChange(PeerConnection.IceGatheringState s){}public void onIceCandidate(IceCandidate c){queue(()->{if(peers.get(e)!=slot)return;try{signal("ice",new JSONObject().put("candidate",c.sdp).put("sdpMid",c.sdpMid).put("sdpMLineIndex",c.sdpMLineIndex),e);}catch(Exception ex){closePeer(e);}});}public void onIceCandidatesRemoved(IceCandidate[] c){}public void onAddStream(MediaStream s){}public void onRemoveStream(MediaStream s){}public void onDataChannel(DataChannel d){}public void onRenegotiationNeeded(){}});
        if(p==null)return;slot.pc=p;peers.put(e,slot);p.setAudioPlayout(false);p.setAudioRecording(captureAudio);slot.videoSender=p.addTrack(track,Collections.singletonList("sentinel-stream"));if(slot.videoSender==null){closePeer(e);return;}if(audioTrack!=null&&p.addTrack(audioTrack,Collections.singletonList("sentinel-stream"))==null){closePeer(e);return;}
        if(replay!=null&&replayOwners.contains(e))openReplay(e,slot);
        p.createOffer(new Sdp(){@Override public void onCreateSuccess(SessionDescription d){queue(()->{if(peers.get(e)!=slot)return;p.setLocalDescription(new Sdp(){@Override public void onSetSuccess(){queue(()->{if(peers.get(e)!=slot)return;try{signal("offer",new JSONObject().put("type","offer").put("sdp",d.description),e);}catch(Exception ex){closePeer(e);}});}@Override public void onSetFailure(String err){queue(()->{if(peers.get(e)==slot)closePeer(e);});}},d);});}@Override public void onCreateFailure(String error){queue(()->{if(peers.get(e)==slot)closePeer(e);});}},new MediaConstraints());
    }
    boolean replayEligible(int e,Peer p){synchronized(mediaLock){return !closing&&authorization.valid(SystemClock.elapsedRealtime())&&replay!=null&&replay.allowed()&&replayOwners.contains(e)&&peers.get(e)==p&&p.replayChannel!=null&&p.replayChannel.state()==DataChannel.State.OPEN;}}
    void openReplay(int e,Peer p){try{DataChannel d=p.pc.createDataChannel("sentinel-replay-v1",new DataChannel.Init());if(d==null)return;p.replayChannel=d;d.registerObserver(new DataChannel.Observer(){public void onBufferedAmountChange(long n){}public void onStateChange(){}public void onMessage(DataChannel.Buffer b){if(b.binary||b.data.remaining()>256)return;byte[] data=new byte[b.data.remaining()];b.data.get(data);String msg=new String(data,StandardCharsets.UTF_8);queue(()->replayRequest(e,p,msg));}});}catch(RuntimeException ex){Log.w(TAG,"Replay channel unavailable");}}
    boolean replayJson(Peer p,JSONObject obj){try{return p.replayChannel.send(new DataChannel.Buffer(java.nio.ByteBuffer.wrap(obj.toString().getBytes(StandardCharsets.UTF_8)),false));}catch(Exception ex){return false;}}
    void replayUnavailable(Peer p){try{replayJson(p,new JSONObject().put("type","unavailable"));}catch(Exception ignored){}}
    void replayRequest(int e,Peer p,String msg){if(p.sendingReplay)return;if(!replayEligible(e,p)){if(replayOwners.contains(e)&&peers.get(e)==p)replayUnavailable(p);return;}long now=SystemClock.elapsedRealtime();if(now-p.lastReplayRequest<350)return;p.lastReplayRequest=now;try{JSONObject req=new JSONObject(msg);NativeReplay rr=replay;if("list".equals(req.optString("type"))){JSONArray list=new JSONArray();for(ReplayBuffer.Clip c:rr.ring.list(now))list.put(new JSONObject().put("id",c.id).put("start",c.start).put("end",c.end));replayJson(p,new JSONObject().put("type","list").put("clips",list).put("now",rr.wallNow()));return;}if(!"clip".equals(req.optString("type")))return;long id=req.optLong("id",-1);ReplayBuffer.Clip c=rr.ring.get(id,now);if(c==null){replayUnavailable(p);return;}long ttl=ReplayBuffer.HOUR-(now-c.elapsed);if(!replayJson(p,new JSONObject().put("type","begin").put("id",id).put("size",c.data.length).put("mime","video/webm;codecs=vp8").put("ttl",ttl)))return;p.sendingReplay=true;sendReplayChunk(e,p,rr,id,0,c.data.length,now+Math.min(15000,ttl));}catch(Exception ex){p.sendingReplay=false;replayUnavailable(p);}}
    void sendReplayChunk(int e,Peer p,NativeReplay rr,long clipId,int offset,int total,long deadline){try{long now=SystemClock.elapsedRealtime();if(!replayEligible(e,p)||rr!=replay||now>=deadline||rr.ring.get(clipId,now)==null){p.sendingReplay=false;if(peers.get(e)==p)replayUnavailable(p);return;}if(offset==total){p.sendingReplay=false;replayJson(p,new JSONObject().put("type","end").put("id",clipId));return;}int next=offset;if(p.replayChannel.bufferedAmount()<65536){byte[] data=rr.ring.chunk(clipId,offset,16384,now);if(data==null){p.sendingReplay=false;replayUnavailable(p);return;}try{if(!replayEligible(e,p)||!p.replayChannel.send(new DataChannel.Buffer(java.nio.ByteBuffer.wrap(data),true))){p.sendingReplay=false;replayUnavailable(p);return;}next+=data.length;}finally{Arrays.fill(data,(byte)0);}}final int n=next;worker.schedule(()->sendReplayChunk(e,p,rr,clipId,n,total,deadline),35,TimeUnit.MILLISECONDS);}catch(Exception ex){p.sendingReplay=false;if(peers.get(e)==p)replayUnavailable(p);}}
    void signal(String type,JSONObject data,int e) throws Exception {if(closing||!peers.containsKey(e))return;request("signal","POST",new JSONObject().put("type",type).put("data",data).put("epoch",e),auth,id);}
    static class Sdp implements SdpObserver {public void onCreateSuccess(SessionDescription d){}public void onSetSuccess(){}public void onCreateFailure(String e){}public void onSetFailure(String e){}}
    static class HttpError extends IOException {final int code;HttpError(int c,String m){super(m);code=c;}}
    JSONObject request(String path,String method,JSONObject body,String token,String room) throws Exception {URL u=new URL(base+"/api/"+path+(room==null?"":"?id="+URLEncoder.encode(room,"UTF-8")));HttpURLConnection c=(HttpURLConnection)u.openConnection();try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(6000);c.setReadTimeout(6000);c.setRequestMethod(method);c.setRequestProperty("Accept","application/json");if(token!=null)c.setRequestProperty("Authorization","Bearer "+token);if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}}int code=c.getResponseCode();if(code<200||code>=300)throw new HttpError(code,"HTTP "+code);try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>2_000_000)throw new IOException("Resposta muito grande");}return new JSONObject(out.toString("UTF-8"));}}finally{c.disconnect();}}
    void closePeer(int e){Peer old=peers.remove(e);if(old!=null){if(old.replayChannel!=null){try{old.replayChannel.unregisterObserver();old.replayChannel.close();old.replayChannel.dispose();}catch(RuntimeException ignored){}}try{old.pc.close();}catch(RuntimeException ex){Log.e(TAG,"Falha ao fechar conexão",ex);}try{old.pc.dispose();}catch(RuntimeException ex){Log.e(TAG,"Falha ao liberar conexão",ex);}}}
    void closeAll(){for(int e:new ArrayList<>(peers.keySet()))closePeer(e);}
    @Override public void onTaskRemoved(Intent rootIntent){stopSelf();super.onTaskRemoved(rootIntent);}
    @Override public void onDestroy(){closing=true;NativeReplay rr=replay;replay=null;replayOptIn=false;if(rr!=null)rr.close();VigiaDetector g=vigia;vigia=null;if(g!=null)g.close();vigiaOptIn=false;main.removeCallbacks(privacyWatch);clearAuthorization();if(orientationListener!=null){orientationListener.disable();orientationListener=null;}invite="";if(!status.startsWith("Falha")&&!status.startsWith("Erro")&&!status.startsWith("Sessão")&&!status.startsWith("Câmera desconectada")&&!status.startsWith("Captura interrompida"))status="Monitoramento encerrado";stopForeground(STOP_FOREGROUND_REMOVE);worker.execute(()->{try{closeAll();if(capturer!=null){if(captureRunning)try{capturer.stopCapture();}catch(Exception ignored){}captureRunning=false;capturer.dispose();}synchronized(mediaLock){if(track!=null){track.dispose();track=null;}if(audioTrack!=null){audioTrack.dispose();audioTrack=null;}if(audioSource!=null){audioSource.dispose();audioSource=null;}}if(source!=null)source.dispose();if(texture!=null)texture.dispose();if(factory!=null)factory.dispose();if(egl!=null)egl.release();if(auth!=null&&id!=null)try{request("leave","POST",new JSONObject(),auth,id);}catch(Exception ignored){}}finally{if(wake!=null&&wake.isHeld())wake.release();audioActive=false;running=false;}});worker.shutdown();super.onDestroy();}
}
