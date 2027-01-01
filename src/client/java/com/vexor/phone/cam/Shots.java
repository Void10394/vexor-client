package com.vexor.phone.cam;

import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.ui.Tx;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Die eigenen Fotos und Videos: ganz normale Dateien im Screenshot-Ordner, neueste zuerst. */
public final class Shots {
   public static final Path DIR = FabricLoader.getInstance().getGameDir().resolve("screenshots").resolve("Vexor Phone");
   private static final Path POSTERS = Data.DIR.resolve("vorschau");
   private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
   private static volatile List<Shot> all = List.of();
   private static volatile boolean loaded;

   public record Shot(Path file, boolean film, long time, long size) {
      public String name() {
         return this.file.getFileName().toString();
      }
   }

   private Shots() {
   }

   public static List<Shot> all() {
      return all;
   }

   public static boolean loaded() {
      return loaded;
   }

   public static Shot latest() {
      List<Shot> l = all;
      return l.isEmpty() ? null : l.get(0);
   }

   /** Liest den Ordner im Hintergrund neu. */
   public static void refresh() {
      Pictures.background(Shots::read);
   }

   private static void read() {
      List<Shot> found = new ArrayList<>();
      if (Files.isDirectory(DIR)) {
         try (Stream<Path> files = Files.list(DIR)) {
            files.forEach(f -> {
               String n = f.getFileName().toString().toLowerCase(Locale.ROOT);
               boolean film = n.endsWith(".mp4");
               if (!n.startsWith(".") && (film || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png"))) {
                  try {
                     long size = Files.size(f);
                     if (size > 0L) {
                        found.add(new Shot(f, film, Files.getLastModifiedTime(f).toMillis(), size));
                     }
                  } catch (IOException ignored) {
                     // Gerade geloescht oder gesperrt: beim naechsten Mal.
                  }
               }
            });
         } catch (IOException e) {
            Data.LOG.warn("[Vexor] Fotos: Ordner nicht lesbar: {}", e.toString());
         }
      }

      found.sort(Comparator.comparingLong(Shot::time).reversed());
      all = List.copyOf(found);
      loaded = true;
   }

   /** Freier Dateiname fuer eine neue Aufnahme. */
   static Path next(String ending) {
      String base = "VP_" + NAME.format(LocalDateTime.now());
      Path f = DIR.resolve(base + ending);

      for (int i = 2; Files.exists(f); i++) {
         f = DIR.resolve(base + "_" + i + ending);
      }

      return f;
   }

   /** Legt Bilder vom PC zu den Fotos; Formate, die nicht jeder kennt, werden zu JPG. */
   public static void keep(List<Path> files) {
      Pictures.background(() -> {
         int good = 0;
         for (Path f : files) {
            try {
               String n = f.getFileName().toString().toLowerCase(Locale.ROOT);
               byte[] data = Files.readAllBytes(f);
               BufferedImage image = Pictures.own(data, 4096);
               if (image != null) {
                  String kind = n.substring(Math.max(0, n.lastIndexOf('.')));
                  boolean same = kind.equals(".jpg") || kind.equals(".jpeg") || kind.equals(".png");
                  Files.createDirectories(DIR);
                  Files.write(next(same ? kind : ".jpg"), same ? data : Pictures.fine(image, 0.94F));
                  good++;
               }
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
               Data.LOG.warn("[Vexor] Fotos: ein Bild liess sich nicht uebernehmen: {}", e.toString());
            }
         }

         read();
         int n = good;
         Minecraft.getInstance().execute(() -> Phone.os.ui.toast(
            n == 0
               ? Tx.t("This picture could not be read.", "Dieses Bild ließ sich nicht lesen.")
               : n == 1 ? Tx.t("Saved to Photos", "In „Fotos“ gesichert") : n + Tx.t(" pictures saved to Photos", " Bilder in „Fotos“ gesichert")
         ));
      });
   }

   public static void delete(Shot s) {
      List<Shot> rest = new ArrayList<>(all);
      rest.remove(s);
      all = List.copyOf(rest);
      Pictures.background(() -> {
         try {
            Files.deleteIfExists(s.file);
            Files.deleteIfExists(poster(s.file));
         } catch (IOException e) {
            Data.LOG.warn("[Vexor] Fotos: {} liess sich nicht loeschen: {}", s.name(), e.toString());
            read();
         }
      });
   }

   /** Bild einer Aufnahme; bei Videos das erste Bild. Null, solange es laedt. */
   public static Tex picture(Shot s, int side) {
      if (!s.film) {
         return Pictures.file(s.file, side);
      }

      return Pictures.get("film " + s.file, side, () -> posterBytes(s.file));
   }

   private static Path poster(Path film) {
      return POSTERS.resolve(film.getFileName() + ".jpg");
   }

   private static byte[] posterBytes(Path film) {
      Path kept = poster(film);

      try {
         if (Files.isRegularFile(kept)) {
            return Files.readAllBytes(kept);
         }

         byte[] made = Movie.poster(film);
         if (made != null) {
            Files.createDirectories(POSTERS);
            Files.write(kept, made);
         }

         return made;
      } catch (IOException e) {
         return null;
      }
   }
}
