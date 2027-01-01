package com.vexor.phone.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.blaze3d.Blaze3D;
import com.sun.jna.Function;
import com.sun.jna.Platform;
import com.sun.jna.WString;
import com.sun.jna.ptr.IntByReference;
import com.vexor.phone.Data;
import com.vexor.phone.net.Cloud.Answer;
import com.vexor.phone.net.Cloud.No;
import com.vexor.phone.ui.Tx;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Das Spotify-Konto des Spielers, nur ueber die offizielle Web API von Spotify.
 *
 * Angemeldet wird im Browser des PCs auf der Seite von Spotify selbst (Authorization Code mit PKCE). Vexor sieht dabei weder
 * Passwort noch E-Mail; zurueck kommt ein Zugang, den man bei Spotify jederzeit wieder entziehen kann. Er liegt verschluesselt
 * auf diesem PC und geht nie an den Vexor-Server.
 *
 * Alles hier laeuft auf dem Spielfaden, nur das Netz und die Tuer fuer die Rueckkehr aus dem Browser nicht.
 */
public final class Spotify {
   public enum State {
      /** Kein Konto ist verbunden. */
      OUT,
      /** Die Seite von Spotify ist im Browser offen, das Handy wartet auf die Antwort. */
      ASKING,
      IN
   }

   /** Tests stellen einen nachgebauten Dienst auf diesen PC; sonst gilt immer der echte. */
   private static final String TEST = System.getProperty("vexor.phone.spotify", "").replaceAll("/+$", "");
   private static final boolean REAL = !TEST.matches("http://127\\.0\\.0\\.1:\\d{2,5}");
   private static final String ACCOUNTS = REAL ? "https://accounts.spotify.com" : TEST;
   private static final String API = (REAL ? "https://api.spotify.com" : TEST) + "/v1";
   /** Nur was die App wirklich braucht: sehen und steuern, was laeuft, Playlists und Gemerktes lesen, Lieder merken. */
   private static final String SCOPES = "user-read-playback-state user-modify-playback-state playlist-read-private playlist-read-collaborative user-library-read user-library-modify";
   private static final int PORT = 8888;
   /** Diese Adresse muss der Spieler bei Spotify eintragen. Der Port darf beim Anmelden ein anderer sein, der Rest nicht. */
   public static final String BACK = "http://127.0.0.1:" + PORT + "/callback";
   public static final String DASHBOARD = "https://developer.spotify.com/dashboard";
   public static final String GRANTS = "https://www.spotify.com/account/apps/";
   /** So lange gilt eine Anmeldung bei Spotify, danach muss man sich neu anmelden. */
   private static final long LIFE = 180L * 86_400_000L;
   private static final long PATIENCE = 600_000L;
   private static final SecureRandom RANDOM = new SecureRandom();

   private record Order(String method, String path, String body, Answer answer, boolean again) {
   }

   private static final List<Order> QUEUE = new ArrayList<>();
   private static State state = State.OUT;
   private static String given;
   private static boolean awake;
   private static boolean opening;
   private static String refresh;
   private static String access;
   private static long accessUntil;
   private static boolean refreshing;
   /** Zaehlt die Verbindungen, damit spaete Antworten eines alten Kontos nichts mehr aendern. */
   private static int round;
   private static long restUntil;
   private static boolean quota;
   private static No trouble;
   private static Door door;

   private Spotify() {
   }

   // ------------------------------------------------------------ Zustand

   private static JsonObject here() {
      return Data.section(Data.here, "spotify");
   }

   /** Holt beim ersten Mal den gespeicherten Zugang hervor. Beim Spielstart passiert deshalb gar nichts. */
   public static void wake() {
      if (awake) {
         return;
      }

      awake = true;
      String locked = Data.text(here(), "token", "");
      if (locked.isEmpty()) {
         return;
      }

      opening = true;
      Thread.ofVirtual().start(() -> {
         String open = Vault.unlock(locked);
         Cloud.game(() -> {
            opening = false;
            if (open != null && state == State.OUT) {
               refresh = open;
               state = State.IN;
            }

            List<Order> all = List.copyOf(QUEUE);
            QUEUE.clear();
            all.forEach(Spotify::order);
         });
      });
   }

   public static State state() {
      wake();
      return state;
   }

   /** Ist ein Konto verbunden? Stimmt auch schon, waehrend der gespeicherte Zugang noch aufgeht. */
   public static boolean in() {
      wake();
      return state == State.IN || opening;
   }

   /** Aendert sich mit jedem Verbinden und Trennen; Listen des alten Kontos gelten dann nicht mehr. */
   public static int round() {
      return round;
   }

   /** Warum das letzte Anmelden nicht geklappt hat oder die Verbindung endete; null = alles gut. */
   public static No trouble() {
      return trouble;
   }

   public static void forgive() {
      trouble = null;
   }

   public static String name() {
      return Data.text(here(), "name", "");
   }

   public static String id() {
      return Data.text(here(), "id", "");
   }

   /** Bis dahin gilt die Anmeldung, dann verlangt Spotify eine neue. */
   public static long until() {
      return Data.number(here(), "born", 0L) + LIFE;
   }

   /** Weiss das Handy schon, dass dieses Konto kein Premium hat? Nach einem Tag wird es wieder versucht. */
   public static boolean free() {
      return System.currentTimeMillis() - Data.number(here(), "free", 0L) < 86_400_000L;
   }

   // ------------------------------------------------------------ Kennung (Client ID)

   private static String given() {
      if (given == null) {
         given = Cloud.given("spotify");
      }

      return given;
   }

   /** Bringt dieser Build eine Kennung mit? */
   public static boolean built() {
      return good(given());
   }

   public static String own() {
      return Data.text(here(), "client", "");
   }

   public static String client() {
      return own().isEmpty() ? given() : own();
   }

   /** Hat das Anmelden mit der jetzigen Kennung schon einmal geklappt? Dann braucht es die Anleitung nicht mehr. */
   public static boolean proven() {
      return !own().isEmpty() && own().equals(Data.text(here(), "used", ""));
   }

   public static boolean good(String client) {
      return client.matches("[0-9a-f]{32}");
   }

   public static void own(String client) {
      Data.putHere("spotify", "client", client.isEmpty() ? null : client);
   }

   // ------------------------------------------------------------ Anmelden

   /** Oeffnet die Anmeldung von Spotify im Browser und wartet, bis der Spieler dort zustimmt. */
   public static void connect() {
      wake();
      cancel();
      trouble = null;
      if (!good(client())) {
         trouble = new No("client");
         return;
      }

      state = State.ASKING;
      door = new Door(client(), word(48), word(16));
      Thread t = new Thread(door, "Vexor-Spotify-Anmeldung");
      t.setDaemon(true);
      t.start();
   }

   /** Zeigt die Anmeldeseite noch einmal, falls das Fenster zu ist. */
   public static void again() {
      if (door != null && !door.page.isEmpty()) {
         visit(door.page);
      }
   }

   public static void cancel() {
      if (door != null) {
         door.shut();
         door = null;
      }

      if (state == State.ASKING) {
         state = State.OUT;
      }
   }

   /** Trennt das Konto und loescht alles, was hier darueber stand. Die Kennung bleibt fuer das naechste Mal. */
   public static void disconnect() {
      cancel();
      gone(null);
   }

   private static void gone(No why) {
      round++;
      state = State.OUT;
      trouble = why;
      refresh = null;
      access = null;
      refreshing = false;
      restUntil = 0L;
      for (String key : new String[]{"token", "born", "id", "name", "free"}) {
         Data.putHere("spotify", key, null);
      }

      Remote.dropCovers();
      List<Order> all = List.copyOf(QUEUE);
      QUEUE.clear();
      all.forEach(o -> o.answer.on(null, new No("signin")));
   }

   private static String word(int bytes) {
      byte[] b = new byte[bytes];
      RANDOM.nextBytes(b);
      return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
   }

   private static String challenge(String verifier) {
      try {
         byte[] sum = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
         return Base64.getUrlEncoder().withoutPadding().encodeToString(sum);
      } catch (NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }
   }

   public static String encode(String s) {
      return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
   }

   private static String form(String... pairs) {
      StringBuilder b = new StringBuilder();
      for (int i = 0; i < pairs.length; i += 2) {
         b.append(i == 0 ? "" : "&").append(pairs[i]).append('=').append(encode(pairs[i + 1]));
      }

      return b.toString();
   }

   private static HttpRequest token(String form) {
      return HttpRequest.newBuilder(URI.create(ACCOUNTS + "/api/token"))
         .timeout(Duration.ofSeconds(15L))
         .header("User-Agent", "VexorPhone")
         .header("Content-Type", "application/x-www-form-urlencoded")
         .POST(BodyPublishers.ofString(form))
         .build();
   }

   private static JsonObject json(HttpResponse<String> r) {
      try {
         JsonElement e = r == null || r.body() == null || r.body().isBlank() ? null : JsonParser.parseString(r.body());
         return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
      } catch (RuntimeException e) {
         return null;
      }
   }

   /** Merkt sich den Zugang verschluesselt. */
   private static void keep(String token) {
      refresh = token;
      int mine = round;
      Thread.ofVirtual().start(() -> {
         String locked = Vault.lock(token);
         Cloud.game(() -> {
            if (mine == round) {
               Data.putHere("spotify", "token", locked);
            }
         });
      });
   }

   private static void take(JsonObject t) {
      access = Data.text(t, "access_token", null);
      accessUntil = System.currentTimeMillis() + Math.max(60L, Data.number(t, "expires_in", 3600L)) * 1000L;
      String next = Data.text(t, "refresh_token", "");
      if (!next.isEmpty() && !next.equals(refresh)) {
         keep(next);
      }
   }

   /**
    * Die Tuer fuer die Rueckkehr aus dem Browser: ein kleiner Empfang, den nur dieser PC erreicht. Er kennt eine einzige Seite und
    * nimmt nur eine Antwort an, die das Kennwort dieser Anmeldung mitbringt.
    */
   private static final class Door implements Runnable {
      private final String client;
      private final String verifier;
      private final String word;
      private volatile ServerSocket socket;
      private volatile boolean shut;
      private String page = "";

      Door(String client, String verifier, String word) {
         this.client = client;
         this.verifier = verifier;
         this.word = word;
      }

      void shut() {
         this.shut = true;
         ServerSocket s = this.socket;
         if (s != null) {
            try {
               s.close();
            } catch (IOException ignored) {
               // Sie war schon zu.
            }
         }
      }

      private static ServerSocket open() throws IOException {
         InetAddress here = InetAddress.getByAddress(new byte[]{127, 0, 0, 1});

         try {
            return new ServerSocket(PORT, 4, here);
         } catch (IOException taken) {
            return new ServerSocket(0, 4, here);
         }
      }

      @Override
      public void run() {
         try (ServerSocket s = open()) {
            this.socket = s;
            String back = "http://127.0.0.1:" + s.getLocalPort() + "/callback";
            String url = ACCOUNTS + "/authorize?" + form(
               "client_id", this.client,
               "response_type", "code",
               "redirect_uri", back,
               "state", this.word,
               "scope", SCOPES,
               "code_challenge_method", "S256",
               "code_challenge", challenge(this.verifier)
            );
            Cloud.game(() -> {
               if (door == this) {
                  this.page = url;
                  visit(url);
               }
            });
            long until = System.currentTimeMillis() + PATIENCE;
            while (!this.shut) {
               long left = until - System.currentTimeMillis();
               if (left <= 0L) {
                  this.over(new No("late"));
                  return;
               }

               s.setSoTimeout((int)left);
               Socket guest;
               try {
                  guest = s.accept();
               } catch (SocketTimeoutException e) {
                  continue;
               }

               try (guest) {
                  if (this.serve(guest, back)) {
                     return;
                  }
               } catch (IOException ignored) {
                  // Dieser Besuch ging schief, der naechste zaehlt.
               }
            }
         } catch (IOException e) {
            if (!this.shut) {
               Data.LOG.warn("[Vexor] Handy: Anmeldung bei Spotify kann nicht warten: {}", e.toString());
               this.over(new No("port"));
            }
         }
      }

      /** @return true, wenn die Anmeldung damit erledigt ist */
      private boolean serve(Socket guest, String back) throws IOException {
         // Browser oeffnen gern eine Leitung auf Vorrat, ueber die nie etwas kommt; sie darf die richtige nicht lange aufhalten.
         guest.setSoTimeout(1_500);
         String[] ask = head(guest.getInputStream()).split(" ");
         if (ask.length < 2 || !ask[0].equals("GET") || !(ask[1] + "?").startsWith("/callback?")) {
            answer(guest, 404, "", "");
            return false;
         }

         Map<String, String> q = query(ask[1]);
         if (!this.word.equals(q.get("state"))) {
            answer(guest, 400, Tx.t("This is not your sign-in", "Das ist nicht deine Anmeldung"), Tx.t("Go back to Minecraft and start again there.", "Geh zurück zu Minecraft und beginne dort noch einmal."));
            return false;
         }

         No no = q.containsKey("code") ? this.trade(q.get("code"), back) : new No("access_denied".equals(q.get("error")) ? "denied" : "broken");
         if (no == null) {
            answer(guest, 200, Tx.t("Connected", "Verbunden"), Tx.t("You can close this page and go back to Minecraft.", "Du kannst diese Seite schließen und zu Minecraft zurückgehen."));
         } else {
            this.over(no);
            answer(guest, 200, Tx.t("Not connected", "Nicht verbunden"), say(no) + " " + Tx.t("You can close this page.", "Du kannst diese Seite schließen."));
         }

         return true;
      }

      /** Tauscht den Schein aus dem Browser gegen den Zugang. @return null, wenn es geklappt hat */
      private No trade(String code, String back) {
         try {
            HttpResponse<String> r = Cloud.http().send(
               token(form("grant_type", "authorization_code", "code", code, "redirect_uri", back, "client_id", this.client, "code_verifier", this.verifier)),
               BodyHandlers.ofString()
            );
            JsonObject t = json(r);
            if (r.statusCode() != 200 || t == null || Data.text(t, "access_token", "").isEmpty() || Data.text(t, "refresh_token", "").isEmpty()) {
               Data.LOG.warn("[Vexor] Handy: Spotify gibt keinen Zugang: {} {}", r.statusCode(), Data.text(t, "error", ""));
               return new No(r.statusCode() >= 500 ? "down" : "invalid_client".equals(Data.text(t, "error", "")) ? "client" : "broken");
            }

            HttpResponse<String> m = Cloud.http().send(ask("/me", Data.text(t, "access_token", "")).GET().build(), BodyHandlers.ofString());
            JsonObject me = json(m);
            if (m.statusCode() != 200 || me == null) {
               return m.statusCode() == 403 ? new No("member") : new No(m.statusCode() == 429 ? "slow" : "down");
            }

            Cloud.game(() -> {
               if (door == this) {
                  this.done(t, me);
               }
            });
            return null;
         } catch (IOException e) {
            return new No("offline");
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new No("offline");
         }
      }

      private void done(JsonObject tokens, JsonObject me) {
         door = null;
         round++;
         state = State.IN;
         trouble = null;
         restUntil = 0L;
         refresh = null;
         refreshing = false;
         String id = Data.text(me, "id", "");
         String name = Data.text(me, "display_name", "");
         Data.putHere("spotify", "used", this.client);
         Data.putHere("spotify", "born", System.currentTimeMillis());
         Data.putHere("spotify", "id", id);
         Data.putHere("spotify", "name", name.isBlank() ? id : name);
         Data.putHere("spotify", "free", null);
         take(tokens);
      }

      private void over(No no) {
         Cloud.game(() -> {
            if (door == this) {
               door = null;
               state = State.OUT;
               trouble = no;
            }
         });
      }

      /** Liest den Kopf der Anfrage ganz und liefert seine erste Zeile. */
      private static String head(InputStream in) throws IOException {
         StringBuilder b = new StringBuilder();
         int last = 0;
         while (b.length() < 16_384) {
            int c = in.read();
            if (c < 0) {
               break;
            }

            b.append((char)c);
            last = c == '\n' ? last + 1 : c == '\r' ? last : 0;
            if (last == 2) {
               break;
            }
         }

         int end = b.indexOf("\r\n");
         return end < 0 ? "" : b.substring(0, end);
      }

      private static Map<String, String> query(String path) {
         Map<String, String> q = new HashMap<>();
         int at = path.indexOf('?');
         for (String part : at < 0 ? new String[0] : path.substring(at + 1).split("&")) {
            int is = part.indexOf('=');
            if (is > 0) {
               try {
                  q.put(part.substring(0, is), URLDecoder.decode(part.substring(is + 1), StandardCharsets.UTF_8));
               } catch (IllegalArgumentException ignored) {
                  // Unlesbar: dann fehlt der Wert eben.
               }
            }
         }

         return q;
      }

      private static void answer(Socket guest, int status, String title, String text) {
         String html = "<!doctype html><html lang=\"" + Tx.t("en", "de") + "\"><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\"><title>Vexor Phone</title>"
            + "<style>body{margin:0;min-height:100vh;display:grid;place-items:center;background:#08090d;color:#f5f6fc;font:17px/1.5 system-ui,sans-serif}"
            + "main{max-width:24rem;padding:2.2rem;text-align:center}h1{font-size:1.7rem;margin:0 0 .6rem}p{margin:0;color:#9ba1b8}</style>"
            + "<main><h1>" + title + "</h1><p>" + text + "</p></main></html>";
         byte[] body = html.getBytes(StandardCharsets.UTF_8);
         String head = "HTTP/1.1 " + status + (status == 200 ? " OK" : status == 404 ? " Not Found" : " Bad Request")
            + "\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + body.length
            + "\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nContent-Security-Policy: default-src 'none'; style-src 'unsafe-inline'\r\nConnection: close\r\n\r\n";

         try {
            guest.getOutputStream().write(head.getBytes(StandardCharsets.US_ASCII));
            guest.getOutputStream().write(body);
            guest.getOutputStream().flush();
         } catch (IOException ignored) {
            // Der Browser ist schon weg; an der Anmeldung aendert das nichts.
         }
      }
   }

   // ------------------------------------------------------------ Fragen

   private static HttpRequest.Builder ask(String path, String token) {
      return HttpRequest.newBuilder(URI.create(API + path))
         .timeout(Duration.ofSeconds(15L))
         .header("User-Agent", "VexorPhone")
         .header("Authorization", "Bearer " + token);
   }

   /** Fragt die Web API. Die Antwort kommt auf dem Spielfaden; ohne Inhalt ist sie JsonNull. */
   public static void get(String path, Answer answer) {
      order(new Order("GET", path, null, answer, false));
   }

   public static void send(String method, String path, JsonObject body, Answer answer) {
      order(new Order(method, path, body == null ? null : body.toString(), answer, false));
   }

   private static void order(Order o) {
      wake();
      long now = System.currentTimeMillis();
      if (opening) {
         QUEUE.add(o);
      } else if (state != State.IN) {
         Cloud.game(() -> o.answer.on(null, new No("signin")));
      } else if (now < restUntil) {
         // Spotify hat um eine Pause gebeten: bis dahin geht nichts mehr hinaus.
         No no = new No(quota ? "quota" : "slow", new JsonPrimitive((restUntil - now + 999L) / 1000L));
         Cloud.game(() -> o.answer.on(null, no));
      } else if (access == null || now > accessUntil - 60_000L) {
         QUEUE.add(o);
         refresh();
      } else {
         go(o);
      }
   }

   private static void go(Order o) {
      HttpRequest.Builder r = ask(o.path, access);
      if (o.body != null) {
         r.header("Content-Type", "application/json");
      }

      r.method(o.method, o.body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(o.body));
      int mine = round;
      Cloud.http().sendAsync(r.build(), BodyHandlers.ofString()).whenComplete((a, e) -> {
         JsonElement got = JsonNull.INSTANCE;
         if (a != null && a.body() != null && !a.body().isBlank()) {
            try {
               got = JsonParser.parseString(a.body());
            } catch (RuntimeException ignored) {
               // Manche Befehle beantwortet Spotify mit etwas, das kein JSON ist; der Status sagt genug.
            }
         }

         JsonElement body = got;
         long pause = pause(a);
         Cloud.game(() -> {
            if (mine != round) {
               o.answer.on(null, new No("signin"));
            } else {
               came(o, a == null ? 0 : a.statusCode(), body, pause);
            }
         });
      });
   }

   /** So viele Sekunden will Spotify Ruhe; 0 = es nennt keine Zahl. */
   private static long pause(HttpResponse<?> r) {
      try {
         return r == null ? 0L : r.headers().firstValueAsLong("Retry-After").orElse(0L);
      } catch (NumberFormatException e) {
         return 0L;
      }
   }

   private static void came(Order o, int status, JsonElement body, long pause) {
      if (status >= 200 && status < 300) {
         o.answer.on(body, null);
         return;
      }

      JsonObject error = body.isJsonObject() && body.getAsJsonObject().get("error") instanceof JsonObject e ? e : null;
      String reason = Data.text(error, "reason", "");
      String message = Data.text(error, "message", "");
      if (status == 401 && !o.again) {
         access = null;
         order(new Order(o.method, o.path, o.body, o.answer, true));
         return;
      }

      String code;
      if (status == 429) {
         quota = reason.equals("QUOTA_EXCEEDED");
         long wait = Math.max(quota ? 60L : 1L, Math.min(86_400L, pause > 0L ? pause : quota ? 900L : 10L));
         restUntil = System.currentTimeMillis() + wait * 1000L;
         o.answer.on(null, new No(quota ? "quota" : "slow", new JsonPrimitive(wait)));
         return;
      } else if (reason.equals("PREMIUM_REQUIRED")) {
         Data.putHere("spotify", "free", System.currentTimeMillis());
         code = "premium";
      } else if (reason.equals("NO_ACTIVE_DEVICE")) {
         code = "device";
      } else if (status == 403) {
         code = message.contains("not registered") ? "member" : message.contains("scope") ? "signin" : "restricted";
      } else {
         code = switch (status) {
            case 0 -> "offline";
            case 401 -> "signin";
            case 404 -> "gone";
            default -> status >= 500 ? "down" : "broken";
         };
      }

      if (code.equals("broken") || code.equals("restricted")) {
         Data.LOG.info("[Vexor] Handy: Spotify lehnt {} {} ab: {} {}", o.method, o.path.replaceAll("\\?.*", ""), status, message);
      }

      o.answer.on(null, new No(code));
   }

   private static void refresh() {
      if (refreshing) {
         return;
      }

      refreshing = true;
      int mine = round;
      String form = form("grant_type", "refresh_token", "refresh_token", refresh, "client_id", Data.text(here(), "used", client()));
      Cloud.http().sendAsync(token(form), BodyHandlers.ofString()).whenComplete((a, e) -> {
         JsonObject t = json(a);
         Cloud.game(() -> {
            if (mine != round) {
               return;
            }

            refreshing = false;
            int status = a == null ? 0 : a.statusCode();
            String error = Data.text(t, "error", "");
            if (status == 200 && !Data.text(t, "access_token", "").isEmpty()) {
               take(t);
               List<Order> all = List.copyOf(QUEUE);
               QUEUE.clear();
               all.forEach(Spotify::go);
            } else if (error.equals("invalid_grant")) {
               // Nach 180 Tagen oder wenn der Spieler Vexor den Zugang bei Spotify entzogen hat.
               gone(new No("expired"));
            } else {
               No no = new No(status == 0 ? "offline" : error.equals("invalid_client") ? "client" : "down");
               List<Order> all = List.copyOf(QUEUE);
               QUEUE.clear();
               all.forEach(o -> o.answer.on(null, no));
            }
         });
      });
   }

   // ------------------------------------------------------------ Hinaus zu Spotify

   private static Boolean installed;

   /** Ist das Programm von Spotify auf diesem PC? Dann gehen Adressen, die mit spotify: beginnen, direkt dorthin. */
   public static boolean installed() {
      if (installed == null) {
         installed = false;
         if (Platform.isWindows()) {
            try {
               // ASSOCF_IS_PROTOCOL, ASSOCSTR_FRIENDLYAPPNAME
               installed = Function.getFunction("shlwapi", "AssocQueryStringW").invokeInt(new Object[]{0x1000, 4, new WString("spotify"), null, new char[260], new IntByReference(260)}) == 0;
            } catch (Throwable e) {
               Data.LOG.info("[Vexor] Handy: ob Spotify da ist, bleibt offen: {}", e.toString());
            }
         }
      }

      return installed;
   }

   /** Zeigt ein Lied, ein Album oder eine Playlist bei Spotify; ohne Angaben Spotify selbst. */
   public static void open(String uri, String link) {
      if (installed()) {
         visit(uri.startsWith("spotify:") ? uri : "spotify:");
      } else {
         visit(link.startsWith("https://open.spotify.com/") ? link : "https://www.spotify.com/download/");
      }
   }

   /** Oeffnet eine Adresse ausserhalb des Spiels. Tests schreiben sie nur ins Protokoll. */
   public static void visit(String url) {
      if (REAL) {
         Blaze3D.openUri(URI.create(url));
      } else {
         Data.LOG.info("[Vexor] Handy: Seite {}", url);
      }
   }

   /** Von dort duerfen Titelbilder kommen. */
   static boolean picture(String url) {
      return url.startsWith("https://") || !REAL && url.startsWith(TEST + "/");
   }

   // ------------------------------------------------------------ Worte

   /** Was eine Absage bedeutet, so dass man weiss, was hilft. */
   public static String say(No no) {
      long n = no.number();
      return switch (no.code()) {
         case "offline" -> Tx.t("No connection to Spotify.", "Keine Verbindung zu Spotify.");
         case "down" -> Tx.t("Spotify has a problem right now. Try again later.", "Bei Spotify klemmt es gerade. Versuch es später noch einmal.");
         case "slow" -> n > 90L
            ? Tx.t("Spotify asks for a break. Try again in " + (n + 59L) / 60L + " minutes.", "Spotify bittet um eine Pause. Versuch es in " + (n + 59L) / 60L + " Minuten noch einmal.")
            : Tx.t("Spotify asks for a short break. Try again in a moment.", "Spotify bittet um eine kurze Pause. Versuch es gleich noch einmal.");
         case "quota" -> Tx.t("Your Client ID has reached Spotify's limit for now. It works again later by itself.", "Deine Client ID hat das Limit von Spotify erreicht. Später geht es von selbst wieder.");
         case "premium" -> Tx.t("Spotify only allows this with Premium.", "Das erlaubt Spotify nur mit Premium.");
         case "device" -> Tx.t("Spotify is not open anywhere. Open it on this PC first.", "Spotify ist nirgends offen. Öffne es zuerst auf diesem PC.");
         case "restricted" -> Tx.t("Spotify does not allow this right now.", "Das erlaubt Spotify gerade nicht.");
         case "gone" -> Tx.t("Spotify does not show this to other apps.", "Das zeigt Spotify anderen Apps nicht.");
         case "member" -> Tx.t(
            "This Client ID belongs to someone else, and they have not added you. Make your own Client ID, it is quick.",
            "Diese Client ID gehört jemand anderem, und du stehst dort nicht auf der Liste. Mach dir eine eigene, das geht schnell."
         );
         case "client" -> Tx.t("Spotify does not know this Client ID. Check it for typos.", "Spotify kennt diese Client ID nicht. Prüf, ob du dich vertippt hast.");
         case "denied" -> Tx.t("You did not allow it on Spotify's page.", "Du hast es auf der Seite von Spotify nicht erlaubt.");
         case "late" -> Tx.t("That took too long. Start again.", "Das hat zu lange gedauert. Beginne noch einmal.");
         case "port" -> Tx.t("This PC does not let the phone wait for Spotify's answer. A firewall may block it.", "Dieser PC lässt das Handy nicht auf die Antwort von Spotify warten. Vielleicht blockt es eine Firewall.");
         case "expired" -> Tx.t("Your sign-in at Spotify has ended. Connect again, it takes a few seconds.", "Deine Anmeldung bei Spotify ist abgelaufen. Verbinde dich neu, das dauert nur ein paar Sekunden.");
         case "signin" -> Tx.t("Connect your Spotify account again.", "Verbinde dein Spotify-Konto noch einmal.");
         default -> Tx.t("That did not work. Try again.", "Das hat nicht geklappt. Versuch es noch einmal.");
      };
   }

   // ------------------------------------------------------------ Kleine Helfer zum Lesen

   static JsonObject child(JsonObject o, String name) {
      return o != null && o.get(name) instanceof JsonObject c ? c : null;
   }

   static JsonArray list(JsonObject o, String name) {
      return o != null && o.get(name) instanceof JsonArray a ? a : new JsonArray();
   }
}
