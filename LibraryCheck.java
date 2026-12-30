package app.folio;

import java.io.*;
import java.util.*;

class LibraryCheck {
  public static void main(String[] args) {
    List<Book> list = new ArrayList<>();
    int total = 0;
    for (File f : new File(args[0]).listFiles())
      if (f.isDirectory()) {
        Book b = new Book(f.getName(), f.getPath(), args[0]);
        for (File t : f.listFiles())
          if (Book.audio(t.getName())) b.tracks.add(new Book.Track(t.getName(), t.getPath()));
        b.tracks.sort((a, c) -> Book.natural(a.name, c.name));
        if (b.tracks.isEmpty()) throw new AssertionError(f);
        total += b.tracks.size();
        list.add(b);
      }
    list.sort(Book::compare);
    for (int i = 0; i < list.size(); i++) {
      Book b = list.get(i);
      if (i > 0 && !b.follows(list.get(i - 1))) throw new AssertionError(b.name);
      System.out.println(b.title + " " + b.tracks.size() + " " + b.tracks.get(0).name);
    }
    if (Book.natural("Chapter 10", "Chapter 2") <= 0 || list.isEmpty()) throw new AssertionError();
    System.out.println(list.size() + " books / " + total + " tracks");
  }
}
