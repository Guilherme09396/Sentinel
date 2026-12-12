package br.sentinel.camera;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.net.URI;
import java.net.URL;
import java.net.HttpURLConnection;
import java.io.OutputStream;
import android.app.AlertDialog;

public final class MainActivity extends Activity {
    private EditText pair, name;
    private Spinner quality, facing;
    private Switch microphone, vigia, replay;
    private TextView status, link;
    private Button start, stop, portal, revoke;
    private TextView pairingLabel;
    private boolean revoking=false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable(){public void run(){render();handler.postDelayed(this,1800);}};
    private static final int BG=0xff0a1118, PANEL=0xff172831, MINT=0xff8ce7c7, WHITE=0xfff0f5fa, MUTED=0xffa1b1c3;
    int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    GradientDrawable shape(int c){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(13));return d;}
    TextView label(String t,int size,int color){TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(color);return v;}
    void add(LinearLayout l,View v,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);l.addView(v,p);}
    Button button(String t,int color){Button b=new Button(this);b.setText(t);b.setAllCaps(false);b.setMinHeight(dp(52));b.setTextColor(color==MINT?BG:WHITE);b.setBackground(shape(color));return b;}
    EditText field(String hint,String value){EditText e=new EditText(this);e.setSingleLine();e.setTextColor(WHITE);e.setHintTextColor(MUTED);e.setHint(hint);e.setText(value);e.setPadding(dp(14),dp(12),dp(14),dp(12));e.setBackground(shape(PANEL));return e;}
    Spinner options(String... values){Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);s.setBackground(shape(PANEL));s.setMinimumHeight(dp(48));return s;}
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(22),dp(28),dp(22),dp(32));scroll.addView(root);setContentView(scroll);root.setOnApplyWindowInsetsListener((v,insets)->{v.setPadding(dp(22),dp(28)+insets.getSystemWindowInsetTop(),dp(22),dp(32)+insets.getSystemWindowInsetBottom());return insets;});root.requestApplyInsets();
        TextView brand=label("◈  SENTINEL / CAMERA",14,MINT);brand.setTypeface(null,Typeface.BOLD);add(root,brand,0);TextView title=label("Câmera deste aparelho",28,WHITE);title.setTypeface(null,Typeface.BOLD);add(root,title,18);add(root,label("MONITORAMENTO PRIVADO · 0.8.2",15,MUTED),8);
        status=label("Inativo",16,MINT);status.setPadding(dp(16),dp(18),dp(16),dp(18));status.setBackground(shape(PANEL));add(root,status,16);
        pairingLabel=label("Vínculo privado · código de uso único",13,MUTED);add(root,pairingLabel,20);pair=field("Ex.: ABCD-2345","");pair.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);pair.setSaveEnabled(false);pair.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);pair.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.AllCaps(),new android.text.InputFilter.LengthFilter(9)});add(root,pair,7);
        portal=button("Minhas câmeras / gerar código",PANEL);add(root,portal,8);portal.setOnClickListener(v->startActivity(new Intent(this,ViewerActivity.class)));
        add(root,label("Nome da câmera",13,MUTED),15);name=field("Ex.: Entrada",getPreferences(0).getString("name","Minha câmera"));name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});add(root,name,7);
        add(root,label("Qualidade",13,MUTED),15);quality=options("Eco · 480p / 15 fps","Equilibrada · 720p / 20 fps","Detalhe · 1080p / 24 fps");quality.setSelection(Math.max(0,Math.min(2,getPreferences(0).getInt("qualityProfile",0))));add(root,quality,7);add(root,label("Em espera, o sensor de vídeo é suspenso. Ao receber um espectador autorizado, a câmera volta automaticamente. Em calor elevado, a qualidade diminui.",12,MUTED),5);
        add(root,label("Câmera",13,MUTED),15);facing=options("Traseira","Frontal");add(root,facing,7);
        microphone=new Switch(this);microphone.setText("Capturar áudio ambiente");microphone.setTextColor(WHITE);microphone.setMinHeight(dp(48));microphone.setChecked(getPreferences(0).getBoolean("audioOptIn",false));add(root,microphone,18);add(root,label("Opcional · autorize o microfone apenas em ambientes onde a captura de áudio é permitida. O espectador ativa o som no painel.",12,MUTED),4);
        vigia=new Switch(this);vigia.setText("Permitir modo Vigia nesta câmera");vigia.setTextColor(WHITE);vigia.setMinHeight(dp(48));vigia.setChecked(false);add(root,vigia,15);add(root,label("Permite análise local de presença e atividade intensa, apenas quando o proprietário armar pelo painel. Não reconhece identidades nem confirma brigas. Consome mais energia enquanto armado.",12,MUTED),4);
        replay=new Switch(this);replay.setText("Replay · última hora");replay.setTextColor(WHITE);replay.setMinHeight(dp(48));replay.setChecked(false);add(root,replay,15);add(root,label("Grava vídeo sem áudio na RAM, por até 60 minutos. Somente o proprietário pode rever. Aumenta consumo de bateria; ao parar a câmera, todo o histórico é descartado.",12,MUTED),4);
        start=button("Ativar monitoramento",MINT);add(root,start,20);start.setOnClickListener(v->requestStart());
        link=label("Dispositivo ainda não vinculado",14,WHITE);link.setPadding(dp(16),dp(16),dp(16),dp(16));link.setBackground(shape(PANEL));add(root,link,16);
        stop=button("Encerrar câmera",0xff61333c);add(root,stop,8);stop.setOnClickListener(v->stopService(new Intent(this,CameraService.class)));
        revoke=button("Remover dispositivo",PANEL);add(root,revoke,8);revoke.setOnClickListener(v->revokeLink());
        add(root,label("Até 3 espectadores autorizados. Após ativar, bloqueie a tela; mantenha a notificação ativa. Encerrar o serviço interrompe a captura e preserva o vínculo. Monitore apenas ambientes autorizados.",13,MUTED),20);render();
    }
    String pairCode(){return pair.getText().toString().trim().replace("-", "").replace(" ", "").toUpperCase(java.util.Locale.ROOT);}
    void requestStart(){if(CameraService.running)return;if(!DeviceStore.linked(this,BuildConfig.SERVER_ORIGIN)&&!pairCode().matches("[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{8}")){Toast.makeText(this,"Informe o código de 8 caracteres do painel.",Toast.LENGTH_LONG).show();return;}
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.CAMERA},1);return;}if(microphone.isChecked()&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},3);return;}if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},2);return;}launch();}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)requestStart();else {if(r==3)microphone.setChecked(false);Toast.makeText(this,r==3?"Microfone não autorizado. Você pode iniciar somente com vídeo.":"Permissão necessária para monitoramento visível.",Toast.LENGTH_LONG).show();}}
    void launch(){String n=name.getText().toString().trim();getPreferences(0).edit().putString("name",n).putBoolean("audioOptIn",microphone.isChecked()).putInt("qualityProfile",quality.getSelectedItemPosition()).apply();int h=new int[]{480,720,1080}[quality.getSelectedItemPosition()];Intent i=new Intent(this,CameraService.class).putExtra("pair",pairCode()).putExtra("name",n).putExtra("height",h).putExtra("front",facing.getSelectedItemPosition()==1).putExtra("audio",microphone.isChecked()).putExtra("vigia",vigia.isChecked()).putExtra("replay",replay.isChecked());try{startForegroundService(i);start.setEnabled(false);}catch(Exception e){Toast.makeText(this,"Não foi possível iniciar o serviço.",Toast.LENGTH_LONG).show();}}
    void revokeLink(){if(CameraService.running||revoking)return;String base=BuildConfig.SERVER_ORIGIN;new AlertDialog.Builder(this).setTitle("Remover dispositivo?").setMessage("Todos os espectadores perderão o acesso. Um novo código será necessário.").setNegativeButton("Cancelar",null).setPositiveButton("Remover",(dialog,which)->{revoking=true;new Thread(()->{boolean ok=false;HttpURLConnection c=null;try{org.json.JSONObject stored=DeviceStore.read(this,base);if(stored!=null){c=(HttpURLConnection)new URL(base+"/api/revoke?id="+stored.getString("id")).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(6000);c.setReadTimeout(6000);c.setRequestMethod("POST");c.setRequestProperty("Authorization","Bearer "+stored.getString("owner"));c.setRequestProperty("Content-Type","application/json");c.setDoOutput(true);try(OutputStream out=c.getOutputStream()){out.write(new byte[]{123,125});}int code=c.getResponseCode();ok=code==200||code==404||code==403;}else ok=true;if(ok)DeviceStore.clear(this,base);}catch(Exception ignored){}finally{if(c!=null)c.disconnect();}final boolean result=ok;runOnUiThread(()->{revoking=false;Toast.makeText(this,result?"Dispositivo removido.":"Não foi possível remover. Confira a conexão.",Toast.LENGTH_LONG).show();render();});}).start();}).show();}
    void render(){boolean active=CameraService.running,linked=DeviceStore.linked(this,BuildConfig.SERVER_ORIGIN);status.setText(CameraService.status);link.setText(linked?"Vínculo permanente ativo · acessos gerenciados pelo painel":"Gere um código no painel para vincular este aparelho");pair.setVisibility(linked?View.GONE:View.VISIBLE);pairingLabel.setVisibility(linked?View.GONE:View.VISIBLE);if(linked&&pair.length()>0)pair.setText("");pair.setEnabled(!active);start.setEnabled(!active&&!revoking);revoke.setEnabled(linked&&!active&&!revoking);stop.setEnabled(active);name.setEnabled(!active);quality.setEnabled(!active);facing.setEnabled(!active);microphone.setEnabled(!active);vigia.setEnabled(!active);replay.setEnabled(!active);if(active){microphone.setChecked(CameraService.audioActive);vigia.setChecked(CameraService.vigiaOptIn);replay.setChecked(CameraService.replayOptIn);}}
    @Override protected void onResume(){super.onResume();handler.post(refresh);}@Override protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
}
