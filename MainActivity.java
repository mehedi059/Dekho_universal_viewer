package com.mehedi.dekho;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import androidx.core.content.FileProvider;
import androidx.core.content.pm.PackageInfoCompat;
import com.getcapacitor.BridgeActivity;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends BridgeActivity {
  private volatile String pName = null, pData = null;

  @Override public void onCreate(Bundle b) {
    super.onCreate(b);
    getBridge().getWebView().addJavascriptInterface(new Object() {
      @JavascriptInterface public String name() { String n = pName; return n == null ? "" : n; }
      @JavascriptInterface public String take() { String d = pData; pData = null; pName = null; return d == null ? "" : d; }
      @JavascriptInterface public int version() {
        try { return (int) PackageInfoCompat.getLongVersionCode(getPackageManager().getPackageInfo(getPackageName(), 0)); }
        catch (Exception e) { return 0; }
      }
      @JavascriptInterface public String install(final String url) {
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
          Intent s = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()));
          s.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
          startActivity(s);
          return "perm";
        }
        new Thread(() -> {
          try {
            File f = new File(getCacheDir(), "update.apk");
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(true);
            InputStream in = c.getInputStream();
            FileOutputStream o = new FileOutputStream(f);
            byte[] bf = new byte[65536]; int r;
            while ((r = in.read(bf)) > 0) o.write(bf, 0, r);
            o.close(); in.close();
            Uri u = FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".fileprovider", f);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(u, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
          } catch (Exception e) {
            runOnUiThread(() -> getBridge().getWebView().evaluateJavascript("dekhoMsg('bad')", null));
          }
        }).start();
        return "ok";
      }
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
