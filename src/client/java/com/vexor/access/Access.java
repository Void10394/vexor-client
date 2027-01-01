package com.vexor.access;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.vexor.vip.VipState;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.Properties;
import java.util.function.Consumer;
import net.vexor.client.module.ClientModule;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * FREE oder VIP+? Die einzige Quelle ist die Rolle auf dem Vexor-Discord. Das Backend fragt sie ab und unterschreibt die Antwort
 * zusammen mit einer Zufallszahl von hier. Der Status steht nur im Arbeitsspeicher und laeuft nach zehn Minuten ohne neue Antwort ab;
 * auf der Festplatte liegt nur der Anmeldeschluessel, der allein nichts freischaltet.
 */
public final class Access {
   static final Logger LOG = LoggerFactory.getLogger("Fps Extra");
   private static final String MAGIC = "vexor-access-v1";
   private static final long MAX_TTL_SEC = 600L;
   private static final long RECHECK_MS = 120_000L;
   private static final Path TOKENS = FabricLoader.getInstance().getConfigDir().resolve("vexor-session.json");
   private static final Object WAKE = new Object();
   private static final SecureRandom RANDOM = new SecureRandom();
   private static HttpClient http;
   private static String server = "";
   private static String key = "";
   private static PublicKey publicKey;
   private static boolean started;

   public enum Status { STARTING, SIGNED_OUT, VERIFIED, OFFLINE, UNAVAILABLE }

   private record Grant(String uuid, boolean vip, long until) {
   }

   private static volatile Grant grant;
   private static volatile Status status = Status.STARTING;
   private static volatile String message = "";
   private static volatile String username = "";
   private static volatile boolean member;
   private static volatile boolean eggOpened;
   private static volatile long verifiedAt;
   private static volatile boolean checking;
   private static volatile String linkCode = "";
   private static volatile String linkUrl = "";
   private static volatile String device;
   private static volatile long linkUntil;
   private static volatile boolean linkBusy;
   private static volatile boolean force;
   private static volatile long revision;

   private Access() {
   }

   // ------------------------------------------------------------ Abfragen

   public static boolean vip() {
      Grant g = grant;
      return g != null && g.vip && System.nanoTime() - g.until < 0L;
   }

   /** Darf und soll diese Funktion laufen? */
   public static boolean allows(ClientModule module) {
      Setup s = Setup.get();
      return switch (Groups.of(module)) {
         case CORE, STANDARD -> true;
         case FPS -> s.fps;
         case VISUALS -> s.visuals && vip();
         case UNKNOWN -> false;
      };
   }

   public static Status status() {
      return status;
   }

   public static String message() {
      return message;
   }

   public static String username() {
      return username;
   }

   public static boolean member() {
      return member;
   }

   public static boolean eggOpened() {
      return eggOpened;
   }

   public static boolean checking() {
      return checking;
   }

   public static long verifiedAt() {
      return verifiedAt;
   }

   public static boolean linking() {
      return linkBusy || device != null;
   }

   public static String linkCode() {
      return linkCode;
   }

   public static boolean signedIn() {
      return !token(VipState.sessionUuid()).isEmpty();
   }

   /** Zaehlt hoch, wenn sich Status oder Auswahl geaendert haben. */
   public static long revision() {
      return revision;
   }

   public static synchronized void changed() {
      revision++;
   }

   // ------------------------------------------------------------ Start

   public static synchronized void start() {
      if (started) {
         return;
      }

      started = true;
      Properties p = new Properties();
      try (InputStream in = Access.class.getResourceAsStream("/vexor-brain.properties")) {
         if (in != null) {
            p.load(in);
         }

         server = strip(p.getProperty("server", "").trim());
         key = p.getProperty("key", "").trim();
         publicKey = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(p.getProperty("updateKey", "").trim())));
      } catch (Exception e) {
         publicKey = null;
      }

      if (server.isEmpty() || publicKey == null) {
         status = Status.UNAVAILABLE;
         message = "Discord verification is not available in this build.";
         return;
      }

      http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).followRedirects(HttpClient.Redirect.NEVER).build();
      Thread t = new Thread(Access::loop, "Vexor-Access");
      t.setDaemon(true);
      t.setPriority(Thread.MIN_PRIORITY);
      t.start();
   }

   private static void loop() {
      String lastUuid = "";
      long next = 0L;
      while (true) {
         try {
            String uuid = VipState.sessionUuid();
            if (!uuid.equals(lastUuid)) {
               // Konto gewechselt: der Status des alten gilt nicht weiter.
               lastUuid = uuid;
               next = 0L;
               Grant g = grant;
               if (g != null && !g.uuid.equals(uuid)) {
                  drop();
               }
            }

            if (device != null) {
               pollLink(uuid);
            }

            long now = System.currentTimeMillis();
            if (!uuid.isEmpty() && (force || now >= next)) {
               boolean asked = force;
               force = false;
               next = now + (check(uuid, asked) ? RECHECK_MS : 20_000L);
            }

            if (Setup.get().dirty && status == Status.VERIFIED) {
               pushConfig(uuid);
            }
         } catch (Throwable e) {
            LOG.debug("[Vexor] Zugang: {}", e.toString());
         }

         synchronized (WAKE) {
            try {
               WAKE.wait(device != null ? 2000L : 1000L);
            } catch (InterruptedException e) {
               return;
            }
         }
      }
   }

   private static void drop() {
      grant = null;
      username = "";
      member = false;
      eggOpened = false;
      verifiedAt = 0L;
      changed();
   }

   private static void wake() {
      synchronized (WAKE) {
         WAKE.notifyAll();
      }
   }

   public static void checkNow() {
      force = true;
      wake();
   }

   // ------------------------------------------------------------ Pruefung

   /** true = Antwort erhalten (auch "FREE"), false = Server nicht erreichbar. */
   private static boolean check(String uuid, boolean asked) {
      String token = token(uuid);
      if (token.isEmpty()) {
         if (status != Status.SIGNED_OUT) {
            status = Status.SIGNED_OUT;
            drop();
         }

         return true;
      }

      checking = true;
      try {
         byte[] raw = new byte[24];
         RANDOM.nextBytes(raw);
         String nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
         JsonObject body = new JsonObject();
         body.addProperty("nonce", nonce);
         body.addProperty("uuid", uuid);
         if (asked) {
            body.addProperty("now", true);
         }

         long sentAt = System.nanoTime();
         Reply r = post("/v1/access/check", body, token);
         if (r.status == 401 || r.status == 403) {
            if (r.status == 401 && !"signed_out".equals(r.error())) {
               throw new IOException("HTTP 401");
            }

            saveToken(uuid, "");
            status = Status.SIGNED_OUT;
            message = r.text("Please connect Discord again.");
            drop();
            return true;
         }

         if (r.status != 200) {
            offline(r.text("The verification server is not answering right now."));
            return false;
         }

         accept(r.json, uuid, nonce, sentAt);
         return true;
      } catch (Exception e) {
         offline("The verification server cannot be reached. Trying again automatically.");
         return false;
      } finally {
         checking = false;
      }
   }

   private static void offline(String text) {
      // Kein VIP+ auf Verdacht: ein bestaetigter Status bleibt nur, bis er ablaeuft.
      message = text;
      status = Status.OFFLINE;
   }

   private static void accept(JsonObject j, String uuid, String nonce, long asked) throws Exception {
      String tier = str(j, "tier");
      String discord = str(j, "discordId");
      long ttl = j.get("ttl").getAsLong();
      String signed = String.join("\n", MAGIC, uuid, nonce, discord, tier, Long.toString(ttl)) + "\n";
      Signature s = Signature.getInstance("Ed25519");
      s.initVerify(publicKey);
      s.update(signed.getBytes(StandardCharsets.UTF_8));
      if (!uuid.equals(str(j, "uuid")) || !nonce.equals(str(j, "nonce")) || !s.verify(Base64.getDecoder().decode(str(j, "sig")))) {
         throw new IOException("Unterschrift ungueltig");
      }

      boolean before = vip();
      boolean vip = "vip".equals(tier);
      String name = str(j, "username");
      boolean news = before != vip || !name.equals(username) || status != Status.VERIFIED;
      username = name;
      member = Setup.bool(j, "member", false);
      eggOpened = Setup.bool(j, "eggOpened", false);
      verifiedAt = System.currentTimeMillis();
      takeConfig(j, vip);
      grant = new Grant(uuid, vip, asked + Math.min(MAX_TTL_SEC, Math.max(0L, ttl)) * 1_000_000_000L);
      status = Status.VERIFIED;
      message = "";
      if (news) {
         LOG.info("[Vexor] Discord bestaetigt: {}", vip ? "VIP+" : "FREE");
         changed();
      }
   }

   private static long freeRev;

   /** Auf der Website geaendert? Die neuere Auswahl gewinnt, eine noch nicht gesendete von hier geht vor. */
   private static void takeConfig(JsonObject j, boolean vip) {
      Setup s = Setup.get();
      long rev = j.has("configRev") ? j.get("configRev").getAsLong() : 0L;
      if (s.dirty || rev <= s.rev || !(j.get("config") instanceof JsonObject c)) {
         return;
      }

      // Ohne VIP+ schickt der Server nur einen Teil. Dieser Stand gilt nicht als uebernommen, sonst fehlt der Rest, sobald die Rolle da ist.
      if (!vip && rev <= freeRev) {
         return;
      }

      s.fps = Setup.bool(c, "fps", s.fps);
      if (!vip) {
         freeRev = rev;
      } else {
         s.rev = rev;
         s.visuals = Setup.bool(c, "visuals", s.visuals);
         Themes theme = Themes.of(str(c, "theme"));
         if (!theme.id().equals(s.theme)) {
            s.theme = theme.id();
            Minecraft.getInstance().execute(theme::apply);
         }
      }

      s.save();
      changed();
   }

   private static void pushConfig(String uuid) throws Exception {
      Setup s = Setup.get();
      JsonObject c = new JsonObject();
      c.addProperty("fps", s.fps);
      c.addProperty("visuals", s.visuals);
      c.addProperty("theme", s.theme);
      s.dirty = false;
      Reply r = null;
      try {
         r = post("/v1/access/config", c, token(uuid));
      } finally {
         if (r == null || r.status != 200) {
            s.dirty = true;
         }
      }

      if (r.status == 200) {
         s.rev = r.json.get("configRev").getAsLong();
         s.save();
      } else {
         Thread.sleep(5000L);
      }
   }

   // ------------------------------------------------------------ Discord verbinden

   public static void connect() {
      if (linkBusy || http == null) {
         return;
      }

      if (device != null && System.currentTimeMillis() < linkUntil) {
         open(linkUrl);
         return;
      }

      linkBusy = true;
      message = "";
      async(() -> {
         try {
            JsonObject body = new JsonObject();
            body.addProperty("name", VipState.sessionName());
            body.addProperty("uuid", VipState.sessionUuid());
            Reply r = post("/v1/access/link", body, "");
            if (r.status != 200) {
               message = r.text("Discord verification is not available right now. You can keep using VEXOR FREE.");
               return;
            }

            String url = str(r.json, "url");
            if (!url.startsWith("https://") && !url.startsWith("http://127.0.0.1:")) {
               throw new IOException("Adresse");
            }

            linkCode = str(r.json, "code");
            linkUrl = url;
            linkUntil = System.currentTimeMillis() + r.json.get("expires").getAsLong() * 1000L;
            device = str(r.json, "device");
            open(url);
         } catch (Exception e) {
            message = "The verification server cannot be reached. Please try again in a moment.";
         } finally {
            linkBusy = false;
            wake();
         }
      });
   }

   public static void cancelLink() {
      device = null;
      linkCode = "";
   }

   private static void pollLink(String uuid) {
      String d = device;
      if (d == null) {
         return;
      }

      if (System.currentTimeMillis() > linkUntil) {
         cancelLink();
         message = "The sign-in has expired. Please start again.";
         return;
      }

      try {
         JsonObject body = new JsonObject();
         body.addProperty("device", d);
         Reply r = post("/v1/access/poll", body, "");
         if (r.status == 200 && r.json.has("token")) {
            saveToken(uuid, str(r.json, "token"));
            if (d.equals(device)) {
               cancelLink();
            }

            force = true;
         } else if (r.status == 410) {
            cancelLink();
            message = r.text("The sign-in has expired. Please start again.");
         }
      } catch (Exception retry) {
         // naechste Runde
      }
   }

   public static void disconnect() {
      String uuid = VipState.sessionUuid();
      String token = token(uuid);
      saveToken(uuid, "");
      status = Status.SIGNED_OUT;
      message = "";
      drop();
      async(() -> {
         try {
            post("/v1/access/logout", new JsonObject(), token);
         } catch (Exception ignored) {
            // laeuft auf dem Server von selbst ab
         }
      });
   }

   // ------------------------------------------------------------ Easter Egg und Tageskiste

   public record Result(boolean ok, boolean won, boolean granted, boolean ready, long waitSec, String text) {
   }

   public static void openEgg(Consumer<Result> done) {
      roll("/v1/egg/open", r -> {
         if (r.ok) {
            eggOpened = true;
            if (r.won) {
               checkNow();
            }
         }

         done.accept(r);
      });
   }

   public static void openChest(Consumer<Result> done) {
      roll("/v1/chest/open", done);
   }

   private static void roll(String path, Consumer<Result> done) {
      async(() -> {
         Result out;
         try {
            Reply r = post(path, new JsonObject(), token(VipState.sessionUuid()));
            out = r.status == 200
               ? new Result(true, Setup.bool(r.json, "won", false), Setup.bool(r.json, "granted", false), Setup.bool(r.json, "ready", true), r.json.has("waitSec") ? r.json.get("waitSec").getAsLong() : 0L, "")
               : new Result(false, false, false, r.status >= 500 || r.status == 429, 0L, r.text("That did not work. Please try again in a moment."));
         } catch (Exception e) {
            out = new Result(false, false, false, true, 0L, "The Vexor server cannot be reached. Nothing was used up, please try again later.");
         }

         Result result = out;
         Minecraft.getInstance().execute(() -> done.accept(result));
      });
   }

   // ------------------------------------------------------------ Netz und Schluessel

   private record Reply(int status, JsonObject json) {
      String error() {
         return str(this.json, "error");
      }

      String text(String fallback) {
         String m = str(this.json, "message");
         return m.isEmpty() || m.length() > 220 ? fallback : m;
      }
   }

   private static Reply post(String path, JsonObject body, String token) throws Exception {
      if (http == null) {
         throw new IOException("aus");
      }

      HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(server + path)).timeout(Duration.ofSeconds(15L))
         .header("content-type", "application/json").header("x-vexor-key", key).header("User-Agent", "Vexor-Client");
      if (!token.isEmpty()) {
         b.header("authorization", "Bearer " + token);
      }

      HttpResponse<String> r = http.send(b.POST(HttpRequest.BodyPublishers.ofString(body.toString())).build(), HttpResponse.BodyHandlers.ofString());
      JsonObject j = new JsonObject();
      try {
         JsonElement e = JsonParser.parseString(r.body());
         if (e.isJsonObject()) {
            j = e.getAsJsonObject();
         }
      } catch (RuntimeException notJson) {
         if (r.statusCode() == 200) {
            throw new IOException("keine gueltige Antwort");
         }
      }

      return new Reply(r.statusCode(), j);
   }

   private static String str(JsonObject o, String name) {
      return o.get(name) instanceof JsonPrimitive p ? p.getAsString() : "";
   }

   private static JsonObject tokens;

   private static synchronized String token(String uuid) {
      if (tokens == null) {
         try {
            tokens = Files.isRegularFile(TOKENS) ? JsonParser.parseString(Files.readString(TOKENS)).getAsJsonObject() : new JsonObject();
         } catch (IOException | RuntimeException broken) {
            tokens = new JsonObject();
         }
      }

      return uuid.isEmpty() ? "" : str(tokens, uuid);
   }

   private static synchronized void saveToken(String uuid, String value) {
      token(uuid);
      if (value.isEmpty()) {
         tokens.remove(uuid);
      } else {
         tokens.addProperty(uuid, value);
      }

      Setup.write(TOKENS, tokens.toString());
   }

   private static void async(Runnable job) {
      Thread t = new Thread(job, "Vexor-Access-Job");
      t.setDaemon(true);
      t.start();
   }

   public static void open(String url) {
      try {
         com.mojang.blaze3d.Blaze3D.openUri(URI.create(url));
      } catch (Throwable e) {
         message = "The browser could not be opened.";
      }
   }

   private static String strip(String s) {
      return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
   }
}
