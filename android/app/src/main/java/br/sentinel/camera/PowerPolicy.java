package br.sentinel.camera;

/** Deterministic, bounded capture profiles. Android thermal levels: MODERATE=2, SEVERE=3. */
final class PowerPolicy {
    static final class Profile {
        private final int width,height,fps;
        Profile(int w,int h,int f){width=w;height=h;fps=f;}
        int width(){return width;} int height(){return height;} int fps(){return fps;}
    }
    // Caps video payload bitrate, not total wire traffic. WebRTC can select less.
    static int bitrate(int height,int viewers){
        int single=height>=1080?2200000:height>=720?1200000:600000;
        return Math.min(single,2400000/Math.max(1,Math.min(3,viewers)));
    }
    static Profile profile(int requested,int thermal,boolean wasReduced){
        int h=requested>=1080?1080:requested>=720?720:480;
        boolean hot=thermal>=3 || (wasReduced && thermal>=2);
        if(hot)h=480;
        int fps=hot?12:h==1080?24:h==720?20:15;
        return new Profile((h*16/9+1)&~1,h,fps);
    }
}
