package br.sentinel.camera;

import android.media.*;
import android.os.*;
import org.webrtc.VideoFrame;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Opt-in native Replay: video only; no files, no network uploads. */
final class NativeReplay {
    final ReplayBuffer ring=new ReplayBuffer();
    private final ExecutorService encoder=Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy=new AtomicBoolean();
    private final long wallOffset=System.currentTimeMillis()-SystemClock.elapsedRealtime();
    private volatile long lease=-1; private volatile boolean closed,paused=true,failed; private volatile long generation;
    private long lastFrame,clipStart=-1; private MediaCodec codec; private ReplayBuffer.Webm clip;
    private static final int W=640,H=360,FPS=10;
    private volatile boolean live;
    void setLive(boolean value){live=value;}
    boolean allowed(){long now=SystemClock.elapsedRealtime();return !closed&&!paused&&!failed&&lease>=0&&now-lease<15000;}
    boolean failed(){return failed;}
    long wallNow(){return wallOffset+SystemClock.elapsedRealtime();}
    void authorize(long request,boolean thermal){if(closed)return;if(thermal||SystemClock.elapsedRealtime()-request>=15000){suspend();return;}lease=request;paused=false;}
    synchronized void suspend(){if(paused)return;paused=true;lease=-1;generation++;ring.clear();try{encoder.execute(this::reset);}catch(RejectedExecutionException ignored){}}
    void tick(){ring.prune(SystemClock.elapsedRealtime());if(!allowed())suspend();}
    void frame(VideoFrame frame,int rotation){long now=SystemClock.elapsedRealtime();if(!allowed()||now-lastFrame<1000/(live?8:FPS)||!busy.compareAndSet(false,true))return;lastFrame=now;long gen=generation;VideoFrame sample;try{sample=AuxiliaryFrame.copy(frame,rotation,640);}catch(RuntimeException|LinkageError e){busy.set(false);return;}try{encoder.execute(()->{try{if(allowed()&&generation==gen)encode(sample,rotation,now,gen);}catch(Exception|LinkageError e){failed=true;ring.clear();reset();}finally{sample.release();busy.set(false);}});}catch(RejectedExecutionException e){sample.release();busy.set(false);}}
    private void start() throws Exception {MediaFormat f=MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_VP8,W,H);f.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);f.setInteger(MediaFormat.KEY_BIT_RATE,400000);f.setInteger(MediaFormat.KEY_FRAME_RATE,FPS);f.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,2);codec=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_VP8);codec.configure(f,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);codec.start();}
    private void encode(VideoFrame frame,int rotation,long now,long gen)throws Exception{if(codec==null)start();drain(gen);if(clipStart>=0&&now-clipStart>=25000){reset();start();}int index=codec.dequeueInputBuffer(0);if(index<0)return;VideoFrame.I420Buffer b=frame.getBuffer().toI420();if(b==null)throw new IllegalStateException();try{android.media.Image image=codec.getInputImage(index);if(image==null)throw new IllegalStateException("YUV encoder unavailable");android.media.Image.Plane[] planes=image.getPlanes();int r=((rotation%360)+360)%360;fill(planes[0],b.getDataY(),b.getStrideY(),b.getWidth(),b.getHeight(),W,H,r,16);fill(planes[1],b.getDataU(),b.getStrideU(),(b.getWidth()+1)/2,(b.getHeight()+1)/2,W/2,H/2,r,128);fill(planes[2],b.getDataV(),b.getStrideV(),(b.getWidth()+1)/2,(b.getHeight()+1)/2,W/2,H/2,r,128);codec.queueInputBuffer(index,0,W*H*3/2,now*1000,0);}finally{b.release();}drain(gen);}
    private static void fill(android.media.Image.Plane p,ByteBuffer src,int stride,int sw,int sh,int dw,int dh,int r,int bg){ByteBuffer out=p.getBuffer();int rw=r==90||r==270?sh:sw,rh=r==90||r==270?sw:sh;double factor=Math.min((double)dw/rw,(double)dh/rh);int fw=Math.max(1,(int)(rw*factor)),fh=Math.max(1,(int)(rh*factor)),ox=(dw-fw)/2,oy=(dh-fh)/2;int sb=src.position(),ob=out.position();if(r==0&&sw==dw&&sh==dh&&p.getPixelStride()==1){ByteBuffer row=src.duplicate();ByteBuffer dest=out.duplicate();for(int y=0;y<dh;y++){row.limit(src.limit());row.position(sb+y*stride);row.limit(sb+y*stride+dw);dest.position(ob+y*p.getRowStride());dest.put(row);}return;}for(int y=0;y<dh;y++)for(int x=0;x<dw;x++){int v=bg;if(x>=ox&&x<ox+fw&&y>=oy&&y<oy+fh){int a=(x-ox)*rw/fw,c=(y-oy)*rh/fh,sx=a,sy=c;if(r==90){sx=c;sy=sh-1-a;}else if(r==180){sx=sw-1-a;sy=sh-1-c;}else if(r==270){sx=sw-1-c;sy=a;}v=src.get(sb+sy*stride+sx)&255;}out.put(ob+y*p.getRowStride()+x*p.getPixelStride(),(byte)v);}}
    private void drain(long gen){MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();for(int j=0;j<12;j++){int i=codec.dequeueOutputBuffer(info,0);if(i==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED)continue;if(i<0)break;try{if(info.size<=0||(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)!=0)continue;ByteBuffer b=codec.getOutputBuffer(i);if(b==null||info.size>ReplayBuffer.MAX_CLIP)continue;byte[] data=new byte[info.size];b.position(info.offset);b.limit(info.offset+info.size);b.get(data);try{if(!allowed()||generation!=gen)continue;long t=info.presentationTimeUs/1000;boolean key=(info.flags&MediaCodec.BUFFER_FLAG_KEY_FRAME)!=0;if(key&&(clip==null||t-clipStart>=19000)){if(clip!=null){byte[] done=clip.finish();synchronized(this){if(allowed()&&generation==gen)ring.add(wallOffset+clipStart,wallOffset+t,clipStart,done,SystemClock.elapsedRealtime());else Arrays.fill(done,(byte)0);}}clip=new ReplayBuffer.Webm(W,H);clipStart=t;}if(clip!=null&&!clip.append(data,(int)(t-clipStart),key)){clip.clear();clip=null;clipStart=-1;}}finally{Arrays.fill(data,(byte)0);}}finally{codec.releaseOutputBuffer(i,false);}}}
    private void reset(){if(clip!=null){clip.clear();clip=null;}clipStart=-1;if(codec!=null){try{codec.stop();}catch(Exception ignored){}try{codec.release();}catch(Exception ignored){}codec=null;}}
    synchronized void close(){if(closed)return;closed=true;paused=true;generation++;ring.clear();try{encoder.execute(this::reset);}catch(RejectedExecutionException ignored){}encoder.shutdown();}
}
