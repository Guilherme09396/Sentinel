package br.sentinel.camera;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
public final class ReplayBufferTest {
 public static void main(String[] args)throws Exception {
  ReplayBuffer tiny=new ReplayBuffer(4);byte[] old={1,2,3};tiny.add(1000,2000,1000,old,2000);tiny.add(2000,3000,2000,new byte[]{4,5,6},3000);if(tiny.list(3000).size()!=1||!Arrays.equals(old,new byte[3]))throw new AssertionError("RAM cap");ReplayBuffer ring=new ReplayBuffer();byte[] a={1,2,3};ring.add(1000,21000,1000,a,21000);if(ring.list(21000).size()!=1)throw new AssertionError("missing clip");if(!Arrays.equals(ring.chunk(1,1,2,21000),new byte[]{2,3}))throw new AssertionError("chunk");ring.prune(3601000);if(!ring.list(3601000).isEmpty()||!Arrays.equals(a,new byte[3]))throw new AssertionError("expiry");byte[] b={4,5};ring.add(5000,25000,5000,b,25000);ring.clear();if(!Arrays.equals(b,new byte[2])||ring.get(2,25000)!=null)throw new AssertionError("clear");ReplayBuffer.Webm mux=new ReplayBuffer.Webm(320,240);if(mux.append(new byte[]{1},0,false))throw new AssertionError("first frame must be key");
  if(args.length==2){byte[] ivf=Files.readAllBytes(Path.of(args[0]));ByteBuffer in=ByteBuffer.wrap(ivf).order(ByteOrder.LITTLE_ENDIAN);in.position(32);int frames=0;while(in.remaining()>=12){int len=in.getInt();long pts=in.getLong();byte[] packet=new byte[len];in.get(packet);if(!mux.append(packet,(int)(pts*125),(packet[0]&1)==0))throw new AssertionError("mux frame");frames++;}byte[] out=mux.finish();Files.write(Path.of(args[1]),out);System.out.println("WebM mux: "+frames+" VP8 frames");}
  System.out.println("Replay buffer: clipping, expiry, wiping and keyframe checks OK");
 }
}
