package app.folio;

import java.util.*;
import java.util.regex.*;

class Book {
  static final Pattern NUM = Pattern.compile("\\d+(?:\\.\\d+)?"),
      PART = Pattern.compile("\\d+|\\D+");

  static boolean audio(String n) {
    return n.matches("(?i).*\\.(mp3|m4a|m4b|ogg|opus|wav|flac|aac)$");
  }

  static int natural(String a, String b) {
    Matcher x = PART.matcher(a), y = PART.matcher(b);
    while (x.find() && y.find()) {
      String p = x.group(), q = y.group();
      int c = p.compareToIgnoreCase(q);
      if (Character.isDigit(p.charAt(0)) && Character.isDigit(q.charAt(0)))
        c = new java.math.BigInteger(p).compareTo(new java.math.BigInteger(q));
      if (c != 0) return c;
    }
    return a.length() - b.length();
  }

  static class Track {
    String name, url;

    Track(String n, String u) {
      name = n;
      url = u;
    }
  }

  String name, key, parent, title, series = "", cover;
  double number = -1;
  ArrayList<Track> tracks = new ArrayList<>();

  Book(String n, String k, String p) {
    name = n;
    key = k;
    parent = p;
    title = n;
    Matcher m = NUM.matcher(n);
    if (m.find()) {
      number = Double.parseDouble(m.group());
      series = n.substring(0, m.start()).trim();
      String t = n.substring(m.end()).replaceFirst("^[ ._-]+", "");
      if (!t.isEmpty()) title = t;
    }
  }

  boolean follows(Book b) {
    return parent.equals(b.parent)
        && series.equalsIgnoreCase(b.series)
        && b.number >= 0
        && number > b.number;
  }

  static int compare(Book a, Book b) {
    int c = a.parent.compareTo(b.parent);
    if (c == 0) c = a.series.compareToIgnoreCase(b.series);
    if (c == 0) c = Double.compare(a.number, b.number);
    return c == 0 ? natural(a.name, b.name) : c;
  }
}
