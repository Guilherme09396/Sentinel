package br.sentinel.camera;

import java.util.*;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/** Bounded RAM-only video history. All access synchronized; expiry is based on elapsed time. */
final class ReplayBuffer {
    static final long HOUR=3600000, LIMIT=192L*1024*1024;
    static final int MAX_CLIP=2*1024*1024;
    static final class Clip { final long id,start,end,elapsed; final byte[] data;
        Clip(long id,long start,long end,long elapsed,byte[] data){this.id=id;this.start=start;this.end=end;this.elapsed=elapsed;this.data=data;}}
    private final long limit;
    ReplayBuffer(){this(Math.min(LIMIT,Math.max(16L*1024*1024,Runtime.getRuntime().maxMemory()/3)));}
    ReplayBuffer(long limit){this.limit=Math.min(LIMIT,Math.max(1,limit));}
    private final ArrayDeque<Clip> clips=new ArrayDeque<>(); private long bytes,seq;
    synchronized void prune(long now){while(!clips.isEmpty()&&(now-clips.peek().elapsed>=HOUR||bytes>limit)){Clip c=clips.remove();bytes-=c.data.length;Arrays.fill(c.data,(byte)0);}}
    synchronized void add(long start,long end,long elapsed,byte[] data,long now){if(data.length==0||data.length>MAX_CLIP||now-elapsed>=HOUR||end<=start||end-start>25000){Arrays.fill(data,(byte)0);return;}clips.add(new Clip(++seq,start,end,elapsed,data));bytes+=data.length;prune(now);}
    synchronized List<Clip> list(long now){prune(now);return new ArrayList<>(clips);}
    synchronized Clip get(long id,long now){prune(now);for(Clip c:clips)if(c.id==id)return c;return null;}
    synchronized byte[] chunk(long id,int offset,int size,long now){Clip c=get(id,now);if(c==null||offset<0||offset>=c.data.length)return null;return Arrays.copyOfRange(c.data,offset,Math.min(c.data.length,offset+size));}
    synchronized void clear(){for(Clip c:clips)Arrays.fill(c.data,(byte)0);clips.clear();bytes=0;}
    /** Small standalone WebM segment, VP8, one cluster and a keyframe at the start. */
    static final class Webm {
        private final byte[] blocks=new byte[MAX_CLIP-1024]; private int used; private int last=-1; final int width,height;
        Webm(int w,int h){width=w;height=h;}
        boolean append(byte[] encoded,int ms,boolean key){if(ms<0||ms>25000||ms<last||used==0&&!key)return false;byte[] head=concat(id(0xa3),size(encoded.length+4),new byte[]{(byte)0x81,(byte)(ms>>8),(byte)ms,(byte)(key?0x80:0)});if(used+head.length+encoded.length>blocks.length)return false;System.arraycopy(head,0,blocks,used,head.length);used+=head.length;System.arraycopy(encoded,0,blocks,used,encoded.length);used+=encoded.length;last=ms;return true;}
        byte[] finish(){if(used==0)return new byte[0];byte[] ebml=el(0x1a45dfa3,concat(num(0x4286,1),num(0x42f7,1),num(0x42f2,4),num(0x42f3,8),str(0x4282,"webm"),num(0x4287,2),num(0x4285,2)));byte[] info=el(0x1549a966,concat(num(0x2ad7b1,1000000),str(0x4d80,"Sentinel"),str(0x5741,"Sentinel"),el(0x4489,ByteBuffer.allocate(8).putDouble(last+125).array())));byte[] tracks=el(0x1654ae6b,el(0xae,concat(num(0xd7,1),num(0x73c5,1),num(0x83,1),str(0x86,"V_VP8"),el(0xe0,concat(num(0xb0,width),num(0xba,height))))));byte[] time=num(0xe7,0);byte[] ch=concat(id(0x1f43b675),size(time.length+used),time);byte[] prefix=concat(ebml,id(0x18538067),size(info.length+tracks.length+ch.length+used),info,tracks,ch);byte[] result=Arrays.copyOf(prefix,prefix.length+used);System.arraycopy(blocks,0,result,prefix.length,used);clear();return result;}
        void clear(){Arrays.fill(blocks,0,used,(byte)0);used=0;last=-1;}
        private static byte[] id(long x){int n=1;while((x>>>(8*n))!=0&&n<4)n++;byte[] b=new byte[n];for(int i=n-1;i>=0;i--){b[i]=(byte)x;x>>>=8;}return b;}
        private static byte[] size(int x){int n=1;while(x>=((1L<<(7*n))-1))n++;byte[] b=new byte[n];for(int i=n-1;i>=0;i--){b[i]=(byte)x;x>>>=8;}b[0]|=(byte)(1<<(8-n));return b;}
        private static byte[] concat(byte[]... all){ByteArrayOutputStream b=new ByteArrayOutputStream();for(byte[] a:all)b.write(a,0,a.length);return b.toByteArray();}
        private static byte[] el(long id,byte[] b){return concat(id(id),size(b.length),b);}
        private static byte[] num(long id,int n){return el(id,id(n));}
        private static byte[] str(long id,String s){return el(id,s.getBytes(StandardCharsets.US_ASCII));}
    }
}
