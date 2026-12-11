package br.sentinel.camera;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

/** Native role chooser; the existing camera activity keeps its private device store. */
public final class HomeActivity extends Activity {
    private static final int BG=0xff0a1118, MINT=0xff8ce7c7, WHITE=0xfff1f5f9, MUTED=0xffa8bac8;
    private TextView deviceStatus;
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(null,Typeface.BOLD);return v;}
    void add(LinearLayout box,View v,int margin){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(margin);box.addView(v,p);}
    GradientDrawable shape(int color,int line){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(22));d.setStroke(dp(1),line);return d;}
    void role(LinearLayout root,String index,String title,String description,String action,int color,int border,Class<?> target){
        LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(20),dp(18),dp(20),dp(18));card.setBackground(shape(color,border));
        add(card,text(index,12,MINT,true),0);add(card,text(title,25,WHITE,true),12);add(card,text(description,15,MUTED,false),8);
        Button open=new Button(this);open.setText(action+"  →");open.setAllCaps(false);open.setTextColor(BG);open.setBackground(shape(MINT,MINT));open.setMinHeight(dp(48));open.setOnClickListener(v->startActivity(new Intent(this,target)));card.setClickable(true);card.setOnClickListener(v->open.performClick());add(card,open,20);add(root,card,16);
    }
    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(24),dp(20),dp(24),dp(24));scroll.addView(root);setContentView(scroll);
        root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(dp(24),dp(20)+i.getSystemWindowInsetTop(),dp(24),dp(24)+i.getSystemWindowInsetBottom());return i;});root.requestApplyInsets();
        add(root,text("◈  SENTINEL",16,MINT,true),0);add(root,text("Sua central de\nsegurança.",32,WHITE,true),20);add(root,text("Escolha como usar este aparelho. Seus vínculos ficam salvos na conta.",15,MUTED,false),8);
        deviceStatus=text("",13,MINT,true);add(root,deviceStatus,20);
        role(root,"01  /  CENTRAL AO VIVO","Usar como espectador","Veja seus ambientes, personalize a grade e gerencie os acessos.","Abrir central",0xff142b27,0xff31584a,ViewerActivity.class);
        role(root,"02  /  DISPOSITIVO","Usar como câmera","Transforme este aparelho em uma câmera vinculada, inclusive com tela bloqueada.","Configurar câmera",0xff172633,0xff31495d,MainActivity.class);
        add(root,text("Acesso autenticado · Vídeo criptografado\nSomente ambientes autorizados · v0.7.4.2 Fast Connect",12,MUTED,false),24);
    }
    @Override public void onResume(){super.onResume();deviceStatus.setText(CameraService.running?"●  Câmera deste aparelho em funcionamento":DeviceStore.linked(this,BuildConfig.SERVER_ORIGIN)?"◈  Este aparelho está vinculado":"○  Nenhuma câmera nativa vinculada");}
}
