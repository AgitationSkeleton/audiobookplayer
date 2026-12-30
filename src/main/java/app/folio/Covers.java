package app.folio;

import android.graphics.*;
import android.net.Uri;
import android.widget.ImageView;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import org.json.*;

class Covers {
  static ExecutorService queue = Executors.newSingleThreadExecutor();

  static InputStream fetch(String url) throws Exception {
    URLConnection c = new URL(url).openConnection();
    c.setRequestProperty(
        "User-Agent", "Folio/1.0 (https://github.com/AgitationSkeleton/audiobookplayer)");
    c.setConnectTimeout(6000);
    c.setReadTimeout(8000);
    return c.getInputStream();
  }

  static void show(Book b, ImageView v, boolean online) {
    queue.execute(
        () -> {
          try {
            Bitmap art = null;
            if (b.cover != null)
              try (InputStream s =
                  v.getContext().getContentResolver().openInputStream(Uri.parse(b.cover))) {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = 2;
                art = BitmapFactory.decodeStream(s, null, o);
              } catch (Exception ignored) {
              }
            File cache = new File(v.getContext().getCacheDir(), "art" + b.key.hashCode());
            if (art == null) art = BitmapFactory.decodeFile(cache.getPath());
            if (art == null && online && v.isAttachedToWindow()) {
              Thread.sleep(1100);
              if (!v.isAttachedToWindow()
                  || !v.getContext()
                      .getSharedPreferences("folio", 0)
                      .getBoolean("Online covers", true)) return;
              String q = Uri.encode(b.title + " " + b.series);
              try (BufferedReader in =
                  new BufferedReader(
                      new InputStreamReader(
                          fetch(
                              "https://openlibrary.org/search.json?q="
                                  + q
                                  + "&fields=cover_i,title&limit=5")))) {
                StringBuilder data = new StringBuilder();
                String line;
                while ((line = in.readLine()) != null) data.append(line);
                JSONArray results = new JSONObject(data.toString()).getJSONArray("docs");
                for (int i = 0; i < results.length(); i++) {
                  JSONObject doc = results.getJSONObject(i);
                  if (!doc.has("cover_i")
                      || !doc.optString("title")
                          .toLowerCase(java.util.Locale.ROOT)
                          .contains(b.title.toLowerCase(java.util.Locale.ROOT))) continue;
                  try (InputStream stream =
                      fetch(
                          "https://covers.openlibrary.org/b/id/"
                              + doc.getInt("cover_i")
                              + "-M.jpg")) {
                    art = BitmapFactory.decodeStream(stream);
                    if (art != null)
                      try (FileOutputStream out = new FileOutputStream(cache)) {
                        art.compress(Bitmap.CompressFormat.JPEG, 90, out);
                      }
                  }
                  break;
                }
              }
            }
            Bitmap result = art;
            if (result != null) v.post(() -> v.setImageBitmap(result));
          } catch (Exception ignored) {
          }
        });
  }
}
