package br.sentinel.camera;
import org.webrtc.VideoFrame;
/** Detach a bounded analysis frame from the camera-owned texture before returning. */
final class AuxiliaryFrame {
    static VideoFrame copy(VideoFrame source,int rotation,int maxSide){
        VideoFrame.Buffer b=source.getBuffer();int w=b.getWidth(),h=b.getHeight();
        double scale=Math.min(1d,(double)maxSide/Math.max(w,h));
        int dw=Math.max(2,((int)(w*scale))&~1),dh=Math.max(2,((int)(h*scale))&~1);
        VideoFrame.Buffer small=b.cropAndScale(0,0,w,h,dw,dh);
        try{VideoFrame.I420Buffer cpu=small.toI420();if(cpu==null)throw new IllegalStateException("I420 unavailable");return new VideoFrame(cpu,rotation,source.getTimestampNs());}finally{small.release();}
    }
}
