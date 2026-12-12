package br.sentinel.camera;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.graphics.Color;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.ByteArrayInputStream;
import java.util.Collections;

/** First-party, viewer-only WebView. No native JavaScript interface or file access. */
public final class ViewerActivity extends Activity {
    private static final int BG=0xff0a1118, MINT=0xff8ce7c7;
    private WebView web;
    private FrameLayout frame;
    private LinearLayout content, bar;
    private Button exitScreen;
    private boolean nativeFull;
    private static final String APK_URL="https://github.com/Guilherme09396/sentiel/releases/download/sentinel-v0.8.4/Sentinel-Android-v0.8.4.apk";
    private TextView message;
    private ProgressBar progress;
    private View custom;
    private WebChromeClient.CustomViewCallback customCallback;
    private boolean closing;
    static boolean trusted(Uri u){return u!=null&&TrustedOrigin.matches(BuildConfig.SERVER_ORIGIN,u.toString());}
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void fail(String text){message.setText(text);message.setVisibility(View.VISIBLE);progress.setVisibility(View.GONE);}
    @Override public void onCreate(Bundle state){super.onCreate(state);setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE|WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        frame=new FrameLayout(this);frame.setBackgroundColor(BG);content=new LinearLayout(this);content.setOrientation(1);frame.addView(content,new FrameLayout.LayoutParams(-1,-1));setContentView(frame);
        frame.setOnApplyWindowInsetsListener((v,i)->{if(nativeFull||custom!=null)content.setPadding(0,0,0,0);else content.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});frame.requestApplyInsets();
        bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(8),dp(2),dp(8),dp(2));
        Button back=new Button(this);back.setText("‹ Modos");back.setAllCaps(false);back.setTextColor(MINT);back.setBackgroundColor(BG);back.setOnClickListener(v->leave());bar.addView(back);
        TextView title=new TextView(this);title.setText("CENTRAL PRIVADA");title.setTextSize(11);title.setGravity(Gravity.CENTER);title.setTextColor(0xffa8bac8);bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        Button reload=new Button(this);reload.setText("↻");reload.setContentDescription("Recarregar painel");reload.setTextColor(MINT);reload.setBackgroundColor(BG);reload.setOnClickListener(v->{if(web!=null){message.setVisibility(View.GONE);web.loadUrl(BuildConfig.SERVER_ORIGIN+"/");}});bar.addView(reload,new LinearLayout.LayoutParams(dp(52),dp(48)));Button full=new Button(this);full.setText("⛶");full.setContentDescription("Tela cheia");full.setTextColor(MINT);full.setBackgroundColor(BG);full.setOnClickListener(v->nativeFullscreen(true));bar.addView(full,new LinearLayout.LayoutParams(dp(48),dp(48)));content.addView(bar);
        exitScreen=new Button(this);exitScreen.setText("×");exitScreen.setContentDescription("Sair da tela cheia");exitScreen.setTextColor(MINT);exitScreen.setBackgroundColor(0xdd172630);exitScreen.setVisibility(View.GONE);FrameLayout.LayoutParams ex=new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.END);ex.setMargins(0,dp(8),dp(8),0);frame.addView(exitScreen,ex);exitScreen.setOnClickListener(v->nativeFullscreen(false));
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);content.addView(progress,new LinearLayout.LayoutParams(-1,dp(3)));message=new TextView(this);message.setTextColor(Color.WHITE);message.setPadding(dp(16),dp(12),dp(16),dp(12));message.setVisibility(View.GONE);content.addView(message);
        try{web=new WebView(this);}catch(RuntimeException e){fail("Android System WebView indisponível. Atualize-o pela Play Store.");return;}
        web.setBackgroundColor(BG);content.addView(web,new LinearLayout.LayoutParams(-1,0,1));WebView.setWebContentsDebuggingEnabled(false);
        WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setSupportMultipleWindows(false);s.setSafeBrowsingEnabled(true);s.setMediaPlaybackRequiresUserGesture(false);s.setUserAgentString(s.getUserAgentString()+" SentinelAndroidViewer/0.7");
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){if(r.isForMainFrame()&&r.hasGesture()&&APK_URL.equals(r.getUrl().toString())){try{startActivity(new Intent(Intent.ACTION_VIEW,r.getUrl()));}catch(ActivityNotFoundException ex){Toast.makeText(ViewerActivity.this,"Abra o site em um navegador para baixar.",Toast.LENGTH_LONG).show();}return true;}return !trusted(r.getUrl());}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){Uri u=r.getUrl();if(("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme()))&&!trusted(u))return new WebResourceResponse("text/plain","UTF-8",403,"Blocked",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));return null;}
            @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();fail("Conexão HTTPS não confiável. Acesso bloqueado.");}
            @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){if(!trusted(Uri.parse(url))){v.stopLoading();fail("Endereço não autorizado.");}else {message.setVisibility(View.GONE);progress.setVisibility(View.VISIBLE);}}
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame())fail("Não foi possível abrir o Sentinel. Confira a internet e toque em recarregar.");}
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(r.isForMainFrame())fail("Servidor indisponível (HTTP "+e.getStatusCode()+"). Tente recarregar.");}
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){if(custom!=null)hideFull();content.removeView(v);v.destroy();web=null;fail("O componente de visualização foi encerrado. Volte aos modos e abra novamente.");return true;}
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public void onProgressChanged(WebView v,int p){progress.setProgress(p);progress.setVisibility(p==100?View.GONE:View.VISIBLE);}
            @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
            @Override public boolean onCreateWindow(WebView v,boolean dialog,boolean gesture,android.os.Message result){return false;}
            @Override public void onShowCustomView(View v,CustomViewCallback callback){if(custom!=null){callback.onCustomViewHidden();return;}nativeFullscreen(false);custom=v;customCallback=callback;content.setVisibility(View.GONE);frame.addView(v,new FrameLayout.LayoutParams(-1,-1));getWindow().getDecorView().setSystemUiVisibility(5894);}
            @Override public void onHideCustomView(){hideFull();}
        });
        web.setDownloadListener((url,ua,disposition,mime,length)->Toast.makeText(this,"Use o site no navegador para exportar arquivos.",Toast.LENGTH_LONG).show());
        web.loadUrl(BuildConfig.SERVER_ORIGIN+"/");
    }
    void nativeFullscreen(boolean on){nativeFull=on;if(bar!=null)bar.setVisibility(on?View.GONE:View.VISIBLE);if(exitScreen!=null)exitScreen.setVisibility(on?View.VISIBLE:View.GONE);getWindow().getDecorView().setSystemUiVisibility(on?5894:0);if(on)content.setPadding(0,0,0,0);frame.requestApplyInsets();}
    void hideFull(){if(custom==null)return;frame.removeView(custom);custom=null;content.setVisibility(View.VISIBLE);getWindow().getDecorView().setSystemUiVisibility(0);WebChromeClient.CustomViewCallback cb=customCallback;customCallback=null;if(cb!=null)cb.onCustomViewHidden();}
    void leave(){if(closing)return;new AlertDialog.Builder(this).setTitle("Voltar aos modos?").setMessage("A visualização atual será encerrada. Seu login e os vínculos permanecem.").setNegativeButton("Continuar",null).setPositiveButton("Voltar",(d,w)->{closing=true;if(web!=null&&trusted(Uri.parse(web.getUrl()==null?"":web.getUrl())))web.evaluateJavascript("(window.sentinelViewerClose?.(),true)",result->{if(!isFinishing())finish();});else finish();new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->{if(!isFinishing())finish();},800);}).show();}
    @Override public void onBackPressed(){if(custom!=null){hideFull();return;}if(nativeFull){nativeFullscreen(false);return;}if(web!=null&&trusted(Uri.parse(web.getUrl()==null?"":web.getUrl())))web.evaluateJavascript("window.sentinelViewerBack?.() || false",r->{if(!"true".equals(r)&&!isFinishing())leave();});else leave();}
    @Override protected void onPause(){if(custom!=null)hideFull();if(nativeFull)nativeFullscreen(false);if(web!=null){if(trusted(Uri.parse(web.getUrl()==null?"":web.getUrl())))web.evaluateJavascript("window.sentinelViewerClose?.()",null);web.onPause();CookieManager.getInstance().flush();}super.onPause();}
    @Override protected void onResume(){super.onResume();if(web!=null){web.onResume();if(trusted(Uri.parse(web.getUrl()==null?"":web.getUrl())))web.evaluateJavascript("window.sentinelViewerResume?.()",null);}}
    @Override protected void onDestroy(){if(custom!=null)hideFull();nativeFullscreen(false);if(web!=null){content.removeView(web);web.stopLoading();web.destroy();web=null;}super.onDestroy();}
}
