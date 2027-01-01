package com.vexor.phone.games;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.audio.Music;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.games.Rift.Card;
import com.vexor.phone.games.Rift.Unit;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Duel;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * RIFTKEEP: Kartenduell zweier Burgen ueber einen Riss hinweg, gegen den Computer oder einen Freund. Regeln in {@link Rift}, das Bild
 * baut {@link RiftStage}. Gegen einen Freund rechnen beide Handys dieselbe Partie und schicken sich nur, wer wann welche Karte legt.
 */
public final class RiftkeepApp extends GameApp {
   private enum Page {
      HOME, CARDS, FRIEND, PLAY, END
   }

   /** Ab hier liegen die Handkarten. */
   private static final float TRAY = 670.0F;
   private static final float VIEW = 690.0F;
   static final int OURS = 0xFF4A9DFF;
   static final int THEIRS = 0xFFF0503C;
   private static final int ENERGY = 0xFFFFC048;
   private static final int INK = 0xFF2A1A04;
   private static final int TOP_LEVEL = 8;
   private static final int[] PRICES = {15, 30, 50, 80, 120, 170, 230};
   private static final int[] RUNGS = {0, 100, 250, 450, 700, 1000};
   private static final String[] RUNG_EN = {"Recruit", "Soldier", "Knight", "Captain", "Commander", "King"};
   private static final String[] RUNG_DE = {"Rekrut", "Soldat", "Ritter", "Hauptmann", "Kommandant", "König"};
   private static final String[] FOES = {"Aldric", "Varek", "Morwen", "Cassian", "Ysolde", "Thorne", "Ragnar", "Selene"};
   /** Bildausschnitt je Karte: Mitte ueber dem Boden und Hoehe. */
   private static final float[][] FRAME = {
      {1.08F, 2.75F}, {0.56F, 1.5F}, {0.80F, 1.9F}, {0.68F, 2.3F}, {0.24F, 1.75F}, {1.02F, 2.5F}, {0.92F, 2.2F}, {0.25F, 2.9F}, {0.68F, 2.2F}, {0.95F, 2.5F}, {0.42F, 2.2F}, {1.02F, 2.4F}, {1.95F, 4.5F}, {2.9F, 6.7F}
   };

   /** So viele Schritte im Voraus sagt jeder, was er tut; so lange darf die Leitung brauchen, ohne dass es stockt. */
   private static final int DELAY = 10;
   private static final int BEAT = 5;
   private static final int CHECK = 90;
   /** Gegen Freunde haben alle Karten dieselbe Stufe. */
   private static final int EVEN = 4;

   private record Wave(float x, float y, float r, float born, float life, int color, int card) {
   }

   private record Order(int tick, int side, int slot, int card, float x, float y) {
   }

   private final Random random = new Random();
   private final RiftStage stage = new RiftStage("riftkeep", Canvas.W, VIEW);
   private final RiftStage wideStage = new RiftStage("riftkeep-home", Canvas.W, Canvas.H);
   private final RiftStage[] booths = new RiftStage[Rift.CARDS.length];
   private final Tex[] faces = new Tex[Rift.CARDS.length];
   private final Rivals rivals = new Rivals("riftkeep");
   private final List<Wave> waves = new ArrayList<>();
   private Page page = Page.HOME;
   private Rift rift;
   private Rift demo;
   private String foe = "";
   private float clock;
   private float shake;
   private boolean paused;
   private boolean leave;
   private int chosen = -1;
   private int pulling = -1;
   private float atX;
   private float atY;
   private float refused;
   private float endFor;
   private long gained;
   private int points;
   private int fresh = -1;
   private int shown = -1;
   private int swap = -1;
   private String call = "";
   private float callFor;
   private boolean rushed;
   private boolean extra;
   /** Auf welcher Seite man spielt; gegen den Computer immer 0. */
   private int me;

   // Gegen einen Freund
   private Duel duel;
   private int match;
   private boolean dealt;
   private long seed;
   private int[] deckMine;
   private int tick;
   private int mineTo;
   private int theirsTo;
   private float owed;
   private float stalled;
   private long last;
   private final List<Order> orders = new ArrayList<>();
   private final Map<Integer, Integer> sumsMine = new HashMap<>();
   private final Map<Integer, Integer> sumsTheirs = new HashMap<>();
   private int lastSum;
   /** 0 normal zu Ende, 1 ich gab auf, 2 der andere gab auf, 3 der andere ist weg, 4 Rechnungen passten nicht zusammen */
   private int palEnd;
   private boolean againMine;
   private boolean againTheirs;

   public RiftkeepApp() {
      super("riftkeep", Music.ARENA);
   }

   @Override
   public String name() {
      return "Riftkeep";
   }

   @Override
   public String category() {
      return Tx.t("Game · Strategy", "Spiel · Strategie");
   }

   @Override
   public String about() {
      return Tx.t(
         "Two fortresses, one rift, three crossings. Send out troops from your eight cards, hold the shrine in the middle for faster energy and bring down the other keep. Twelve cards to collect and raise. Play against the computer, which grows with you, or live against a friend from phone to phone.",
         "Zwei Festungen, ein Riss, drei Übergänge. Schick Truppen aus deinen acht Karten los, halte den Schrein in der Mitte für schnellere Energie und bring die andere Burg zu Fall. Zwölf Karten zum Sammeln und Aufwerten. Spiel gegen den Computer, der mit dir wächst, oder live gegen einen Freund von Handy zu Handy."
      );
   }

   @Override
   float loud() {
      return this.page == Page.PLAY && !this.paused ? 0.34F : 0.24F;
   }

   @Override
   void pause() {
      this.pulling = -1;
      if (this.page == Page.PLAY && !this.pal()) {
         this.paused = true;
      }
   }

   @Override
   void forget() {
      this.part();
      this.page = Page.HOME;
      this.rift = null;
      this.shown = -1;
      this.swap = -1;
   }

   @Override
   public void opened() {
      super.opened();
      Duel d = Duel.of("riftkeep");
      if (d != null && d.state() != Duel.State.OVER && this.page != Page.PLAY && this.page != Page.END) {
         this.page = Page.FRIEND;
      }
   }

   @Override
   public void tick() {
      super.tick();
      this.friend();
   }

   // ------------------------------------------------------------ Vorrat

   private int[] list(String key, int size, int[] other) {
      JsonElement e = this.save().get(key);
      if (e == null || !e.isJsonArray() || e.getAsJsonArray().size() != size) {
         return other;
      }

      int[] out = new int[size];
      try {
         for (int i = 0; i < size; i++) {
            out[i] = e.getAsJsonArray().get(i).getAsInt();
         }
      } catch (RuntimeException broken) {
         return other;
      }

      return out;
   }

   private void list(String key, int[] all) {
      JsonArray a = new JsonArray();
      for (int i : all) {
         a.add(i);
      }

      this.store(key, a);
   }

   private int level(int card) {
      int[] all = this.list("levels", Rift.DECK, new int[Rift.DECK]);
      return Math.max(1, Math.min(TOP_LEVEL, all[card]));
   }

   private boolean has(int card) {
      return this.stored("wins") >= Rift.CARDS[card].wins();
   }

   private int[] deck() {
      int[] d = this.list("deck", 8, Rift.FIRST.clone());
      long seen = 0L;
      for (int c : d) {
         if (c < 0 || c >= Rift.DECK || !this.has(c) || (seen >> c & 1L) != 0L) {
            return Rift.FIRST.clone();
         }

         seen |= 1L << c;
      }

      return d;
   }

   private static int rung(long points) {
      int n = 0;
      while (n + 1 < RUNGS.length && points >= RUNGS[n + 1]) {
         n++;
      }

      return n;
   }

   private static String rungName(long points) {
      return Tx.t(RUNG_EN[rung(points)], RUNG_DE[rung(points)]);
   }

   // ------------------------------------------------------------ Partie

   private boolean pal() {
      return this.duel != null;
   }

   private void start() {
      long points = this.stored("points");
      int[] mine = new int[Rift.DECK + 1];
      for (int i = 0; i < Rift.DECK; i++) {
         mine[i] = this.level(i);
      }

      mine[Rift.DECK] = 1 + rung(points);
      int[] theirs = new int[Rift.DECK + 1];
      Arrays.fill(theirs, 1 + (int)Math.min(6L, points / 190L));
      theirs[Rift.DECK] = 1 + rung(points);
      this.me = 0;
      this.ready(new Rift(this.deck(), this.foeDeck(points), mine, theirs, this.random.nextLong()));
      this.rift.mind(1, Math.min(1.0F, points / 950.0F));
      this.foe = FOES[this.random.nextInt(FOES.length)];
   }

   private void ready(Rift rift) {
      this.rift = rift;
      this.page = Page.PLAY;
      this.paused = false;
      this.leave = false;
      this.chosen = -1;
      this.pulling = -1;
      this.waves.clear();
      this.stage.clearSparks();
      this.rushed = false;
      this.extra = false;
      this.shake = 0.0F;
      this.points = 0;
      this.gained = 0L;
      this.fresh = -1;
      this.call(Tx.t("Destroy the keep!", "Zerstöre die Burg!"));
      Sounds.effect(Sounds.HORN, 0.6F, 1.0F);
   }

   /** Der Gegner braucht vorne etwas Festes und genug, das in den Himmel schiesst. */
   private int[] foeDeck(long points) {
      List<Integer> all = new ArrayList<>();
      for (int i = 0; i < Rift.DECK; i++) {
         if (Rift.CARDS[i].wins() <= points / 40L) {
            all.add(i);
         }
      }

      while (true) {
         java.util.Collections.shuffle(all, this.random);
         int solid = 0;
         int air = 0;
         int spells = 0;
         int[] d = new int[8];
         for (int i = 0; i < 8; i++) {
            d[i] = all.get(i);
            Card c = Rift.CARDS[d[i]];
            solid += c.hp() > 800 ? 1 : 0;
            air += c.is(Rift.AIR) ? 1 : 0;
            spells += c.is(Rift.SPELL) ? 1 : 0;
         }

         if (solid >= 1 && air >= 2 && spells <= 2) {
            return d;
         }
      }
   }

   private void call(String s) {
      this.call = s;
      this.callFor = 2.0F;
   }

   private void finish(boolean gaveUp) {
      boolean won = !gaveUp && this.rift.winner == 0;
      boolean even = !gaveUp && this.rift.winner < 0;
      long before = this.stored("points");
      long wins = this.stored("wins");
      this.points = won ? 30 : even ? 0 : -(int)Math.min(before, 18L);
      this.gained = won ? 14L + this.rift.fallen[1] * 4L : even ? 5L : gaveUp ? 0L : 3L + this.rift.fallen[1] * 2L;
      this.store("points", before + this.points);
      this.store("best", Math.max(this.stored("best"), before + this.points));
      if (won) {
         this.store("wins", wins + 1L);
         for (int i = 0; i < Rift.DECK; i++) {
            if (Rift.CARDS[i].wins() == wins + 1L) {
               this.fresh = i;
            }
         }
      }

      this.over(won);
   }

   private void over(boolean won) {
      earn(this.gained);
      this.page = Page.END;
      this.endFor = 0.0F;
      this.chosen = -1;
      this.pulling = -1;
      this.paused = false;
      this.leave = false;
      if (this.seen()) {
         Sounds.effect(won ? Sounds.RECORD_BEST : Sounds.CLOSE, 0.7F, won ? 1.0F : 0.7F);
      }
   }

   private boolean seen() {
      return Phone.open() && Phone.os.showing(this.id);
   }

   // ------------------------------------------------------------ Gegen einen Freund

   /** Laeuft in jedem Bild und zwanzigmal je Sekunde, auch wenn das Handy steckt: die Partie wartet nicht. */
   private void friend() {
      Duel d = Duel.of("riftkeep");
      if (d != null && d != this.duel && d.state() == Duel.State.PLAY) {
         this.duel = d;
         this.match = 0;
         this.hello();
      }

      if (this.duel == null) {
         return;
      }

      for (JsonObject m = this.duel.next(); m != null; m = this.duel.next()) {
         this.heard(m);
      }

      long now = System.nanoTime();
      float dt = Math.min(0.25F, (now - this.last) / 1.0E9F);
      this.last = now;
      if (this.page == Page.PLAY && this.dealt) {
         this.advance(dt);
      }

      if (this.duel.state() == Duel.State.OVER && this.page != Page.END) {
         if (this.page == Page.PLAY && this.dealt) {
            this.settle(3);
         } else {
            this.duel = null;
         }
      }
   }

   /** Beide sagen ihr Deck und eine Zufallszahl; aus beiden Zahlen zusammen wird gemischt. */
   private void hello() {
      this.dealt = false;
      this.againMine = false;
      this.againTheirs = false;
      this.page = Page.FRIEND;
      this.seed = this.random.nextLong();
      this.deckMine = this.deck();
      JsonObject o = new JsonObject();
      o.addProperty("hi", this.match);
      JsonArray a = new JsonArray();
      for (int c : this.deckMine) {
         a.add(c);
      }

      o.add("deck", a);
      o.addProperty("seed", Long.toString(this.seed));
      this.duel.say(o);
   }

   private static int[] numbers(JsonElement e, int size) {
      if (e == null || !e.isJsonArray() || e.getAsJsonArray().size() != size) {
         return null;
      }

      int[] out = new int[size];
      try {
         for (int i = 0; i < size; i++) {
            out[i] = e.getAsJsonArray().get(i).getAsInt();
         }
      } catch (RuntimeException broken) {
         return null;
      }

      return out;
   }

   private void heard(JsonObject m) {
      if (m.has("hi")) {
         int[] theirs = numbers(m.get("deck"), 8);
         if (this.dealt || theirs == null || Arrays.stream(theirs).distinct().filter(c -> c >= 0 && c < Rift.DECK).count() != 8L || Data.number(m, "hi", -1L) != this.match) {
            return;
         }

         long other;
         try {
            other = Long.parseLong(Data.text(m, "seed", "0"));
         } catch (NumberFormatException e) {
            other = 0L;
         }

         this.deal(theirs, this.seed ^ other);
      } else if (m.has("t")) {
         this.theirsTo = Math.max(this.theirsTo, (int)Data.number(m, "t", 0L));
         int[] c = numbers(m.get("c"), 5);
         if (c != null && c[0] > this.tick && c[1] >= 0 && c[1] < 4) {
            this.orders.add(new Order(c[0], 1 - this.me, c[1], c[2], c[3] / 10.0F, c[4] / 10.0F));
         }

         int[] k = numbers(m.get("k"), 2);
         if (k != null && this.dealt) {
            this.sumsTheirs.put(k[0], k[1]);
            this.compare(k[0]);
         }
      } else if (m.has("quit") && this.page == Page.PLAY) {
         this.settle(2);
      } else if (m.has("again")) {
         this.againTheirs = true;
         this.rematch();
      }
   }

   private void deal(int[] theirs, long seed) {
      int[] even = new int[Rift.DECK + 1];
      Arrays.fill(even, EVEN);
      this.me = this.duel.seat;
      this.foe = this.duel.who.name;
      this.tick = 0;
      this.mineTo = DELAY;
      this.theirsTo = DELAY;
      this.owed = 0.0F;
      this.stalled = 0.0F;
      this.lastSum = 0;
      this.palEnd = 0;
      this.orders.clear();
      this.sumsMine.clear();
      this.sumsTheirs.clear();
      this.dealt = true;
      this.ready(this.me == 0 ? new Rift(this.deckMine, theirs, even, even, seed) : new Rift(theirs, this.deckMine, even, even, seed));
   }

   private void advance(float dt) {
      this.owed = Math.min(0.4F, this.owed + dt);
      boolean stuck = false;
      while (this.owed >= Rift.STEP && !this.rift.over) {
         this.beat();
         if (this.tick >= Math.min(this.mineTo, this.theirsTo)) {
            stuck = true;
            break;
         }

         this.owed -= Rift.STEP;
         this.tick++;
         for (int side = 0; side < 2; side++) {
            for (Order o : this.orders) {
               if (o.tick == this.tick && o.side == side && this.rift.hand[side][o.slot] == o.card) {
                  this.rift.play(side, o.slot, o.x, o.y);
               }
            }
         }

         this.orders.removeIf(o -> o.tick <= this.tick);
         this.rift.step();
         if (this.tick % CHECK == 0) {
            this.sumsMine.put(this.tick, this.rift.sum());
            this.compare(this.tick);
         }

         if (this.page != Page.PLAY) {
            return;
         }
      }

      this.beat();
      this.stalled = stuck ? this.stalled + dt : 0.0F;
      if (this.rift.over) {
         this.settle(0);
      }
   }

   /** Sagt dem anderen, bis wohin er rechnen darf, weil von hier nichts mehr dazwischen kommt. */
   private void beat() {
      if (this.tick + DELAY - this.mineTo < BEAT) {
         return;
      }

      this.mineTo = this.tick + DELAY;
      JsonObject o = new JsonObject();
      o.addProperty("t", this.mineTo);
      Integer sum = this.sumsMine.get(this.lastSum + CHECK);
      if (sum != null) {
         this.lastSum += CHECK;
         JsonArray k = new JsonArray();
         k.add(this.lastSum);
         k.add(sum);
         o.add("k", k);
      }

      this.duel.say(o);
   }

   private void compare(int tick) {
      Integer a = this.sumsMine.get(tick);
      Integer b = this.sumsTheirs.get(tick);
      if (a != null && b != null && !a.equals(b) && this.page == Page.PLAY) {
         Data.LOG.warn("Riftkeep: Die Partien der beiden Handys laufen auseinander (Schritt {})", tick);
         this.settle(4);
      }
   }

   private void order(int slot, int card, float x, float y) {
      int at = this.mineTo + 1;
      int x10 = Math.round(x * 10.0F);
      int y10 = Math.round(y * 10.0F);
      this.orders.add(new Order(at, this.me, slot, card, x10 / 10.0F, y10 / 10.0F));
      this.mineTo = at;
      JsonObject o = new JsonObject();
      o.addProperty("t", at);
      JsonArray c = new JsonArray();
      for (int v : new int[]{at, slot, card, x10, y10}) {
         c.add(v);
      }

      o.add("c", c);
      this.duel.say(o);
   }

   private boolean ordered(int slot) {
      for (Order o : this.orders) {
         if (o.side == this.me && o.slot == slot) {
            return true;
         }
      }

      return false;
   }

   /** Energie abzueglich dessen, was schon unterwegs ist. */
   private float energy() {
      float e = this.rift.energy[this.me];
      for (Order o : this.orders) {
         if (o.side == this.me) {
            e -= Rift.CARDS[o.card].cost();
         }
      }

      return Math.max(0.0F, e);
   }

   /** Partie gegen den Freund vorbei. Auf Punkte und Rang hat sie keinen Einfluss. */
   private void settle(int how) {
      this.palEnd = how;
      boolean won = this.won();
      this.gained = this.rift.time < 60.0F || how == 1 || how == 4 ? 0L : won ? 12L : 4L;
      if (won) {
         this.store("friendwins", this.stored("friendwins") + 1L);
      }

      this.over(won);
   }

   private boolean won() {
      return switch (this.palEnd) {
         case 1, 4 -> false;
         case 2, 3 -> true;
         default -> this.rift.winner == this.me;
      };
   }

   private void rematch() {
      if (this.againMine && this.againTheirs && this.duel != null && this.duel.state() == Duel.State.PLAY) {
         this.match++;
         this.hello();
      }
   }

   /** Trennt sich vom Freund. */
   private void part() {
      Duel d = Duel.of("riftkeep");
      if (d != null) {
         d.leave();
      }

      this.duel = null;
      this.dealt = false;
      this.palEnd = 0;
   }

   private void tell(String what) {
      JsonObject o = new JsonObject();
      o.addProperty(what, 1);
      this.duel.say(o);
   }

   // ------------------------------------------------------------ Bedienung

   @Override
   public boolean back() {
      if (this.shown >= 0) {
         this.shown = -1;
         return true;
      }

      if (this.swap >= 0) {
         this.swap = -1;
         return true;
      }

      switch (this.page) {
         case HOME -> {
            return false;
         }
         case PLAY -> {
            this.paused = !this.paused;
            this.leave = this.pal();
         }
         default -> {
            if (this.page != Page.CARDS) {
               this.part();
            }

            this.page = Page.HOME;
         }
      }

      return true;
   }

   @Override
   public boolean key(int scancode, boolean down) {
      if (this.page == Page.PLAY && !this.paused && scancode >= 30 && scancode <= 33) {
         if (down) {
            this.chosen = this.chosen == scancode - 30 ? -1 : scancode - 30;
            Sounds.play(Sounds.TICK);
         }

         return true;
      }

      return false;
   }

   /** Ein Platz, an dem die Karte erlaubt ist: der gezeigte oder der naechste daneben. */
   private float[] near(int card, float x, float y) {
      for (int r = 0; r <= 12; r++) {
         for (int i = 0; i < (r == 0 ? 1 : 16); i++) {
            double a = Math.PI * 2.0 * i / 16.0 + Math.PI / 2.0;
            float px = x + (float)Math.cos(a) * r * 7.0F;
            float py = y + (float)Math.sin(a) * r * 7.0F;
            if (this.rift.may(this.me, card, px, py)) {
               return new float[]{px, py};
            }
         }
      }

      return null;
   }

   private void drop(int slot, float px, float py) {
      int card = this.rift.hand[this.me][slot];
      if (this.ordered(slot)) {
         return;
      }

      if (this.energy() < Rift.CARDS[card].cost()) {
         this.refused = 1.0F;
         Sounds.effect(Sounds.CLOSE, 0.4F, 0.8F);
         return;
      }

      float[] at = this.stage.floor(px, py);
      float[] best = at == null ? null : this.near(card, RiftStage.rx(at[0]), RiftStage.ry(at[1]));
      if (best != null && this.pal()) {
         this.order(slot, card, best[0], best[1]);
         this.chosen = -1;
      } else if (best != null && this.rift.play(this.me, slot, best[0], best[1])) {
         this.chosen = -1;
      } else {
         this.refused = 1.0F;
         this.call(Tx.t("Only on your side", "Nur auf deiner Seite"));
         Sounds.effect(Sounds.CLOSE, 0.4F, 0.8F);
      }
   }

   /** Macht aus dem, was in der Partie geschah, Funken, Wellen und Klang. */
   private void events(Rift rift, RiftStage s, boolean loud) {
      int strikes = 0;
      for (Rift.Event e : rift.events) {
         boolean mine = e.side() == this.me;
         int team = mine ? OURS : THEIRS;
         float x = RiftStage.wx(e.x());
         float z = RiftStage.wz(e.y());
         switch (e.what()) {
            case Rift.DEPLOYED -> {
               this.waves.add(new Wave(x, z, 2.1F, this.clock, 0.55F, team, -1));
               s.burst(x, 0.3F, z, 12, 3.4F, 0.5F, 0.11F, 7.0F, e.side() == 0 ? 0xFF8C7A56 : 0xFF6A5A5C, 0xFFD8CCB0);
               if (loud) {
                  Sounds.effect(Sounds.DEPLOY, mine ? 0.6F : 0.4F, 1.15F - Rift.CARDS[e.card()].size() * 0.018F);
               }
            }
            case Rift.SHOOT -> {
               if (loud && strikes++ < 2) {
                  Sounds.effect(Sounds.DART, 0.16F, 0.9F + this.random.nextFloat() * 0.3F);
               }
            }
            case Rift.STRIKE -> {
               s.burst(x, 0.9F, z, 4, 3.0F, 0.25F, 0.07F, 4.0F, 0xFFFFF0C8, 0xFFFFC860);
               if (loud && strikes++ < 2) {
                  Sounds.effect(Sounds.THUD, 0.16F, 1.3F + this.random.nextFloat() * 0.4F);
               }
            }
            case Rift.BURST -> {
               int color = e.card() == Rift.STORMRAY ? 0xFFBFE8FF : 0xFFFF9A3A;
               this.waves.add(new Wave(x, z, 1.9F, this.clock, 0.4F, color, -1));
               s.burst(x, 0.5F, z, 16, 5.0F, 0.5F, 0.12F, 9.0F, color, 0xFFFFF2C8);
               if (loud) {
                  Sounds.effect(Sounds.THUD, 0.3F, 0.8F);
               }
            }
            case Rift.DIED -> {
               s.burst(x, 0.7F, z, 18, 3.6F, 0.6F, 0.13F, 8.0F, team, 0xFF2A2F38);
               if (loud) {
                  Sounds.effect(Sounds.SQUISH, 0.28F, 1.1F);
               }
            }
            case Rift.CAST -> {
               this.waves.add(new Wave(x, z, Rift.CARDS[e.card()].splash() / RiftStage.K, this.clock, e.card() == Rift.HAILFALL ? 1.1F : 1.3F, team, e.card()));
               if (loud) {
                  this.shake = Math.max(this.shake, 0.5F);
                  Sounds.effect(e.card() == Rift.HAILFALL ? Sounds.GLASS : Sounds.SLIDE, 0.55F, 0.8F);
               }
            }
            case Rift.FELL -> {
               this.waves.add(new Wave(x, z, 5.5F, this.clock, 0.8F, 0xFFFFD890, -1));
               s.burst(x, 1.6F, z, 50, 8.5F, 1.2F, 0.24F, 12.0F, 0xFF8A8480, 0xFF57504E);
               s.burst(x, 1.8F, z, 34, 6.5F, 0.9F, 0.13F, 6.0F, 0xFFFFC860, 0xFFFF7A30);
               if (loud) {
                  this.shake = 1.0F;
                  this.call(
                     e.card() == Rift.HEART
                        ? mine ? Tx.t("Your keep has fallen", "Deine Burg ist gefallen") : Tx.t("The keep has fallen!", "Die Burg ist gefallen!")
                        : mine ? Tx.t("You lost a tower", "Du hast einen Turm verloren") : Tx.t("Tower destroyed!", "Turm zerstört!")
                  );
                  Sounds.effect(Sounds.CRASH, 0.7F, 0.8F);
                  Phone.rumble(0.6F);
               }
            }
            case Rift.SHRINE -> {
               this.waves.add(new Wave(x, z, 3.4F, this.clock, 0.9F, team, -1));
               if (loud) {
                  this.call(mine ? Tx.t("The shrine is yours: more energy", "Der Schrein gehört dir: mehr Energie") : Tx.t("They took the shrine", "Der Gegner hat den Schrein"));
                  Sounds.effect(Sounds.POWER, 0.45F, mine ? 1.2F : 0.7F);
               }
            }
            default -> this.waves.add(new Wave(x, z, 3.7F, this.clock, 0.6F, 0xFF62E0A0, -1));
         }
      }

      rift.events.clear();
   }

   // ------------------------------------------------------------ Bild

   @Override
   public void draw(Ui ui) {
      this.music();
      this.friend();
      float dt = Math.min(0.05F, ui.dt);
      Canvas c = ui.c;
      if (!this.portraits()) {
         c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0xFF10141C);
         ui.spinner(195.0F, 420.0F, 16.0F, Look.WHITE);
         return;
      }

      boolean on = Phone.open() && !(this.paused && !this.pal());
      if (on) {
         this.clock += dt;
      }

      switch (this.page) {
         case HOME -> {
            this.home(ui);
            return;
         }
         case CARDS -> {
            this.cards(ui);
            return;
         }
         case FRIEND -> {
            this.friendPage(ui);
            return;
         }
         default -> {
         }
      }

      if (on) {
         this.shake = Math.max(0.0F, this.shake - dt * 2.4F);
         this.callFor = Math.max(0.0F, this.callFor - dt);
      }

      this.refused = Math.max(0.0F, this.refused - dt * 2.5F);
      if (on && this.page == Page.PLAY && !this.pal()) {
         this.rift.run(dt);
         if (this.rift.over) {
            this.finish(false);
         }
      }

      this.events(this.rift, this.stage, true);
      if (this.page == Page.PLAY) {
         if (this.rift.rush() && !this.rushed) {
            this.rushed = true;
            this.call(Tx.t("Double energy!", "Doppelte Energie!"));
            Sounds.effect(Sounds.HORN, 0.45F, 1.3F);
         }

         if (this.rift.extra && !this.extra) {
            this.extra = true;
            this.call(Tx.t("Overtime: next tower wins", "Verlängerung: Der nächste Turm gewinnt"));
            Sounds.effect(Sounds.HORN, 0.55F, 0.8F);
         }
      }

      c.vertical(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0xFF10141C, 0xFF1A202B);
      RiftStage s = this.stage;
      float end = this.page == Page.END ? Ui.ease(this.endFor / 1.6F) : 0.0F;
      s.camera(this.me == 0 ? 0.0F : 180.0F, 56.0F - end * 12.0F, 94.4F - end * 12.0F, 23.0F, 0.0F, 0.0F, 0.0F, 26.0F);
      if (this.page == Page.PLAY && !this.paused) {
         this.hands(ui);
      }

      this.battle(s, this.rift, on ? dt : 0.0F);
      if (this.page == Page.PLAY) {
         this.plans(s);
      }

      c.push();
      c.translate((float)Math.sin(this.clock * 71.0F) * this.shake * 4.0F, (float)Math.cos(this.clock * 59.0F) * this.shake * 4.0F);
      c.layer(s.finish(30.0F, 60.0F), 0.0F, 0.0F, Canvas.W, VIEW, 0.0F, -1);
      for (Unit u : this.rift.units) {
         this.bar(c, s, u);
      }

      c.pop();
      this.hud(ui);
      if (this.page == Page.END) {
         this.end(ui);
      } else if (this.paused) {
         this.pausePage(ui);
      }
   }

   /** Alles auf dem Feld. */
   private void battle(RiftStage s, Rift rift, float dt) {
      s.land(this.clock, rift.shrine, rift.pull, this.me);
      for (int side = 0; side < 2; side++) {
         for (int i = 0; i < 3; i++) {
            Unit u = rift.tower(side, i);
            float x = RiftStage.wx(i == 0 ? 85.0F : i == 1 ? 305.0F : 195.0F);
            float y = i == 2 ? 540.0F : 452.0F;
            float z = RiftStage.wz(side == 0 ? y : Rift.H - y);
            if (u == null) {
               s.ruin(x, z, side, i == 2, this.clock);
            } else {
               s.tower(x, z, side, i == 2, u.struck, u.hurt, this.clock, this.me);
            }
         }
      }

      for (Unit u : rift.units) {
         if (!u.tower()) {
            s.unit(u, this.clock, dt, this.me);
         }
      }

      s.tidy(rift.units);
      for (Rift.Shot shot : rift.shots) {
         s.shot(shot, this.clock, this.me);
      }

      this.waves.removeIf(w -> this.clock - w.born > w.life || this.clock < w.born);
      for (Wave w : this.waves) {
         float t = (this.clock - w.born) / w.life;
         if (w.card == Rift.HAILFALL) {
            s.storm(w.x, w.y, w.r, t);
         } else if (w.card == Rift.ROOTSNARE) {
            float grow = Math.min(1.0F, t * 5.0F) * Math.min(1.0F, (1.0F - t) * 4.0F);
            s.disc(w.x, 0.06F, w.y, 0.0F, w.r, 36, Canvas.mix(0x006A8A3A, 0x666A8A3A, grow));
            s.roots(w.x, w.y, w.r * 0.9F, grow);
            s.roots(w.x, w.y, w.r * 0.45F, grow);
         } else {
            s.wave(w.x, w.y, w.r, t, w.color);
         }
      }

      s.sparks(dt, 0.0F, 0.0F);
   }

   /** Wo die gewaehlte Karte hin darf, wo sie landen wuerde und was gerade unterwegs ist. */
   private void plans(RiftStage s) {
      boolean held = this.pulling >= 0 && this.atY < TRAY - 14.0F;
      int slot = held ? this.pulling : this.chosen;
      for (Order o : this.orders) {
         if (o.side == this.me) {
            float r = Rift.CARDS[o.card].is(Rift.SPELL) ? Rift.CARDS[o.card].splash() / RiftStage.K : 0.9F;
            float beat = 0.5F + 0.5F * (float)Math.sin(this.clock * 14.0F);
            s.disc(RiftStage.wx(o.x), 0.07F, RiftStage.wz(o.y), r * 0.86F, r, 30, Canvas.mix(0x80FFFFFF, 0xE6FFFFFF, beat));
         }
      }

      if (slot < 0 || this.ordered(slot)) {
         return;
      }

      int card = this.rift.hand[this.me][slot];
      Card k = Rift.CARDS[card];
      if (!k.is(Rift.SPELL)) {
         int red = Look.alpha(0xFFE02A38, 0.26F + this.refused * 0.3F);
         for (int i = 0; i < 2; i++) {
            float own = this.rift.tower(1 - this.me, i) == null ? 200.0F : Rift.BOTTOM + 10.0F;
            float z0 = RiftStage.wz(this.me == 0 ? 0.0F : Rift.H);
            float z1 = RiftStage.wz(this.me == 0 ? own : Rift.H - own);
            s.veil(i == 0 ? -9.75F : 0.0F, z0, i == 0 ? 0.0F : 9.75F, z1, 0.05F, red);
            float w = this.me == 0 ? 0.09F : -0.09F;
            s.veil(i == 0 ? -9.75F : 0.0F, z1 - w, i == 0 ? 0.0F : 9.75F, z1, 0.055F, 0xCCFFFFFF);
         }
      }

      if (!held) {
         return;
      }

      float[] at = s.floor(this.atX, this.atY);
      float[] best = at == null ? null : this.near(card, RiftStage.rx(at[0]), RiftStage.ry(at[1]));
      if (best == null) {
         return;
      }

      float x = RiftStage.wx(best[0]);
      float z = RiftStage.wz(best[1]);
      if (k.is(Rift.SPELL)) {
         float r = k.splash() / RiftStage.K;
         s.disc(x, 0.06F, z, 0.0F, r, 40, 0x40CFEFFF);
         s.disc(x, 0.065F, z, r - 0.12F, r, 44, 0xE6FFFFFF);
         return;
      }

      if (k.range() > 30.0F) {
         float r = (k.range() + k.size()) / RiftStage.K;
         s.disc(x, 0.06F, z, r - 0.07F, r, 52, 0x99FFFFFF);
      }

      for (int i = 0; i < k.count(); i++) {
         double a = Math.PI * 2.0 * i / k.count() + (this.me == 0 ? -Math.PI / 2.0 : Math.PI / 2.0);
         float r = k.count() == 1 ? 0.0F : 13.0F / RiftStage.K;
         float px = x + (float)Math.cos(a) * r;
         float pz = z + (float)Math.sin(a) * r;
         s.disc(px, 0.07F, pz, 0.0F, k.size() / RiftStage.K, 24, OURS & 0xFFFFFF | 0x8C000000);
         s.solid.push();
         s.solid.pose.translate(px, (k.is(Rift.FLY) ? 1.55F : 0.0F) + 0.18F + 0.08F * (float)Math.sin(this.clock * 6.0F), pz).rotateY(this.me == 0 ? (float)Math.PI : 0.0F).scale(k.is(Rift.HOUSE) ? 1.1F : RiftStage.BIG);
         s.model(card, OURS, 0.0F, 0.0F, 0.0F, this.clock);
         s.solid.pop();
      }
   }

   /** Karten ziehen oder antippen und dann aufs Feld tippen. */
   private void hands(Ui ui) {
      if (ui.tap(Ui.id("riftkeep-field"), 0.0F, 104.0F, Canvas.W, TRAY - 104.0F) && this.chosen >= 0) {
         this.drop(this.chosen, ui.startX(), ui.startY());
      }

      for (int i = 0; i < 4; i++) {
         int id = Ui.id("riftkeep-hand", i);
         if (ui.drag(id, cardX(i), TRAY + 8.0F, 74.0F, 96.0F)) {
            this.pulling = i;
            this.atX = ui.pointerX();
            this.atY = ui.pointerY() - 26.0F;
         } else if (ui.tappedOn(id)) {
            this.pulling = -1;
            this.chosen = this.chosen == i ? -1 : i;
            Sounds.play(Sounds.TICK);
         } else if (ui.dropped(id)) {
            this.pulling = -1;
            if (this.atY < TRAY - 14.0F) {
               this.drop(i, this.atX, this.atY);
            }
         } else if (this.pulling == i && !ui.pointerDown()) {
            this.pulling = -1;
         }
      }
   }

   private static float cardX(int i) {
      return 74.0F + i * 78.0F;
   }

   private void bar(Canvas c, RiftStage s, Unit u) {
      int color = u.side == this.me ? OURS : THEIRS;
      float k = Math.max(0.0F, Math.min(1.0F, u.hp / u.most));
      if (!u.tower() && k >= 1.0F && u.healed <= 0.0F) {
         return;
      }

      float[] p = s.spot(RiftStage.wx(u.x), RiftStage.tall(u.card) + (u.tower() ? 0.15F : 0.2F), RiftStage.wz(u.y));
      if (u.tower()) {
         float w = u.card == Rift.HEART ? 58.0F : 44.0F;
         float y = p[1] - 11.0F;
         c.rect(p[0] - w * 0.5F, y, w, 11.0F, 3.0F, 0xCC0A0D12);
         c.rect(p[0] - w * 0.5F + 1.5F, y + 1.5F, Math.max(3.0F, (w - 3.0F) * k), 8.0F, 2.0F, color);
         c.centered(Face.BOLD, 8.5F, Integer.toString((int)Math.ceil(u.hp)), p[0], y + 5.5F, Look.WHITE);
         return;
      }

      float w = 14.0F + u.what.size() * 0.9F;
      c.rect(p[0] - w * 0.5F, p[1], w, 4.6F, 1.6F, 0xCC0A0D12);
      c.rect(p[0] - w * 0.5F + 0.8F, p[1] + 0.8F, Math.max(1.5F, (w - 1.6F) * k), 3.0F, 1.0F, color);
      if (u.healed > 0.0F) {
         c.bold(13.0F, "+", p[0] + w * 0.5F + 2.0F, p[1] + 2.0F - (1.0F - u.healed) * 12.0F, Look.alpha(0xFF7DF0A0, u.healed));
      }
   }

   private void hud(Ui ui) {
      Canvas c = ui.c;
      c.vertical(0.0F, 0.0F, Canvas.W, 112.0F, 0.0F, 0xE60C1017, 0x000C1017);
      if (this.page == Page.PLAY && ui.iconButton(Ui.id("riftkeep-pause"), this.pal() ? Icon.FLAG : Icon.PAUSE, 34.0F, 78.0F, 34.0F, Look.WHITE, 0x80060A10)) {
         this.paused = true;
         this.leave = this.pal();
      }

      c.bold(14.0F, Type.fit(Face.BOLD, 14.0F, this.foe, 96.0F), 60.0F, 75.0F, Look.WHITE);
      c.text(11.0F, this.pal() ? Tx.t("Friend", "Freund") : Tx.t("Computer", "Computer"), 60.0F, 90.0F, 0x99FFFFFF);
      // Gefallene Bauwerke
      c.rect(163.0F, 62.0F, 64.0F, 32.0F, 9.0F, 0x99060A10);
      c.centered(Face.BOLD, 18.0F, Integer.toString(this.rift.fallen[1 - this.me]), 179.0F, 78.0F, OURS);
      c.centered(Face.BOLD, 14.0F, ":", 195.0F, 77.0F, 0x99FFFFFF);
      c.centered(Face.BOLD, 18.0F, Integer.toString(this.rift.fallen[this.me]), 211.0F, 78.0F, THEIRS);
      int left = (int)Math.ceil(this.rift.left());
      String time = left / 60 + ":" + (left % 60 < 10 ? "0" : "") + left % 60;
      boolean hot = this.rift.rush();
      c.rect(312.0F, 62.0F, 62.0F, 32.0F, 9.0F, hot ? 0xE6B3261E : 0x99060A10);
      c.centered(Face.BOLD, 17.0F, time, 343.0F, 78.0F, Look.WHITE);
      c.push();
      c.translate(0.0F, this.page == Page.END ? Ui.ease(this.endFor / 0.9F) * 170.0F : 0.0F);
      c.vertical(0.0F, TRAY, Canvas.W, Canvas.H - TRAY, 0.0F, 0xFF1C222D, 0xFF12161E);
      c.rect(0.0F, TRAY, Canvas.W, 1.5F, 0.0F, 0x33FFFFFF);
      float has = this.energy();
      c.centered(Face.TEXT, 10.5F, Tx.t("Next", "Danach"), 38.0F, TRAY + 20.0F, 0x99FFFFFF);
      this.card(c, this.rift.upcoming[this.me], 16.0F, TRAY + 30.0F, 44.0F, 56.0F, false, 0);
      for (int i = 0; i < 4; i++) {
         if (this.pulling == i && this.atY < TRAY - 14.0F || this.ordered(i)) {
            c.stroke(cardX(i), TRAY + 8.0F, 72.0F, 94.0F, 9.0F, 1.5F, 0x40FFFFFF);
            continue;
         }

         int card = this.rift.hand[this.me][i];
         float up = ui.anim(Ui.id("riftkeep-up", i), this.chosen == i ? 1.0F : 0.0F, 16.0F) * 9.0F;
         boolean enough = has >= Rift.CARDS[card].cost();
         this.card(c, card, cardX(i), TRAY + 8.0F - up, 72.0F, 94.0F, !enough, 0);
         if (this.chosen == i) {
            c.stroke(cardX(i), TRAY + 8.0F - up, 72.0F, 94.0F, 9.0F, 2.2F, Look.WHITE);
         }

         if (!enough) {
            float k = has / Rift.CARDS[card].cost();
            c.rect(cardX(i) + 8.0F, TRAY + 95.0F, 56.0F, 3.6F, 1.8F, 0x66000000);
            c.rect(cardX(i) + 8.0F, TRAY + 95.0F, 56.0F * k, 3.6F, 1.8F, ENERGY);
         }
      }

      float y = TRAY + 113.0F;
      c.circle(26.0F, y + 9.0F, 14.0F, this.refused > 0.0F ? Canvas.mix(ENERGY, 0xFFFF5068, this.refused) : ENERGY);
      c.centered(Face.BOLD, 15.0F, Integer.toString((int)has), 26.0F, y + 9.0F, INK);
      for (int i = 0; i < 10; i++) {
         float x = 46.0F + i * 33.0F;
         c.rect(x, y + 1.0F, 30.0F, 16.0F, 4.0F, 0x66000000);
         float k = Math.max(0.0F, Math.min(1.0F, has - i));
         if (k > 0.0F) {
            c.rect(x, y + 1.0F, Math.max(4.0F, 30.0F * k), 16.0F, 4.0F, k >= 1.0F ? ENERGY : 0x80FFC048);
         }
      }

      c.pop();
      if (this.stalled > 0.8F && this.page == Page.PLAY) {
         this.banner(c, Tx.t("Waiting for ", "Warte auf ") + this.foe + " …", 1.0F, 1.0F);
      } else if (this.callFor > 0.0F && !this.call.isEmpty()) {
         this.banner(c, this.call, Math.min(1.0F, this.callFor * 2.5F), Ui.ease(Math.min(1.0F, (2.0F - this.callFor) * 6.0F)));
      }

      if (this.page == Page.PLAY && !this.paused && this.stored("wins") == 0L && this.rift.time < 14.0F && this.callFor <= 0.0F && this.rift.played(this.me) == 0) {
         c.rect(45.0F, TRAY - 46.0F, 300.0F, 32.0F, 9.0F, 0xCC0C1017);
         c.centered(Face.TEXT, 14.0F, Tx.t("Drag a card onto your side", "Zieh eine Karte auf deine Seite"), 195.0F, TRAY - 30.0F, Look.WHITE);
      }
   }

   private void banner(Canvas c, String s, float alpha, float in) {
      c.push();
      c.alpha(alpha);
      c.scale(0.86F + 0.14F * in, 195.0F, 250.0F);
      float size = 21.0F;
      while (Type.width(Face.BOLD, size, s) > 340.0F) {
         size -= 1.0F;
      }

      c.horizontal(0.0F, 228.0F, 195.0F, 44.0F, 0.0F, 0x000C1017, 0xD90C1017);
      c.horizontal(195.0F, 228.0F, 195.0F, 44.0F, 0.0F, 0xD90C1017, 0x000C1017);
      c.centered(Face.BOLD, size, s, 195.0F, 250.0F, Look.WHITE);
      c.pop();
   }

   // ------------------------------------------------------------ Karten

   /** Fotografiert jede Figur einmal fuer ihre Karte, eine je Bild. @return true, sobald alle da sind */
   private boolean portraits() {
      if (Blocks.texture() == null) {
         return false;
      }

      for (int i = 0; i < this.faces.length; i++) {
         if (this.faces[i] != null) {
            continue;
         }

         RiftStage s = this.booths[i] = new RiftStage("riftkeep-card-" + i, 112.0F, 112.0F);
         float span = FRAME[i][1];
         s.camera(i >= Rift.LANTERN ? 24.0F : 30.0F, i == Rift.HAILFALL ? 10.0F : 20.0F, span * 2.17F + 1.0F, 26.0F, 0.0F, FRAME[i][0], 0.0F, 0.0F);
         if (i >= Rift.LANTERN) {
            s.tower(0.0F, 0.0F, 0, i == Rift.HEART, 0.0F, 0.0F, 0.0F, 0);
         } else {
            s.model(i, OURS, i == Rift.RAMBEETLE ? 0.0F : 0.16F, 0.0F, 0.0F, i == Rift.STORMRAY || i == Rift.MOTHS ? 0.12F : 0.9F);
         }

         this.faces[i] = s.finish(20.0F, 40.0F);
         return false;
      }

      return true;
   }

   private static int[] shade(int card) {
      Card k = Rift.CARDS[card];
      if (k.is(Rift.SPELL)) {
         return new int[]{0xFF4B5FA8, 0xFF1E2748};
      }

      if (k.is(Rift.HOUSE)) {
         return new int[]{0xFF8C7656, 0xFF3A2F24};
      }

      return k.is(Rift.FLY) ? new int[]{0xFF6B7F99, 0xFF263140} : new int[]{0xFF5F6B7A, 0xFF242A33};
   }

   private void card(Canvas c, int card, float x, float y, float w, float h, boolean dim, int level) {
      int[] s = shade(card);
      float r = w * 0.12F;
      c.shadow(x + 1.0F, y + 2.0F, w - 2.0F, h - 2.0F, r, 6.0F, 0x80000000);
      c.vertical(x, y, w, h, r, s[0], s[1]);
      float size = Math.min(w * 1.02F, h * 0.84F);
      c.layer(this.faces[card], x + (w - size) * 0.5F, y + (w > 60.0F ? (h * 0.86F - size) * 0.5F : (h - size) * 0.5F), size, size, 0.0F, -1);
      if (w > 60.0F) {
         String name = Rift.CARDS[card].name();
         float f = w * 0.145F;
         while (Type.width(Face.BOLD, f, name) > w - 8.0F) {
            f -= 0.5F;
         }

         c.vertical(x, y + h * 0.66F, w, h * 0.34F, r, 0x000A0D12, 0xE60A0D12);
         c.centered(Face.BOLD, f, name, x + w * 0.5F, y + h - w * 0.14F, Look.WHITE);
      }

      c.stroke(x, y, w, h, r, 1.3F, 0x66FFFFFF);
      if (dim) {
         c.rect(x, y, w, h, r, 0x8C0A0D12);
      }

      float d = w * 0.15F;
      c.circle(x + d * 1.15F, y + d * 1.15F, d + 1.4F, 0xFF12161E);
      c.circle(x + d * 1.15F, y + d * 1.15F, d, ENERGY);
      c.centered(Face.BOLD, d * 1.3F, Integer.toString(Rift.CARDS[card].cost()), x + d * 1.15F, y + d * 1.15F, INK);
      if (level > 0) {
         String l = Tx.t("Lv ", "St. ") + level;
         float lw = Type.width(Face.BOLD, 10.5F, l) + 10.0F;
         c.rect(x + w - lw - 4.0F, y + 4.0F, lw, 16.0F, 5.0F, 0xB30A0D12);
         c.centered(Face.BOLD, 10.5F, l, x + w - lw * 0.5F - 4.0F, y + 12.0F, 0xFFFFE2A0);
      }
   }

   // ------------------------------------------------------------ Seiten

   /** Hinter den Seiten laeuft eine echte Schlacht, in der zwei Computer gegeneinander spielen. */
   private void backdrop(Ui ui, float dark) {
      Canvas c = ui.c;
      if (this.demo == null || this.demo.over) {
         int[] even = new int[Rift.DECK + 1];
         Arrays.fill(even, 3);
         this.demo = new Rift(this.foeDeck(1000L), this.foeDeck(1000L), even, even, this.random.nextLong());
         this.demo.mind(0, 0.85F);
         this.demo.mind(1, 0.85F);
         this.waves.clear();
         for (int i = 0; i < 700; i++) {
            this.demo.step();
         }

         this.demo.events.clear();
      }

      float dt = Math.min(0.05F, ui.dt);
      this.me = 0;
      this.demo.run(dt);
      this.events(this.demo, this.wideStage, false);
      c.vertical(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0xFF141A26, 0xFF232C3C);
      RiftStage s = this.wideStage;
      s.camera(34.0F + (float)Math.sin(this.clock * 0.07F) * 62.0F, 27.0F + 5.0F * (float)Math.sin(this.clock * 0.11F), 43.0F, 30.0F, 0.0F, 0.8F, 0.0F, -14.0F);
      this.battle(s, this.demo, dt);
      c.layer(s.finish(4.0F, 30.0F), 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, -1);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.alpha(0xFF0C1017, dark));
   }

   private void home(Ui ui) {
      Canvas c = ui.c;
      this.backdrop(ui, 0.0F);
      c.vertical(0.0F, 0.0F, Canvas.W, 300.0F, 0.0F, 0xE60C1017, 0x000C1017);
      c.vertical(0.0F, 470.0F, Canvas.W, Canvas.H - 470.0F, 0.0F, 0x000C1017, 0xF20C1017);
      this.musicButton(ui);
      purse(c, shards(), 372.0F, 62.0F, 0.0F);
      title(c, "RIFTKEEP", 46.0F, 3.0F, 164.0F, Look.WHITE, 0xFF0C1017);
      c.centered(Face.TEXT, 15.0F, Tx.t("Two fortresses, one rift", "Zwei Festungen, ein Riss"), 195.0F, 204.0F, 0xCCFFFFFF);
      long points = this.stored("points");
      int rung = rung(points);
      c.rect(40.0F, 578.0F, 310.0F, 70.0F, 16.0F, 0xB30C1017);
      c.icon(Icon.TROPHY, 68.0F, 604.0F, 22.0F, 0xFFFFD66B);
      c.bold(17.0F, rungName(points), 90.0F, 610.0F, Look.WHITE);
      c.right(Face.BOLD, 16.0F, Tx.number(points), 332.0F, 610.0F, 0xFFFFE2A0);
      float to = rung + 1 < RUNGS.length ? RUNGS[rung + 1] : Math.max(1L, points);
      float k = rung + 1 < RUNGS.length ? (points - RUNGS[rung]) / (to - RUNGS[rung]) : 1.0F;
      c.rect(58.0F, 627.0F, 274.0F, 6.0F, 3.0F, 0x33FFFFFF);
      if (k > 0.0F) {
         c.rect(58.0F, 627.0F, Math.max(6.0F, 274.0F * k), 6.0F, 3.0F, 0xFFFFD66B);
      }

      if (this.startButton(ui, Tx.t("Battle", "Kämpfen"), OURS)) {
         this.start();
      } else if (this.small(ui, "-friend", Icon.USERS, Tx.t("Friends", "Freunde"), 40.0F, 150.0F)) {
         this.page = Page.FRIEND;
      } else if (this.small(ui, "-cards", Icon.GRID, Tx.t("Cards", "Karten"), 200.0F, 150.0F)) {
         this.page = Page.CARDS;
         this.shown = -1;
         this.swap = -1;
      }
   }

   private void friendPage(Ui ui) {
      Canvas c = ui.c;
      this.backdrop(ui, 0.78F);
      if (ui.iconButton(Ui.id("riftkeep-back"), Icon.BACK, 34.0F, 78.0F, 36.0F, Look.WHITE, 0x66060410)) {
         this.back();
         return;
      }

      c.centered(Face.BOLD, 20.0F, Tx.t("Against a friend", "Gegen einen Freund"), 195.0F, 78.0F, Look.WHITE);
      if (this.rivals.draw(ui, OURS)) {
         ui.spinner(195.0F, 400.0F, 16.0F, Look.WHITE);
         c.centered(Face.TEXT, 15.0F, Tx.t("Shuffling …", "Karten werden gemischt …"), 195.0F, 440.0F, 0xCCFFFFFF);
      }
   }

   private void cards(Ui ui) {
      Canvas c = ui.c;
      this.backdrop(ui, 0.74F);
      if (ui.iconButton(Ui.id("riftkeep-back"), Icon.BACK, 34.0F, 78.0F, 36.0F, Look.WHITE, 0x66060410)) {
         this.back();
         return;
      }

      c.centered(Face.BOLD, 20.0F, Tx.t("Cards", "Karten"), 178.0F, 78.0F, Look.WHITE);
      purse(c, shards(), 372.0F, 62.0F, 0.0F);
      int[] deck = this.deck();
      float mean = 0.0F;
      for (int d : deck) {
         mean += Rift.CARDS[d].cost() / 8.0F;
      }

      c.bold(16.0F, this.swap >= 0 ? Tx.t("Which card should go?", "Welche Karte soll raus?") : Tx.t("Your deck", "Dein Deck"), 24.0F, 130.0F, this.swap >= 0 ? 0xFFFFE27A : Look.WHITE);
      c.right(Face.TEXT, 13.0F, Tx.t("Average cost ", "Kosten im Schnitt ") + String.format(java.util.Locale.ROOT, "%.1f", mean), 366.0F, 130.0F, 0xB3FFFFFF);
      boolean calm = this.shown < 0;
      for (int i = 0; i < 8; i++) {
         float x = 24.0F + i % 4 * 87.0F;
         float y = 144.0F + i / 4 * 116.0F;
         float shake = this.swap >= 0 ? (float)Math.sin(this.clock * 14.0F + i) * 1.4F : 0.0F;
         boolean hit = calm && ui.tap(Ui.id("riftkeep-deck", i), x, y, 81.0F, 108.0F);
         c.push();
         c.rotate(shake, x + 40.0F, y + 54.0F);
         this.card(c, deck[i], x, y, 81.0F, 108.0F, false, this.level(deck[i]));
         c.pop();
         if (hit) {
            if (this.swap >= 0) {
               deck[i] = this.swap;
               this.list("deck", deck);
               this.swap = -1;
               Sounds.effect(Sounds.DEPLOY, 0.5F, 1.2F);
            } else {
               this.shown = deck[i];
            }

            return;
         }
      }

      c.bold(16.0F, Tx.t("Collection", "Vorrat"), 24.0F, 404.0F, Look.WHITE);
      int n = 0;
      for (int i = 0; i < Rift.DECK; i++) {
         int card = i;
         if (Arrays.stream(deck).anyMatch(d -> d == card)) {
            continue;
         }

         float x = 24.0F + n % 4 * 87.0F;
         float y = 418.0F + n / 4 * 116.0F;
         n++;
         boolean own = this.has(i);
         if (calm && ui.tap(Ui.id("riftkeep-stock", i), x, y, 81.0F, 108.0F)) {
            if (own) {
               this.shown = i;
               this.swap = -1;
            } else {
               ui.toast(Tx.t("Comes after ", "Kommt nach ") + Rift.CARDS[i].wins() + (Rift.CARDS[i].wins() == 1 ? Tx.t(" win", " Sieg") : Tx.t(" wins", " Siegen")));
            }
         }

         this.card(c, i, x, y, 81.0F, 108.0F, !own, own ? this.level(i) : 0);
         if (!own) {
            c.icon(Icon.LOCK, x + 40.5F, y + 48.0F, 26.0F, Look.WHITE);
         }
      }

      c.paragraph(
         Face.TEXT, 13.5F,
         Tx.t("Tap a card to read what it does, raise it with shards or put it into your deck. You earn shards in every game on this phone.",
            "Tipp eine Karte an, um zu lesen, was sie kann, sie mit Splittern aufzuwerten oder ins Deck zu nehmen. Splitter bekommst du in jedem Spiel auf diesem Handy."),
         36.0F, 584.0F, Canvas.W - 72.0F, 19.0F, 0x99FFFFFF, true
      );
      if (this.shown >= 0) {
         this.detail(ui, this.shown, deck);
      }
   }

   private void detail(Ui ui, int card, int[] deck) {
      Canvas c = ui.c;
      if (ui.block(Ui.id("riftkeep-veil"), 0.0F, 0.0F, Canvas.W, Canvas.H - 26.0F)) {
         this.shown = -1;
         return;
      }

      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0xB305080D);
      ui.block(Ui.id("riftkeep-detail"), 24.0F, 190.0F, 342.0F, 470.0F);
      c.rect(24.0F, 190.0F, 342.0F, 470.0F, 32.0F, 0xFF1B212C);
      c.stroke(24.0F, 190.0F, 342.0F, 470.0F, 32.0F, 1.0F, 0x33FFFFFF);
      Card k = Rift.CARDS[card];
      int level = this.level(card);
      this.card(c, card, 44.0F, 212.0F, 112.0F, 148.0F, false, level);
      c.bold(21.0F, k.name(), 172.0F, 236.0F, Look.WHITE);
      c.paragraph(Face.TEXT, 14.5F, Tx.t(k.en(), k.de()), 172.0F, 260.0F, 176.0F, 19.0F, 0xCCFFFFFF, false);
      float force = Rift.force(level);
      float next = Rift.force(level + 1);
      boolean top = level >= TOP_LEVEL;
      float y = 390.0F;
      if (k.hp() > 0) {
         this.fact(c, Tx.t("Life", "Leben"), k.hp() * force, top ? 0.0F : k.hp() * next, y);
         y += 34.0F;
      }

      this.fact(c, Tx.t("Damage", "Schaden"), k.hit() * force, top ? 0.0F : k.hit() * next, y);
      y += 34.0F;
      String reach = k.is(Rift.SPELL) ? Tx.t("circle, anywhere", "Kreis, überall") : k.range() > 30.0F ? Tx.t("from afar", "aus der Ferne") : Tx.t("up close", "aus der Nähe");
      c.text(15.0F, Tx.t("Hits", "Trifft"), 48.0F, y, 0xB3FFFFFF);
      boolean ground = !k.is(Rift.AIR) && card != Rift.HAILFALL;
      c.right(Face.BOLD, 15.0F, reach + (k.is(Rift.SIEGE) ? Tx.t(", buildings", ", Bauwerke") : ground ? Tx.t(", ground", ", am Boden") : Tx.t(", ground and air", ", Boden und Luft")), 342.0F, y, Look.WHITE);
      boolean in = Arrays.stream(deck).anyMatch(d -> d == card);
      float by = 520.0F;
      if (top) {
         c.centered(Face.BOLD, 15.0F, Tx.t("Highest level", "Höchste Stufe"), 195.0F, by + 24.0F, 0xFFFFE27A);
      } else {
         int price = PRICES[level - 1];
         if (ui.button(Ui.id("riftkeep-raise"), Tx.t("Raise for ", "Aufwerten für ") + price, Icon.CRYSTAL, 44.0F, by, 302.0F, 50.0F, Ui.PRIMARY, shards() >= price) && pay(price)) {
            int[] all = this.list("levels", Rift.DECK, new int[Rift.DECK]);
            all[card] = level + 1;
            this.list("levels", all);
            Sounds.effect(Sounds.POWER, 0.6F, 1.2F);
         }
      }

      if (ui.button(Ui.id("riftkeep-use"), in ? Tx.t("Close", "Schließen") : Tx.t("Put into deck", "Ins Deck nehmen"), 44.0F, by + 62.0F, 302.0F, 50.0F, Ui.GHOST)) {
         if (!in) {
            this.swap = card;
         }

         this.shown = -1;
      }
   }

   private void fact(Canvas c, String name, float now, float next, float y) {
      c.text(15.0F, name, 48.0F, y, 0xB3FFFFFF);
      String s = Integer.toString(Math.round(now));
      if (next > 0.0F) {
         String more = "+" + (Math.round(next) - Math.round(now));
         c.right(Face.BOLD, 13.0F, more, 342.0F, y, 0xFF7DF0A0);
         c.right(Face.BOLD, 15.0F, s, 342.0F - Type.width(Face.BOLD, 13.0F, more) - 8.0F, y, Look.WHITE);
      } else {
         c.right(Face.BOLD, 15.0F, s, 342.0F, y, Look.WHITE);
      }
   }

   private void pausePage(Ui ui) {
      Canvas c = ui.c;
      ui.block(Ui.id("riftkeep-pause-veil"), 0.0F, 0.0F, Canvas.W, Canvas.H - 26.0F);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, this.pal() ? 0x8C0C1017 : 0xBF0C1017);
      c.centered(Face.BOLD, 34.0F, this.leave ? Tx.t("Give up?", "Aufgeben?") : Tx.t("Paused", "Pause"), 195.0F, 300.0F, Look.WHITE);
      if (this.leave) {
         c.centered(Face.TEXT, 15.0F, this.pal() ? Tx.t("The battle goes on meanwhile.", "Der Kampf läuft solange weiter.") : Tx.t("That counts as a loss.", "Das zählt als Niederlage."), 195.0F, 338.0F, 0xCCFFFFFF);
      }

      if (this.wide(ui, "-go", Icon.PLAY, Tx.t("Play on", "Weiterspielen"), 380.0F, true)) {
         this.paused = false;
         this.leave = false;
      } else if (this.wide(ui, "-leave", this.leave ? Icon.FLAG : Icon.HOME, this.leave ? Tx.t("Give up", "Aufgeben") : Tx.t("End battle", "Kampf beenden"), 450.0F, false)) {
         if (this.leave && this.pal()) {
            this.tell("quit");
            this.settle(1);
         } else if (this.leave) {
            this.finish(true);
         } else {
            this.leave = true;
         }
      }
   }

   private void end(Ui ui) {
      Canvas c = ui.c;
      this.endFor += ui.dt;
      float in = Ui.ease((this.endFor - 1.1F) / 0.35F);
      if (in <= 0.0F) {
         return;
      }

      ui.block(Ui.id("riftkeep-end"), 0.0F, 0.0F, Canvas.W, Canvas.H - 26.0F);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.alpha(0xFF0C1017, 0.76F * in));
      c.push();
      c.alpha(in);
      c.translate(0.0F, (1.0F - in) * 60.0F);
      boolean pal = this.pal();
      boolean won = pal ? this.won() : this.points > 0;
      boolean even = pal ? this.palEnd == 4 || this.palEnd == 0 && this.rift.winner < 0 : this.rift.over && this.rift.winner < 0;
      String head = won ? Tx.t("VICTORY", "SIEG") : even ? Tx.t("DRAW", "UNENTSCHIEDEN") : Tx.t("DEFEAT", "NIEDERLAGE");
      title(c, head, head.length() > 9 ? 34.0F : 46.0F, 2.0F, 176.0F, won ? 0xFFFFDF8A : Look.WHITE, 0xFF0C1017);
      String why = switch (pal ? this.palEnd : 0) {
         case 1 -> Tx.t("You gave up", "Du hast aufgegeben");
         case 2 -> this.foe + Tx.t(" gave up", " hat aufgegeben");
         case 3 -> this.foe + Tx.t(" has left", " ist weg");
         case 4 -> Tx.t("The two phones lost step. Nobody loses.", "Die Handys liefen nicht mehr gleich. Niemand verliert.");
         default -> Tx.t("Against ", "Gegen ") + this.foe;
      };
      c.centered(Face.TEXT, 15.0F, why, 195.0F, 216.0F, 0xB3FFFFFF);
      for (int i = 0; i < 3; i++) {
         // Die Burg in der Mitte zaehlt nur, wenn sie selbst gefallen ist.
         int down = this.rift.fallen[1 - this.me];
         boolean got = down >= 3 || i != 1 && down > i / 2;
         float size = i == 1 ? 104.0F : 84.0F;
         float pop = got ? Ui.ease((this.endFor - 1.3F - i * 0.22F) / 0.3F) : 1.0F;
         size *= 0.5F + 0.5F * pop;
         c.layer(this.faces[i == 1 ? Rift.HEART : Rift.LANTERN], 195.0F + (i - 1) * 92.0F - size * 0.5F, 296.0F - size * 0.5F, size, size, 0.0F, got ? -1 : 0x80707A88);
      }

      if (pal) {
         if (this.gained > 0L) {
            c.icon(Icon.CRYSTAL, 172.0F, 392.0F, 20.0F, 0xFF8FF0FF);
            c.bold(18.0F, "+" + this.gained, 190.0F, 398.5F, Look.WHITE);
         }

         c.centered(Face.TEXT, 14.0F, Tx.t("Wins against friends: ", "Siege gegen Freunde: ") + this.stored("friendwins"), 195.0F, 436.0F, 0xB3FFFFFF);
         boolean here = this.duel.state() == Duel.State.PLAY;
         if (!here) {
            c.centered(Face.TEXT, 14.0F, this.duel.text(), 195.0F, 590.0F, 0xB3FFFFFF);
         }

         String next = !here ? Tx.t("Friends", "Freunde") : this.againMine ? Tx.t("Waiting …", "Warte …") : this.againTheirs ? Tx.t("Accept rematch", "Revanche annehmen") : Tx.t("Rematch", "Revanche");
         if (this.wide(ui, "-again", here ? Icon.REPEAT : Icon.USERS, next, 622.0F, true)) {
            if (!here) {
               this.part();
               this.page = Page.FRIEND;
            } else if (!this.againMine) {
               this.againMine = true;
               this.tell("again");
               this.rematch();
            }
         } else if (this.wide(ui, "-home", Icon.HOME, Tx.t("Home", "Startseite"), 690.0F, false)) {
            this.part();
            this.page = Page.HOME;
         }

         c.pop();
         return;
      }

      c.rect(60.0F, 366.0F, 270.0F, 62.0F, 16.0F, 0x33FFFFFF);
      c.icon(Icon.TROPHY, 92.0F, 397.0F, 22.0F, 0xFFFFD66B);
      c.bold(18.0F, (this.points > 0 ? "+" : "") + this.points, 110.0F, 403.5F, this.points < 0 ? 0xFFFF9A8A : Look.WHITE);
      c.icon(Icon.CRYSTAL, 222.0F, 397.0F, 20.0F, 0xFF8FF0FF);
      c.bold(18.0F, "+" + this.gained, 240.0F, 403.5F, Look.WHITE);
      if (this.fresh >= 0) {
         c.centered(Face.BOLD, 16.0F, Tx.t("New card!", "Neue Karte!"), 195.0F, 458.0F, 0xFFFFDF8A);
         float pop = Ui.ease((this.endFor - 1.5F) / 0.4F);
         c.push();
         c.scale(0.6F + 0.4F * pop, 195.0F, 530.0F);
         this.card(c, this.fresh, 150.0F, 474.0F, 90.0F, 118.0F, false, 0);
         c.pop();
      } else {
         c.centered(Face.TEXT, 15.0F, rungName(this.stored("points")) + " · " + Tx.number(this.stored("points")), 195.0F, 470.0F, 0xB3FFFFFF);
      }

      if (this.wide(ui, "-again", Icon.PLAY, Tx.t("Next battle", "Nächster Kampf"), 622.0F, true)) {
         this.start();
      } else if (this.wide(ui, "-home", Icon.HOME, Tx.t("Home", "Startseite"), 690.0F, false)) {
         this.page = Page.HOME;
      }

      c.pop();
   }
}
