package app.volna.player;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import com.getcapacitor.BridgeActivity;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import org.json.JSONObject;

public class MainActivity extends BridgeActivity {

  @Override
  public void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    handleIntent(getIntent());
  }

  @Override
  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    handleIntent(intent);
  }

  private String fileName(Uri uri) {
    String name = null;
    try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
      if (c != null && c.moveToFirst()) {
        int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
        if (i >= 0) name = c.getString(i);
      }
    } catch (Exception e) {
    }
    if (name == null || name.isEmpty()) name = uri.getLastPathSegment();
    if (name == null || name.isEmpty()) name = "track.mp3";
    return name.replaceAll("[\\\\/:*?\"<>|]", "_");
  }

  private void handleIntent(Intent intent) {
    if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction()) || intent.getData() == null) return;
    final Uri uri = intent.getData();
    new Thread(() -> {
      try {
        String name = fileName(uri);
        File dir = new File(getCacheDir(), "incoming");
        dir.mkdirs();
        File f = new File(dir, name);
        try (InputStream in = getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(f)) {
          byte[] buf = new byte[65536];
          int n;
          while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
        deliver(name, f.getAbsolutePath(), 0);
      } catch (Exception e) {
      }
    }).start();
  }

  private void deliver(final String name, final String path, final int tries) {
    final String js = "(function(){if(typeof window.volnaOpen!=='function')return false;window.volnaOpen("
        + JSONObject.quote(name) + "," + JSONObject.quote(path) + ");return true})()";
    new Handler(Looper.getMainLooper()).post(() -> {
      if (getBridge() == null || getBridge().getWebView() == null) return;
      getBridge().getWebView().evaluateJavascript(js, value -> {
        if (!"true".equals(value) && tries < 40) {
          new Handler(Looper.getMainLooper()).postDelayed(() -> deliver(name, path, tries + 1), 500);
        }
      });
    });
  }
}
