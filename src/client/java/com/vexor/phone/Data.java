package com.vexor.phone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Was das Handy sich merkt. {@link #mine} gehoert zum Konto und wandert in die Cloud (Spielstaende, Einstellungen, Apps),
 * {@link #here} bleibt auf diesem PC (Anmeldung, Spotify, Lautstaerke).
 *
 * Gelesen wird einmal, geschrieben erst zwei Sekunden nach der letzten Aenderung und nie auf dem Spielfaden.
 */
public final class Data {
   public static final Logger LOG = LoggerFactory.getLogger("Vexor Phone");
   public static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("vexor-phone");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
   private static final Path MINE = DIR.resolve("phone.json");
   private static final Path HERE = DIR.resolve("this-pc.json");
   public static JsonObject mine = new JsonObject();
   public static JsonObject here = new JsonObject();
   private static long mineChanged;
   private static long hereChanged;
   /** Zaehlt jede Aenderung am Konto-Teil; daran erkennt die Cloud, dass es etwas zu sichern gibt. */
   private static long revision;

   private Data() {
   }

   public static void load() {
      mine = read(MINE);
      here = read(HERE);
   }

   private static JsonObject read(Path file) {
      try {
         if (Files.isRegularFile(file)) {
            JsonElement e = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            if (e.isJsonObject()) {
               return e.getAsJsonObject();
            }
         }
      } catch (Exception e) {
         LOG.warn("[Vexor] Handy: {} ist nicht lesbar, es beginnt neu ({})", file.getFileName(), e.toString());
         try {
            // Nie still wegwerfen: die unlesbare Datei bleibt daneben liegen.
            Files.move(file, file.resolveSibling(file.getFileName() + ".kaputt"), StandardCopyOption.REPLACE_EXISTING);
         } catch (IOException ignored) {
         }
      }

      return new JsonObject();
   }

   public static synchronized void changed() {
      mineChanged = System.currentTimeMillis();
      revision++;
   }

   public static synchronized void changedHere() {
      hereChanged = System.currentTimeMillis();
   }

   public static synchronized long revision() {
      return revision;
   }

   /** Das Konto, dem der Stand auf diesem Handy gehoert; 0 = noch keinem. */
   public static long owner() {
      return number(section(here, "account"), "owner", 0L);
   }

   /** Der Konto-Teil als ein Stueck Text, so wie er in die Cloud geht. */
   public static synchronized String json() {
      return mine.toString();
   }

   /** Ein anderer Stand gilt: vom Server geholt oder zusammengefuehrt. */
   public static synchronized void replace(JsonObject other) {
      mine = other;
      changed();
   }

   /** Legt den Stand eines Kontos zur Seite, bevor ein anderer Spieler dieses Handy benutzt. */
   public static void park(long account) {
      write(DIR.resolve("phone-" + account + ".json"), json());
   }

   /** Holt den zur Seite gelegten Stand eines Kontos zurueck oder liefert null. */
   public static JsonObject unpark(long account) {
      Path file = DIR.resolve("phone-" + account + ".json");
      if (!Files.isRegularFile(file)) {
         return null;
      }

      JsonObject o = read(file);

      try {
         Files.deleteIfExists(file);
      } catch (IOException e) {
         LOG.warn("[Vexor] Handy: {} laesst sich nicht loeschen: {}", file.getFileName(), e.toString());
      }

      return o;
   }

   /** Jede Sekunde aus dem Hintergrund. */
   static void flush(boolean now) {
      String a = null;
      String b = null;
      synchronized (Data.class) {
         long t = System.currentTimeMillis();
         if (mineChanged != 0L && (now || t - mineChanged > 2000L)) {
            a = GSON.toJson(mine);
            mineChanged = 0L;
         }

         if (hereChanged != 0L && (now || t - hereChanged > 2000L)) {
            b = GSON.toJson(here);
            hereChanged = 0L;
         }
      }

      if (a != null) {
         write(MINE, a);
      }

      if (b != null) {
         write(HERE, b);
      }
   }

   private static void write(Path file, String text) {
      try {
         Files.createDirectories(file.getParent());
         Path temp = file.resolveSibling(file.getFileName() + ".neu");
         Files.writeString(temp, text, StandardCharsets.UTF_8);
         Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException e) {
         LOG.warn("[Vexor] Handy: {} laesst sich nicht speichern: {}", file.getFileName(), e.toString());
      }
   }

   // ------------------------------------------------------------ Lesen und Schreiben

   public static JsonObject section(JsonObject root, String name) {
      synchronized (Data.class) {
         JsonElement e = root.get(name);
         if (e == null || !e.isJsonObject()) {
            JsonObject o = new JsonObject();
            root.add(name, o);
            return o;
         }

         return e.getAsJsonObject();
      }
   }

   public static String text(JsonObject o, String key, String otherwise) {
      JsonElement e = o == null ? null : o.get(key);
      return e != null && e.isJsonPrimitive() ? e.getAsString() : otherwise;
   }

   public static long number(JsonObject o, String key, long otherwise) {
      try {
         JsonElement e = o == null ? null : o.get(key);
         return e != null && e.isJsonPrimitive() ? e.getAsLong() : otherwise;
      } catch (RuntimeException e) {
         return otherwise;
      }
   }

   public static float decimal(JsonObject o, String key, float otherwise) {
      try {
         JsonElement e = o == null ? null : o.get(key);
         return e != null && e.isJsonPrimitive() ? e.getAsFloat() : otherwise;
      } catch (RuntimeException e) {
         return otherwise;
      }
   }

   public static boolean flag(JsonObject o, String key, boolean otherwise) {
      JsonElement e = o == null ? null : o.get(key);
      return e != null && e.isJsonPrimitive() ? e.getAsBoolean() : otherwise;
   }

   /** Schreibt in den Konto-Teil; nur echte Aenderungen zaehlen. */
   public static void put(String section, String key, Object value) {
      if (set(section(mine, section), key, value)) {
         changed();
      }
   }

   public static void putHere(String section, String key, Object value) {
      if (set(section(here, section), key, value)) {
         changedHere();
      }
   }

   private static boolean set(JsonObject o, String key, Object value) {
      synchronized (Data.class) {
         JsonElement old = o.get(key);
         JsonElement now = value == null ? null : value instanceof JsonElement e ? e : GSON.toJsonTree(value);
         if (now == null) {
            return o.remove(key) != null;
         }

         if (now.equals(old)) {
            return false;
         }

         o.add(key, now);
         return true;
      }
   }
}
