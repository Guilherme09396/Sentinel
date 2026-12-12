package br.sentinel.camera;
public class PowerPolicyTest {
    static void eq(int actual,int expected){if(actual!=expected)throw new AssertionError(actual+" != "+expected);}
    public static void main(String[] args){
        eq(PowerPolicy.profile(480,0,false).fps(),15);
        eq(PowerPolicy.profile(720,0,false).fps(),20);
        eq(PowerPolicy.profile(1080,0,false).fps(),24);
        eq(PowerPolicy.profile(1080,3,false).height(),480);
        eq(PowerPolicy.profile(480,3,false).fps(),12);
        eq(PowerPolicy.profile(1080,2,true).fps(),12);
        eq(PowerPolicy.profile(1080,1,true).height(),1080);
        eq(PowerPolicy.profile(-1,0,false).height(),480);
        eq(PowerPolicy.profile(1080,0,false).width()%2,0);
        eq(PowerPolicy.bitrate(480,1),900000);
        eq(PowerPolicy.bitrate(1080,1),2800000);
        eq(PowerPolicy.bitrate(1080,3),1200000);
        eq(PowerPolicy.bitrate(720,2),1800000);
        System.out.println("PowerPolicy: 13 assertions passed");
    }
}
