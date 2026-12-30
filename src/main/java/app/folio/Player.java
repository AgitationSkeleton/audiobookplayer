package app.folio;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.telephony.*;
import android.widget.Toast;
import java.util.*;
import org.json.JSONArray;

public class Player extends Service {
  final Handler h = new Handler(Looper.getMainLooper());
  SharedPreferences p;
  MediaPlayer mp;
  MediaSession session;
  AudioManager audio;
  AudioFocusRequest focus;
  ArrayList<Book> books = new ArrayList<>();
  Book book;
  int index, serial;
  boolean ready, loading, foreground, call, watching, pending;
  TelephonyManager phone;
  PhoneStateListener calls =
      new PhoneStateListener() {
        public void onCallStateChanged(int state, String ignored) {
          call = state != TelephonyManager.CALL_STATE_IDLE;
          if (call) pause();
        }
      };

  void watch() {
    phone = getSystemService(TelephonyManager.class);
    if (phone == null
        || watching
        || checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE)
            != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
    try {
      phone.listen(calls, PhoneStateListener.LISTEN_CALL_STATE);
      watching = true;
      call = phone.getCallState() != TelephonyManager.CALL_STATE_IDLE;
    } catch (SecurityException ignored) {
    }
  }

  void volume() {
    if (ready) {
      float v = p.getInt("volume", 100) / 100f;
      mp.setVolume(v, v);
    }
  }

  void mix() {
    if (p.getBoolean("Mix with other apps", true)) audio.abandonAudioFocusRequest(focus);
    else if (playing() && audio.requestAudioFocus(focus) != 1) pause();
  }

  String error = "";
  Runnable update = () -> {};

  class Link extends Binder {
    Player get() {
      return Player.this;
    }
  }

  public IBinder onBind(Intent i) {
    return new Link();
  }

  BroadcastReceiver unplug =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          if (p.getBoolean("Pause on disconnect", false)) pause();
        }
      };

  public void onCreate() {
    p = getSharedPreferences("folio", 0);
    audio = getSystemService(AudioManager.class);
    focus =
        new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs())
            .setOnAudioFocusChangeListener(
                f -> {
                  if (f < 0 && !p.getBoolean("Mix with other apps", true)) pause();
                })
            .build();
    getSystemService(NotificationManager.class)
        .createNotificationChannel(
            new NotificationChannel("audio", "Listening", NotificationManager.IMPORTANCE_LOW));
    session = new MediaSession(this, "Folio");
    session.setCallback(
        new MediaSession.Callback() {
          public void onPlay() {
            play();
          }

          public void onPause() {
            pause();
          }

          public void onStop() {
            pause();
          }
        });
    if (Build.VERSION.SDK_INT >= 33)
      registerReceiver(
          unplug, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), RECEIVER_EXPORTED);
    else registerReceiver(unplug, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
    h.post(
        new Runnable() {
          public void run() {
            if (playing()) save();
            h.postDelayed(this, 3000);
          }
        });
    watch();
    scan(p.getString("root", ""));
  }

  AudioAttributes attrs() {
    return new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build();
  }

  void walk(Uri tree, String id, String name, String parent, List<Book> out) {
    Uri folder = DocumentsContract.buildDocumentUriUsingTree(tree, id);
    Book b = new Book(name, folder.toString(), parent);
    try (android.database.Cursor c =
        getContentResolver()
            .query(
                DocumentsContract.buildChildDocumentsUriUsingTree(tree, id),
                new String[] {"document_id", "_display_name", "mime_type"},
                null,
                null,
                null)) {
      while (c.moveToNext()) {
        String key = c.getString(0),
            n = c.getString(1),
            url = DocumentsContract.buildDocumentUriUsingTree(tree, key).toString();
        if ("vnd.android.document/directory".equals(c.getString(2))) walk(tree, key, n, id, out);
        else if (Book.audio(n)) b.tracks.add(new Book.Track(n, url));
        else if (n.matches("(?i).*\\.(jpg|jpeg|png|webp)$")) b.cover = url;
      }
    }
    if (!b.tracks.isEmpty()) {
      b.tracks.sort((x, y) -> Book.natural(x.name, y.name));
      out.add(b);
    }
  }

  void scan(String root) {
    if (root.isEmpty() || loading) return;
    loading = true;
    update.run();
    new Thread(
            () -> {
              ArrayList<Book> found = new ArrayList<>();
              try {
                Uri u = Uri.parse(root);
                String id = DocumentsContract.getTreeDocumentId(u);
                walk(
                    u,
                    id,
                    id.substring(Math.max(id.lastIndexOf('/'), id.lastIndexOf(':')) + 1),
                    "",
                    found);
                found.sort(Book::compare);
                if (found.isEmpty()) throw new Exception("No audio found");
                h.post(
                    () -> {
                      loading = false;
                      error = "";
                      save();
                      release();
                      books = found;
                      book = null;
                      p.edit().putString("root", root).apply();
                      for (Book b : books)
                        if (b.key.equals(p.getString("last", ""))) open(b, false);
                      update.run();
                    });
              } catch (Exception e) {
                h.post(
                    () -> {
                      loading = false;
                      error = "Cannot read books. Choose a folder with audio.";
                      update.run();
                    });
              }
            })
        .start();
  }

  boolean playing() {
    return ready && mp.isPlaying();
  }

  int pos() {
    return ready ? mp.getCurrentPosition() : 0;
  }

  int duration() {
    return ready ? mp.getDuration() : 0;
  }

  void save() {
    if (ready) store(pos());
  }

  void store(int ms) {
    p.edit()
        .putString("last", book.key)
        .putInt(book.key, index)
        .putInt("at" + book.key, ms)
        .apply();
  }

  void release() {
    release(false);
  }

  void release(boolean keep) {
    serial++;
    ready = false;
    if (mp != null) {
      mp.release();
      mp = null;
    }
    if (keep) return;
    session.setActive(false);
    if (foreground) {
      stopForeground(STOP_FOREGROUND_REMOVE);
      stopSelf();
      foreground = false;
    }
    audio.abandonAudioFocusRequest(focus);
  }

  void open(Book b, boolean start) {
    if (book == b && ready) {
      if (start) play();
      return;
    }
    save();
    load(b, Math.min(b.tracks.size() - 1, p.getInt(b.key, 0)), p.getInt("at" + b.key, 0), start);
  }

  void load(Book b, int i, int ms, boolean start) {
    release(start && foreground);
    pending = start;
    book = b;
    index = i;
    error = "";
    mp = new MediaPlayer();
    mp.setAudioAttributes(attrs());
    mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
    mp.setOnPreparedListener(
        m -> {
          if (m != mp) return;
          ready = true;
          volume();
          if (ms > 0) m.seekTo(ms, MediaPlayer.SEEK_CLOSEST);
          store(ms);
          if (pending) play();
          update.run();
        });
    mp.setOnCompletionListener(
        m -> {
          if (m != mp) return;
          if (index + 1 < book.tracks.size() && p.getBoolean("Auto chapters", true))
            load(book, index + 1, 0, true);
          else {
            int next = books.indexOf(book) + 1;
            if (index + 1 == book.tracks.size()
                && p.getBoolean("Auto books", false)
                && next < books.size()
                && books.get(next).follows(book)) {
              store(0);
              p.edit().putInt(book.key, 0).apply();
              openNext(books.get(next));
            } else {
              pause();
              update.run();
            }
          }
        });
    mp.setOnErrorListener(
        (m, w, x) -> {
          if (m == mp) failed();
          return true;
        });
    try {
      mp.setDataSource(this, Uri.parse(b.tracks.get(i).url));
      mp.prepareAsync();
    } catch (Exception e) {
      failed();
    }
    update.run();
  }

  void openNext(Book b) {
    load(b, Math.min(b.tracks.size() - 1, p.getInt(b.key, 0)), p.getInt("at" + b.key, 0), true);
  }

  void failed() {
    release();
    error = "Unable to play this track";
    update.run();
  }

  JSONArray history() {
    try {
      return new JSONArray(p.getString("undo" + book.key, "[]"));
    } catch (Exception e) {
      return new JSONArray();
    }
  }

  void jump(int i, int ms, int undo) {
    if (!ready) return;
    JSONArray a = history(), list = new JSONArray();
    list.put(new JSONArray().put(index).put(pos()));
    for (int j = 0; j < a.length() && list.length() < 12; j++) if (j != undo) list.put(a.opt(j));
    p.edit().putString("undo" + book.key, list.toString()).apply();
    if (i != index) load(book, i, ms, playing());
    else {
      mp.seekTo(ms, MediaPlayer.SEEK_CLOSEST);
      store(ms);
      status();
    }
  }

  void play() {
    if (!ready || playing()) return;
    watch();
    if (call || audio.getMode() == AudioManager.MODE_IN_CALL) {
      pause();
      Toast.makeText(this, "Playback paused during call", Toast.LENGTH_SHORT).show();
      return;
    }
    if (!foreground) startForegroundService(new Intent(this, Player.class));
    foreground = true;
    showNotification();
    if (!p.getBoolean("Mix with other apps", true) && audio.requestAudioFocus(focus) != 1) {
      pause();
      return;
    }
    mp.start();
    speed();
    status();
    showNotification();
  }

  void speed() {
    if (playing())
      try {
        mp.setPlaybackParams(mp.getPlaybackParams().setSpeed(p.getFloat("speed", 1)));
      } catch (Exception ignored) {
      }
  }

  void pause() {
    pending = false;
    if (playing()) mp.pause();
    save();
    status();
    audio.abandonAudioFocusRequest(focus);
    if (foreground) {
      stopForeground(STOP_FOREGROUND_REMOVE);
      foreground = false;
      stopSelf();
    }
  }

  void status() {
    if (!ready) return;
    session.setActive(true);
    session.setMetadata(
        new MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, book.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "Chapter " + (index + 1))
            .build());
    session.setPlaybackState(
        new PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY_PAUSE
                    | PlaybackState.ACTION_PLAY
                    | PlaybackState.ACTION_PAUSE)
            .setState(
                playing() ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                pos(),
                p.getFloat("speed", 1))
            .build());
  }

  void showNotification() {
    PendingIntent pi =
        PendingIntent.getActivity(
            this, 0, new Intent(this, Main.class), PendingIntent.FLAG_IMMUTABLE);
    session.setSessionActivity(pi);
    startForeground(
        7,
        new Notification.Builder(this, "audio")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(book.title)
            .setContentText("Chapter " + (index + 1))
            .setContentIntent(pi)
            .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()))
            .build());
  }

  public int onStartCommand(Intent i, int f, int id) {
    return START_NOT_STICKY;
  }

  public void onDestroy() {
    if (watching) phone.listen(calls, 0);
    save();
    release();
    session.release();
    unregisterReceiver(unplug);
    h.removeCallbacksAndMessages(null);
    super.onDestroy();
  }
}
