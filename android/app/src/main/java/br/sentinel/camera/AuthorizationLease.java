package br.sentinel.camera;

/** Uses elapsed realtime, not wall clock. Caller serializes access. */
final class AuthorizationLease {
    private final long duration;
    private long lastRequest = -1;
    AuthorizationLease(long duration){this.duration=duration;}
    void confirm(long started){lastRequest=started;}
    void clear(){lastRequest=-1;}
    boolean valid(long now){return lastRequest>=0 && now>=lastRequest && now-lastRequest<duration;}
}
