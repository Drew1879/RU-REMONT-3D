package com.ruremont.planner;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.ValueCallback;
import android.net.Uri;
import android.widget.Toast;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private WebView web;
    private static final int SCAN=101, SAVE=102, PICK=103;
    private String pendingSave;
    private ValueCallback<Uri[]> chooser;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        web=new WebView(this);
        setContentView(web);
        if(android.os.Build.VERSION.SDK_INT>=30)web.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;
        });
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(true);
        web.getSettings().setAllowFileAccessFromFileURLs(false);
        web.getSettings().setAllowUniversalAccessFromFileURLs(false);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView w, android.webkit.WebResourceRequest r){ return true; }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, FileChooserParams params){
                if(chooser!=null)chooser.onReceiveValue(null);
                chooser=cb;
                Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);
                try{startActivityForResult(i,PICK);return true;}catch(Exception e){chooser.onReceiveValue(null);chooser=null;return false;}
            }
        });
        web.addJavascriptInterface(new Bridge(),"NativeRoom");
        web.loadUrl("file:///android_asset/index.html");
    }
    private final class Bridge {
        @JavascriptInterface public void scan(double height){launchScan(height,false);}
        @JavascriptInterface public void scanFloor(double height){launchScan(height,true);}
        private void launchScan(double height,boolean floorOnly){
            runOnUiThread(()->{
                Intent i=new Intent(MainActivity.this, ScanActivity.class);
                i.putExtra("height",height);i.putExtra("floorOnly",floorOnly);
                startActivityForResult(i,SCAN);
            });
        }
        @JavascriptInterface public void saveFile(String name,String data,String mime){
            runOnUiThread(()->{
                pendingSave=data;
                Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType(mime.startsWith("text/csv")?"text/csv":("application/dxf".equals(mime)?"application/octet-stream":"application/json"));
                i.putExtra(Intent.EXTRA_TITLE,name);
                try{startActivityForResult(i,SAVE);}catch(Exception e){pendingSave=null;Toast.makeText(MainActivity.this,"Не удалось открыть сохранение",Toast.LENGTH_LONG).show();}
            });
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==SCAN&&result==RESULT_OK&&data!=null){
            String json=data.getStringExtra("scan");
            if(json!=null)web.evaluateJavascript("window.applyNativeScan("+json+");",null);
        } else if(request==SAVE){
            String content=pendingSave;pendingSave=null;
            if(result==RESULT_OK&&data!=null&&data.getData()!=null&&content!=null){
                try(OutputStream stream=getContentResolver().openOutputStream(data.getData())){
                    if(stream==null)throw new IllegalStateException();
                    stream.write(content.getBytes(StandardCharsets.UTF_8));Toast.makeText(this,"Файл сохранён",Toast.LENGTH_SHORT).show();
                }catch(Exception e){Toast.makeText(this,"Не удалось сохранить файл",Toast.LENGTH_LONG).show();}
            }
        } else if(request==PICK&&chooser!=null){
            chooser.onReceiveValue(result==RESULT_OK&&data!=null&&data.getData()!=null?new Uri[]{data.getData()}:null);chooser=null;
        }
    }
    @Override protected void onDestroy(){ if(web!=null){web.removeJavascriptInterface("NativeRoom");web.destroy();}super.onDestroy();}
}
