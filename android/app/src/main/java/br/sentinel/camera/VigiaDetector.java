package br.sentinel.camera;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.os.SystemClock;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector;
import org.webrtc.VideoFrame;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/** Inference stays on this device; only an integer count leaves this class. */
final class VigiaDetector {
    static final class Report {
        final String epoch,state; final int count; final long at; final Boolean motion;
        Report(String e,String s,int c){this(e,s,c,null);} Report(String e,String s,int c,Boolean m){epoch=e;state=s;count=c;motion=m;at=SystemClock.elapsedRealtime();}
    }
    private final Context context;
    private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy=new AtomicBoolean();
    private final AtomicReference<Report> latest=new AtomicReference<>();
    private volatile String epoch;
    private volatile long leaseUntil;
    private volatile boolean closed;
    private volatile long lastSample; private volatile boolean motionEnabled; private String sampledEpoch; private int[] previous;
    private ObjectDetector detector; // executor thread only
    VigiaDetector(Context context){this.context=context.getApplicationContext();}
    void setCommand(String next,long requestStarted,boolean motion){motionEnabled=motion;if(closed)return;if(next==null){disarm();return;}if(!next.equals(epoch)){latest.set(null);lastSample=0;}leaseUntil=requestStarted+15000;epoch=next;}
    boolean armed(){return !closed&&epoch!=null&&SystemClock.elapsedRealtime()<leaseUntil;}
    void disarm(){String old=epoch;epoch=null;leaseUntil=0;latest.set(null);if(old!=null&&!closed)try{executor.execute(this::releaseDetector);}catch(RejectedExecutionException ignored){}}
    private void releaseDetector(){previous=null;sampledEpoch=null;if(detector!=null){try{detector.close();}catch(RuntimeException ignored){}detector=null;}}
    Report take(){Report r=latest.getAndSet(null);return r!=null&&armed()&&r.epoch.equals(epoch)&&SystemClock.elapsedRealtime()-r.at<10000?r:null;}
    void thermal(){String e=epoch;if(armed()&&e!=null)latest.set(new Report(e,"thermal",0));}
    void frame(VideoFrame frame,int rotation){
        long now=SystemClock.elapsedRealtime();String e=epoch;
        if(!armed()||e==null||now-lastSample<4000||!busy.compareAndSet(false,true))return;
        lastSample=now;final VideoFrame sample;try{sample=AuxiliaryFrame.copy(frame,rotation,416);}catch(RuntimeException|LinkageError ex){busy.set(false);if(armed()&&e.equals(epoch))latest.set(new Report(e,"error",0));return;}
        try{executor.execute(()->{Bitmap input=null;
            try{if(!armed()||!e.equals(epoch))return;input=smallBitmap(sample,rotation);
                if(detector==null)detector=ObjectDetector.createFromOptions(context,ObjectDetector.ObjectDetectorOptions.builder().setBaseOptions(BaseOptions.builder().setModelAssetPath("vigia-person.tflite").build()).setCategoryAllowlist(Collections.singletonList("person")).setScoreThreshold(.50f).setMaxResults(30).build());
                MPImage image=new BitmapImageBuilder(input).build();int count;
                try{count=detector.detect(image).detections().size();}finally{image.close();}
                if(!e.equals(sampledEpoch)){previous=null;sampledEpoch=e;}
                int[] grid=lumaGrid(input);boolean useMotion=motionEnabled;VigiaActivitySignal.Result signal=VigiaActivitySignal.assess(grid,useMotion?previous:null,count);previous=useMotion&&!signal.uncertain?grid:null;
                if(armed()&&e.equals(epoch))latest.set(signal.uncertain?new Report(e,"uncertain",0):new Report(e,"ok",Math.min(30,count),useMotion?signal.motion:null));
            }catch(Exception|LinkageError ex){if(armed()&&e.equals(epoch))latest.set(new Report(e,"error",0));releaseDetector();}
            finally{if(input!=null)input.recycle();sample.release();busy.set(false);}
        });}catch(Exception|LinkageError ex){sample.release();busy.set(false);if(armed()&&e.equals(epoch))latest.set(new Report(e,"error",0));}
    }
    private static int[] lumaGrid(Bitmap b){int[] out=new int[32*24];for(int y=0;y<24;y++)for(int x=0;x<32;x++){int p=b.getPixel(Math.min(b.getWidth()-1,(int)((x+.5)*b.getWidth()/32)),Math.min(b.getHeight()-1,(int)((y+.5)*b.getHeight()/24)));out[y*32+x]=(int)Math.round(.299*((p>>16)&255)+.587*((p>>8)&255)+.114*(p&255));}return out;}
    private static int clamp(int n){return Math.max(0,Math.min(255,n));}
    private static Bitmap smallBitmap(VideoFrame frame,int rotation){
        VideoFrame.I420Buffer b=frame.getBuffer().toI420();if(b==null)throw new IllegalStateException("I420 unavailable");
        try{int sw=b.getWidth(),sh=b.getHeight();float scale=Math.min(1f,416f/Math.max(sw,sh));int w=Math.max(1,Math.round(sw*scale)),h=Math.max(1,Math.round(sh*scale));int[] rgb=new int[w*h];ByteBuffer y=b.getDataY(),u=b.getDataU(),v=b.getDataV();
            for(int j=0;j<h;j++){int sy=j*sh/h;for(int i=0;i<w;i++){int sx=i*sw/w;int yy=Math.max(0,(y.get(sy*b.getStrideY()+sx)&255)-16),uu=(u.get((sy/2)*b.getStrideU()+sx/2)&255)-128,vv=(v.get((sy/2)*b.getStrideV()+sx/2)&255)-128;rgb[j*w+i]=0xff000000|(clamp((298*yy+409*vv+128)>>8)<<16)|(clamp((298*yy-100*uu-208*vv+128)>>8)<<8)|clamp((298*yy+516*uu+128)>>8);}}
            Bitmap raw=Bitmap.createBitmap(rgb,w,h,Bitmap.Config.ARGB_8888);if(rotation%360==0)return raw;Matrix m=new Matrix();m.postRotate(rotation);Bitmap corrected=Bitmap.createBitmap(raw,0,0,w,h,m,true);if(corrected!=raw)raw.recycle();return corrected;
        }finally{b.release();}
    }
    void close(){closed=true;epoch=null;latest.set(null);try{executor.execute(this::releaseDetector);}catch(RejectedExecutionException ignored){}executor.shutdown();}
}
