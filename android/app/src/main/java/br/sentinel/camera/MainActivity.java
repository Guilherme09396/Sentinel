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
    private EditText server, name;
    private Spinner quality, facing;
    private TextView status, link;
    private Button start, stop, share, copy, revoke;
    private boolean revoking=false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable(){public void run(){render();handler.postDelayed(this,800);}};
    private static final int BG=0xff0b1017, PANEL=0xff182532, MINT=0xff72e4c3, WHITE=0xfff0f5fa, MUTED=0xffa1b1c3;
    int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    GradientDrawable shape(int c){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(13));return d;}
    TextView label(String t,int size,int color){TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(color);return v;}
    void add(LinearLayout l,View v,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);l.addView(v,p);}
    Button button(String t,int color){Button b=new Button(this);b.setText(t);b.setAllCaps(false);b.setMinHeight(dp(52));b.setTextColor(color==MINT?BG:WHITE);b.setBackground(shape(color));return b;}
    EditText field(String hint,String value){EditText e=new EditText(this);e.setSingleLine();e.setTextColor(WHITE);e.setHintTextColor(MUTED);e.setHint(hint);e.setText(value);e.setPadding(dp(14),dp(12),dp(14),dp(12));e.setBackground(shape(PANEL));return e;}
    Spinner options(String... values){Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);s.setBackground(shape(PANEL));s.setMinimumHeight(dp(48));return s;}
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(22),dp(28),dp(22),dp(32));scroll.addView(root);setContentView(scroll);root.setOnApplyWindowInsetsListener((v,insets)->{v.setPadding(dp(22),dp(28)+insets.getSystemWindowInsetTop(),dp(22),dp(32)+insets.getSystemWindowInsetBottom());return insets;});root.requestApplyInsets();
        TextView brand=label("◈  SENTINEL / CAMERA",14,MINT);brand.setTypeface(null,Typeface.BOLD);add(root,brand,0);TextView title=label("Seu espaço.\nSempre à vista.",32,WHITE);title.setTypeface(null,Typeface.BOLD);add(root,title,18);add(root,label("Modo câmera Android · v0.5.1",15,MUTED),8);
        status=label("Inativo",16,MINT);status.setPadding(dp(16),dp(18),dp(16),dp(18));status.setBackground(shape(PANEL));add(root,status,22);
        add(root,label("Endereço HTTPS do servidor",13,MUTED),22);server=field("https://sentinel.seu-subdominio.workers.dev",getPreferences(0).getString("server",""));server.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);add(root,server,7);
        add(root,label("Nome da câmera",13,MUTED),15);name=field("Ex.: Entrada",getPreferences(0).getString("name","Minha câmera"));name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});add(root,name,7);
        add(root,label("Qualidade",13,MUTED),15);quality=options("HD 720p","Econômica 480p · teste","Full HD 1080p");add(root,quality,7);
        add(root,label("Câmera",13,MUTED),15);facing=options("Traseira","Frontal");add(root,facing,7);
        start=button("Ativar monitoramento",MINT);add(root,start,20);start.setOnClickListener(v->requestStart());
        link=label("Nenhum convite ativo",13,WHITE);link.setTextIsSelectable(true);link.setPadding(dp(14),dp(14),dp(14),dp(14));link.setBackground(shape(PANEL));add(root,link,16);
        copy=button("Copiar convite privado",PANEL);add(root,copy,8);copy.setOnClickListener(v->{if(!CameraService.invite.isEmpty()){((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Convite Sentinel",CameraService.invite));Toast.makeText(this,"Convite copiado",Toast.LENGTH_SHORT).show();}});
        share=button("Compartilhar convite",PANEL);add(root,share,8);share.setOnClickListener(v->{if(!CameraService.invite.isEmpty())try{startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,CameraService.invite),"Compartilhar acesso privado"));}catch(android.content.ActivityNotFoundException e){Toast.makeText(this,"Use Copiar convite privado.",Toast.LENGTH_LONG).show();}});
        stop=button("Encerrar câmera",0xff61333c);add(root,stop,8);stop.setOnClickListener(v->stopService(new Intent(this,CameraService.class)));
        revoke=button("Excluir vínculo permanente",PANEL);add(root,revoke,8);revoke.setOnClickListener(v->revokeLink());
        add(root,label("Para o primeiro teste, selecione 480p. A versão de diagnóstico usa codificação de vídeo por software. Após ativar, você pode bloquear a tela. A notificação de monitoramento permanece visível. Fechar o app pelos recentes ou encerrar o serviço interrompe a captura, mas preserva o vínculo. Esta versão Android transmite vídeo sem áudio. Informe as pessoas no ambiente e monitore apenas locais autorizados.",13,MUTED),20);render();
    }
    void requestStart(){if(CameraService.running)return;try{URI u=new URI(server.getText().toString().trim());if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null||!(u.getPath().isEmpty()||u.getPath().equals("/")))throw new Exception();}catch(Exception e){Toast.makeText(this,"Informe a origem HTTPS do servidor, sem caminho.",Toast.LENGTH_LONG).show();return;}
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.CAMERA},1);return;}if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},2);return;}launch();}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)requestStart();else Toast.makeText(this,"Permissão necessária para monitoramento visível.",Toast.LENGTH_LONG).show();}
    void launch(){String url=server.getText().toString().trim().replaceAll("/+$","");String n=name.getText().toString().trim();getPreferences(0).edit().putString("server",url).putString("name",n).apply();int h=new int[]{720,480,1080}[quality.getSelectedItemPosition()];Intent i=new Intent(this,CameraService.class).putExtra("server",url).putExtra("name",n).putExtra("height",h).putExtra("front",facing.getSelectedItemPosition()==1);try{startForegroundService(i);start.setEnabled(false);}catch(Exception e){Toast.makeText(this,"Não foi possível iniciar o serviço.",Toast.LENGTH_LONG).show();}}
    void revokeLink(){if(CameraService.running||revoking)return;String base=server.getText().toString().trim().replaceAll("/+$","");SharedPreferences prefs=getSharedPreferences("sentinel_links",MODE_PRIVATE);String id=prefs.getString(base+".id",null),owner=prefs.getString(base+".owner",null);if(id==null||owner==null){Toast.makeText(this,"Não há vínculo salvo neste endereço.",Toast.LENGTH_SHORT).show();return;}
        new AlertDialog.Builder(this).setTitle("Excluir vínculo?").setMessage("Todos os monitores perderão acesso à câmera cadastrada.").setNegativeButton("Cancelar",null).setPositiveButton("Excluir",(dialog,which)->{revoking=true;new Thread(()->{boolean ok=false;HttpURLConnection c=null;try{URI u=new URI(base);if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null)throw new Exception();c=(HttpURLConnection)new URL(base+"/api/revoke?id="+id).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(6000);c.setReadTimeout(6000);c.setRequestMethod("POST");c.setRequestProperty("Authorization","Bearer "+owner);c.setRequestProperty("Content-Type","application/json");c.setDoOutput(true);try(OutputStream out=c.getOutputStream()){out.write(new byte[]{123,125});}int code=c.getResponseCode();ok=code==200||code==404||code==403;if(ok)prefs.edit().remove(base+".id").remove(base+".owner").commit();}catch(Exception ignored){}finally{if(c!=null)c.disconnect();}final boolean result=ok;runOnUiThread(()->{revoking=false;Toast.makeText(this,result?"Vínculo removido.":"Não foi possível excluir. Confira a conexão.",Toast.LENGTH_LONG).show();render();});}).start();}).show();}
    void render(){boolean active=CameraService.running;status.setText(CameraService.status);link.setText(CameraService.invite.isEmpty()?"Nenhum convite ativo":CameraService.invite);start.setEnabled(!active&&!revoking);revoke.setEnabled(!active&&!revoking);stop.setEnabled(active);share.setEnabled(active&&!CameraService.invite.isEmpty());copy.setEnabled(active&&!CameraService.invite.isEmpty());server.setEnabled(!active);name.setEnabled(!active);quality.setEnabled(!active);facing.setEnabled(!active);}
    @Override protected void onResume(){super.onResume();handler.post(refresh);}@Override protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
}
