package com.vexor.brain;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Sagt Bescheid, wenn es eine neuere Version gibt. Gefragt wird einmal pro Spielstart, gesendet wird dabei nur die eigene
 * Build-Nummer. Die Mod laedt selbst nichts herunter und fuehrt nichts aus, was nicht in dieser Jar steht: eine neue Version
 * holt sich jeder selbst auf der Website.
 */
public final class UpdateNotice implements ClientModInitializer {
   public static final String SITE = "https://vexorclient.pages.dev";
   private static final Logger LOG = LoggerFactory.getLogger("Vexor");
   private static volatile int localBuild;
   private static volatile int newerBuild;
   private static volatile boolean checked;

   public static int localBuild() {
      return localBuild;
   }

   /** Neuere Version auf der Website; 0 = keine bekannt. */
   public static int newerBuild() {
      return newerBuild;
   }

   public static boolean checked() {
      return checked;
   }

   @Override
   public void onInitializeClient() {
      localBuild = number(load("/vexor-build.properties").getProperty("build"));
      Properties brain = load("/vexor-brain.properties");
      String server = brain.getProperty("server", "").trim();
      Thread t = new Thread(() -> run(server, brain.getProperty("key", "").trim()), "Vexor-Update-Notice");
      t.setDaemon(true);
      t.setPriority(Thread.MIN_PRIORITY);
      t.start();
   }

   private static void run(String server, String key) {
      try {
         removeOlder();
      } catch (IOException | RuntimeException e) {
         LOG.info("[Vexor] Alte Fassung nicht entfernt: {}", e.toString());
      }

      try {
         Thread.sleep(20_000L);
         if (server.isEmpty() || localBuild <= 0) {
            return;
         }

         try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).followRedirects(HttpClient.Redirect.NEVER).build()) {
            HttpRequest ask = HttpRequest.newBuilder(URI.create(server + "/v1/update/latest?build=" + localBuild)).timeout(Duration.ofSeconds(15L))
               .header("x-vexor-key", key).header("User-Agent", "Vexor-Client").GET().build();
            HttpResponse<String> r = http.send(ask, HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() == 200) {
               JsonObject j = JsonParser.parseString(r.body()).getAsJsonObject();
               int build = j.get("build").getAsInt();
               if (build > localBuild) {
                  newerBuild = build;
                  tell(build);
               }
            }

            checked = r.statusCode() == 200 || r.statusCode() == 204;
         }
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      } catch (IOException | RuntimeException e) {
         LOG.debug("[Vexor] Versionsabfrage: {}", e.toString());
      }
   }

   private static void tell(int build) {
      Minecraft mc = Minecraft.getInstance();
      mc.execute(() -> {
         // Mit eingerichtetem Handy kommt die Mitteilung dort an.
         if (!com.vexor.phone.Phone.works() || !com.vexor.phone.Prefs.setUp) {
            SystemToast.addOrUpdate(mc.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
               Component.literal("New Vexor version " + build), Component.literal("Get it on vexorclient.pages.dev"));
         }
      });
   }

   /** Liegt nach einem Wechsel noch eine aeltere Vexor-Jar im selben Ordner, kommt sie weg. Andere Mods werden nicht angefasst. */
   private static void removeOlder() throws IOException {
      ModContainer mod = FabricLoader.getInstance().getModContainer("fpsextra").orElse(null);
      if (mod == null || mod.getOrigin().getKind() != ModOrigin.Kind.PATH || mod.getOrigin().getPaths().size() != 1) {
         return;
      }

      Path own = mod.getOrigin().getPaths().get(0).toAbsolutePath();
      if (!own.toString().toLowerCase(Locale.ROOT).endsWith(".jar") || !Files.isRegularFile(own)) {
         return;
      }

      try (DirectoryStream<Path> jars = Files.newDirectoryStream(own.getParent(), "*.jar")) {
         for (Path jar : jars) {
            int build = jar.toAbsolutePath().equals(own) ? 0 : vexorBuild(jar);
            if (build > 0 && build < localBuild) {
               Files.deleteIfExists(jar);
               LOG.info("[Vexor] Alte Fassung entfernt: {}", jar.getFileName());
            }
         }
      }
   }

   private static int vexorBuild(Path jar) {
      try (ZipFile z = new ZipFile(jar.toFile())) {
         ZipEntry mod = z.getEntry("fabric.mod.json");
         ZipEntry info = z.getEntry("vexor-build.properties");
         if (mod == null || info == null) {
            return 0;
         }

         try (InputStream a = z.getInputStream(mod); InputStream b = z.getInputStream(info)) {
            Properties p = new Properties();
            p.load(b);
            String id = JsonParser.parseString(new String(a.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().get("id").getAsString();
            return "fpsextra".equals(id) ? number(p.getProperty("build")) : 0;
         }
      } catch (IOException | RuntimeException notOurs) {
         return 0;
      }
   }

   private static Properties load(String res) {
      Properties p = new Properties();
      try (InputStream in = UpdateNotice.class.getResourceAsStream(res)) {
         if (in != null) {
            p.load(in);
         }
      } catch (IOException ignored) {
         // ohne Angaben gibt es keinen Hinweis
      }

      return p;
   }

   private static int number(String s) {
      try {
         return Integer.parseInt(s == null ? "" : s.trim());
      } catch (NumberFormatException e) {
         return 0;
      }
   }
}
