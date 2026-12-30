package com.josywtf.webkitty;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.util.Collections;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public final class InstructionsActivity extends StyledActivity {
    private static final String HOST = "guide.webkitty.invalid";
    private static final String HOME = "https://" + HOST + "/WebKitty-guide-final.html";
    private static final String RAR = "files/PS4-Avatar.rar";
    private static final int SAVE_RAR = 41;
    private static final Set<String> PAGES = new HashSet<>(Arrays.asList("WebKitty-guide-final.html","avatar.html",
            "network-install.html","profile.html","sources.html","sources-old.html","yota-dns.html"));
    private WebView web;

    @SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        Button back = button("‹ Назад",CONTROL,ACCENT,15);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-1,-2);
        buttonParams.setMargins(dp(12),dp(8),dp(12),dp(8));
        root.addView(back,buttonParams);
        back.setOnClickListener(v -> goBack());
        web = new WebView(this);
        web.setBackgroundColor(BG);
        root.addView(web,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        root.setOnApplyWindowInsetsListener((v,insets) -> {
            root.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets;
        });
        root.requestApplyInsets();
        WebSettings settings = web.getSettings();
        // Only pinned local HTML is executed, for disclosure and anchor navigation.
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setDomStorageEnabled(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                String path = localPath(u);
                if (path != null && PAGES.contains(path) && "GET".equals(request.getMethod())) {
                    try {
                        return new WebResourceResponse("text/html","UTF-8",200,"OK",
                                Collections.singletonMap("Cache-Control","no-store"),getAssets().open("guide/" + path));
                    } catch (IOException ignored) {}
                }
                return new WebResourceResponse("text/plain","UTF-8",403,"Forbidden",
                        Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (!request.isForMainFrame()) return true;
                Uri u = request.getUrl();
                String path = localPath(u);
                if (path != null) {
                    if (PAGES.contains(path)) return false;
                    if (RAR.equals(path)) saveArchive();
                    return true;
                }
                if ("https".equals(u.getScheme()) || "http".equals(u.getScheme())) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW,u)); }
                    catch (RuntimeException e) { Toast.makeText(InstructionsActivity.this,"Нет приложения для открытия ссылки",Toast.LENGTH_SHORT).show(); }
                }
                return true;
            }
        });
        if (state == null || web.restoreState(state) == null) web.loadUrl(HOME);
    }

    private static String localPath(Uri uri) {
        if (!"https".equals(uri.getScheme()) || !HOST.equals(uri.getHost()) ||
                uri.getPort()!=-1 || uri.getUserInfo()!=null) return null;
        String p = uri.getPath();
        return p != null && p.startsWith("/") ? p.substring(1) : null;
    }

    private void saveArchive() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/vnd.rar");
        i.putExtra(Intent.EXTRA_TITLE,"PS4-Avatar.rar");
        try { startActivityForResult(i,SAVE_RAR); }
        catch (RuntimeException e) { Toast.makeText(this,"Нет приложения для сохранения файла",Toast.LENGTH_SHORT).show(); }
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if (requestCode!=SAVE_RAR || resultCode!=RESULT_OK || data==null || data.getData()==null) return;
        try (InputStream in=getAssets().open("guide/"+RAR);
             OutputStream out=getContentResolver().openOutputStream(data.getData())) {
            if (out==null) throw new IOException("No output stream");
            byte[] buffer=new byte[8192];
            for(int n;(n=in.read(buffer))!=-1;) out.write(buffer,0,n);
            Toast.makeText(this,"Архив сохранён",Toast.LENGTH_SHORT).show();
        } catch(IOException e) {
            Toast.makeText(this,"Не удалось сохранить архив",Toast.LENGTH_LONG).show();
        }
    }

    private void goBack() { if (web!=null && web.canGoBack()) web.goBack(); else finish(); }
    @Override public void onBackPressed() { goBack(); }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (web!=null) web.saveState(out);
    }
    @Override protected void onDestroy() {
        if (web!=null) { web.stopLoading(); web.destroy(); web=null; }
        super.onDestroy();
    }
}
