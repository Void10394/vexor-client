package com.vexor.phone.net;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.Blaze3D;
import com.vexor.phone.Data;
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
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Das Lichess-Konto des Spielers ueber die offizielle Board-Schnittstelle von Lichess. Angemeldet wird im Browser auf der Seite von
 * Lichess (Authorization Code mit PKCE); Vexor sieht das Passwort nie. Der Zugang liegt verschluesselt auf diesem PC, geht nie an den
 * Vexor-Server und laesst sich bei Lichess jederzeit entziehen.
 *
 * Waehrend einer Partie gegen Menschen hilft das Handy nicht: der eingebaute Rechner ist dann aus.
 */
public final class Lichess {
   public enum State {
      OUT, ASKING, IN
   }

   /** Eine laufende oder beendete Partie, so wie Lichess sie meldet. */
   public static final class Game {
      public final String id;
      public String white = "";
      public String black = "";
      public boolean mine = true;
      public boolean known;
      public String start = "startpos";
      public String moves = "";
      public long whiteTime = -1L;
      public long blackTime = -1L;
      /** Als diese Zeiten galten. */
      public long at;
      public String status = "started";
      public String winner = "";
      public boolean offered;
      public boolean away;

      Game(String id) {
         this.id = id;
      }

      public boolean over() {
         return !this.status.equals("started") && !this.status.equals("created");
      }
   }

   private static final String TEST = System.getProperty("vexor.phone.lichess", "").replaceAll("/+$", "");
   private static final boolean REAL = !TEST.matches("http://127\\.0\\.0\\.1:\\d{2,5}");
   private static final String HOST = REAL ? "https://lichess.org" : TEST;
   /** Lichess verlangt keine Anmeldung der App, nur einen eigenen Namen. */
   private static final String CLIENT = "vexor-phone";
   private static final String SCOPES = "board:play challenge:write";
   private static final long PATIENCE = 600_000L;
   private static final SecureRandom RANDOM = new SecureRandom();
   private static State state = State.OUT;
   private static boolean awake;
   private static String token;
   private static String trouble = "";
   private static Door door;
   private static int round;
   private static boolean here;
   private static Tap events;
   private static Tap seek;
   private static Tap stream;
   private static Game game;
   private static long eventsAgain;
   private static long streamAgain;

   private Lichess() {
   }

   // ------------------------------------------------------------ Zustand

   public static void wake() {
      if (awake) {
         return;
      }

      awake = true;
      String locked = Data.text(Data.section(Data.here, "lichess"), "token", "");
      if (!locked.isEmpty()) {
         Thread.ofVirtual().start(() -> {
            String open = Vault.unlock(locked);
            Cloud.game(() -> {
               if (open != null && state == State.OUT) {
                  token = open;
                  state = State.IN;
               }
            });
         });
      }
   }

   public static State state() {
      return state;
   }

   public static String name() {
      return Data.text(Data.section(Data.here, "lichess"), "name", "");
   }

   public static String trouble() {
      return trouble;
   }

   public static void forgive() {
      trouble = "";
   }

   public static Game game() {
      return game;
   }

   public static boolean seeking() {
      return seek != null;
   }

   // ------------------------------------------------------------ Anmelden

   public static void connect() {
      wake();
      cancel();
      trouble = "";
      state = State.ASKING;
      door = new Door(word(48), word(16));
      Thread t = new Thread(door, "Vexor-Lichess-Anmeldung");
      t.setDaemon(true);
      t.start();
   }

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

   /** Trennt das Konto; Lichess vergisst den Zugang dabei auch. */
   public static void disconnect() {
      String old = token;
      gone("");
      if (old != null) {
         Cloud.http().sendAsync(ask("/api/token", old).DELETE().build(), BodyHandlers.discarding());
      }
   }

   private static void gone(String why) {
      cancel();
      round++;
      leave();
      close();
      token = null;
      state = State.OUT;
      trouble = why;
      Data.putHere("lichess", "token", null);
      Data.putHere("lichess", "name", null);
      Data.putHere("lichess", "id", null);
   }

   private static String word(int bytes) {
      byte[] b = new byte[bytes];
      RANDOM.nextBytes(b);
      return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
   }

   private static String form(String... pairs) {
      StringBuilder b = new StringBuilder();
      for (int i = 0; i < pairs.length; i += 2) {
         b.append(i == 0 ? "" : "&").append(pairs[i]).append('=').append(URLEncoder.encode(pairs[i + 1], StandardCharsets.UTF_8));
      }

      return b.toString();
   }

   private static HttpRequest.Builder ask(String path, String token) {
      HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(HOST + path)).header("User-Agent", "VexorPhone");
      return token == null ? b : b.header("Authorization", "Bearer " + token);
   }

   private static void visit(String url) {
      if (REAL) {
         Blaze3D.openUri(URI.create(url));
      } else {
         Data.LOG.info("[Vexor] Handy: Seite {}", url);
      }
   }

   private static JsonObject json(String s) {
      try {
         JsonElement e = s == null || s.isBlank() ? null : JsonParser.parseString(s);
         return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
      } catch (RuntimeException e) {
         return null;
      }
   }

   /** Wartet auf die Rueckkehr aus dem Browser. Nur dieser PC erreicht sie, und nur mit dem Kennwort dieser Anmeldung. */
   private static final class Door implements Runnable {
      private final String verifier;
      private final String word;
      private volatile ServerSocket socket;
      private volatile boolean shut;
      private String page = "";

      Door(String verifier, String word) {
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
               // War schon zu.
            }
         }
      }

      @Override
      public void run() {
         try (ServerSocket s = new ServerSocket(0, 4, InetAddress.getByAddress(new byte[]{127, 0, 0, 1}))) {
            this.socket = s;
            String back = "http://127.0.0.1:" + s.getLocalPort() + "/callback";
            byte[] sum = MessageDigest.getInstance("SHA-256").digest(this.verifier.getBytes(StandardCharsets.US_ASCII));
            String url = HOST + "/oauth?" + form(
               "response_type", "code",
               "client_id", CLIENT,
               "redirect_uri", back,
               "scope", SCOPES,
               "state", this.word,
               "code_challenge_method", "S256",
               "code_challenge", Base64.getUrlEncoder().withoutPadding().encodeToString(sum)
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
                  this.over("late");
                  return;
               }

               s.setSoTimeout((int)left);
               try (Socket guest = s.accept()) {
                  if (this.serve(guest, back)) {
                     return;
                  }
               } catch (SocketTimeoutException ignored) {
                  // Die Zeit ist um, oben wird es bemerkt.
               } catch (IOException e) {
                  if (this.shut) {
                     return;
                  }
               }
            }
         } catch (Exception e) {
            if (!this.shut) {
               Data.LOG.warn("[Vexor] Handy: Anmeldung bei Lichess kann nicht warten: {}", e.toString());
               this.over("port");
            }
         }
      }

      private boolean serve(Socket guest, String back) throws IOException {
         guest.setSoTimeout(1_500);
         String[] line = head(guest.getInputStream()).split(" ");
         if (line.length < 2 || !line[0].equals("GET") || !(line[1] + "?").startsWith("/callback?")) {
            answer(guest, 404, "", "");
            return false;
         }

         Map<String, String> q = query(line[1]);
         if (!this.word.equals(q.get("state"))) {
            answer(guest, 400, Tx.t("This is not your sign-in", "Das ist nicht deine Anmeldung"), Tx.t("Go back to Minecraft and start again there.", "Geh zurück zu Minecraft und beginne dort noch einmal."));
            return false;
         }

         String no = q.containsKey("code") ? this.trade(q.get("code"), back) : "access_denied".equals(q.get("error")) ? "denied" : "broken";
         if (no.isEmpty()) {
            answer(guest, 200, Tx.t("Connected", "Verbunden"), Tx.t("You can close this page and go back to Minecraft.", "Du kannst diese Seite schließen und zu Minecraft zurückgehen."));
         } else {
            this.over(no);
            answer(guest, 200, Tx.t("Not connected", "Nicht verbunden"), say(no));
         }

         return true;
      }

      private String trade(String code, String back) {
         try {
            HttpRequest r = ask("/api/token", null)
               .timeout(Duration.ofSeconds(15L))
               .header("Content-Type", "application/x-www-form-urlencoded")
               .POST(BodyPublishers.ofString(form("grant_type", "authorization_code", "code", code, "code_verifier", this.verifier, "redirect_uri", back, "client_id", CLIENT)))
               .build();
            HttpResponse<String> a = Cloud.http().send(r, BodyHandlers.ofString());
            String access = Data.text(json(a.body()), "access_token", "");
            if (a.statusCode() != 200 || access.isEmpty()) {
               Data.LOG.warn("[Vexor] Handy: Lichess gibt keinen Zugang: {}", a.statusCode());
               return a.statusCode() >= 500 ? "down" : "broken";
            }

            HttpResponse<String> m = Cloud.http().send(ask("/api/account", access).timeout(Duration.ofSeconds(15L)).GET().build(), BodyHandlers.ofString());
            JsonObject me = json(m.body());
            if (m.statusCode() != 200 || me == null) {
               return "down";
            }

            String locked = Vault.lock(access);
            Cloud.game(() -> {
               if (door == this) {
                  door = null;
                  round++;
                  token = access;
                  state = State.IN;
                  trouble = "";
                  Data.putHere("lichess", "token", locked);
                  Data.putHere("lichess", "id", Data.text(me, "id", ""));
                  Data.putHere("lichess", "name", Data.text(me, "username", Data.text(me, "id", "")));
               }
            });
            return "";
         } catch (IOException e) {
            return "offline";
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "offline";
         }
      }

      private void over(String why) {
         Cloud.game(() -> {
            if (door == this) {
               door = null;
               state = State.OUT;
               trouble = why;
            }
         });
      }

      private static String head(InputStream in) throws IOException {
         StringBuilder b = new StringBuilder();
         while (b.length() < 16_384 && b.indexOf("\r\n\r\n") < 0) {
            int c = in.read();
            if (c < 0) {
               break;
            }

            b.append((char)c);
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

      private static void answer(Socket guest, int status, String title, String text) throws IOException {
         String html = "<!doctype html><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\"><title>Vexor Phone</title>"
            + "<style>body{margin:0;min-height:100vh;display:grid;place-items:center;background:#08090d;color:#f5f6fc;font:17px/1.5 system-ui,sans-serif}"
            + "main{max-width:24rem;padding:2.2rem;text-align:center}h1{font-size:1.7rem;margin:0 0 .6rem}p{margin:0;color:#9ba1b8}</style>"
            + "<main><h1>" + title + "</h1><p>" + text + "</p></main>";
         byte[] body = html.getBytes(StandardCharsets.UTF_8);
         String head = "HTTP/1.1 " + status + " OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + body.length
            + "\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nContent-Security-Policy: default-src 'none'; style-src 'unsafe-inline'\r\nConnection: close\r\n\r\n";
         guest.getOutputStream().write(head.getBytes(StandardCharsets.US_ASCII));
         guest.getOutputStream().write(body);
         guest.getOutputStream().flush();
      }
   }

   // ------------------------------------------------------------ Laufende Leitungen

   /** Eine Leitung, ueber die Lichess Zeile um Zeile schickt, bis eine Seite aufhoert. */
   private static final class Tap {
      private volatile Stream<String> lines;
      private volatile boolean shut;

      static Tap open(HttpRequest request, Consumer<JsonObject> each, Consumer<Integer> end) {
         Tap t = new Tap();
         int mine = round;
         Thread.ofVirtual().start(() -> {
            int status = 0;
            JsonObject no = null;
            try {
               HttpResponse<Stream<String>> r = Cloud.http().send(request, BodyHandlers.ofLines());
               status = r.statusCode();
               try (Stream<String> s = r.body()) {
                  t.lines = s;
                  if (t.shut) {
                     return;
                  }

                  var it = s.iterator();
                  while (it.hasNext()) {
                     JsonObject o = json(it.next());
                     if (o == null) {
                        continue;
                     }

                     if (status != 200) {
                        no = o;
                     } else {
                        Cloud.game(() -> {
                           if (!t.shut && mine == round) {
                              each.accept(o);
                           }
                        });
                     }
                  }
               }
            } catch (InterruptedException e) {
               Thread.currentThread().interrupt();
            } catch (Exception e) {
               // Abgerissen oder von uns geschlossen.
            }

            int last = status;
            if (no != null) {
               Data.LOG.info("[Vexor] Handy: Lichess sagt {}: {}", status, Data.text(no, "error", ""));
            }

            Cloud.game(() -> {
               if (!t.shut && mine == round) {
                  end.accept(last);
               }
            });
         });
         return t;
      }

      void shut() {
         this.shut = true;
         Stream<String> s = this.lines;
         if (s != null) {
            Thread.ofVirtual().start(s::close);
         }
      }
   }

   /** Die Schach-App ist offen (true) oder zu. Nur solange sie offen ist, haelt das Handy eine Leitung zu Lichess. */
   public static void here(boolean open) {
      here = open;
      if (!open) {
         close();
      }
   }

   private static void close() {
      for (Tap t : new Tap[]{events, seek, stream}) {
         if (t != null) {
            t.shut();
         }
      }

      events = null;
      seek = null;
      stream = null;
   }

   public static void tick() {
      if (!here || state != State.IN || token == null) {
         return;
      }

      long now = System.currentTimeMillis();
      if (events == null && now > eventsAgain) {
         eventsAgain = now + 6_000L;
         events = Tap.open(ask("/api/stream/event", token).GET().build(), Lichess::event, status -> {
            events = null;
            if (status == 401) {
               gone("signin");
            } else if (status == 429) {
               // Lichess bittet um eine volle Minute Ruhe.
               eventsAgain = System.currentTimeMillis() + 65_000L;
               trouble = "slow";
            }
         });
      }

      if (game != null && !game.over() && stream == null && now > streamAgain) {
         streamAgain = now + 3_000L;
         String id = game.id;
         stream = Tap.open(ask("/api/board/game/stream/" + id, token).GET().build(), Lichess::line, status -> {
            stream = null;
            if (status == 429) {
               streamAgain = System.currentTimeMillis() + 65_000L;
            } else if (status == 404 && game != null && game.id.equals(id)) {
               game = null;
               trouble = "gone";
            }
         });
      }
   }

   private static void event(JsonObject o) {
      JsonObject g = o.get("game") instanceof JsonObject x ? x : null;
      if (g == null || !Data.text(o, "type", "").equals("gameStart") || game != null && !game.over()) {
         return;
      }

      // Nur Partien, die sich hier spielen lassen; Bullet und Aehnliches laeuft bei Lichess selbst weiter.
      JsonObject compat = g.get("compat") instanceof JsonObject x ? x : null;
      if (!Data.flag(compat, "board", true)) {
         return;
      }

      join(Data.text(g, "gameId", Data.text(g, "id", "")));
   }

   private static void join(String id) {
      if (!id.matches("[A-Za-z0-9]{8,12}")) {
         return;
      }

      stopSeek();
      if (stream != null) {
         stream.shut();
         stream = null;
      }

      streamAgain = 0L;
      game = new Game(id.substring(0, 8));
   }

   private static String player(JsonObject p) {
      if (p == null) {
         return "?";
      }

      long ai = Data.number(p, "aiLevel", 0L);
      if (ai > 0L) {
         return Tx.t("Lichess computer ", "Lichess-Computer ") + ai;
      }

      String name = Data.text(p, "name", Data.text(p, "id", "?"));
      long rating = Data.number(p, "rating", 0L);
      return rating > 0L ? name + " (" + rating + ")" : name;
   }

   private static void line(JsonObject o) {
      Game g = game;
      if (g == null) {
         return;
      }

      switch (Data.text(o, "type", "")) {
         case "gameFull" -> {
            JsonObject w = o.get("white") instanceof JsonObject x ? x : null;
            JsonObject b = o.get("black") instanceof JsonObject x ? x : null;
            g.white = player(w);
            g.black = player(b);
            g.mine = Data.text(w, "id", "").equals(Data.text(Data.section(Data.here, "lichess"), "id", "-"));
            g.start = Data.text(o, "initialFen", "startpos");
            if (o.get("state") instanceof JsonObject s) {
               state(g, s);
            }

            if (!o.has("clock")) {
               g.whiteTime = g.blackTime = -1L;
            }

            g.known = true;
         }
         case "gameState" -> state(g, o);
         case "opponentGone" -> g.away = Data.flag(o, "gone", false);
         default -> {
         }
      }
   }

   private static void state(Game g, JsonObject s) {
      g.moves = Data.text(s, "moves", "");
      g.whiteTime = Data.number(s, "wtime", -1L);
      g.blackTime = Data.number(s, "btime", -1L);
      g.at = System.currentTimeMillis();
      g.status = Data.text(s, "status", "started");
      g.winner = Data.text(s, "winner", "");
      g.offered = Data.flag(s, g.mine ? "bdraw" : "wdraw", false);
   }

   // ------------------------------------------------------------ Spielen

   /** Sucht einen echten Gegner. Solange die Leitung offen ist, steht das Angebot bei Lichess. */
   public static void seek(int minutes, int plus, boolean rated) {
      if (state != State.IN || seek != null) {
         return;
      }

      trouble = "";
      HttpRequest r = ask("/api/board/seek", token)
         .header("Content-Type", "application/x-www-form-urlencoded")
         .POST(BodyPublishers.ofString(form("rated", Boolean.toString(rated), "time", Integer.toString(minutes), "increment", Integer.toString(plus))))
         .build();
      seek = Tap.open(r, o -> {
      }, status -> {
         seek = null;
         if (status != 200) {
            trouble = status == 429 ? "slow" : status == 0 ? "offline" : status == 401 ? "signin" : "refused";
         }
      });
   }

   public static void stopSeek() {
      if (seek != null) {
         seek.shut();
         seek = null;
      }
   }

   /** Partie gegen den Computer von Lichess, zehn Minuten je Seite. */
   public static void computer(int level) {
      trouble = "";
      send("/api/challenge/ai", form("level", Integer.toString(level), "clock.limit", "600", "clock.increment", "5", "color", "random"), o -> join(Data.text(o, "id", "")));
   }

   /** @param failed laeuft, wenn Lichess den Zug nicht annimmt */
   public static void move(String uci, Runnable failed) {
      Game g = game;
      if (g == null || !uci.matches("[a-h][1-8][a-h][1-8][qrbn]?")) {
         return;
      }

      post("/api/board/game/" + g.id + "/move/" + uci, "", o -> {
      }, failed);
   }

   public static void resign() {
      if (game != null) {
         // Vor dem zweiten Zug gibt es nichts aufzugeben, dann wird abgebrochen.
         boolean early = game.moves.isBlank() || game.moves.trim().split(" ").length < 2;
         send("/api/board/game/" + game.id + (early ? "/abort" : "/resign"), "", o -> {
         });
      }
   }

   public static void draw(boolean yes) {
      if (game != null) {
         game.offered = false;
         send("/api/board/game/" + game.id + "/draw/" + (yes ? "yes" : "no"), "", o -> {
         });
      }
   }

   /** Die Partie wegraeumen, nicht aufgeben. */
   public static void leave() {
      if (stream != null) {
         stream.shut();
         stream = null;
      }

      game = null;
   }

   private static void send(String path, String body, Consumer<JsonObject> ok) {
      post(path, body, ok, () -> {
      });
   }

   private static void post(String path, String body, Consumer<JsonObject> ok, Runnable failed) {
      if (token == null) {
         return;
      }

      int mine = round;
      HttpRequest r = ask(path, token)
         .timeout(Duration.ofSeconds(15L))
         .header("Content-Type", "application/x-www-form-urlencoded")
         .POST(body.isEmpty() ? BodyPublishers.noBody() : BodyPublishers.ofString(body))
         .build();
      Cloud.http().sendAsync(r, BodyHandlers.ofString()).whenComplete((a, e) -> {
         JsonObject o = a == null ? null : json(a.body());
         Cloud.game(() -> {
            if (mine != round) {
               return;
            }

            int status = a == null ? 0 : a.statusCode();
            if (status >= 200 && status < 300) {
               ok.accept(o == null ? new JsonObject() : o);
            } else {
               Data.LOG.info("[Vexor] Handy: Lichess lehnt ab: {} {}", status, Data.text(o, "error", ""));
               trouble = status == 0 ? "offline" : status == 401 ? "signin" : status == 429 ? "slow" : "refused";
               if (status == 401) {
                  gone("signin");
               }

               failed.run();
            }
         });
      });
   }

   public static String say(String no) {
      return switch (no) {
         case "offline" -> Tx.t("No connection to Lichess.", "Keine Verbindung zu Lichess.");
         case "down" -> Tx.t("Lichess has a problem right now. Try again later.", "Bei Lichess klemmt es gerade. Versuch es später noch einmal.");
         case "slow" -> Tx.t("Lichess asks for a one minute break.", "Lichess bittet um eine Minute Pause.");
         case "denied" -> Tx.t("You did not allow it on Lichess's page.", "Du hast es auf der Seite von Lichess nicht erlaubt.");
         case "late" -> Tx.t("That took too long. Start again.", "Das hat zu lange gedauert. Beginne noch einmal.");
         case "port" -> Tx.t("This PC does not let the phone wait for the answer. A firewall may block it.", "Dieser PC lässt das Handy nicht auf die Antwort warten. Vielleicht blockt es eine Firewall.");
         case "signin" -> Tx.t("Connect your Lichess account again.", "Verbinde dein Lichess-Konto noch einmal.");
         case "gone" -> Tx.t("Lichess no longer knows this game.", "Lichess kennt diese Partie nicht mehr.");
         case "refused" -> Tx.t("Lichess did not accept that.", "Lichess hat das nicht angenommen.");
         default -> Tx.t("That did not work. Try again.", "Das hat nicht geklappt. Versuch es noch einmal.");
      };
   }
}
