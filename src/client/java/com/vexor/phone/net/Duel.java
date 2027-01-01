package com.vexor.phone.net;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.Prefs;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.ui.Note;
import com.vexor.phone.ui.Tx;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Ein Spiel gegen einen Freund, von Handy zu Handy. Wie bei einem Anruf bringt der Vexor-Server beide in einem Raum zusammen und
 * reicht weiter, was die Spiele sich schicken. Jede Sendung hat eine Nummer: reisst die Leitung kurz ab, wird nachgeschickt, was
 * fehlt. Alles hier laeuft auf dem Spielfaden.
 */
public final class Duel {
   public enum State {
      /** Die Einladung ist draussen. */
      ASKING,
      /** Jemand hat hier eingeladen. */
      ASKED,
      /** Angenommen, die Leitung baut sich auf. */
      LINK,
      PLAY,
      OVER
   }

   /** Fassung der Spielregeln. Nur zwei Handys mit derselben koennen gegeneinander spielen. */
   private static int rules(String game) {
      return switch (game) {
         case "chess" -> 1;
         case "riftkeep" -> 1;
         default -> 0;
      };
   }

   public static String title(String game) {
      return game.equals("chess") ? Tx.t("Chess", "Schach") : "Riftkeep";
   }

   private static final int BURST = 40;
   private static Duel now;
   /** Ein beendetes Spiel, von dem der Server noch nichts weiss. */
   private static String owed;

   public final Person who;
   public final String game;
   /** 0 hat eingeladen, 1 wurde eingeladen. */
   public final int seat;
   private State state;
   private String id = "";
   private String ticket = "";
   private String text = "";
   private boolean cancelled;
   private final long born = System.currentTimeMillis();
   private long awaySince;
   private Line line;
   private int round;
   private int tries;
   private long retryAt;
   private boolean there;
   private final List<JsonObject> sent = new ArrayList<>();
   private final ArrayDeque<JsonObject> in = new ArrayDeque<>();
   private int expected;
   private long begged;

   private Duel(Person who, String game, int seat, State state) {
      this.who = who;
      this.game = game;
      this.seat = seat;
      this.state = state;
   }

   // ------------------------------------------------------------ Fuer die Spiele

   /** Das laufende oder gerade beendete Spiel; null, wenn es keins gibt. */
   public static Duel now() {
      return now;
   }

   /** Das Spiel, wenn es zu dieser App gehoert. */
   public static Duel of(String game) {
      return now != null && now.game.equals(game) ? now : null;
   }

   public static boolean busy() {
      return now != null && now.state != State.OVER;
   }

   public State state() {
      return this.state;
   }

   /** Beide gerade verbunden? */
   public boolean there() {
      return this.there && this.line != null;
   }

   /** Warum es vorbei ist. */
   public String text() {
      return this.text;
   }

   /** Schickt etwas an das Spiel auf dem anderen Handy; es kommt genau einmal und in der richtigen Reihenfolge an. */
   public void say(JsonObject what) {
      JsonObject m = new JsonObject();
      m.addProperty("i", this.sent.size());
      m.add("d", what);
      this.sent.add(m);
      if (this.there()) {
         this.line.send(m.toString());
      }
   }

   /** Das Naechste vom anderen oder null. */
   public JsonObject next() {
      return this.in.poll();
   }

   // ------------------------------------------------------------ Einladen

   public static void ask(Person p, String game) {
      if (busy()) {
         now.leave();
      }

      if (!Cloud.online()) {
         Phone.os.ui.toast(Cloud.say(new Cloud.No(Cloud.signedIn() ? "offline" : Cloud.built() ? "login" : "none")));
         return;
      }

      Duel d = new Duel(p, game, 0, State.ASKING);
      now = d;
      Cloud.ask("duel.ask", Cloud.body("id", p.id, "game", game, "v", rules(game)), (ok, no) -> {
         if (ok == null) {
            d.over(switch (no.code()) {
               case "op" -> Tx.t("The phone server does not support this yet.", "Der Handy-Server kann das noch nicht.");
               case "busy" -> Tx.t(p.name + " is playing with someone else right now.", p.name + " spielt gerade mit jemand anderem.");
               case "offline" -> Cloud.online() ? Tx.t(p.name + " is not online.", p.name + " ist nicht online.") : Cloud.say(no);
               default -> Cloud.say(no);
            });
            return;
         }

         d.id = Data.text(ok.getAsJsonObject(), "duel", "");
         d.ticket = Data.text(ok.getAsJsonObject(), "ticket", "");
         if (d.cancelled || d.state == State.OVER) {
            end(d.id);
         } else {
            d.connect();
         }
      });
   }

   private static void asked(JsonObject m) {
      Person p = Social.person(m.get("who"));
      String game = Data.text(m, "game", "");
      String id = Data.text(m, "duel", "");
      if (p == null || now != null && now.id.equals(id)) {
         return;
      }

      if (busy() || rules(game) == 0 || Data.number(m, "v", 0L) != rules(game)) {
         if (!busy()) {
            Phone.os.notify(new Note("messages", "duel", p.name, Tx.t("wants to play with you. You both need the same Vexor version for that.", "möchte mit dir spielen. Dafür braucht ihr beide dieselbe Vexor-Version."), p::face, null));
         }

         end(id);
         return;
      }

      Duel d = new Duel(p, game, 1, State.ASKED);
      d.id = id;
      now = d;
      Note n = new Note(game, "duel", p.name, Tx.t("challenges you to ", "fordert dich heraus: ") + title(game), p::face, () -> Phone.os.open(game));
      n.sticky = true;
      n.yes = () -> {
         d.accept();
         Phone.os.open(game);
      };
      n.no = d::leave;
      Phone.os.notify(n);
      if (!Prefs.quiet) {
         Sounds.effect(Sounds.HORN, 0.5F, 1.2F);
      }
   }

   public void accept() {
      if (this.state != State.ASKED) {
         return;
      }

      this.state = State.LINK;
      Phone.os.clear("duel");
      Cloud.ask("duel.yes", Cloud.body("duel", this.id), (ok, no) -> {
         if (this.state == State.OVER) {
            return;
         }

         if (ok == null) {
            this.over(no.is("gone") ? Tx.t("The invitation is no longer valid.", "Die Einladung gilt nicht mehr.") : Cloud.say(no));
         } else {
            this.ticket = Data.text(ok.getAsJsonObject(), "ticket", "");
            this.connect();
         }
      });
   }

   /** Ablehnen, zuruecknehmen oder aufhoeren. */
   public void leave() {
      if (this.state != State.OVER) {
         if (this.id.isEmpty()) {
            this.cancelled = true;
         } else {
            end(this.id);
         }

         this.over("");
      }

      if (now == this) {
         now = null;
      }
   }

   private static void end(String id) {
      Cloud.ask("duel.end", Cloud.body("duel", id), (ok, no) -> {
         if (no != null && no.is("offline")) {
            owed = id;
         }
      });
   }

   private void over(String why) {
      if (this.state == State.OVER) {
         return;
      }

      this.state = State.OVER;
      this.text = why;
      this.round++;
      this.there = false;
      if (this.line != null) {
         this.line.close();
         this.line = null;
      }

      Phone.os.clear("duel");
   }

   // ------------------------------------------------------------ Vom Server

   static void hello(JsonObject m) {
      if (owed != null) {
         String o = owed;
         owed = null;
         end(o);
      }

      JsonElement e = m.get("duel");
      JsonObject d = e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
      if (now != null && now.state == State.ASKED && (d == null || !now.id.equals(Data.text(d, "duel", "")))) {
         now.over("");
         now = null;
      }

      if (d != null) {
         asked(d);
      }
   }

   /** @return true, wenn die Meldung ein Spiel betraf */
   static boolean push(String p, JsonObject m) {
      if (p.equals("duel")) {
         asked(m);
         return true;
      }

      if (!p.startsWith("duel.")) {
         return false;
      }

      if (now == null || now.id.isEmpty() || !now.id.equals(Data.text(m, "duel", ""))) {
         return true;
      }

      switch (p) {
         case "duel.yes" -> {
            if (now.state == State.ASKING) {
               now.begin();
            }
         }
         case "duel.taken" -> {
            if (now.state == State.ASKED) {
               now.over("");
               now = null;
            }
         }
         case "duel.end" -> {
            if (now.state == State.ASKED) {
               now.over("");
               now = null;
            } else {
               String name = now.who.name;
               now.over(switch (Data.text(m, "why", "")) {
                  case "no" -> Tx.t(name + " does not want to play right now.", name + " möchte gerade nicht.");
                  case "late" -> Tx.t(name + " did not answer.", name + " hat nicht geantwortet.");
                  default -> Tx.t(name + " has left.", name + " ist gegangen.");
               });
            }
         }
         default -> {
         }
      }

      return true;
   }

   /** Der andere hat angenommen. */
   private void begin() {
      this.state = this.there ? State.PLAY : State.LINK;
      this.awaySince = 0L;
      Sounds.effect(Sounds.HORN, 0.5F, 1.0F);
      if (!Phone.open() || !Phone.os.showing(this.game)) {
         Phone.os.notify(new Note(this.game, "duel", this.who.name, Tx.t("is ready. Tap to play.", "ist bereit. Tippen und spielen."), this.who::face, () -> Phone.os.open(this.game)));
      }
   }

   static void offline() {
      if (now != null && now.state == State.ASKED) {
         now.over("");
         now = null;
      }
   }

   /** Das Spiel geht zu. @return true, wenn dem Server noch etwas gesagt wurde */
   static boolean quit() {
      if (!busy()) {
         return false;
      }

      boolean say = !now.id.isEmpty() && Cloud.online();
      now.leave();
      return say;
   }

   // ------------------------------------------------------------ Takt und Leitung

   /** Zwanzigmal je Sekunde. */
   public static void tick() {
      if (now != null) {
         now.step();
      }
   }

   private void step() {
      long t = System.currentTimeMillis();
      switch (this.state) {
         case ASKING -> {
            if (t - this.born > 62_000L) {
               if (!this.id.isEmpty()) {
                  end(this.id);
               }

               this.over(Tx.t(this.who.name + " did not answer.", this.who.name + " hat nicht geantwortet."));
               return;
            }
         }
         case ASKED -> {
            if (t - this.born > 62_000L) {
               this.over("");
               now = null;
            }

            return;
         }
         case LINK, PLAY -> {
            if (this.there()) {
               this.awaySince = 0L;
            } else if (this.awaySince == 0L) {
               this.awaySince = t;
            } else if (t - this.awaySince > 45_000L) {
               end(this.id);
               this.over(Tx.t("Connection lost", "Verbindung verloren"));
               return;
            }
         }
         case OVER -> {
            return;
         }
      }

      if (this.line == null && !this.ticket.isEmpty() && t > this.retryAt) {
         this.connect();
      }
   }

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
               if (mine == Duel.this.round) {
                  Duel.this.heard(s);
               }
            });
         }

         @Override
         public void closed(int code, String reason, int status) {
            Cloud.game(() -> {
               if (mine == Duel.this.round) {
                  Duel.this.line = null;
                  Duel.this.there = false;
                  Duel.this.retryAt = System.currentTimeMillis() + Math.min(5_000L, 400L * (1L << Math.min(4, Duel.this.tries)));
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

      switch (Data.text(m, "t", "")) {
         case "here" -> {
            this.tries = 0;
            if (!Cloud.list(m.get("others")).isEmpty()) {
               this.met();
            }
         }
         case "came" -> this.met();
         case "left" -> this.there = false;
         case "say" -> {
            JsonElement d = m.get("d");
            if (d != null && d.isJsonObject()) {
               this.said(d.getAsJsonObject());
            }
         }
         default -> {
         }
      }
   }

   private void met() {
      this.there = true;
      if (this.state == State.LINK) {
         this.state = State.PLAY;
      } else if (this.state == State.ASKING) {
         // Im Raum ist man erst, wenn man angenommen hat.
         this.begin();
         this.state = State.PLAY;
      }

      // Beide sagen, was sie schon haben; der andere schickt den Rest.
      this.beg();
   }

   private void beg() {
      this.begged = System.currentTimeMillis();
      JsonObject m = new JsonObject();
      m.addProperty("h", this.expected);
      this.line.send(m.toString());
   }

   private void said(JsonObject m) {
      if (m.has("h")) {
         int from = (int)Math.max(0L, Data.number(m, "h", 0L));
         for (int i = from; i < Math.min(this.sent.size(), from + BURST); i++) {
            this.line.send(this.sent.get(i).toString());
         }

         return;
      }

      int i = (int)Data.number(m, "i", -1L);
      JsonElement d = m.get("d");
      if (i == this.expected && d != null && d.isJsonObject()) {
         this.expected++;
         this.in.add(d.getAsJsonObject());
      } else if (i > this.expected && System.currentTimeMillis() - this.begged > 500L) {
         this.beg();
      }
   }
}
