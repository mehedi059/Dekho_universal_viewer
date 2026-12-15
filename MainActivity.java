package com.mehedi.dekho;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import com.getcapacitor.BridgeActivity;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class MainActivity extends BridgeActivity {
  private volatile String pName = null, pData = null;

  @Override public void onCreate(Bundle b) {
    super.onCreate(b);
    getBridge().getWebView().addJavascriptInterface(new Object() {
      @JavascriptInterface public String name() { String n = pName; return n == null ? "" : n; }
      @JavascriptInterface public String take() { String d = pData; pData = null; pName = null; return d == null ? "" : d; }
    }, "DekhoNative");
    handle(getIntent());
  }

  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); handle(i); }

  private void handle(Intent i) {
    if (i == null || !Intent.ACTION_VIEW.equals(i.getAction()) || i.getData() == null) return;
    final Uri u = i.getData();
    i.setAction(Intent.ACTION_MAIN);
    new Thread(() -> {
      String n = u.getLastPathSegment() == null ? "file" : u.getLastPathSegment();
      String d = "-";
      try {
        try (Cursor c = getContentResolver().query(u, null, null, null, null)) {
          if (c != null && c.moveToFirst()) {
            int x = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
            if (x >= 0 && c.getString(x) != null) n = c.getString(x);
          }
        } catch (Exception e) { }
        InputStream in = getContentResolver().openInputStream(u);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[65536]; int r;
        while ((r = in.read(b)) > 0) o.write(b, 0, r);
        in.close();
        d = Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
      } catch (Exception e) { n = "?"; }
      pData = d;
      pName = n;
      runOnUiThread(() -> getBridge().getWebView().evaluateJavascript("window.dekhoPull&&dekhoPull()", null));
    }).start();
  }
}
