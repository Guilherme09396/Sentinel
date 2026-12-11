package br.sentinel.camera;

public final class TrustedOriginTest {
    public static void main(String[] args){
        String base="https://sentinel.example.workers.dev";
        String[] allowed={base,base+"/",base+"/api/account",base+":443/", "https://SENTINEL.EXAMPLE.WORKERS.DEV/"};
        String[] blocked={null,"", "http://sentinel.example.workers.dev", "https://sentinel.example.workers.dev.evil.com/", "https://evil.com/?url="+base, "https://sentinel.example.workers.dev@evil.com/", "https://evil.com@sentinel.example.workers.dev/", base+":444/", "file:///data/local/tmp/test.html", "content://sentinel.example.workers.dev/", "javascript:alert(1)", "https://sentinel.example.workers.dev%2eevil.com/", "https://sentinel.example.workers.dev\\@evil.com/", "https://sentinel.example.workers.dev./"};
        for(String s:allowed)if(!TrustedOrigin.matches(base,s))throw new AssertionError("Blocked valid origin: "+s);
        for(String s:blocked)if(TrustedOrigin.matches(base,s))throw new AssertionError("Allowed invalid origin: "+s);
        System.out.println("TrustedOrigin: "+(allowed.length+blocked.length)+" cases passed");
    }
}
