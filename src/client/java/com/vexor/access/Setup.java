package com.vexor.access;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Die Auswahl des Spielers. Sie liegt in config\vexor-setup.json und bleibt deshalb bei jedem Update erhalten. Hier steht nur, was
 * jemand haben moechte, nie, was er haben darf: das entscheidet Access.
 */
public final class Setup {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("vexor-setup.json");
   private static final Setup INSTANCE = load();
   public volatile boolean doneFree;
   public volatile boolean doneVip;
   public volatile boolean fps = true;
   public volatile boolean visuals = true;
   public volatile String theme = "vexor";
   /** Stand auf dem Server; dirty = hier geaendert und noch nicht dort gespeichert. */
   volatile long rev;
   volatile boolean dirty;
   /** Minecraft-Einstellungen, wie sie vor dem FPS Boost waren. */
   JsonObject vanilla = new JsonObject();
   /** Dasselbe fuer den Boost Mode. */
   JsonObject turbo = new JsonObject();

   private Setup() {
   }

   public static Setup get() {
      return INSTANCE;
   }

   private static Setup load() {
      Setup s = new Setup();
      try {
         if (Files.isRegularFile(FILE)) {
            JsonObject o = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();
            s.doneFree = bool(o, "doneFree", false);
            s.doneVip = bool(o, "doneVip", false);
            s.fps = bool(o, "fps", true);
            s.visuals = bool(o, "visuals", true);
            s.theme = o.has("theme") ? Themes.of(o.get("theme").getAsString()).id() : "vexor";
            s.rev = o.has("rev") ? o.get("rev").getAsLong() : 0L;
            s.dirty = bool(o, "dirty", false);
            if (o.has("turbo") && o.get("turbo").isJsonObject()) {
               s.turbo = o.getAsJsonObject("turbo");
            }

            if (o.has("vanilla") && o.get("vanilla").isJsonObject()) {
               s.vanilla = o.getAsJsonObject("vanilla");
            }
         }
      } catch (IOException | RuntimeException broken) {
         // Kaputte Datei: Vorgaben nehmen und das Setup noch einmal zeigen.
         return new Setup();
      }

      return s;
   }

   static boolean bool(JsonObject o, String key, boolean fallback) {
      return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsBoolean() : fallback;
   }

   public synchronized void save() {
      JsonObject o = new JsonObject();
      o.addProperty("doneFree", this.doneFree);
      o.addProperty("doneVip", this.doneVip);
      o.addProperty("fps", this.fps);
      o.addProperty("visuals", this.visuals);
      o.addProperty("theme", this.theme);
      o.addProperty("rev", this.rev);
      o.addProperty("dirty", this.dirty);
      o.add("vanilla", this.vanilla);
      o.add("turbo", this.turbo);
      write(FILE, GSON.toJson(o));
   }

   static void write(Path file, String text) {
      try {
         Files.createDirectories(file.getParent());
         Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
         Files.writeString(tmp, text, StandardCharsets.UTF_8);
         try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (IOException notAtomic) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
         }
      } catch (IOException e) {
         Access.LOG.warn("[Vexor] {} konnte nicht gespeichert werden: {}", file.getFileName(), e.toString());
      }
   }

   /** Auswahl wurde im Mod-Menue geaendert: speichern, senden, anwenden. */
   public void markChanged() {
      this.dirty = true;
      this.save();
      Access.changed();
   }
}
