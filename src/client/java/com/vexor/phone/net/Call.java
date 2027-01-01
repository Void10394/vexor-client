package com.vexor.phone.net;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.PhoneApps;
import com.vexor.phone.Prefs;
import com.vexor.phone.apps.CallsApp;
import com.vexor.phone.audio.Mic;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.audio.Speaker;
import com.vexor.phone.audio.Voice;
import com.vexor.phone.cam.Lens;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.ui.Note;
import com.vexor.phone.ui.Tx;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.lwjgl.system.MemoryUtil;

/**
 * Ein Anruf mit Ton und auf Wunsch mit Bild. Er laeuft ueber den Vexor-Server, deshalb ist es egal, auf welchem Minecraft-Server
 * die beiden gerade spielen, und keiner erfaehrt die Adresse des anderen.
 *
 * Vier Faeden arbeiten zusammen: das Spiel (Zustand, Kamera, Bildschirm), die Stimme (Mikrofon und Senden), ein Bildfaden (Packen
 * und Auspacken) und das Netz (Empfangen). Das Mikrofon geht erst auf, wenn beide den Anruf angenommen haben.
 */
public final class Call {
   public enum State {
      /** Es klingelt beim anderen. */
      OUT,
      /** Es klingelt hier. */
      IN,
      /** Angenommen, die Leitung baut sich auf. */
      LINK,
      TALK,
      /** Vorbei; steht noch kurz da. */
      OVER
   }

   private record Pic(int width, int height, ByteBuffer pixels) {
   }

   private static final int VOICE = 1;
   private static final int PICTURE = 2;
   private static final int MUTED = 4;
   private static final int DARK = 8;
   /** Kopf jedes Pakets: Zeichen, eigene Nummer, zuletzt gehoerte Nummer, Laenge des Tons. */
   private static final int HEAD = 7;
   /** So viele Pakete duerfen unterwegs sein, bevor Bilder ausfallen. Der andere bestaetigt spaetestens jedes vierte. */
   private static final int FLYING = 12;
   private static final int[][] SIZES = {{352, 768}, {240, 528}};
   private static final Canvas LAB = new Canvas("call");
   /** Beendete Anrufe, deren Bilder noch auf der Grafikkarte liegen. */
   private static final List<Call> DONE = new ArrayList<>();
   private static Call now;
   /** Ein aufgelegter Anruf, von dem der Server noch nichts weiss. */
   private static String owed;

   public final Person who;
   public final boolean outgoing;
   /** Als Videoanruf begonnen. */
   public final boolean video;
   private final long born = System.currentTimeMillis();
   private volatile State state;
   private String id = "";
   private String ticket = "";
   private String text = "";
   private boolean cancelled;
   private boolean unanswered;
   private long since;
   private long overAt;
   private Speaker.Voice ring;

   private volatile Line line;
   private volatile int round;
   private int tries;
   private long retryAt;
   /** Der Server hat die Leitung zugemacht; der Grund kommt gleich ueber die andere. */
   private long shutAt;
   private volatile boolean there;
   private long awaySince;

   private volatile boolean muted;
   private volatile boolean camera;
   private boolean front = true;
   private volatile boolean dark = true;
   private volatile boolean deaf;
   private volatile float mine;
   private volatile boolean otherMuted;
   private volatile boolean otherDark = true;
   private volatile float theirs;
   private volatile long theirsAt;
   private volatile long heardAt;
   private Thread talker;
   private final Voice voice = new Voice();
   private volatile Speaker.Stream speaker;
   private int skipped;

   private volatile int seq;
   private volatile int acked;
   private volatile int got;
   private volatile int fresh;
   private volatile long sentAt;
   private int told = -1;
   /** So viele Bytes darf ein Bild gerade haben. */
   private volatile int target = 13_000;
   private long paceAt;
   private float quality = 0.55F;
   private final AtomicReference<byte[]> going = new AtomicReference<>();
   private final AtomicReference<byte[]> coming = new AtomicReference<>();
   private final AtomicReference<Pic> arrived = new AtomicReference<>();
   private final AtomicBoolean packing = new AtomicBoolean();
   private ExecutorService painter;
   private Tex small;
   private Tex remote;
   private GpuBuffer copy;
   private long shot;
   private long shotAt;

   private Call(Person who, boolean outgoing, boolean video, State state) {
      this.who = who;
      this.outgoing = outgoing;
      this.video = video;
      this.camera = video && outgoing;
      this.state = state;
   }

   // ------------------------------------------------------------ Fuer die Oberflaeche

   /** Der laufende Anruf oder null. */
   public static Call now() {
      return now;
   }

   /** Gibt es einen Anruf, der noch nicht vorbei ist? */
   public static boolean busy() {
      return now != null && now.state != State.OVER;
   }

   public State state() {
      return this.state;
   }

   public boolean muted() {
      return this.muted;
   }

   public void mute(boolean on) {
      this.muted = on;
   }

   public boolean camera() {
      return this.camera;
   }

   public void camera(boolean on) {
      this.camera = on;
   }

   public boolean front() {
      return this.front;
   }

   public void flip() {
      this.front = !this.front;
   }

   /** Schickt das Handy gerade Bilder? Nicht, solange es in der Tasche steckt oder die Kamera-App laeuft. */
   public boolean sending() {
      return !this.dark;
   }

   /** Kein Mikrofon gefunden, oder Windows gibt es nicht frei. */
   public boolean deaf() {
      return this.deaf && !this.muted;
   }

   public boolean otherMuted() {
      return this.otherMuted;
   }

   /** Das Bild des anderen; null, wenn er keines schickt. */
   public Tex picture() {
      return this.otherDark || this.remote == null || this.remote.closed() ? null : this.remote;
   }

   public float mine() {
      return this.mine;
   }

   public float theirs() {
      return System.nanoTime() - this.theirsAt < 250_000_000L ? this.theirs : 0.0F;
   }

   public long seconds() {
      return this.since == 0L ? 0L : ((this.overAt == 0L ? System.currentTimeMillis() : this.overAt) - this.since) / 1000L;
   }

   /** Zeile unter dem Namen. */
   public String status() {
      return switch (this.state) {
         case OUT -> this.id.isEmpty() ? Tx.t("Calling …", "Ruft an …") : Tx.t("Ringing …", "Es klingelt …");
         case IN -> this.video ? Tx.t("Video call", "Videoanruf") : Tx.t("Call", "Anruf");
         case LINK -> Tx.t("Connecting …", "Verbinden …");
         case TALK -> this.shaky() ? Tx.t("Reconnecting …", "Verbindung wird aufgebaut …") : Tx.duration(this.seconds());
         case OVER -> this.text;
      };
   }

   /** Der andere ging nicht dran: jetzt laesst sich ihm eine Sprachnachricht hinterlassen. */
   public boolean unanswered() {
      return this.unanswered;
   }

   /** Mitten im Gespraech ohne Verbindung. */
   public boolean shaky() {
      return this.state == State.TALK && (this.line == null || !this.there);
   }

   // ------------------------------------------------------------ Anfang und Ende

   public static void start(Person p, boolean video) {
      if (busy()) {
         Phone.os.ui.toast(Tx.t("You are already in a call.", "Du bist schon in einem Anruf."));
         return;
      }

      if (!Cloud.online()) {
         Phone.os.ui.toast(Cloud.say(new Cloud.No(Cloud.signedIn() ? "offline" : Cloud.built() ? "login" : "none")));
         return;
      }

      Call c = new Call(p, true, video, State.OUT);
      take(c);
      c.ring = Sounds.loop(Sounds.CALLING, 0.7F);
      CallsApp.show();
      Cloud.ask("call.start", Cloud.body("id", p.id, "video", video), (ok, no) -> {
         if (ok == null) {
            boolean away = no.is("offline") && Cloud.online();
            if (away || no.is("busy")) {
               c.alone(away ? Tx.t("Not reachable", "Nicht erreichbar") : Cloud.say(no));
            } else {
               c.over(Cloud.say(no));
            }

            return;
         }

         c.id = Data.text(ok.getAsJsonObject(), "call", "");
         c.ticket = Data.text(ok.getAsJsonObject(), "ticket", "");
         if (c.cancelled || c.state == State.OVER) {
            end(c.id);
         } else {
            c.connect();
         }
      });
   }

   private static void take(Call c) {
      if (now != null) {
         DONE.add(now);
      }

      now = c;
   }

   private static void ring(JsonObject m) {
      Person p = Social.person(m.get("who"));
      if (p == null || busy()) {
         return;
      }

      Call c = new Call(p, false, Data.flag(m, "video", false), State.IN);
      c.id = Data.text(m, "call", "");
      take(c);
      if (!Prefs.quiet) {
         c.ring = Sounds.loop(Sounds.RING, 0.9F);
      }

      Note n = new Note(c.video ? "calls" : "phone", "call", p.name, c.status(), p::face, CallsApp::show);
      n.sticky = true;
      n.yes = () -> {
         c.accept(c.video);
         CallsApp.show();
      };
      n.no = c::decline;
      Phone.os.notify(n);
      if (Phone.open() && !Prefs.quiet && !CallsApp.recording() && (Phone.os.locked() || Phone.os.current() == null || Phone.os.current() instanceof CallsApp)) {
         // Niemand ist gerade in einer anderen App oder spricht etwas auf: der Anruf fuellt den ganzen Bildschirm.
         CallsApp.show();
      }
   }

   public void accept(boolean withPicture) {
      if (this.state != State.IN) {
         return;
      }

      this.camera = withPicture;
      this.state = State.LINK;
      this.quiet();
      Cloud.ask("call.answer", Cloud.body("call", this.id), (ok, no) -> {
         if (this.state == State.OVER) {
            return;
         }

         if (ok == null) {
            this.over(no.is("gone") ? Tx.t("The call is already over", "Der Anruf ist schon vorbei") : Cloud.say(no));
         } else {
            this.ticket = Data.text(ok.getAsJsonObject(), "ticket", "");
            this.connect();
            this.listen();
         }
      });
   }

   public void decline() {
      if (this.state == State.IN) {
         end(this.id);
         this.vanish();
      }
   }

   public void hangUp() {
      if (this.state == State.OVER) {
         return;
      }

      if (this.id.isEmpty()) {
         this.cancelled = true;
      } else {
         end(this.id);
      }

      this.over(Tx.t("Call ended", "Anruf beendet"));
   }

   private static void end(String id) {
      Cloud.ask("call.end", Cloud.body("call", id), (ok, no) -> {
         if (no != null && no.is("offline")) {
            owed = id;
         }
      });
   }

   /** Kein Klingeln und keine Karte mehr. */
   private void quiet() {
      if (this.ring != null) {
         this.ring.stop();
         this.ring = null;
      }

      Phone.os.clear("call");
   }

   private void over(String text) {
      if (this.state == State.OVER) {
         return;
      }

      this.state = State.OVER;
      this.text = text;
      this.overAt = System.currentTimeMillis();
      this.quiet();
      this.close();
      Sounds.play(Sounds.HANG_UP);
      CallsApp.stale();
   }

   /** Der andere ging nicht dran. Wer nicht auf den Anruf schaut, bekommt das Angebot zum Aufsprechen als Mitteilung. */
   private void alone(String text) {
      if (this.state == State.OVER) {
         return;
      }

      this.unanswered = true;
      this.over(text);
      if (!CallsApp.watching(this)) {
         Phone.os.notify(new Note(this.video ? "calls" : "phone", "alone-" + this.who.id, this.who.name, text + Tx.t(" · Leave a voicemail?", " · Aufsprechen?"), this.who::face, () -> CallsApp.leave(this.who)));
      }
   }

   /** Raeumt die letzte Seite eines beendeten Anrufs weg. */
   public void dismiss() {
      if (this.state == State.OVER && now == this) {
         now = null;
         DONE.add(this);
      }
   }

   /** Ein Klingeln, das niemand angenommen hat, hinterlaesst keinen Abschiedsbildschirm. */
   private void vanish() {
      this.state = State.OVER;
      this.quiet();
      this.close();
      if (now == this) {
         now = null;
         DONE.add(this);
      }

      CallsApp.stale();
   }

   private void close() {
      this.round++;
      this.there = false;
      Line l = this.line;
      this.line = null;
      if (l != null) {
         l.close();
      }

      if (this.talker != null) {
         this.talker.interrupt();
      }

      if (this.speaker != null) {
         this.speaker.close();
      }

      if (this.painter != null) {
         this.painter.shutdown();
      }
   }

   // ------------------------------------------------------------ Vom Server

   static void hello(JsonObject m) {
      if (owed != null) {
         String o = owed;
         owed = null;
         end(o);
      }

      JsonElement e = m.get("ring");
      JsonObject r = e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
      if (now != null && now.state == State.IN && (r == null || !now.id.equals(Data.text(r, "call", "")))) {
         now.vanish();
      }

      if (r != null && !busy()) {
         ring(r);
      }
   }

   /** @return true, wenn die Meldung einen Anruf betraf */
   static boolean push(String p, JsonObject m) {
      if (p.equals("ring")) {
         ring(m);
         return true;
      }

      boolean ours = now != null && !now.id.isEmpty() && now.id.equals(Data.text(m, "call", ""));
      switch (p) {
         case "answered" -> {
            if (ours && now.state == State.OUT) {
               now.answered();
            }
         }
         case "taken" -> {
            if (ours && now.state == State.IN) {
               now.vanish();
            }
         }
         case "ended" -> {
            if (ours) {
               now.ended(Data.text(m, "why", ""));
            }
         }
         default -> {
            return false;
         }
      }

      return true;
   }

   private void ended(String why) {
      if (this.state == State.IN) {
         this.vanish();
      } else if (this.outgoing && this.since == 0L && (why.equals("declined") || why.equals("missed"))) {
         this.alone(why.equals("declined") ? Tx.t("Declined", "Abgelehnt") : Tx.t("No answer", "Keine Antwort"));
      } else {
         this.over(Tx.t("Call ended", "Anruf beendet"));
      }
   }

   private void answered() {
      this.state = State.LINK;
      this.quiet();
      this.listen();
      if (this.there) {
         this.talk();
      }
   }

   private void talk() {
      this.state = State.TALK;
      this.awaySince = 0L;
      if (this.since == 0L) {
         this.since = System.currentTimeMillis();
         Sounds.play(Sounds.UNLOCK);
      }
   }

   /** Die Leitung zum Vexor-Server ist weg. Ein laufendes Gespraech hat seine eigene und geht weiter. */
   static void offline() {
      if (now != null && now.state == State.IN) {
         now.vanish();
      }
   }

   /** Das Spiel geht zu. @return true, wenn dem Server noch etwas gesagt wurde */
   static boolean quit() {
      if (!busy()) {
         return false;
      }

      Call c = now;
      boolean say = !c.id.isEmpty() && Cloud.online();
      if (say) {
         // Klingelt es noch, hat niemand abgelehnt: der Anrufer liest "Keine Antwort" und kann aufsprechen.
         Cloud.ask("call.end", Cloud.body("call", c.id, "away", c.state == State.IN), (ok, no) -> {
         });
      }

      c.close();
      c.state = State.OVER;
      return say;
   }

   // ------------------------------------------------------------ Takt

   /** Zwanzigmal je Sekunde. */
   public static void tick() {
      if (now != null) {
         now.step();
      }
   }

   private void step() {
      long t = System.currentTimeMillis();
      switch (this.state) {
         case OUT -> {
            if (t - this.born > 42_000L) {
               this.cancelled = true;
               if (this.id.isEmpty()) {
                  this.over(Tx.t("No connection", "Keine Verbindung"));
               } else {
                  end(this.id);
                  this.alone(Tx.t("No answer", "Keine Antwort"));
               }

               return;
            }
         }
         case IN -> {
            if (t - this.born > 50_000L) {
               this.vanish();
               return;
            }
         }
         case LINK -> {
            if (this.awaySince == 0L) {
               this.awaySince = t;
            } else if (t - this.awaySince > 25_000L) {
               this.hangUp();
               this.text = Tx.t("No connection", "Keine Verbindung");
               return;
            }
         }
         case TALK -> {
            if (!this.shaky()) {
               this.awaySince = 0L;
               if (System.nanoTime() - this.heardAt > 12_000_000_000L) {
                  this.line.cut("nichts gehoert");
               }
            } else if (this.awaySince == 0L) {
               this.awaySince = t;
            } else if (t - this.awaySince > 25_000L) {
               this.hangUp();
               this.text = Tx.t("Connection lost", "Verbindung verloren");
               return;
            }
         }
         case OVER -> {
            // Steht dort noch die Frage nach einer Sprachnachricht, bleibt Zeit fuer die Antwort.
            if (t - this.overAt > (this.unanswered && CallsApp.watching(this) ? 45_000L : 2_400L)) {
               this.dismiss();
            }

            return;
         }
      }

      if (this.shutAt != 0L) {
         if (t - this.shutAt > 1_500L) {
            this.over(Tx.t("Call ended", "Anruf beendet"));
         }
      } else if (this.line == null && !this.ticket.isEmpty() && t > this.retryAt) {
         this.connect();
      }
   }

   // ------------------------------------------------------------ Leitung

   private void connect() {
      if (!this.id.matches("[0-9a-f]{24}")) {
         this.over(Tx.t("No connection", "Keine Verbindung"));
         return;
      }

      int mine = ++this.round;
      this.tries++;
      this.there = false;
      this.line = Line.open(Cloud.http(), URI.create(Cloud.base().replaceFirst("^http", "ws") + "/v1/call/" + this.id), this.ticket, new Line.Ear() {
         @Override
         public void text(String s) {
            Cloud.game(() -> {
               if (mine == Call.this.round) {
                  Call.this.heard(s);
               }
            });
         }

         @Override
         public void bytes(byte[] b) {
            if (mine == Call.this.round) {
               Call.this.packet(b);
            }
         }

         @Override
         public void closed(int code, String reason, int status) {
            Cloud.game(() -> {
               if (mine == Call.this.round) {
                  Call.this.dropped(code, status);
               }
            });
         }
      });
   }

   private void heard(String s) {
      JsonObject m;
      try {
         m = JsonParser.parseString(s).getAsJsonObject();
      } catch (RuntimeException e) {
         return;
      }

      boolean came = switch (Data.text(m, "t", "")) {
         case "here" -> {
            this.tries = 0;
            yield !Cloud.list(m.get("others")).isEmpty();
         }
         case "came" -> true;
         default -> false;
      };

      if (came) {
         this.there = true;
         this.heardAt = System.nanoTime();
         this.told = -1;
         if (this.state == State.OUT) {
            // Im Raum ist man erst, wenn man angenommen hat. Der Bescheid darueber kommt manchmal spaeter an.
            this.answered();
         } else if (this.state != State.TALK) {
            this.talk();
         }
      } else if (Data.text(m, "t", "").equals("left")) {
         this.there = false;
         this.otherDark = true;
      }
   }

   private void dropped(int code, int status) {
      this.line = null;
      this.there = false;
      long t = System.currentTimeMillis();
      if (code == 1000 || status == 403) {
         this.shutAt = t;
      } else {
         this.retryAt = t + Math.min(4_000L, 300L * this.tries);
         Data.LOG.info("[Vexor] Anruf: Leitung weg ({} {}), Versuch {}", code, status, this.tries);
      }
   }

   // ------------------------------------------------------------ Hoeren

   private static int two(byte[] b, int at) {
      return (b[at] & 255) << 8 | b[at + 1] & 255;
   }

   /** Vom Netzfaden. Vor dem Kopf steht der Platz des Absenders, den der Server dazugeschrieben hat. */
   private void packet(byte[] b) {
      if (b.length < 1 + HEAD) {
         return;
      }

      int flags = b[1];
      this.got = two(b, 2);
      this.acked = two(b, 4);
      this.fresh++;
      this.heardAt = System.nanoTime();
      this.otherMuted = (flags & MUTED) != 0;
      this.otherDark = (flags & DARK) != 0;
      int n = two(b, 6);
      int at = 1 + HEAD;
      if (at + n > b.length) {
         return;
      }

      if ((flags & VOICE) != 0) {
         this.hear(Voice.unpack(b, at, n));
      }

      if ((flags & PICTURE) != 0 && b.length > at + n) {
         this.coming.set(Arrays.copyOfRange(b, at + n, b.length));
         this.paint(this::unpack);
      }
   }

   private void hear(short[] pcm) {
      Speaker.Stream s = this.speaker;
      if (s == null || pcm.length == 0) {
         return;
      }

      float loud = Voice.loudness(pcm);
      float ahead = s.ahead();
      // Nach einem Haenger kommt alles auf einmal. Damit die Stimme nicht hinterherhinkt, fallen zuerst leise Stellen weg.
      if (ahead > 1.0F || ahead > 0.3F && loud < 0.02F || ahead > 0.5F && ++this.skipped % 3 == 0) {
         return;
      }

      s.write(pcm);
      this.theirs = Math.min(1.0F, loud * 5.0F);
      this.theirsAt = System.nanoTime();
      this.voice.played(pcm, Prefs.volume, this.theirsAt + (long)(ahead * 1.0E9F));
   }

   // ------------------------------------------------------------ Sprechen

   /** Ab jetzt sind Mikrofon und Lautsprecher offen. */
   private void listen() {
      if (this.talker != null) {
         return;
      }

      this.speaker = Speaker.stream(Voice.RATE, false, 0.12F);
      this.painter = Executors.newSingleThreadExecutor(r -> {
         Thread t = new Thread(r, "Vexor-Phone-Anrufbild");
         t.setDaemon(true);
         return t;
      });
      this.talker = new Thread(this::speak, "Vexor-Phone-Stimme");
      this.talker.setDaemon(true);
      this.talker.start();
   }

   private boolean open() {
      return this.state == State.LINK || this.state == State.TALK;
   }

   private void speak() {
      Voice voice = this.voice;
      Mic mic = null;
      short[] frame = new short[Voice.FRAME];
      int filled = 0;
      long tried = 0L;
      long last = System.nanoTime();

      try {
         while (this.open()) {
            long t = System.nanoTime();
            if (this.muted) {
               tried = 0L;
               if (mic != null) {
                  // Stumm heisst: das Mikrofon ist wirklich zu.
                  mic.close();
                  mic = null;
                  voice.reset();
               }
            } else if (mic == null && (tried == 0L || t - tried > 3_000_000_000L)) {
               tried = t;
               mic = Mic.open(Prefs.mic, Voice.RATE);
               this.deaf = mic == null;
               filled = 0;
            }

            if (mic != null) {
               short[] in = mic.read(Voice.FRAME - filled);
               System.arraycopy(in, 0, frame, filled, in.length);
               filled += in.length;
               if (filled == Voice.FRAME) {
                  filled = 0;
                  last = t;
                  byte[][] out = voice.speak(frame, t);
                  this.mine = voice.level();
                  if (out.length == 0) {
                     this.send(null);
                  }

                  for (byte[] b : out) {
                     this.send(b);
                  }

                  continue;
               }
            }

            if (t - last > (mic == null ? 60_000_000L : 100_000_000L)) {
               last = t;
               this.mine = 0.0F;
               this.send(null);
            }

            Thread.sleep(5L);
         }
      } catch (InterruptedException e) {
         // Aufgelegt.
      } catch (Throwable e) {
         Data.LOG.warn("[Vexor] Anruf: Stimme gestoert", e);
      } finally {
         if (mic != null) {
            mic.close();
         }
      }
   }

   /** Alle 60 Millisekunden: Ton, das neueste Bild oder nur ein Lebenszeichen, alles in einem Paket. */
   private void send(byte[] voice) {
      Line l = this.line;
      if (l == null || !this.there) {
         return;
      }

      long t = System.nanoTime();
      int backlog = l.backlog();
      boolean jam = (this.seq - this.acked & 0xFFFF) > FLYING || backlog > 2;
      byte[] picture = null;
      if (this.dark) {
         this.going.set(null);
      } else if (!jam) {
         picture = this.going.getAndSet(null);
      }

      if (jam && t - this.paceAt > 400_000_000L) {
         this.paceAt = t;
         this.target = Math.max(4_500, this.target * 3 / 4);
      } else if (!jam && t - this.paceAt > 1_200_000_000L) {
         this.paceAt = t;
         this.target = Math.min(21_000, this.target + this.target / 14);
      }

      int mood = (this.muted || this.deaf ? MUTED : 0) | (this.dark ? DARK : 0);
      if (backlog > 10 || voice == null && picture == null && mood == this.told && this.fresh < 4 && t - this.sentAt < 900_000_000L) {
         return;
      }

      int n = voice == null ? 0 : voice.length;
      int p = picture == null ? 0 : picture.length;
      int number = this.seq + 1 & 0xFFFF;
      int heard = this.got;
      byte[] b = new byte[HEAD + n + p];
      b[0] = (byte)(mood | (n > 0 ? VOICE : 0) | (p > 0 ? PICTURE : 0));
      b[1] = (byte)(number >> 8);
      b[2] = (byte)number;
      b[3] = (byte)(heard >> 8);
      b[4] = (byte)heard;
      b[5] = (byte)(n >> 8);
      b[6] = (byte)n;
      if (n > 0) {
         System.arraycopy(voice, 0, b, HEAD, n);
      }

      if (p > 0) {
         System.arraycopy(picture, 0, b, HEAD + n, p);
      }

      this.seq = number;
      this.told = mood;
      this.fresh = 0;
      this.sentAt = t;
      l.send(b);
   }

   // ------------------------------------------------------------ Bilder

   /** @return false, wenn der Bildfaden schon Feierabend hat */
   private boolean paint(Runnable work) {
      ExecutorService p = this.painter;
      if (p == null) {
         return false;
      }

      try {
         p.execute(work);
         return true;
      } catch (RejectedExecutionException e) {
         return false;
      }
   }

   /** In jedem Bild, bevor das Spiel die Welt zeichnet. */
   public static void frame() {
      if (now != null) {
         now.show();
      }

      for (Iterator<Call> it = DONE.iterator(); it.hasNext(); ) {
         Call c = it.next();
         if (!c.packing.get() && (c.painter == null || c.painter.isTerminated())) {
            c.free();
            it.remove();
         }
      }
   }

   private void show() {
      Pic p = this.arrived.getAndSet(null);
      if (p != null) {
         if (this.remote == null || this.remote.width != p.width || this.remote.height != p.height) {
            if (this.remote != null) {
               this.remote.close();
            }

            this.remote = Tex.image("call", p.width, p.height, true);
         }

         this.remote.write(p.pixels, 0, 0, p.width, p.height);
         MemoryUtil.memFree(p.pixels);
      }

      boolean want = this.camera && (this.state == State.OUT || this.open()) && Phone.mode() != Phone.Mode.AWAY && Phone.os.current() != PhoneApps.CAMERA;
      if (want) {
         Lens.call(this.front);
      }

      // Mit einem Shaderpack gibt es nur das Bild des Spiels, und das zeigt den Spieler nur bei offenem Handy von vorn.
      this.dark = !want || this.state != State.TALK || Lens.borrowed() && this.front && !Phone.open();
      long t = System.nanoTime();
      Tex view = Lens.picture();
      if (!this.dark && this.there && view != null && Lens.frames() != this.shot && this.going.get() == null && t - this.shotAt > (this.target < 7_000 ? 110_000_000L : 40_000_000L)
         && this.packing.compareAndSet(false, true)) {
         this.shot = Lens.frames();
         this.shotAt = t;
         this.capture(view);
      }
   }

   /** Verkleinert das Bild der Kamera und holt es von der Grafikkarte. */
   private void capture(Tex view) {
      int[] size = SIZES[this.target < 7_000 ? 1 : 0];
      int w = size[0];
      int h = size[1];
      if (this.small == null || this.small.width != w) {
         if (this.small != null) {
            this.small.close();
            this.copy.close();
         }

         this.small = Tex.target("call out", w, h, false);
         this.copy = RenderSystem.getDevice().createBuffer(() -> "Vexor Phone call", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, w * h * 4L);
      }

      LAB.begin(this.small.view(), w, h, 1.0F);
      LAB.opaque(view, 0.0F, 0.0F, w, h, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, -1);
      LAB.end(null);
      GpuBuffer from = this.copy;
      RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(this.small.texture(), from, 0L, () -> {
         int[] rows = new int[w * h];

         try (var map = from.map(true, false)) {
            map.data().order(ByteOrder.nativeOrder()).asIntBuffer().get(rows);
         }

         if (!this.paint(() -> this.pack(rows, w, h))) {
            this.packing.set(false);
         }
      }, 0);
   }

   private void pack(int[] rows, int w, int h) {
      try {
         BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
         int[] out = ((DataBufferInt)image.getRaster().getDataBuffer()).getData();

         for (int y = 0; y < h; y++) {
            int from = (h - 1 - y) * w;
            int to = y * w;

            for (int x = 0; x < w; x++) {
               int p = rows[from + x];
               out[to + x] = (p & 255) << 16 | p & 0xFF00 | p >> 16 & 255;
            }
         }

         byte[] jpeg = Pictures.jpeg(image, this.quality);
         // Naehert sich der erlaubten Groesse, statt jedes Bild mehrmals zu packen.
         this.quality = Math.max(0.3F, Math.min(0.82F, this.quality * (float)Math.pow(this.target / (double)jpeg.length, 0.3)));
         if (jpeg.length < 120_000 && !this.dark) {
            this.going.set(jpeg);
         }
      } catch (Throwable e) {
         Data.LOG.warn("[Vexor] Anruf: Bild laesst sich nicht packen: {}", e.toString());
      } finally {
         this.packing.set(false);
      }
   }

   private void unpack() {
      byte[] b = this.coming.getAndSet(null);
      if (b == null) {
         return;
      }

      try {
         BufferedImage image = Pictures.decode(b, 1024);
         if (image != null) {
            Pic old = this.arrived.getAndSet(new Pic(image.getWidth(), image.getHeight(), Pictures.rgba(image)));
            if (old != null) {
               MemoryUtil.memFree(old.pixels);
            }
         }
      } catch (Throwable e) {
         // Ein kaputtes Bild faellt aus, das naechste kommt gleich.
      }
   }

   private void free() {
      for (Tex t : new Tex[]{this.small, this.remote}) {
         if (t != null) {
            t.close();
         }
      }

      if (this.copy != null) {
         this.copy.close();
         this.copy = null;
      }

      Pic p = this.arrived.getAndSet(null);
      if (p != null) {
         MemoryUtil.memFree(p.pixels);
      }
   }
}
