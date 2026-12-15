package app.hutaoking.mellow;
import android.app.*;
import android.graphics.Color;
import android.os.Bundle;
import android.webkit.*;
import android.net.Uri;
import android.widget.Toast;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;

public class AsterPlayer extends Activity {
    WebView web;
    boolean rendered;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        web=new WebView(this);web.setBackgroundColor(Color.BLACK);
        web.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;
        });
        setContentView(web);
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setAllowContentAccess(false);s.setAllowFileAccess(false);s.setSupportMultipleWindows(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
                Uri u=req.getUrl();
                if(!"https".equals(u.getScheme())||!"app.hutaoking.mellow".equals(u.getAuthority())||!u.getPath().startsWith("/api/"))return null;
                List<String> parts=u.getPathSegments();
                try{
                    if(req.isForMainFrame()||!"GET".equals(req.getMethod())||parts.size()!=3)throw new java.io.IOException();
                    String uri=SourceLinks.directory(parts.get(1),parts.get(2));
                    byte[] json=JSONObject.quote(SourceLinks.readPage(uri)).getBytes("UTF-8");
                    return new WebResourceResponse("application/json","utf-8",200,"OK",Collections.singletonMap("X-Content-Type-Options","nosniff"),new java.io.ByteArrayInputStream(json));
                }catch(Exception ex){
                    return new WebResourceResponse("text/plain","utf-8",502,"Unavailable",null,null);
                }
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){
                Uri u=req.getUrl();
                if(req.isForMainFrame()){
                    if("aster:close".equals(u.toString()))finish();
                    return true;
                }
                String host=u.getHost();
                return !"https".equals(u.getScheme())||!("player.bilibili.com".equals(host)||"www.youtube.com".equals(host)||"v.qq.com".equals(host)||"player.youku.com".equals(host)||"hhjx.hhplayer.com".equals(host));
            }
            private void notifyFrame(WebView view,WebResourceRequest request){
                Uri uri=request.getUrl();
                if(!"hhjx.hhplayer.com".equals(uri.getHost())||!"/".equals(uri.getPath())||uri.getQuery()==null)return;
                String arg=JSONObject.quote(uri.toString());
                view.evaluateJavascript("window.asterFrameFailed&&window.asterFrameFailed("+arg+")",null);
            }
            @Override public void onReceivedError(WebView view,WebResourceRequest request,WebResourceError error){notifyFrame(view,request);}
            @Override public void onReceivedHttpError(WebView view,WebResourceRequest request,WebResourceResponse response){notifyFrame(view,request);}
            @Override public void onPageFinished(WebView v,String url){rendered=true;}
        });
        worker.execute(()->{
            try{
                String script=Series.read(getAssets().open("hls.light.min.js"),500000)+"\n;"+Series.read(Updates.asset(this,"together.js"),200000)+"\n"+Series.read(Updates.asset(this,"viewer.js"),200000);
                String payload=getIntent().getStringExtra("data");
                if(payload==null)throw new JSONException("missing");
                String text=android.util.Base64.encodeToString(payload.getBytes("UTF-8"),android.util.Base64.NO_WRAP);
                String html="<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'><style>body{background:#141114}</style><div id=root></div><script>"+script+
                    "\nconst data=JSON.parse(new TextDecoder().decode(Uint8Array.from(atob('"+text+"'),c=>c.charCodeAt(0))));"+
                    "window.asterStart="+getIntent().getIntExtra("position",-1)+";mountPlayer(document.getElementById('root'),...data,()=>location.href='aster:close');</script>";
                runOnUiThread(()->{if(!isDestroyed()&&!isFinishing())web.loadDataWithBaseURL("https://app.hutaoking.mellow/",html,"text/html","UTF-8",null);});
            }catch(Exception ex){runOnUiThread(()->{Toast.makeText(this,"播放器初始化失败",Toast.LENGTH_SHORT).show();finish();});}
        });
    }
    @Override public void onBackPressed(){if(rendered)web.evaluateJavascript("if(window.asterBack)asterBack();else location.href='aster:close'",null);else finish();}
    @Override protected void onPause(){web.onPause();super.onPause();}
    @Override protected void onResume(){super.onResume();web.onResume();}
    @Override protected void onDestroy(){worker.shutdownNow();web.stopLoading();web.destroy();super.onDestroy();}
}
