package br.sentinel.camera;
public class AuthorizationLeaseTest {
 public static void main(String[] args){
  AuthorizationLease a=new AuthorizationLease(15000);
  if(a.valid(0))throw new AssertionError("must start denied");
  a.confirm(1000);
  if(!a.valid(1000)||!a.valid(15999)||a.valid(16000)||a.valid(999))throw new AssertionError("lease timing");
  a.confirm(17000);if(!a.valid(17001))throw new AssertionError("renewal");
  a.clear();if(a.valid(17002))throw new AssertionError("revocation");
  System.out.println("AuthorizationLease: 7 assertions passed");
 }
}
