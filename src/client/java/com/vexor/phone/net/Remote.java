package com.vexor.phone.net;

import com.vexor.phone.Data;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Bilder aus dem Netz: Fotos der Spieler und Titelbilder. Jedes wird einmal geladen und liegt danach auf der Festplatte, dort
 * hoechstens {@link #MOST} Bytes; die am laengsten nicht angesehenen gehen zuerst. Hoechstens vier laden gleichzeitig.
 */
public final class Remote {
   private static final Path DIR = Data.DIR.resolve("bilder");
   private static final long MOST = 250_000_000L;
   private static final int BIGGEST = 6_000_000;
   private static final int SIDE_BY_SIDE = 4;
   /** So beginnen die Dateien der Titelbilder; Fotos der Spieler tragen nur Ziffern und a bis f, Zeichen von Seiten ein w. */
   private static final String COVER = "titel-";

   private static final class File {
      final Path path;
      final URI from;
      boolean there;
      boolean loading;
      boolean gone;
      long retryAt;
      int tries;
      long touched;

      File(Path path, URI from) {
         this.path = path;
         this.from = from;
      }
   }

   private static final Map<String, File> FILES = new HashMap<>();
   /** Adresse und Dateiname dazu; Listen fragen in jedem Bild danach. */
   private static final Map<String, String> NAMES = new HashMap<>();
   private static final ArrayDeque<File> WAITING = new ArrayDeque<>();
   private static int running;
   private static boolean tidied;

   private Remote() {
   }

   /** Ein Foto vom Vexor-Server; null, solange es laedt. */
   public static Tex photo(String id, int side) {
      return id.isEmpty() ? null : picture(id, side, () -> URI.create(Cloud.base() + "/v1/media/" + id));
   }

   /** Gibt es dieses Foto nicht mehr? */
   public static boolean gone(String id) {
      File f = FILES.get(id);
      return f != null && f.gone;
   }

   /** Ein Bild irgendwo im Netz, zum Beispiel das Zeichen einer Seite; nur ueber https. */
   public static Tex web(String url, int side) {
      if (url == null || !url.startsWith("https://")) {
         return null;
      }

      return picture(name("w", url), side, () -> URI.create(url));
   }

   /** Ein Titelbild von Spotify. Es liegt nur kurz auf der Festplatte: hoechstens einen Tag, und nie laenger als die Verbindung zum Konto. */
   public static Tex cover(String url, int side) {
      return url == null || !Spotify.picture(url) ? null : picture(name(COVER, url), side, () -> URI.create(url));
   }

   /** Die Datei zu einem Titelbild, falls sie schon hier liegt. */
   public static Path coverFile(String url) {
      return file(name(COVER, url));
   }

   /** Beim Spielstart, im Hintergrund: Titelbilder von gestern gehen. */
   public static void freshen() {
      sweep(System.currentTimeMillis() - 86_400_000L);
   }

   /** Das Konto ist getrennt: alle Titelbilder verschwinden, aus dem Speicher und von der Festplatte. */
   static void dropCovers() {
      FILES.keySet().removeIf(k -> k.startsWith(COVER));
      WAITING.removeIf(f -> f.path.getFileName().toString().startsWith(COVER));
      Pictures.forgetAll(DIR.resolve(COVER).toString());
      Pictures.background(() -> sweep(Long.MAX_VALUE));
   }

   /** Loescht Titelbilder, die aelter sind als dieser Zeitpunkt. */
   private static void sweep(long before) {
      try (Stream<Path> s = Files.isDirectory(DIR) ? Files.list(DIR) : Stream.empty()) {
         for (Path p : s.filter(p -> p.getFileName().toString().startsWith(COVER)).toList()) {
            if (Files.getLastModifiedTime(p).toMillis() < before) {
               Files.deleteIfExists(p);
            }
         }
      } catch (IOException | java.io.UncheckedIOException e) {
         Data.LOG.warn("[Vexor] Handy: Titelbilder lassen sich nicht loeschen: {}", e.toString());
      }
   }

   /** Die Datei zu einem Foto, falls sie schon hier liegt. */
   public static Path file(String id) {
      File f = FILES.get(id);
      return f != null && f.there ? f.path : null;
   }

   /** Der Dateiname zu einer Adresse, mit dem Anfang, der die Art des Bildes verraet. */
   private static String name(String kind, String url) {
      String known = NAMES.get(url);
      if (known != null && known.startsWith(kind)) {
         return known;
      }

      if (NAMES.size() > 2_000) {
         NAMES.clear();
      }

      try {
         String s = kind + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(url.getBytes(StandardCharsets.UTF_8)), 0, 16);
         NAMES.put(url, s);
         return s;
      } catch (NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }
   }

   private static Tex picture(String key, int side, java.util.function.Supplier<URI> from) {
      File f = FILES.get(key);
      long now = System.currentTimeMillis();
      if (f == null) {
         f = new File(DIR.resolve(key + ".jpg"), from.get());
         f.there = Files.isRegularFile(f.path);
         FILES.put(key, f);
      }

      if (f.there) {
         if (now - f.touched > 3_600_000L) {
            // Zuletzt angesehen: danach richtet sich, was beim Aufraeumen bleiben darf.
            f.touched = now;
            Path p = f.path;
            Pictures.background(() -> {
               try {
                  Files.setLastModifiedTime(p, FileTime.fromMillis(now));
               } catch (IOException ignored) {
                  // Dann gilt eben das alte Datum.
               }
            });
         }

         return Pictures.received(f.path, side);
      }

      if (!f.loading && !f.gone && now > f.retryAt) {
         f.loading = true;
         WAITING.addFirst(f);
         next();
      }

      return null;
   }

   private static void next() {
      while (running < SIDE_BY_SIDE && !WAITING.isEmpty()) {
         File f = WAITING.poll();
         running++;
         HttpRequest r;

         try {
            r = HttpRequest.newBuilder(f.from).timeout(Duration.ofSeconds(25L)).header("User-Agent", "VexorPhone").GET().build();
         } catch (IllegalArgumentException e) {
            f.gone = true;
            running--;
            continue;
         }

         Cloud.http().sendAsync(r, BodyHandlers.ofByteArray()).whenComplete((a, e) -> {
            boolean good = false;
            boolean never = false;
            if (a != null) {
               byte[] b = a.body();
               never = a.statusCode() == 404 || a.statusCode() == 403 || a.statusCode() == 410;
               if (a.statusCode() == 200 && b.length > 100 && b.length < BIGGEST) {
                  good = write(f.path, b);
               }
            }

            boolean there = good;
            boolean missing = never;
            Cloud.game(() -> {
               running--;
               f.loading = false;
               f.there = there;
               f.gone = missing;
               f.retryAt = System.currentTimeMillis() + Math.min(120_000L, 3_000L << Math.min(f.tries++, 6));
               next();
            });
         });
      }
   }

   private static boolean write(Path to, byte[] b) {
      try {
         Files.createDirectories(DIR);
         tidy();
         Path temp = to.resolveSibling(to.getFileName() + "." + Thread.currentThread().threadId() + ".neu");
         Files.write(temp, b);
         Files.move(temp, to, StandardCopyOption.REPLACE_EXISTING);
         return true;
      } catch (IOException e) {
         Data.LOG.warn("[Vexor] Handy: Bild laesst sich nicht ablegen: {}", e.toString());
         return false;
      }
   }

   /** Einmal je Spielstart: haelt den Ordner klein. */
   private static synchronized void tidy() throws IOException {
      if (tidied) {
         return;
      }

      tidied = true;
      List<Path> all = new ArrayList<>();
      try (Stream<Path> s = Files.list(DIR)) {
         s.forEach(all::add);
      }

      Map<Path, Long> age = new HashMap<>();
      long size = 0L;

      for (Path p : all) {
         age.put(p, Files.getLastModifiedTime(p).toMillis());
         size += Files.size(p);
      }

      all.sort(Comparator.comparingLong(age::get));

      for (Path p : all) {
         if (size <= MOST) {
            break;
         }

         size -= Files.size(p);
         Files.deleteIfExists(p);
      }
   }
}
