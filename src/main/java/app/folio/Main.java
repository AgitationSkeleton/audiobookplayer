package app.folio;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.JSONArray;

public class Main extends Activity {
  Player s;
  SharedPreferences p;
  Handler handler = new Handler(Looper.getMainLooper());
  LinearLayout panel;
  ScrollView scroll;
  TextView play, time, caption;
  SeekBar seek;
  int page, accent, ink, base, back;
  boolean dragging, light, busy;
  String lastClip = "";
  String[] themes = {"Evergreen", "Aero blue", "Amethyst", "Amber", "Graphite"};
  int[] colors = {0xff397b69, 0xff23699d, 0xff735594, 0xff995720, 0xff566475};
  String[] controls = {
    "Play / pause",
    "Rewind",
    "Forward",
    "Previous",
    "Next",
    "Seek bar",
    "Clock",
    "Undo",
    "Chapters",
    "Speed",
    "Cover"
  };
  ServiceConnection connection =
      new ServiceConnection() {
        public void onServiceConnected(ComponentName n, IBinder b) {
          s = ((Player.Link) b).get();
          s.update = Main.this::draw;
          if (page == 0 && (s.book != null || s.loading && p.contains("last"))) page = 1;
          draw();
          tick.run();
        }

        public void onServiceDisconnected(ComponentName n) {
          s = null;
        }
      };

  public void onCreate(Bundle state) {
    super.onCreate(state);
    p = getSharedPreferences("folio", 0);
    if (state != null) page = state.getInt("page");
    if (Build.VERSION.SDK_INT >= 33)
      getOnBackInvokedDispatcher()
          .registerOnBackInvokedCallback(
              0,
              () -> {
                if (page != 0) go(0);
                else finish();
              });
    bindService(new Intent(this, Player.class), connection, BIND_AUTO_CREATE);
  }

  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putInt("page", page);
  }

  protected void onPause() {
    if (s != null) s.save();
    super.onPause();
  }

  protected void onDestroy() {
    if (s != null) s.update = () -> {};
    unbindService(connection);
    handler.removeCallbacksAndMessages(null);
    super.onDestroy();
  }

  @android.annotation.SuppressLint("GestureBackNavigation") // Legacy Android only
  public void onBackPressed() {
    if (page != 0) go(0);
    else super.onBackPressed();
  }

  boolean phoneNeeded() {
    return getPackageManager().hasSystemFeature("android.hardware.telephony")
        && checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE)
            != android.content.pm.PackageManager.PERMISSION_GRANTED;
  }

  void askPhone() {
    p.edit().putBoolean("asked", true).apply();
    requestPermissions(new String[] {android.Manifest.permission.READ_PHONE_STATE}, 9);
  }

  public void onRequestPermissionsResult(int code, String[] names, int[] results) {
    super.onRequestPermissionsResult(code, names, results);
    if (code == 9 && s != null) {
      s.watch();
      draw();
    }
  }

  void go(int n) {
    page = n;
    draw();
  }

  boolean yes(String k) {
    return p.getBoolean(k, true);
  }

  int dp(int x) {
    return Math.round(x * getResources().getDisplayMetrics().density);
  }

  int mix(int a, int b, float t) {
    return Color.rgb(
        (int) (Color.red(a) * (1 - t) + Color.red(b) * t),
        (int) (Color.green(a) * (1 - t) + Color.green(b) * t),
        (int) (Color.blue(a) * (1 - t) + Color.blue(b) * t));
  }

  GradientDrawable glass(int c, boolean pressed) {
    int hi = mix(c, Color.WHITE, pressed ? .08f : .39f), lo = mix(c, Color.BLACK, .27f);
    GradientDrawable g =
        new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] {hi, mix(c, hi, .5f), mix(c, hi, .42f), lo, c});
    g.setCornerRadius(dp(10));
    g.setStroke(dp(1), pressed ? lo : hi);
    return g;
  }

  void bevel(View v, int c) {
    StateListDrawable bg = new StateListDrawable();
    bg.addState(new int[] {android.R.attr.state_pressed}, glass(mix(c, Color.BLACK, .22f), true));
    bg.addState(new int[] {}, glass(c, false));
    v.setBackground(bg);
    v.setElevation(dp(3));
  }

  <T extends View> T add(LinearLayout box, T v, int height) {
    boolean row = box.getOrientation() == LinearLayout.HORIZONTAL;
    LinearLayout.LayoutParams lp =
        new LinearLayout.LayoutParams(row ? 0 : -1, height < 0 ? height : dp(height), row ? 1 : 0);
    int m = dp(3);
    lp.setMargins(m, m, m, m);
    box.addView(v, lp);
    return v;
  }

  LinearLayout row() {
    LinearLayout l = new LinearLayout(this);
    l.setGravity(17);
    return add(panel, l, -2);
  }

  TextView label(String t, int size) {
    TextView v = new TextView(this);
    v.setText(t);
    v.setTextSize(size);
    v.setTextColor(ink);
    v.setGravity(17);
    v.setPadding(0, dp(4), 0, dp(4));
    if (size >= 20) v.setTypeface(Typeface.SERIF, Typeface.BOLD);
    return add(panel, v, -2);
  }

  Button button(LinearLayout box, String name, Runnable action) {
    Button v = new Button(this);
    v.setAllCaps(false);
    v.setText(name);
    v.setTextColor(Color.WHITE);
    v.setTextSize(15);
    v.setTypeface(Typeface.DEFAULT_BOLD);
    v.setShadowLayer(2, 0, 2, 0xff101010);
    v.setPadding(dp(3), dp(4), dp(3), dp(4));
    v.setMinHeight(dp(50));
    v.setOnClickListener(a -> action.run());
    bevel(v, base);
    return add(box, v, -2);
  }

  void draw() {
    if (s == null) return;
    play = time = caption = null;
    seek = null;
    dragging = false;
    lastClip = "";
    light = p.getBoolean("Light mode", false);
    accent = colors[p.getInt("palette", 0)];
    back = mix(accent, light ? Color.WHITE : Color.BLACK, .82f);
    ink = light ? 0xff19242a : 0xfff1f6f4;
    base = mix(accent, 0xff303743, .59f);
    scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    scroll.setBackground(
        new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] {mix(back, accent, .42f), back, back}));
    scroll.setOnApplyWindowInsetsListener(
        (v, i) -> {
          v.setPadding(
              i.getSystemWindowInsetLeft(),
              i.getSystemWindowInsetTop(),
              i.getSystemWindowInsetRight(),
              i.getSystemWindowInsetBottom());
          return i;
        });
    panel = new LinearLayout(this);
    panel.setOrientation(LinearLayout.VERTICAL);
    panel.setPadding(dp(12), dp(10), dp(12), dp(24));
    scroll.addView(panel);
    setContentView(scroll);
    if (page == 1 && s.book == null && !s.loading) page = 0;
    LinearLayout nav = row();
    String[] tabs = {"Library", "Player", "Settings"};
    for (int i = 0; i < 3; i++) {
      int n = i;
      Button b = button(nav, tabs[i], () -> go(n));
      if (page == i) bevel(b, accent);
      if (i == 1 && s.book == null) {
        b.setEnabled(false);
        b.setAlpha(.5f);
      }
    }
    if (!s.error.isEmpty()) label(s.error, 15);
    if (s.loading) label("Reading folders\u2026", 16);
    if (page == 0) library();
    else if (page == 1) {
      if (s.book != null) player();
    } else settings();
  }

  ImageView art(Book b, int h) {
    ImageView v = new ImageView(this);
    v.setImageResource(R.drawable.folio);
    v.setScaleType(ImageView.ScaleType.FIT_CENTER);
    bevel(v, accent);
    v.setPadding(dp(5), dp(5), dp(5), dp(5));
    Covers.show(b, v, yes("Online covers"));
    return v;
  }

  void library() {
    label("Folio", 32);
    if (s.books.isEmpty()) {
      label("Your audiobook shelf", 19);
      label("Choose a folder with one subfolder per book. Each audio file becomes a chapter.", 16);
      label(
          "Online covers sends titles and series names to Open Library. Change this in Settings.",
          14);
    } else label(s.books.size() + " books", 14);
    LinearLayout options = row();
    bevel(
        button(
            options,
            "Choose folder",
            () -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 7)),
        accent);
    if (!s.books.isEmpty()) button(options, "Refresh", () -> s.scan(p.getString("root", "")));
    for (Book b : s.books) {
      LinearLayout l = row();
      bevel(l, base);
      l.setPadding(dp(6), dp(6), dp(6), dp(6));
      l.addView(art(b, 62), dp(56), dp(66));
      TextView v = new TextView(this);
      v.setTextColor(Color.WHITE);
      v.setTextSize(16);
      v.setPadding(dp(8), 0, 0, 0);
      v.setText(
          b.name
              + "\n"
              + (p.contains(b.key)
                  ? "Resume  "
                      + (p.getInt(b.key, 0) + 1)
                      + " / "
                      + b.tracks.size()
                      + "   "
                      + clock(p.getInt("at" + b.key, 0))
                  : b.tracks.size() + " tracks"));
      add(l, v, -2);
      l.setOnClickListener(
          x -> {
            page = 1;
            s.open(b, false);
            draw();
          });
    }
  }

  protected void onActivityResult(int req, int result, Intent data) {
    super.onActivityResult(req, result, data);
    if (result == RESULT_OK && req == 7 && data != null) {
      Uri u = data.getData();
      try {
        getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        s.scan(u.toString());
      } catch (Exception e) {
        label("Folder permission unavailable", 16);
      }
    }
  }

  String clock(int ms) {
    return String.format(Locale.US, "%d:%02d", ms / 60000, ms / 1000 % 60);
  }

  void player() {
    Book b = s.book;
    label(b.series.isEmpty() ? "NOW PLAYING" : b.series.toUpperCase(Locale.ROOT), 13);
    if (yes("Cover")) {
      int h = Math.max(104, Math.min(220, getResources().getConfiguration().screenHeightDp / 4));
      LinearLayout l = row();
      ImageView v = art(b, h);
      l.addView(v, dp(h), dp(h));
    }
    label(b.title, 24);
    label("Chapter " + (s.index + 1) + " of " + b.tracks.size(), 16);
    if (!s.ready) {
      if (s.error.isEmpty()) label("Opening\u2026", 15);
      else button(panel, "Retry", () -> s.open(b, false));
      return;
    }
    if (p.getBoolean("Captions", false)) caption = label("Preparing captions\u2026", 17);
    if (yes("Clock")) {
      time = label("", 19);
      time.setTypeface(Typeface.MONOSPACE);
    }
    if (yes("Seek bar")) {
      seek = add(panel, new SeekBar(this), 46);
      seek.setMax(s.duration());
      seek.setContentDescription("Chapter position");
      seek.setProgressTintList(ColorStateList.valueOf(mix(accent, Color.WHITE, .45f)));
      seek.setOnSeekBarChangeListener(
          new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar v) {
              dragging = true;
            }

            public void onProgressChanged(SeekBar v, int ms, boolean user) {
              if (user && time != null) time.setText(clock(ms) + " / " + clock(s.duration()));
              if (user && !dragging) {
                move(s.index, ms, -1, true);
                v.setProgress(s.pos());
              }
            }

            public void onStopTrackingTouch(SeekBar v) {
              dragging = false;
              move(s.index, v.getProgress(), -1, true);
            }
          });
    }
    LinearLayout transport = row();
    int step = p.getInt("step", 10);
    if (yes("Rewind"))
      button(transport, "-" + step + "s", () -> move(s.index, s.pos() - 1000 * step, -1, false));
    if (yes("Play / pause")) {
      play =
          button(
              transport,
              "Play",
              () -> {
                if (s.playing()) s.pause();
                else if (phoneNeeded() && !p.getBoolean("asked", false))
                  dialog("Pause for phone calls?")
                      .setMessage(
                          "Allow Phone access to detect ringing and active cellular calls. Folio"
                              + " does not use phone numbers. Press Play again after granting"
                              + " access.")
                      .setPositiveButton("Continue", (d, i) -> askPhone())
                      .setNegativeButton(
                          "Skip",
                          (d, i) -> {
                            p.edit().putBoolean("asked", true).apply();
                            s.play();
                          })
                      .show();
                else s.play();
                refresh();
              });
      bevel(play, accent);
    }
    if (yes("Forward"))
      button(transport, "+" + step + "s", () -> move(s.index, s.pos() + 1000 * step, -1, false));
    LinearLayout chapters = row();
    if (yes("Previous"))
      button(chapters, "Previous", () -> move(Math.max(0, s.index - 1), 0, -1, true));
    if (yes("Chapters"))
      button(
          chapters,
          "Chapters",
          () -> {
            String[] items = new String[b.tracks.size()];
            for (int i = 0; i < items.length; i++) items[i] = b.tracks.get(i).name;
            int id = s.serial;
            dialog("Chapters")
                .setItems(
                    items,
                    (d, i) -> {
                      if (id == s.serial) move(i, 0, -1, true);
                    })
                .show();
          });
    if (yes("Next") && s.index + 1 < b.tracks.size())
      button(chapters, "Next", () -> move(s.index + 1, 0, -1, true));
    LinearLayout more = row();
    if (yes("Undo")) button(more, "Undo seek", this::undo);
    if (yes("Speed"))
      button(
          more,
          p.getFloat("speed", 1) + "\u00d7",
          () ->
              choose(
                  "Playback speed",
                  new String[] {"0.75", "1.0", "1.15", "1.25", "1.5", "1.75", "2.0"},
                  x -> {
                    p.edit().putFloat("speed", Float.parseFloat(x)).apply();
                    s.speed();
                    draw();
                  }));
    refresh();
  }

  AlertDialog.Builder dialog(String title) {
    return new AlertDialog.Builder(
            this,
            light
                ? android.R.style.Theme_Material_Light_Dialog_Alert
                : android.R.style.Theme_Material_Dialog_Alert)
        .setTitle(title);
  }

  void move(int i, int ms, int undo, boolean major) {
    int dest = Math.max(0, i == s.index ? Math.min(ms, s.duration() - 1) : ms), id = s.serial;
    Runnable jump =
        () -> {
          if (id == s.serial) s.jump(i, dest, undo);
        };
    if (p.getBoolean(major ? "Confirm seeks" : "Confirm short jumps", major))
      dialog("Move to chapter " + (i + 1) + " at " + clock(dest) + "?")
          .setPositiveButton("Move", (d, w) -> jump.run())
          .setNegativeButton("Cancel", null)
          .show();
    else jump.run();
  }

  void undo() {
    JSONArray a = s.history();
    int id = s.serial;
    if (a.length() == 0) {
      Toast.makeText(this, "No recent seeks", Toast.LENGTH_SHORT).show();
      return;
    }
    String[] names = new String[a.length()];
    for (int i = 0; i < names.length; i++) {
      JSONArray entry = a.optJSONArray(i);
      names[i] = "Chapter " + (entry.optInt(0) + 1) + "    " + clock(entry.optInt(1));
    }
    dialog("Return to a recent position")
        .setItems(
            names,
            (d, i) -> {
              JSONArray e = a.optJSONArray(i);
              if (id == s.serial && e.optInt(0) < s.book.tracks.size())
                move(e.optInt(0), e.optInt(1), i, true);
            })
        .show();
  }

  void choose(String title, String[] items, java.util.function.Consumer<String> save) {
    dialog(title).setItems(items, (d, i) -> save.accept(items[i])).show();
  }

  void toggle(String key, boolean def) {
    Switch v = new Switch(this);
    v.setText(key);
    v.setTextColor(ink);
    v.setTextSize(16);
    v.setChecked(p.getBoolean(key, def));
    v.setOnCheckedChangeListener(
        (a, on) -> {
          p.edit().putBoolean(key, on).apply();
          if (key.equals("Mix with other apps")) s.mix();
          if (key.equals("Light mode")) draw();
        });
    add(panel, v, 46);
  }

  void settings() {
    label("Appearance", 21);
    toggle("Light mode", false);
    bevel(
        button(
            panel,
            "Glass   /   " + themes[p.getInt("palette", 0)],
            () ->
                choose(
                    "Glass finish",
                    themes,
                    x -> {
                      p.edit().putInt("palette", Arrays.asList(themes).indexOf(x)).apply();
                      draw();
                    })),
        accent);
    label("Listening", 21);
    toggle("Mix with other apps", true);
    label(
        "Keep listening when music or videos start. Cellular calls pause playback with Phone"
            + " access.",
        14);
    toggle("Pause on disconnect", false);
    label("When off, unplugging headphones can send playback to the speaker.", 14);
    if (phoneNeeded()) button(panel, "Allow call detection", this::askPhone);
    TextView level = label("Book volume   " + p.getInt("volume", 100) + "%", 16);
    SeekBar gain = add(panel, new SeekBar(this), 48);
    gain.setContentDescription("Book volume");
    gain.setProgress(p.getInt("volume", 100));
    gain.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onStartTrackingTouch(SeekBar v) {}

          public void onStopTrackingTouch(SeekBar v) {}

          public void onProgressChanged(SeekBar v, int n, boolean user) {
            p.edit().putInt("volume", n).apply();
            level.setText("Book volume   " + n + "%");
            s.volume();
          }
        });
    toggle("Auto chapters", true);
    toggle("Auto books", false);
    label("Continue through numbered books in the same series folder.", 14);
    toggle("Confirm seeks", true);
    toggle("Confirm short jumps", false);
    button(
        panel,
        "Jump interval   /   " + p.getInt("step", 10) + " seconds",
        () ->
            choose(
                "Seconds",
                new String[] {"5", "10", "15", "20", "30", "60"},
                x -> {
                  p.edit().putInt("step", Integer.parseInt(x)).apply();
                  draw();
                }));
    toggle("Online covers", true);
    label("Look up missing covers by title and series on Open Library.", 14);
    toggle("Captions", false);
    label(
        "English speech recognition on this device. Downloads a 41 MB Vosk model on first use."
            + " Captions may lag.",
        14);
    label("Show in player", 21);
    for (String c : controls) toggle(c, true);
  }

  void refresh() {
    if (s == null || page != 1 || !s.ready) return;
    int ms = s.pos();
    if (play != null) play.setText(s.playing() ? "Pause" : "Play");
    if (!dragging) {
      if (time != null) time.setText(clock(ms) + " / " + clock(s.duration()));
      if (seek != null) seek.setProgress(ms);
    }
    if (caption != null && !busy) {
      int start = ms / 6000 * 6000;
      String key = s.serial + "-" + start;
      if (key.equals(lastClip)) return;
      lastClip = key;
      busy = true;
      String url = s.book.tracks.get(s.index).url;
      new Thread(
              () -> {
                String words;
                try {
                  words = Captions.read(getApplicationContext(), url, start);
                } catch (Exception | LinkageError e) {
                  words = "Captions unavailable. Check internet or audio format.";
                }
                String result = words;
                runOnUiThread(
                    () -> {
                      busy = false;
                      if (caption != null
                          && lastClip.equals(key)
                          && s != null
                          && s.pos() / 6000 == start / 6000) caption.setText(result);
                    });
              })
          .start();
    }
  }

  Runnable tick =
      new Runnable() {
        public void run() {
          refresh();
          handler.postDelayed(this, 300);
        }
      };
}
