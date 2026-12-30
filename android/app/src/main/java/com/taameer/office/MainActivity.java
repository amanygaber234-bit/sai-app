package com.taameer.office;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

public class MainActivity extends Activity {
  private WebView web;
  private ValueCallback<Uri[]> picker;
  private byte[] pending;

  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    web = new WebView(this);
    setContentView(web);
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setDomStorageEnabled(true);
    web.addJavascriptInterface(this, "Android");
    web.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
        if (picker != null) picker.onReceiveValue(null);
        picker = cb;
        String[] t = p.getAcceptTypes();
        Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(t.length > 0 && t[0].startsWith("image") ? "image/*" : "*/*");
        startActivityForResult(i, 1);
        return true;
      }
    });
    try (Scanner s = new Scanner(getAssets().open("index.html"), "UTF-8")) {
      web.loadDataWithBaseURL("https://sai.local/", s.useDelimiter("\\A").next(), "text/html", "UTF-8", null);
    } catch (IOException e) { throw new RuntimeException(e); }
  }

  @JavascriptInterface public void save(String json) {
    create(json.getBytes(StandardCharsets.UTF_8), "sai-backup.json", "application/json");
  }

  @JavascriptInterface public void saveFile(String base64, String name, String mime) {
    create(android.util.Base64.decode(base64, android.util.Base64.DEFAULT), name, mime);
  }

  @JavascriptInterface public void print() {
    runOnUiThread(() -> ((android.print.PrintManager) getSystemService(PRINT_SERVICE)).print("sai",
      web.createPrintDocumentAdapter("sai"),
      new android.print.PrintAttributes.Builder().setMediaSize(android.print.PrintAttributes.MediaSize.ISO_A4.asLandscape()).build()));
  }

  private void create(byte[] bytes, String name, String mime) {
    pending = bytes;
    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE);
    i.setType(mime).putExtra(Intent.EXTRA_TITLE, name);
    startActivityForResult(i, 2);
  }

  @Override protected void onActivityResult(int code, int result, Intent data) {
    if (code == 1 && picker != null) {
      picker.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
      picker = null;
    }
    if (code == 2 && result == RESULT_OK && data != null) {
      try (OutputStream o = getContentResolver().openOutputStream(data.getData())) {
        o.write(pending);
        Toast.makeText(this, "تم حفظ الملف", Toast.LENGTH_SHORT).show();
      } catch (Exception e) { Toast.makeText(this, "فشل الحفظ", Toast.LENGTH_LONG).show(); }
    }
  }

  @Override public void onBackPressed() {
    web.evaluateJavascript("(function(){var b=[].find.call(document.querySelectorAll('button'),function(x){return x.textContent==='إلغاء'||x.textContent==='رجوع'});if(b){b.click();return true}return false})()",
      r -> { if (!"true".equals(r)) finish(); });
  }
}
