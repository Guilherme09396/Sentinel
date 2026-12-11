package br.sentinel.camera;

import java.net.URI;

/** Exact HTTPS origin comparison. Never matches an arbitrary subdomain or URL prefix. */
final class TrustedOrigin {
    static boolean matches(String base,String candidate){
        if(base==null||candidate==null)return false;
        try {
            URI b=new URI(base),u=new URI(candidate);
            return "https".equalsIgnoreCase(b.getScheme())&&"https".equalsIgnoreCase(u.getScheme())
                &&b.getHost()!=null&&u.getHost()!=null&&b.getHost().equalsIgnoreCase(u.getHost())
                &&b.getRawUserInfo()==null&&u.getRawUserInfo()==null&&port(b)==port(u);
        }catch(Exception e){return false;}
    }
    private static int port(URI uri){return uri.getPort()==-1?443:uri.getPort();}
}
