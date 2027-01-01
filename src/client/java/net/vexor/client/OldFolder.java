package net.vexor.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleCategory;
import net.vexor.client.module.ModuleRegistry;
import net.fabricmc.loader.api.FabricLoader;

/** Bis b91 hiess der Ordner mit den Einstellungen anders. Beim ersten Start werden sie uebernommen; der alte Ordner bleibt liegen. */
final class OldFolder {
   /** Diese Dateien zusammen hat nur der Einstellungsordner dieser Mod, egal wie er heisst. */
   private static final List<String> OURS = List.of("modules.json", "hud_theme.json", "clickgui.json", "theme.json");

   private static boolean taken;

   private OldFolder() {
   }

   /** Der alte Ordner, an seinem Inhalt erkannt; null, wenn es keinen gibt. */
   private static Path find(Path config) throws IOException {
      try (Stream<Path> all = Files.list(config)) {
         return all.filter(d -> OURS.stream().allMatch(f -> Files.isRegularFile(d.resolve(f)))).findFirst().orElse(null);
      }
   }

   /** Die selbst gewaehlte Menuetaste unter dem neuen Namen eintragen, bevor Minecraft seine Einstellungen liest. */
   private static void menuKey(Path options, String before) throws IOException {
      if (!Files.isRegularFile(options)) {
         return;
      }

      String old = "key_key." + before + ".open_gui:";
      String now = "key_key.vexor.open_gui:";
      List<String> lines = new ArrayList<>(Files.readAllLines(options, StandardCharsets.UTF_8));
      if (lines.stream().anyMatch(l -> l.startsWith(now))) {
         return;
      }

      for (String line : List.copyOf(lines)) {
         if (line.startsWith(old)) {
            lines.add(now + line.substring(old.length()));
            Files.write(options, lines, StandardCharsets.UTF_8);
            return;
         }
      }
   }

   /** Texte kommen unter dem neuen Namen an. Fehlerberichte beginnen ausgeschaltet, auch wenn sie frueher an waren. */
   private static void copy(Path file, Path target, String before) throws IOException {
      if (file.endsWith("gui.ini")) {
         return; // Fensterlagen des alten Menues, entstehen neu
      }

      if (!file.toString().endsWith(".json")) {
         Files.copy(file, target);
         return;
      }

      String big = Character.toUpperCase(before.charAt(0)) + before.substring(1);
      String text = Files.readString(file).replace(before, "vexor").replace(big, "Vexor");
      try {
         JsonElement root = JsonParser.parseString(text);
         clean(root, Set.of());
         text = new GsonBuilder().setPrettyPrinting().create().toJson(root);
      } catch (JsonParseException broken) {
         // so lassen, wie es ist
      }

      Files.writeString(target, text);
   }

   /** In jeder Liste "modules" bleibt nur, was es noch gibt; "ai-reports" faengt neu an. */
   private static void clean(JsonElement at, Set<String> known) {
      if (at instanceof JsonArray list) {
         list.forEach(one -> clean(one, known));
      } else if (at instanceof JsonObject o) {
         if (o.get("modules") instanceof JsonObject modules && !modules.has("modules")) {
            for (String id : List.copyOf(modules.keySet())) {
               if (id.equals("ai-reports") || !known.isEmpty() && !known.contains(id)) {
                  modules.remove(id);
               }
            }
         }

         for (String key : List.copyOf(o.keySet())) {
            if (key.startsWith("##panel_") && !key.equals("##panel_search") && ModuleCategory.values().stream().noneMatch(c -> key.equals("##panel_" + c.name()))) {
               o.remove(key);
               continue;
            }

            clean(o.get(key), known);
         }
      }
   }

   /** Nach der Uebernahme, sobald alle Funktionen bekannt sind: aus Einstellungen und Profilen verschwindet, was es nicht mehr gibt. */
   static void tidy() {
      Path folder = FabricLoader.getInstance().getConfigDir().resolve("vexor");
      if (!taken || !Files.isDirectory(folder)) {
         return;
      }

      Set<String> known = ModuleRegistry.all().stream().map(ClientModule::id).collect(Collectors.toSet());
      try (Stream<Path> all = Files.walk(folder)) {
         for (Path file : all.filter(p -> p.toString().endsWith(".json")).toList()) {
            JsonElement root = JsonParser.parseString(Files.readString(file));
            clean(root, known);
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(root));
         }
      } catch (IOException | RuntimeException e) {
         VexorClientMod.LOGGER.warn("[Vexor] Profile nicht aufgeraeumt: {}", e.toString());
      }
   }

   static void take() {
      Path config = FabricLoader.getInstance().getConfigDir();
      Path to = config.resolve("vexor");
      if (Files.exists(to)) {
         return;
      }

      Path from;
      try {
         from = find(config);
      } catch (IOException | RuntimeException e) {
         VexorClientMod.LOGGER.warn("[Vexor] Alte Einstellungen nicht gefunden: {}", e.toString());
         return;
      }

      if (from == null) {
         return;
      }

      String before = from.getFileName().toString();
      try {
         menuKey(FabricLoader.getInstance().getGameDir().resolve("options.txt"), before);
      } catch (IOException | RuntimeException e) {
         VexorClientMod.LOGGER.warn("[Vexor] Menuetaste nicht uebernommen: {}", e.toString());
      }

      taken = true;
      try (Stream<Path> all = Files.walk(from)) {
         List<Path> files = all.toList();
         for (Path file : files) {
            Path target = to.resolve(from.relativize(file).toString());
            if (Files.isDirectory(file)) {
               Files.createDirectories(target);
            } else {
               copy(file, target, before);
            }
         }
      } catch (IOException | RuntimeException e) {
         VexorClientMod.LOGGER.warn("[Vexor] Alte Einstellungen nicht uebernommen: {}", e.toString());
      }
   }
}
