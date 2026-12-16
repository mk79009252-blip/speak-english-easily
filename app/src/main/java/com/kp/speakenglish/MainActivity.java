package com.kp.speakenglish;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.graphics.Bitmap;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import android.util.Base64;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;

public class MainActivity extends Activity {
    private WebView web;
    private PdfRenderer renderer;
    private ParcelFileDescriptor pfd;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            File pdf = new File(getFilesDir(), "book.pdf");
            if (!pdf.exists()) {
                InputStream in = getAssets().open("book.pdf");
                FileOutputStream out = new FileOutputStream(pdf);
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                in.close(); out.close();
            }
            pfd = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY);
            renderer = new PdfRenderer(pfd);
        } catch (Exception e) { e.printStackTrace(); }

        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new BookBridge(), "Book");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    private class BookBridge {
        @JavascriptInterface public int pageCount() { return renderer == null ? 0 : renderer.getPageCount(); }
        @JavascriptInterface public String renderPage(int pageNo) {
            if (renderer == null || pageNo < 1 || pageNo > renderer.getPageCount()) return "";
            try {
                PdfRenderer.Page page = renderer.openPage(pageNo - 1);
                int width = 1200;
                int height = Math.max(1, (int)(width * (page.getHeight() / (float)page.getWidth())));
                Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                bitmap.eraseColor(android.graphics.Color.WHITE);
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                page.close();
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.JPEG, 86, bytes);
                bitmap.recycle();
                return "data:image/jpeg;base64," + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP);
            } catch (Exception e) { return ""; }
        }
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
    @Override protected void onDestroy() {
        if (renderer != null) renderer.close();
        try { if (pfd != null) pfd.close(); } catch (Exception ignored) {}
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
