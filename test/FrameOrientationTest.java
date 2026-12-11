package br.sentinel.camera;
/** Standalone JVM test; no Android SDK needed for orientation arithmetic. */
public class FrameOrientationTest {
    private static void eq(int actual,int expected){if(actual!=expected)throw new AssertionError(actual+" != "+expected);}
    public static void main(String[] args){
        for(int d=0;d<360;d+=90){
            eq(FrameOrientation.rotation(90,d,false,0),(90+d)%360);
            eq(FrameOrientation.rotation(270,d,true,0),(270-d+360)%360);
        }
        eq(FrameOrientation.rotation(-1,90,false,180),180);
        eq(FrameOrientation.rotation(90,-1,false,270),270);
        eq(FrameOrientation.stableQuadrant(-1,359),0);
        eq(FrameOrientation.stableQuadrant(0,49),0);
        eq(FrameOrientation.stableQuadrant(0,55),90);
        eq(FrameOrientation.stableQuadrant(90,41),90);
        eq(FrameOrientation.stableQuadrant(90,34),0);
        eq(FrameOrientation.stableQuadrant(0,305),270);
        eq(FrameOrientation.stableQuadrant(270,359),0);
        eq(FrameOrientation.stableQuadrant(90,-1),90);
        System.out.println("Orientation arithmetic and hysteresis OK");
    }
}
