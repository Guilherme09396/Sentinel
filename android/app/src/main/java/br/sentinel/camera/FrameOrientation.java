package br.sentinel.camera;

/** Physical orientation is clockwise (OrientationEventListener); WebRTC uses display rotation with the opposite sign. */
final class FrameOrientation {
    private FrameOrientation() {}
    static int stableQuadrant(int previous,int degrees){
        if(degrees<0||degrees>=360)return previous;
        if(previous>=0){int distance=Math.abs(degrees-previous);distance=Math.min(distance,360-distance);if(distance<55)return previous;}
        return ((degrees+45)/90*90)%360;
    }
    static int rotation(int sensor,int physical,boolean front,int fallback){
        if(sensor<0||sensor%90!=0||physical<0||physical%90!=0)return fallback;
        return (sensor+(front?-physical:physical)+360)%360;
    }
}
