package com.vexor.phone.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.vexor.phone.Data;
import com.vexor.phone.Me;
import com.vexor.phone.Phone;
import com.vexor.phone.ui.Note;
import com.vexor.phone.ui.Tx;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.function.Consumer;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import net.minecraft.client.Minecraft;

/**
 * Verbindung zum Vexor-Server. Eine einzige Leitung bleibt offen, solange das Spiel laeuft; darueber kommen Nachrichten, Anrufe
 * und Neuigkeiten von selbst herein. Nichts wird im Takt abgefragt, deshalb kostet sie im Ruhezustand nichts.
 *
 * Alles hier laeuft auf dem Spielfaden, nur das Netz selbst nicht. Ohne Konto wird gar keine Verbindung aufgebaut.
 */
public final class Cloud {
   public enum State {
      /** Dieser Build kennt keinen Server. */
      NONE,
      /** Niemand ist angemeldet. */
      OUT,
      CONNECTING,
      ONLINE,
      /** Angemeldet, aber gerade ohne Verbindung; der naechste Versuch kommt von selbst. */
      OFFLINE
   }

   /** Absage des Servers: ein kurzes Wort, manchmal mit einer Zahl dazu. */
   public record No(String code, JsonElement more) {
      public No(String code) {
         this(code, JsonNull.INSTANCE);
      }

      public boolean is(String code) {
         return this.code.equals(code);
      }

      public long number() {
         try {
            return this.more != null && this.more.isJsonPrimitive() ? this.more.getAsLong() : 0L;
         } catch (RuntimeException e) {
            return 0L;
         }
      }
   }

   /** Genau eines von beiden ist gesetzt. */
   public interface Answer {
      void on(JsonElement ok, No no);
   }

   private record Question(Answer answer, long until) {
   }

   private static final long[] PAUSES = {1_000L, 2_000L, 4_000L, 8_000L, 15_000L, 30_000L, 60_000L};
   private static final long PING = 45_000L;
   private static final int ROUNDS = 210_000;
   private static String base = "";
   private static HttpClient http;
   private static State state = State.NONE;
   private static String token;
   private static Line line;
   /** Zaehlt die Leitungen, damit spaete Rufe einer alten nichts mehr ausloesen. */
   private static int round;
   private static int tries;
   private static long retryAt;
   private static long since;
   private static long pinged;
   private static volatile long heard;
   private static int counter;
   private static final Map<Integer, Question> OPEN = new HashMap<>();
   private static boolean opening;

   private Cloud() {
   }

   // ------------------------------------------------------------ Start und Takt

   public static void start() {
      base = address();
      if (base.isEmpty()) {
         return;
      }

      state = State.OUT;
      String locked = Data.text(account(), "token", "");
      if (!locked.isEmpty()) {
         opening = true;
         Thread.ofVirtual().start(() -> {
            String open = Vault.unlock(locked);
            game(() -> {
               opening = false;
               if (open != null && token == null) {
                  token = open;
                  state = State.OFFLINE;
                  retryAt = 0L;
               }
            });
         });
      }
   }

   private static String address() {
      String s = System.getProperty("vexor.phone.server", "");

      try {
         // Zum Ausprobieren eines eigenen Servers, ohne einen neuen Client zu bauen.
         Path own = Data.DIR.resolve("server.txt");
         if (s.isBlank() && Files.isRegularFile(own)) {
            s = Files.readString(own, StandardCharsets.UTF_8);
         }

         if (s.isBlank()) {
            s = given("phone");
         }

         s = s.strip().replaceAll("/+$", "");
         URI u = URI.create(s);
         boolean local = "127.0.0.1".equals(u.getHost()) || "localhost".equals(u.getHost());
         return "https".equals(u.getScheme()) && u.getHost() != null || "http".equals(u.getScheme()) && local ? s : "";
      } catch (Exception e) {
         Data.LOG.warn("[Vexor] Handy: Serveradresse unbrauchbar: {}", e.toString());
         return "";
      }
   }

   /** Ein Wert, den dieser Build mitbringt; leer, wenn keiner eingetragen ist. */
   static String given(String key) {
      Properties p = new Properties();
      try (InputStream in = Cloud.class.getResourceAsStream("/vexor-build.properties")) {
         if (in != null) {
            p.load(in);
         }
      } catch (IOException e) {
         Data.LOG.warn("[Vexor] Handy: Angaben zum Build sind nicht lesbar: {}", e.toString());
      }

      return p.getProperty(key, "").strip();
   }

   /** Zwanzigmal je Sekunde. */
   public static void tick() {
      if (state == State.NONE) {
         return;
      }

      long now = System.currentTimeMillis();
      if (!OPEN.isEmpty()) {
         List<Question> late = null;
         for (Iterator<Question> it = OPEN.values().iterator(); it.hasNext(); ) {
            Question q = it.next();
            if (now > q.until) {
               it.remove();
               (late = late == null ? new ArrayList<>() : late).add(q);
            }
         }

         if (late != null) {
            late.forEach(q -> q.answer.on(null, new No("offline")));
         }
      }

      if (state == State.OFFLINE && token != null && now >= retryAt) {
         connect();
      } else if (state == State.CONNECTING && now - since > 20_000L) {
         line.cut("keine Antwort");
      } else if (state == State.ONLINE) {
         if (pinged > heard && now - pinged > 15_000L) {
            line.cut("kein Lebenszeichen");
         } else if (now - Math.max(pinged, heard) > PING) {
            pinged = now;
            line.send("ping");
         }

         Sync.tick(now);
      }
   }

   /** Beim Beenden: sichert noch schnell, was offen ist, und legt auf. */
   public static void stop() {
      if (line != null) {
         boolean open = Call.quit() | Duel.quit();
         if (state == State.ONLINE && (Sync.last() | open)) {
            line.drain(1_500L);
         }

         line.close();
         line = null;
         round++;
      }
   }

   static void game(Runnable run) {
      Minecraft.getInstance().execute(run);
   }

   // ------------------------------------------------------------ Zustand

   public static State state() {
      return state;
   }

   public static boolean online() {
      return state == State.ONLINE;
   }

   /** Ist ein Konto auf diesem Handy, auch wenn gerade keine Verbindung besteht? */
   public static boolean signedIn() {
      return token != null || opening;
   }

   /** Gibt es in diesem Build ueberhaupt einen Server? */
   public static boolean built() {
      return state != State.NONE;
   }

   public static String name() {
      return Data.text(account(), "name", "");
   }

   public static long id() {
      return Data.number(account(), "id", 0L);
   }

   /** Liegt alles, was sich geaendert hat, schon im Konto? */
   public static boolean saved() {
      return state == State.ONLINE && Sync.saved();
   }

   /**
    * Adresse einer Seite des Servers. Auf dem eigenen PC bekommt sie einen richtigen Namen: Player anderer Dienste laufen nur
    * auf Seiten, die einen haben.
    */
   public static String page(String path) {
      return base.replaceFirst("//(127\\.0\\.0\\.1|localhost)", "//phone.localhost") + path;
   }

   static JsonObject account() {
      return Data.section(Data.here, "account");
   }

   static String base() {
      return base;
   }

   static String token() {
      return token;
   }

   /** Sofort noch einmal versuchen, zum Beispiel wenn der Spieler das Handy oeffnet. */
   public static void hurry() {
      if (state == State.OFFLINE) {
         tries = 0;
         retryAt = 0L;
      }
   }

   // ------------------------------------------------------------ Leitung

   static HttpClient http() {
      if (http == null) {
         http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10L))
            // Ohne Verschluesselung (nur auf diesem PC) versteht der kleine Testserver kein Umschalten auf HTTP/2.
            .version(base.startsWith("https") ? HttpClient.Version.HTTP_2 : HttpClient.Version.HTTP_1_1)
            .build();
      }

      return http;
   }

   private static void connect() {
      state = State.CONNECTING;
      since = System.currentTimeMillis();
      int mine = ++round;
      line = Line.open(http(), URI.create(base.replaceFirst("^http", "ws") + "/v1/socket"), token, new Line.Ear() {
         @Override
         public void text(String s) {
            heard = System.currentTimeMillis();
            if (s.equals("pong")) {
               return;
            }

            JsonObject o;
            try {
               o = JsonParser.parseString(s).getAsJsonObject();
            } catch (RuntimeException e) {
               return;
            }

            game(() -> {
               if (mine == round) {
                  heard(o);
               }
            });
         }

         @Override
         public void closed(int code, String reason, int status) {
            game(() -> {
               if (mine == round) {
                  lost(code, reason, status);
               }
            });
         }
      });
   }

   private static void heard(JsonObject m) {
      try {
         String push = Data.text(m, "p", "");
         if (push.isEmpty()) {
            Question q = OPEN.remove((int)Data.number(m, "i", -1L));
            if (q != null) {
               if (m.has("no")) {
                  q.answer.on(null, new No(Data.text(m, "no", "broken"), m.has("more") ? m.get("more") : JsonNull.INSTANCE));
               } else {
                  q.answer.on(m.has("ok") ? m.get("ok") : JsonNull.INSTANCE, null);
               }
            }
         } else if (push.equals("hello")) {
            state = State.ONLINE;
            tries = 0;
            pinged = 0L;
            Social.hello(m);
            Sync.hello(Data.number(m, "rev", 0L));
            Proof.offer();
            Call.hello(m);
            Duel.hello(m);
         } else if (push.equals("state")) {
            Sync.pushed(Data.number(m, "rev", 0L));
         } else if (!Call.push(push, m) && !Duel.push(push, m)) {
            Social.push(push, m);
         }
      } catch (RuntimeException e) {
         Data.LOG.warn("[Vexor] Handy: Nachricht vom Server nicht verstanden", e);
      }
   }

   private static void lost(int code, String reason, int status) {
      line = null;
      round++;
      List<Question> open = new ArrayList<>(OPEN.values());
      OPEN.clear();
      boolean was = state == State.ONLINE;
      state = State.OFFLINE;
      if (code == 4001 || status == 401) {
         signedOut();
         Phone.os.notify(new Note("settings", "account", Tx.t("You are signed out", "Du bist abgemeldet"), Tx.t("Sign in again to call and write.", "Melde dich wieder an, um anzurufen und zu schreiben."), null, null));
      } else if (code == 4003 || status == 403) {
         long until = 0L;
         try {
            until = Long.parseLong(reason);
         } catch (RuntimeException ignored) {
            // Beim Verbinden nennt der Server kein Datum.
         }

         retryAt = System.currentTimeMillis() + 3_600_000L;
         Phone.os.notify(new Note("settings", "account", Tx.t("Account suspended", "Konto gesperrt"), say(new No("banned", new JsonPrimitive(until))), null, null));
      } else if (code == 4000) {
         // Dasselbe Konto laeuft in einem zweiten Minecraft auf diesem PC. Nicht gegenseitig hinauswerfen.
         retryAt = System.currentTimeMillis() + 300_000L;
      } else {
         long pause = status == 429 ? 60_000L : PAUSES[Math.min(tries, PAUSES.length - 1)];
         tries++;
         retryAt = System.currentTimeMillis() + pause + (long)(Math.random() * pause * 0.4);
      }

      if (was || tries == 1) {
         Data.LOG.info("[Vexor] Handy: Verbindung zum Server weg ({} {} {})", code, status, reason);
      }

      for (Question q : open) {
         q.answer.on(null, new No("offline"));
      }

      Call.offline();
      Duel.offline();
      Social.offline();
   }

   // ------------------------------------------------------------ Fragen

   /** Baut den Inhalt einer Frage: Name, Wert, Name, Wert ... Leere Werte (null) fallen weg. */
   public static JsonObject body(Object... pairs) {
      JsonObject o = new JsonObject();

      for (int i = 0; i < pairs.length; i += 2) {
         String k = (String)pairs[i];
         switch (pairs[i + 1]) {
            case null -> {
            }
            case JsonElement e -> o.add(k, e);
            case Number n -> o.addProperty(k, n);
            case Boolean b -> o.addProperty(k, b);
            default -> o.addProperty(k, pairs[i + 1].toString());
         }
      }

      return o;
   }

   /** Fragt ueber die offene Leitung. Die Antwort kommt auf dem Spielfaden, spaetestens nach zwoelf Sekunden. */
   public static void ask(String op, JsonObject body, Answer answer) {
      if (state != State.ONLINE) {
         game(() -> answer.on(null, new No(state == State.NONE ? "none" : state == State.OUT ? "login" : "offline")));
         return;
      }

      int i = ++counter;
      JsonObject q = body == null ? new JsonObject() : body;
      q.addProperty("i", i);
      q.addProperty("o", op);
      OPEN.put(i, new Question(answer, System.currentTimeMillis() + 12_000L));
      line.send(q.toString());
   }

   /** Fragen, bei denen nur ein Fehler interessiert. */
   public static void tell(String op, JsonObject body) {
      ask(op, body, (ok, no) -> {
         if (no != null && !no.is("offline")) {
            Phone.os.ui.toast(say(no));
         }
      });
   }

   /** Eine Anfrage ohne Leitung: Konto anlegen, anmelden, Foto hochladen. */
   private static void request(HttpRequest.Builder r, Answer answer) {
      http().sendAsync(r.timeout(Duration.ofSeconds(30L)).header("User-Agent", "VexorPhone").build(), BodyHandlers.ofString()).whenComplete((a, e) -> {
         JsonElement ok = null;
         No no = new No("offline");
         if (a != null) {
            try {
               JsonElement o = JsonParser.parseString(a.body());
               if (o.isJsonObject() && o.getAsJsonObject().has("no")) {
                  JsonObject b = o.getAsJsonObject();
                  no = new No(Data.text(b, "no", "broken"), b.has("more") ? b.get("more") : JsonNull.INSTANCE);
               } else if (a.statusCode() == 200) {
                  ok = o;
               }
            } catch (RuntimeException ignored) {
               no = new No("broken");
            }
         }

         JsonElement right = ok;
         No wrong = ok == null ? no : null;
         game(() -> answer.on(right, wrong));
      });
   }

   private static HttpRequest.Builder to(String path) {
      return HttpRequest.newBuilder(URI.create(base + "/v1/" + path));
   }

   static void post(String path, JsonObject body, Answer answer) {
      request(to(path).header("Content-Type", "application/json").POST(BodyPublishers.ofString(body.toString())), answer);
   }

   /** Laedt ein Foto (media) oder eine Sprachnachricht (voice) hoch; die Antwort nennt die Kennung. */
   static void upload(String path, byte[] data, Answer answer) {
      if (token == null) {
         answer.on(null, new No("login"));
      } else {
         request(to(path).header("Authorization", "Bearer " + token).POST(BodyPublishers.ofByteArray(data)), answer);
      }
   }

   /** Holt eine Datei. @param done auf dem Spielfaden: die Bytes, leer wenn es sie nicht mehr gibt, null ohne Verbindung */
   static void download(String id, Consumer<byte[]> done) {
      http().sendAsync(to("media/" + id).GET().timeout(Duration.ofSeconds(30L)).header("User-Agent", "VexorPhone").build(), BodyHandlers.ofByteArray()).whenComplete((a, e) -> {
         byte[] got = a == null || a.statusCode() >= 500 ? null : a.statusCode() == 200 ? a.body() : new byte[0];
         game(() -> done.accept(got));
      });
   }

   // ------------------------------------------------------------ Konto

   /** Ist dieser Name noch zu haben? null = keine Verbindung. */
   public static void free(String name, Consumer<Boolean> done) {
      request(to("free?name=" + name).GET(), (ok, no) -> done.accept(ok == null ? null : Data.flag(ok.getAsJsonObject(), "free", false)));
   }

   /** Der Schluessel zum Konto. Das Passwort selbst verlaesst diesen PC nie. */
   static String key(String name, String password) {
      try {
         PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), ("vexor-phone:" + name.toLowerCase(java.util.Locale.ROOT)).getBytes(StandardCharsets.UTF_8), ROUNDS, 256);
         byte[] k = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
         spec.clearPassword();
         return HexFormat.of().formatHex(k);
      } catch (java.security.GeneralSecurityException e) {
         throw new IllegalStateException(e);
      }
   }

   private static void keyed(String name, String password, Consumer<String> then) {
      Thread.ofVirtual().start(() -> {
         String k = key(name, password);
         game(() -> then.accept(k));
      });
   }

   public static String device() {
      String os = System.getProperty("os.name", "PC");
      return "Vexor " + Phone.version() + " · " + (os.startsWith("Windows") ? "Windows" : os.startsWith("Mac") ? "Mac" : "Linux");
   }

   /** @param done bekommt die Notfall-Karte oder die Absage */
   public static void join(String name, String password, Answer done) {
      keyed(name, password, k -> proof(name, cert -> {
         JsonObject q = body("name", name, "key", k, "device", device(), "mc", Me.uuid().toString(), "mcn", Me.name(), "cert", cert);
         post("join", q, (ok, no) -> entered(name, ok, no, done));
      }));
   }

   public static void login(String name, String password, Answer done) {
      keyed(name, password, k -> post("login", body("name", name, "key", k, "device", device()), (ok, no) -> entered(name, ok, no, done)));
   }

   /** Neues Passwort mit der Notfall-Karte, oder ohne sie mit dem Minecraft-Konto, das zum Vexor-Konto gehoert. */
   public static void reset(String name, String password, String code, Answer done) {
      keyed(name, password, k -> {
         if (!code.isBlank()) {
            post("reset", body("name", name, "key", k, "device", device(), "code", code), (ok, no) -> entered(name, ok, no, done));
            return;
         }

         proof(name, cert -> {
            if (cert == null) {
               done.on(null, new No("nocert"));
            } else {
               post("reset", body("name", name, "key", k, "device", device(), "cert", cert), (ok, no) -> entered(name, ok, no, done));
            }
         });
      });
   }

   /** Holt eine Zufallszahl vom Server und unterschreibt sie mit dem Minecraft-Konto; null, wenn das nicht geht. */
   private static void proof(String name, Consumer<JsonObject> then) {
      request(to("nonce").GET(), (ok, no) -> {
         if (ok == null || !ok.isJsonPrimitive()) {
            then.accept(null);
         } else {
            Proof.sign(ok.getAsString(), name, then);
         }
      });
   }

   private static void entered(String name, JsonElement ok, No no, Answer done) {
      if (ok == null) {
         done.on(null, no);
         return;
      }

      JsonObject a = ok.getAsJsonObject();
      long id = Data.number(a, "id", 0L);
      String pass = Data.text(a, "token", "");
      Sync.adopt(id);
      Data.putHere("account", "id", id);
      Data.putHere("account", "name", Data.text(a, "name", name));
      Thread.ofVirtual().start(() -> {
         String locked = Vault.lock(pass);
         game(() -> Data.putHere("account", "token", locked));
      });
      token = pass;
      state = State.OFFLINE;
      tries = 0;
      retryAt = 0L;
      done.on(a.has("code") ? a.get("code") : JsonNull.INSTANCE, null);
   }

   /** Meldet dieses Handy ab. Der Stand bleibt im Konto; hier liegt danach nichts mehr davon. */
   public static void signOut() {
      if (Duel.busy()) {
         Duel.now().leave();
      }

      if (Call.busy()) {
         Call.now().hangUp();
      }

      boolean saved = state == State.ONLINE;
      if (saved) {
         Sync.last();
         JsonObject q = body("o", "me.out", "i", ++counter);
         line.send(q.toString());
         // Der Server legt danach selbst auf; bis dahin zaehlt diese Leitung nicht mehr.
         Line old = line;
         Thread.ofVirtual().start(() -> {
            old.drain(1_000L);
            old.close();
         });
      } else if (line != null) {
         line.close();
      }

      line = null;
      round++;
      OPEN.clear();
      signedOut();
      Sync.release(saved);
   }

   /** Ein geloeschtes Konto: auch der Stand auf diesem PC geht. */
   public static void deleted() {
      if (line != null) {
         line.close();
         line = null;
      }

      round++;
      OPEN.clear();
      signedOut();
      Sync.forget();
   }

   private static void signedOut() {
      token = null;
      state = State.OUT;
      Data.putHere("account", "token", null);
      Social.empty();
      Call.offline();
      Duel.offline();
   }

   /** Passwort aendern; die Antwort ist eine neue Notfall-Karte. */
   public static void password(String old, String fresh, Answer done) {
      String name = name();
      keyed(name, old, a -> keyed(name, fresh, b -> ask("me.pass", body("old", a, "key", b), done)));
   }

   /** Etwas, wofuer man das Passwort noch einmal eingeben muss. */
   public static void sure(String op, String password, Answer done) {
      keyed(name(), password, k -> ask(op, body("key", k), done));
   }

   // ------------------------------------------------------------ Absagen in Worten

   private static String minutes(long seconds) {
      return seconds < 90L ? Math.max(1L, seconds) + Tx.t(" seconds", " Sekunden") : Math.round(seconds / 60.0) + Tx.t(" minutes", " Minuten");
   }

   public static String say(No no) {
      return switch (no.code) {
         case "none" -> Tx.t("The Vexor server is not set up in this version yet.", "Der Vexor-Server ist in dieser Version noch nicht eingerichtet.");
         case "offline" -> Tx.t("No connection to the Vexor server right now.", "Gerade keine Verbindung zum Vexor-Server.");
         case "login" -> Tx.t("Please sign in first.", "Bitte melde dich zuerst an.");
         case "wrong" -> Tx.t("Name or password is not right.", "Name oder Passwort stimmt nicht.");
         case "slow" -> no.number() > 20L
            ? Tx.t("Too many tries. Wait ", "Zu viele Versuche. Warte ") + minutes(no.number()) + "."
            : Tx.t("A little slower, please.", "Bitte etwas langsamer.");
         case "banned" -> no.number() <= 0L
            ? Tx.t("This account is suspended.", "Dieses Konto ist gesperrt.")
            : no.number() > System.currentTimeMillis() + 3650L * 86_400_000L
               ? Tx.t("This account is suspended for good.", "Dieses Konto ist dauerhaft gesperrt.")
               : Tx.t("This account is suspended until ", "Dieses Konto ist gesperrt bis ") + Tx.when(no.number()) + ".";
         case "name" -> Tx.t("3 to 16 letters, digits or _", "3 bis 16 Buchstaben, Ziffern oder _");
         case "reserved" -> Tx.t("This name is reserved.", "Dieser Name ist reserviert.");
         case "taken" -> Tx.t("This name is already taken.", "Diesen Namen gibt es schon.");
         case "nocert" -> Tx.t("Your Minecraft account did not answer. Use the emergency card.", "Dein Minecraft-Konto hat nicht geantwortet. Nimm die Notfall-Karte.");
         case "proof" -> Tx.t("Your Minecraft account could not be verified.", "Dein Minecraft-Konto ließ sich nicht prüfen.");
         case "who" -> Tx.t("This player does not exist (any more).", "Diesen Spieler gibt es nicht (mehr).");
         case "closed" -> Tx.t("You cannot reach this player.", "Diesen Spieler kannst du nicht erreichen.");
         case "friends" -> Tx.t("You need to be friends first.", "Dafür müsst ihr Freunde sein.");
         case "gone" -> Tx.t("That is no longer there.", "Das gibt es nicht mehr.");
         case "full" -> Tx.t("The list is full.", "Die Liste ist voll.");
         case "big", "image" -> Tx.t("This picture does not work.", "Dieses Bild geht nicht.");
         case "today" -> Tx.t("That is enough for today. Try again tomorrow.", "Für heute reicht es. Morgen geht es weiter.");
         case "link" -> Tx.t("That is not a link to a TikTok video.", "Das ist kein Link zu einem TikTok-Video.");
         case "private" -> Tx.t("This video is private or gone.", "Dieses Video ist privat oder gelöscht.");
         case "incall" -> Tx.t("You are already in a call.", "Du bist schon in einem Anruf.");
         case "busy" -> Tx.t("Is on another call.", "Telefoniert gerade.");
         case "box" -> no.number() == 1L
            ? Tx.t("Wait until your last voicemails have been heard.", "Warte, bis deine letzten Sprachnachrichten angehört wurden.")
            : Tx.t("This mailbox is full.", "Diese Mailbox ist voll.");
         default -> Tx.t("That did not work. Try again.", "Das hat nicht geklappt. Versuch es noch einmal.");
      };
   }

   static JsonArray list(JsonElement e) {
      return e != null && e.isJsonArray() ? e.getAsJsonArray() : new JsonArray();
   }
}
