package app.folio;

import android.content.Context;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.net.*;
import java.nio.*;
import java.util.zip.*;
import org.json.JSONObject;
import org.vosk.*;

class Captions {
  static final String NAME = "vosk-model-small-en-us-0.15";
  static Model model;

  static synchronized Model init(Context c) throws Exception {
    if (model != null) return model;
    File dir = new File(c.getFilesDir(), NAME);
    File done = new File(dir, "complete");
    if (!done.exists()) {
      File zip = new File(c.getCacheDir(), "speech.zip");
      URLConnection con =
          new URL("https://alphacephei.com/vosk/models/" + NAME + ".zip").openConnection();
      con.setReadTimeout(30000);
      con.setConnectTimeout(15000);
      java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
      byte[] buf = new byte[32768];
      int n;
      try (InputStream in = con.getInputStream();
          FileOutputStream out = new FileOutputStream(zip)) {
        while ((n = in.read(buf)) != -1) {
          digest.update(buf, 0, n);
          out.write(buf, 0, n);
        }
      }
      if (!new java.math.BigInteger(1, digest.digest())
          .toString(16)
          .equals("30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498"))
        throw new IOException();
      try (ZipInputStream in =
          new ZipInputStream(new BufferedInputStream(new FileInputStream(zip)))) {
        ZipEntry e;
        while ((e = in.getNextEntry()) != null) {
          File f = new File(c.getFilesDir(), e.getName());
          if (e.isDirectory()) continue;
          if (!f.getCanonicalPath().startsWith(dir.getCanonicalPath() + "/"))
            throw new IOException();
          f.getParentFile().mkdirs();
          try (FileOutputStream out = new FileOutputStream(f)) {
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
          }
        }
      }
      done.createNewFile();
      zip.delete();
    }
    return model = new Model(dir.getPath());
  }

  static String read(Context c, String url, int start) throws Exception {
    Model speech = init(c);
    MediaExtractor x = new MediaExtractor();
    MediaCodec decoder = null;
    try (Recognizer r = new Recognizer(speech, 16000)) {
      x.setDataSource(c, Uri.parse(url), null);
      int i = 0;
      while (!x.getTrackFormat(i).getString("mime").startsWith("audio/")) i++;
      x.selectTrack(i);
      x.seekTo(start * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
      MediaFormat fmt = x.getTrackFormat(i);
      decoder = MediaCodec.createDecoderByType(fmt.getString("mime"));
      decoder.configure(fmt, null, null, 0);
      decoder.start();
      MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
      boolean end = false;
      int phase = 0;
      StringBuilder words = new StringBuilder();
      for (int loops = 0; loops < 4000; loops++) {
        int input = end ? -1 : decoder.dequeueInputBuffer(3000);
        if (input >= 0) {
          int size = x.readSampleData(decoder.getInputBuffer(input), 0);
          end = size < 0;
          decoder.queueInputBuffer(
              input, 0, Math.max(size, 0), Math.max(0, x.getSampleTime()), end ? 4 : 0);
          if (!end) x.advance();
        }
        int output = decoder.dequeueOutputBuffer(info, 3000);
        if (output < 0) continue;
        if (info.presentationTimeUs >= (start + 6000L) * 1000) break;
        if (info.size > 0 && info.presentationTimeUs >= start * 1000L) {
          MediaFormat f = decoder.getOutputFormat(output);
          int rate = f.getInteger("sample-rate"), channels = f.getInteger("channel-count");
          ShortBuffer pcm =
              decoder.getOutputBuffer(output).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
          short[] samples = new short[pcm.remaining() * 16000 / rate + 2];
          int count = 0;
          while (pcm.remaining() >= channels) {
            int sum = 0;
            for (int k = 0; k < channels; k++) sum += pcm.get();
            phase += 16000;
            while (phase >= rate) {
              samples[count++] = (short) (sum / channels);
              phase -= rate;
            }
          }
          if (count > 0 && r.acceptWaveForm(samples, count))
            words.append(new JSONObject(r.getResult()).optString("text")).append(" ");
        }
        decoder.releaseOutputBuffer(output, false);
        if ((info.flags & 4) != 0) break;
      }
      return words.append(new JSONObject(r.getFinalResult()).optString("text")).toString();
    } finally {
      x.release();
      if (decoder != null) decoder.release();
    }
  }
}
