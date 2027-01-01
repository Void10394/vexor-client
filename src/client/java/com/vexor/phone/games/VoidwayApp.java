package com.vexor.phone.games;

import com.google.gson.JsonObject;
import com.vexor.phone.Phone;
import com.vexor.phone.audio.Music;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;

/** VOIDWAY: Laufspiel ueber Gleise und Daecher. Gelaufen wird mit dem eigenen Skin, gesteuert mit Wischen oder Tasten. */
public final class VoidwayApp extends GameApp {
   private enum Page {
      HOME, RUN, PAUSE, END
   }

   private static final int SWIPE = Ui.id("voidway-swipe");
   private static final int[] PRICES = {200, 500, 1000, 2000, 4000};
   private static final float[] LONGER = {1.0F, 1.2F, 1.4F, 1.65F, 1.9F, 2.2F};
   private static final float[] SECONDS = {8.0F, 14.0F, 10.0F, 6.0F, 10.0F};
   private static final int GOLD = 0xFFFFC63A;
   private static final int TASKS = 0;
   private static final int KIT = 1;
   private static final int TRAILS = 2;
   private final Tasks tasks = new Tasks(this);
   private final DayWord daily = new DayWord(this);
   /** Welche Aufgaben in diesem Lauf schon als geschafft gemeldet sind. */
   private final boolean[] told = new boolean[Tasks.COUNT];
   private JsonObject seen;
   private float letterFor = 9.0F;
   /** Belohnung fuer die geschaffte Stufe, solange das Ergebnis zu sehen ist. */
   private int rewarded;
   private final Road road = new Road();
   private Run run = new Run(3L);
   private Page page = Page.HOME;
   private boolean shop;
   private int shopTab;
   private float behind;
   private float wait;
   private int banked;
   private int revived;
   private boolean record;
   private boolean ended;
   private float endFor;
   private boolean swiping;
   private float swipeX;
   private float swipeY;
   private float swipeWay = 26.0F;
   private final boolean[] down = new boolean[256];
   private float chain;
   private int chainLength;
   private String banner = "";
   private String bannerSub = "";
   private int bannerColor;
   private float bannerFor = 9.0F;
   private float shownScore;
   private float bump;

   public VoidwayApp() {
      super("voidway", Music.VOIDWAY);
   }

   @Override
   public String name() {
      return "Voidway";
   }

   @Override
   public String category() {
      return Tx.t("Game · Runner", "Spiel · Laufen");
   }

   @Override
   public String about() {
      return Tx.t(
         "Run along the rails with your own skin. Switch between three tracks, jump over barriers, slide under gates and take the ramps up onto the trains. Find the letters of the day and finish tasks so that every point counts more. Shards get you longer powers and new glow trails. It gets faster the further you go, through six worlds, and Nox is right behind you.",
         "Lauf mit deinem eigenen Skin über die Gleise. Wechsle zwischen drei Spuren, spring über Absperrungen, rutsch unter Toren durch und lauf über Rampen auf die Züge. Finde die Buchstaben des Tages und erledige Aufgaben, dann zählt jeder Punkt mehr. Mit Splittern verlängerst du deine Kräfte und holst dir neue Leuchtspuren. Je weiter du kommst, desto schneller wird es, durch sechs Welten, und Nox ist dir dicht auf den Fersen."
      );
   }

   @Override
   public boolean fixed() {
      return true;
   }

   // ------------------------------------------------------------ Spielstand

   private int level(int power) {
      return (int)Math.max(0L, Math.min(PRICES.length, this.stored("power" + power)));
   }

   /** Schreibt gesammelte Splitter gut; laeuft auch beim Unterbrechen, damit nichts verloren geht. */
   private void bank() {
      int more = this.run.gathered - this.banked;
      if (more > 0) {
         this.banked = this.run.gathered;
         earn(more);
      }
   }

   /** Auf der Startseite gilt immer der gespeicherte Stand; er kann gerade von einem anderen PC gekommen sein. */
   private void refresh() {
      JsonObject now = this.save();
      if (now != this.seen || this.daily.stale()) {
         this.seen = now;
         this.tasks.load();
         this.daily.load();
      }
   }

   // ------------------------------------------------------------ Ablauf

   @Override
   public void opened() {
      super.opened();
      this.shop = false;
   }

   @Override
   public void closed() {
      super.closed();
      this.road.close();
   }

   @Override
   float loud() {
      return this.page == Page.RUN ? 0.5F : this.page == Page.HOME ? 0.34F : 0.16F;
   }

   @Override
   void pause() {
      if (this.page == Page.RUN && !this.run.over) {
         this.page = Page.PAUSE;
         this.bank();
         this.tasks.keep(this.run);
      }
   }

   @Override
   void forget() {
      this.shop = false;
      this.home();
   }

   /** Beim Weglegen des Handys kommt das Loslassen einer Taste nicht mehr hier an. */
   private void lift() {
      java.util.Arrays.fill(this.down, false);
   }

   private void start() {
      this.lift();
      this.tasks.load();
      this.daily.load();
      this.run = new Run(System.nanoTime());
      this.run.base = this.tasks.factor();
      this.run.word = this.tasks.letters() ? this.daily.missing() + this.daily.word : this.daily.missing();

      for (int i = 0; i < Run.POWERS; i++) {
         this.run.full[i] *= LONGER[this.level(i)];
      }

      this.remember();
      this.rewarded = 0;
      this.letterFor = 9.0F;

      this.road.reset(this.run);
      this.page = Page.RUN;
      this.shop = false;
      this.behind = 0.0F;
      this.wait = 0.0F;
      this.banked = 0;
      this.revived = 0;
      this.record = false;
      this.ended = false;
      this.endFor = 0.0F;
      this.shownScore = 0.0F;
      this.bannerFor = 9.0F;
      Sounds.effect(Sounds.START, 0.7F, 1.0F);
   }

   private void home() {
      this.page = Page.HOME;
      this.run = new Run(3L);
      this.road.reset(this.run);
      this.behind = 0.0F;
      this.seen = null;
   }

   /** Was jetzt schon geschafft ist, wird nicht noch einmal gemeldet. */
   private void remember() {
      for (int i = 0; i < Tasks.COUNT; i++) {
         this.told[i] = this.tasks.done(this.run, i);
      }
   }

   private int price() {
      return 100 << this.revived;
   }

   private void act(int what) {
      if (this.page == Page.RUN && this.wait <= 0.0F) {
         this.run.input(what);
      }
   }

   @Override
   public boolean key(int scancode, boolean pressed) {
      if (scancode < 0 || scancode >= this.down.length) {
         return false;
      }

      boolean again = this.down[scancode] && pressed;
      this.down[scancode] = pressed;
      int what = switch (scancode) {
         case 4, 80 -> Run.LEFT;
         case 7, 79 -> Run.RIGHT;
         case 26, 82, 44 -> Run.JUMP;
         case 22, 81 -> Run.SLIDE;
         default -> -1;
      };
      boolean go = scancode == 44 || scancode == 40 || scancode == 88;
      if (what < 0 && !go && scancode != 19) {
         return false;
      }

      if (!pressed || again || this.shop) {
         return true;
      }

      if (this.page == Page.RUN) {
         if (scancode == 19) {
            this.pause();
         } else if (what >= 0) {
            this.act(what);
         }
      } else if (go) {
         if (this.page == Page.HOME || this.page == Page.END && this.endFor > 0.6F) {
            this.start();
         } else if (this.page == Page.PAUSE) {
            this.resume();
         }
      }

      return true;
   }

   private void resume() {
      this.lift();
      this.page = Page.RUN;
      this.wait = 1.8F;
   }

   @Override
   public boolean back() {
      if (this.shop) {
         this.shop = false;
         return true;
      }

      switch (this.page) {
         case RUN -> {
            if (this.run.over) {
               return true;
            }

            this.pause();
            return true;
         }
         case PAUSE, END -> {
            this.home();
            return true;
         }
         default -> {
            return false;
         }
      }
   }

   // ------------------------------------------------------------ Bild

   @Override
   public void draw(Ui ui) {
      this.music();
      boolean live = this.page == Page.RUN || this.page == Page.PAUSE || this.page == Page.END;
      float dt = ui.dt;
      if (this.page == Page.RUN) {
         this.swipes(ui);
         if (this.wait > 0.0F) {
            this.wait = Math.max(0.0F, this.wait - dt);
         } else if (Phone.open()) {
            this.run.step(dt);
            this.events(dt);
            this.watch();
         }
      }

      this.behind += live ? dt / 0.95F : -dt / 0.6F;
      this.behind = Math.max(0.0F, Math.min(1.0F, this.behind));
      float moving = this.page == Page.PAUSE || this.wait > 0.0F ? 0.0F : dt;
      Tex picture = this.road.draw(this.run, this.behind, live, moving, trail());
      Canvas c = ui.c;
      this.road.sky(c, this.run);
      if (Blocks.texture() != null) {
         c.layer(picture, 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, -1);
      } else {
         ui.spinner(195.0F, 400.0F, 16.0F, Look.WHITE);
      }

      this.drawFlash(ui);
      switch (this.page) {
         case HOME -> this.homePage(ui);
         case RUN -> {
            this.hud(ui);
            if (this.run.over) {
               this.finish();
               if (this.run.overFor > 1.0F) {
                  this.page = Page.END;
                  this.endFor = 0.0F;
               }
            }
         }
         case PAUSE -> this.pausePage(ui);
         case END -> this.endPage(ui);
      }

      if (this.shop) {
         this.shopPage(ui);
      }
   }

   private void swipes(Ui ui) {
      if (ui.drag(SWIPE, 0.0F, 0.0F, Canvas.W, Canvas.H)) {
         if (!this.swiping) {
            this.swiping = true;
            this.swipeX = 0.0F;
            this.swipeY = 0.0F;
            this.swipeWay = 26.0F;
         }

         float dx = ui.dragX() - this.swipeX;
         float dy = ui.dragY() - this.swipeY;
         if (Math.abs(dx) > this.swipeWay || Math.abs(dy) > this.swipeWay) {
            // Gleich beim Wischen, nicht erst beim Loslassen. Ein zweiter Zug ohne abzusetzen braucht einen deutlich laengeren Weg.
            this.act(Math.abs(dx) > Math.abs(dy) ? dx < 0.0F ? Run.LEFT : Run.RIGHT : dy < 0.0F ? Run.JUMP : Run.SLIDE);
            this.swipeX = ui.dragX();
            this.swipeY = ui.dragY();
            this.swipeWay = 150.0F;
         }
      } else {
         this.swiping = false;
      }

      if (ui.tappedOn(SWIPE)) {
         this.act(Run.JUMP);
      }
   }

   private void events(float dt) {
      Run r = this.run;
      int e = r.events;
      r.events = 0;
      World w = World.at(Math.max(0, r.world()));
      this.chain = Math.max(0.0F, this.chain - dt);
      if ((e & Run.JUMPED) != 0) {
         Sounds.effect(Sounds.JUMP, 0.55F, 0.95F + this.road.random.nextFloat() * 0.1F);
         this.road.burst(r.x, r.y + 0.05F, 0.0F, 6, 1.4F, 0.35F, 0.035F, 5.0F, 0xFFFFFFFF, w.accent);
      }

      if ((e & Run.LANDED) != 0) {
         this.road.burst(r.x, r.y + 0.05F, 0.0F, 7, 1.6F, 0.35F, 0.035F, 6.0F, 0xFFFFFFFF, w.accent);
      }

      if ((e & Run.SLID) != 0) {
         Sounds.effect(Sounds.SLIDE, 0.5F, 1.0F);
      }

      if ((e & Run.TURNED) != 0) {
         Sounds.effect(Sounds.LANE, 0.5F, 0.96F + this.road.random.nextFloat() * 0.08F);
      }

      if ((e & Run.SHARD) != 0) {
         this.chainLength = this.chain > 0.0F ? Math.min(14, this.chainLength + 1) : 0;
         this.chain = 0.6F;
         Sounds.effect(Sounds.SHARD, 0.34F, (float)Math.pow(2.0, this.chainLength / 12.0));
         this.road.burst(r.x, r.y + 1.0F, -0.2F, 5, 2.0F, 0.4F, 0.03F, 3.0F, w.accent2, 0xFFFFFFFF);
         this.bump = 1.0F;
      }

      if ((e & Run.POWER) != 0) {
         int p = r.lastPower;
         Sounds.effect(Sounds.POWER, 0.7F, 1.0F);
         this.road.burst(r.x, r.y + 1.0F, 0.0F, 22, 3.6F, 0.7F, 0.05F, 4.0F, Road.ITEM_COLORS[p], 0xFFFFFFFF);
         this.flash(Road.ITEM_COLORS[p], 0.45F);
         this.say(power(p), powerText(p), Road.ITEM_COLORS[p]);
         Phone.rumble(0.35F);
      }

      if ((e & Run.FOUND) != 0) {
         this.road.burst(r.x, r.y + 1.1F, 0.0F, 26, 3.6F, 0.8F, 0.055F, 4.0F, GOLD, 0xFFFFFFFF);
         this.flash(GOLD, 0.4F);
         this.letterFor = 0.0F;
         int reward = this.daily.found();
         if (reward > 0) {
            Sounds.effect(Sounds.RECORD_BEST, 0.6F, 1.1F);
            this.say(this.daily.word, Tx.t("Word complete · +", "Wort komplett · +") + Tx.number(reward), GOLD);
         } else {
            Sounds.effect(Sounds.POWER, 0.6F, 1.35F);
         }

         Phone.rumble(0.35F);
      }

      if ((e & Run.BUMPED) != 0) {
         Sounds.effect(Sounds.CRASH, 0.35F, 1.7F);
         this.road.shake(0.7F);
         this.road.burst(r.x, r.y + 1.0F, 0.0F, 10, 2.4F, 0.4F, 0.04F, 6.0F, 0xFFFFB08A, 0xFFFFFFFF);
         this.flash(Look.RED, 0.4F);
         Phone.rumble(0.6F);
      }

      if ((e & Run.SAVED) != 0) {
         Sounds.effect(Sounds.CRASH, 0.5F, 1.35F);
         this.road.shake(0.8F);
         this.road.burst(r.x, r.y + 1.0F, -0.6F, 40, 5.0F, 0.8F, 0.07F, 7.0F, 0xFF9CD2FF, 0xFFFFFFFF);
         this.flash(0xFF5AB0FF, 0.5F);
         Phone.rumble(0.7F);
      }

      if ((e & Run.CROSSED) != 0) {
         Sounds.effect(Sounds.POWER, 0.6F, 0.75F);
         this.flash(w.accent, 0.55F);
         this.say(w.name(), Tx.t("World ", "Welt ") + (r.world() + 1) + " · ×" + r.times(), w.accent);
      }

      if ((e & Run.CRASHED) != 0) {
         Sounds.effect(Sounds.CRASH, 0.85F, 1.0F);
         this.road.shake(1.8F);
         this.road.burst(r.x, r.y + 1.0F, -0.4F, 46, 4.6F, 0.9F, 0.07F, 9.0F, 0xFFFF7A7A, w.accent);
         this.flash(0xFFFFFFFF, 0.7F);
         Phone.rumble(1.0F);
      }

      if ((e & Run.FELL) != 0) {
         Sounds.effect(Sounds.SLIDE, 0.7F, 0.6F);
         if (w.rails) {
            this.road.burst(r.x, -0.7F, 0.0F, 34, 4.4F, 0.9F, 0.07F, 9.0F, w.water, 0xFFFFFFFF);
         }

         Phone.rumble(0.6F);
      }
   }

   /** Meldet Aufgaben, sobald sie geschafft sind. */
   private void watch() {
      for (int i = 0; i < Tasks.COUNT; i++) {
         if (!this.told[i] && this.tasks.done(this.run, i)) {
            this.told[i] = true;
            Sounds.effect(Sounds.POWER, 0.6F, 1.5F);
            this.say(Tx.t("Task done", "Geschafft"), this.tasks.text(i), 0xFF6FE08A);
            break;
         }
      }
   }

   private void say(String title, String sub, int color) {
      this.banner = title;
      this.bannerSub = sub;
      this.bannerColor = color;
      this.bannerFor = 0.0F;
   }

   /** Haelt das Ergebnis fest, einmal je Ende. */
   private void finish() {
      if (this.ended) {
         return;
      }

      this.ended = true;
      this.bank();
      long score = (long)this.run.score;
      this.record = score > this.stored("best");
      if (this.record) {
         this.store("best", score);
      }

      if ((long)this.run.z > this.stored("far")) {
         this.store("far", (long)this.run.z);
      }

      this.store("runs", this.stored("runs") + 1L);
      this.rewarded = this.tasks.finish(this.run);
      this.remember();
   }

   static String power(int p) {
      return switch (p) {
         case Run.MAGNET -> Tx.t("Magnet", "Magnet");
         case Run.SHIELD -> Tx.t("Shield", "Schild");
         case Run.TWICE -> Tx.t("Double", "Doppelt");
         case Run.SPRING -> Tx.t("Springs", "Sprungfedern");
         default -> Tx.t("Wings", "Flügel");
      };
   }

   private static String powerText(int p) {
      return switch (p) {
         case Run.MAGNET -> Tx.t("Pulls shards towards you", "Zieht Splitter zu dir");
         case Run.SHIELD -> Tx.t("Saves you once", "Fängt einen Treffer ab");
         case Run.TWICE -> Tx.t("Points count twice", "Punkte zählen doppelt");
         case Run.SPRING -> Tx.t("Jump up onto the trains", "Spring bis auf die Züge");
         default -> Tx.t("Fly above it all", "Flieg über alles hinweg");
      };
   }

   // ------------------------------------------------------------ Seiten

   /** Bild einer Kraft aus denselben Wuerfeln wie auf der Strecke. */
   private static void item(Canvas c, int kind, float x, float y, float size) {
      String[] rows = Road.ITEMS[kind];
      float s = size / rows[0].length();

      for (int j = 0; j < rows.length; j++) {
         for (int i = 0; i < rows[j].length(); i++) {
            int color = Road.color(rows[j].charAt(i));
            if (color != 0) {
               c.rect(x + i * s, y + j * s, s + 0.15F, s + 0.15F, 0.0F, color);
            }
         }
      }
   }

   /** Die Buchstaben des Tages: gefundene golden, die anderen blass. */
   private void tiles(Canvas c, float y, float size, float pop) {
      String word = this.daily.word;
      float gap = size * 0.16F;
      float x = (Canvas.W - word.length() * (size + gap) + gap) * 0.5F;

      for (int i = 0; i < word.length(); i++) {
         boolean has = i < this.daily.got;
         float cx = x + size * 0.5F;
         float cy = y + size * 0.5F;
         c.push();
         if (i == this.daily.got - 1 && pop > 0.0F) {
            c.scale(1.0F + pop * 0.5F, cx, cy);
         }

         if (has) {
            c.vertical(x, y, size, size, size * 0.26F, 0xFFFFDF7A, 0xFFFFA92E);
         } else {
            c.rect(x, y, size, size, size * 0.26F, 0x99060410);
            c.stroke(x, y, size, size, size * 0.26F, 1.0F, 0x59FFFFFF);
         }

         c.centered(Face.BOLD, size * 0.56F, word.substring(i, i + 1), cx, cy, has ? 0xFF3A2100 : 0xD9FFFFFF);
         c.pop();
         x += size + gap;
      }
   }

   private String wordNote() {
      if (this.daily.done()) {
         int row = this.daily.row();
         return row > 1 ? Tx.t("Word complete · " + row + " days in a row", "Wort komplett · " + row + " Tage in Folge") : Tx.t("Word complete · new one tomorrow", "Wort komplett · morgen kommt ein neues");
      }

      return Tx.t("Word of the day · +", "Wort des Tages · +") + Tx.number(this.daily.reward());
   }

   /** Eine Aufgabe mit Balken; mit {@code skip} laesst sie sich gegen Splitter ueberspringen. */
   private void taskCard(Ui ui, int i, Run r, float x, float y, float w, float h, boolean skip) {
      Canvas c = ui.c;
      long goal = this.tasks.goal(i);
      long now = this.tasks.progress(r, i);
      boolean done = now >= goal;
      c.rect(x, y, w, h, 18.0F, done ? 0x2E6FE08A : 0x1FFFFFFF);
      float middle = y + h * 0.5F;
      c.circle(x + 28.0F, middle, 17.0F, done ? 0xFF3FBF63 : 0x2EFFFFFF);
      c.icon(done ? Icon.CHECK : this.tasks.icon(i), x + 28.0F, middle, 18.0F, Look.WHITE);
      boolean offer = skip && !done;
      float right = x + w - (offer ? 122.0F : 16.0F);
      String part = Tx.number(now) + " / " + Tx.number(goal);
      float from = x + 56.0F;
      String text = this.tasks.text(i);
      float size = Math.max(11.5F, Math.min(14.5F, 14.5F * (right - from) / Math.max(1.0F, Type.width(Face.BOLD, 14.5F, text))));
      c.bold(size, Type.fit(Face.BOLD, size, text, right - from + 0.5F), from, middle - 5.5F, Look.WHITE);
      float pw = Type.width(Face.BOLD, 12.0F, part);
      c.bold(12.0F, part, right - pw, middle + 17.0F, done ? 0xFF8FF0A8 : 0xB3FFFFFF);
      float bar = right - pw - 10.0F - from;
      c.rect(from, middle + 9.5F, bar, 6.0F, 3.0F, 0x33FFFFFF);
      float full = bar * Math.min(1.0F, now / (float)goal);
      if (full > 0.5F) {
         c.rect(from, middle + 9.5F, Math.max(6.0F, full), 6.0F, 3.0F, done ? 0xFF6FE08A : GOLD);
      }

      if (offer && this.buy(ui, "voidway-skip-" + i, this.tasks.price(), middle - 17.0F) && pay(this.tasks.price())) {
         this.tasks.skip(i);
         Sounds.effect(Sounds.POWER, 0.7F, 1.3F);
         this.cheer(ui, this.tasks.finish(null));
      }
   }

   /** Meldet eine geschaffte Stufe dort, wo gleich keine Ergebnisseite kommt. */
   private void cheer(Ui ui, int reward) {
      if (reward > 0) {
         Sounds.effect(Sounds.RECORD_BEST, 0.6F, 1.0F);
         ui.toast(Tx.t("Level ", "Stufe ") + this.tasks.level + " · ×" + this.tasks.factor() + " · +" + Tx.number(reward) + Tx.t(" shards", " Splitter"));
      }
   }

   private void homePage(Ui ui) {
      Canvas c = ui.c;
      this.refresh();
      World w = World.at(0);
      c.vertical(0.0F, 0.0F, Canvas.W, 250.0F, 0.0F, 0x8C05030F, 0x0005030F);
      c.vertical(0.0F, 560.0F, Canvas.W, 284.0F, 0.0F, 0x0005030F, 0xD905030F);
      title(c, "VOIDWAY", 50.0F, 5.0F, 142.0F, Look.WHITE, w.accent);
      long best = this.stored("best");
      if (best > 0L) {
         best(c, Tx.t("Best ", "Rekord ") + Tx.number(best) + "  ·  ×" + this.tasks.factor(), 184.0F);
      } else {
         c.centered(Face.TEXT, 15.0F, Tx.t("Swipe or use WASD and arrow keys", "Wischen oder WASD und Pfeiltasten"), Canvas.W * 0.5F, 184.0F, 0xE6FFFFFF);
      }

      this.tiles(c, 206.0F, 31.0F, 0.0F);
      caption(c, this.wordNote(), 12.5F, 252.0F, 0xE6FFFFFF);

      purse(c, shards(), 374.0F, 62.0F, 0.0F);
      this.musicButton(ui);
      boolean go = this.startButton(ui, Tx.t("Run", "Laufen"), w.accent);
      if (this.small(ui, "-tasks", Icon.FLAG, Tx.t("Tasks", "Aufgaben"), 24.0F, 110.0F)) {
         this.shop = true;
         this.shopTab = TASKS;
      }

      if (this.small(ui, "-powers", Icon.BOLT, Tx.t("Powers", "Kräfte"), 140.0F, 110.0F)) {
         this.shop = true;
         this.shopTab = KIT;
      }

      if (this.small(ui, "-trails", Icon.STAR, Tx.t("Trails", "Spuren"), 256.0F, 110.0F)) {
         this.shop = true;
         this.shopTab = TRAILS;
      }

      if (go && !this.shop) {
         this.start();
      }
   }

   private void hud(Ui ui) {
      Canvas c = ui.c;
      Run r = this.run;
      this.shownScore += ((float)r.score - this.shownScore) * (1.0F - (float)Math.exp(-ui.dt * 18.0F));
      this.bump = Math.max(0.0F, this.bump - ui.dt * 7.0F);
      c.vertical(0.0F, 0.0F, Canvas.W, 170.0F, 0.0F, 0x8005030F, 0x0005030F);
      if (this.page == Page.RUN && ui.iconButton(Ui.id("voidway-pause"), Icon.PAUSE, 34.0F, 78.0F, 36.0F, Look.WHITE, 0x66060410)) {
         this.pause();
      }

      purse(c, r.gathered, 374.0F, 62.0F, this.bump);
      c.centered(Face.BOLD, 34.0F, Tx.number((long)(this.shownScore + 0.02F)), Canvas.W * 0.5F, 80.0F, Look.WHITE);
      String sub = Tx.number(Math.round(r.z)) + " m";
      float sw = Type.width(Face.BOLD, 13.0F, sub);
      String times = "×" + r.times();
      float tw = Type.width(Face.BOLD, 13.0F, times) + 14.0F;
      float left = (Canvas.W - sw - tw - 8.0F) * 0.5F;
      c.rect(left - 5.0F, 96.0F, sw + tw + 20.0F, 29.0F, 14.5F, 0x4D060410);
      c.rect(left, 100.0F, tw, 21.0F, 10.5F, r.left[Run.TWICE] > 0.0F ? 0xFFFFCE4A : 0x40FFFFFF);
      c.centered(Face.BOLD, 13.0F, times, left + tw * 0.5F, 110.5F, r.left[Run.TWICE] > 0.0F ? 0xFF2A1A00 : Look.WHITE);
      c.bold(13.0F, sub, left + tw + 8.0F, 115.3F, 0xCCFFFFFF);
      float y = 112.0F;

      for (int i = 0; i < Run.POWERS; i++) {
         float part = r.left[i] / r.full[i];
         float a = ui.anim(Ui.id("voidway-power", i), part > 0.0F ? 1.0F : 0.0F, 12.0F);
         if (a < 0.02F) {
            continue;
         }

         c.push();
         c.alpha(a);
         c.circle(34.0F, y + 20.0F, 19.0F, 0x80060410);
         c.ring(34.0F, y + 20.0F, 18.0F, 3.0F, 0.0F, Math.max(0.001F, part), Road.ITEM_COLORS[i]);
         item(c, i, 34.0F - 9.0F, y + 11.0F, 18.0F);
         c.pop();
         y += 46.0F * a;
      }

      this.letterFor += ui.dt;
      if (this.letterFor < 2.8F) {
         float in = Ui.ease(this.letterFor / 0.2F);
         float out = 1.0F - Ui.ease((this.letterFor - 2.4F) / 0.4F);
         c.push();
         c.alpha(in * out);
         this.tiles(c, 140.0F, 32.0F, 1.0F - Ui.ease(this.letterFor / 0.5F));
         c.pop();
      }

      this.bannerFor += ui.dt;
      if (this.bannerFor < 2.2F) {
         float in = Ui.ease(this.bannerFor / 0.22F);
         float out = 1.0F - Ui.ease((this.bannerFor - 1.75F) / 0.45F);
         c.push();
         c.alpha(in * out);
         c.scale(1.18F - 0.18F * in, Canvas.W * 0.5F, 222.0F);
         title(c, this.banner.toUpperCase(Tx.locale()), 33.0F, 2.5F, 214.0F, Look.WHITE, this.bannerColor);
         caption(c, this.bannerSub, 14.5F, 246.0F, Look.WHITE);
         c.pop();
      }

      // Beim allerersten Lauf: was man tun kann
      if (this.stored("runs") == 0L && r.z < 95.0 && this.page == Page.RUN) {
         float a = Math.min(1.0F, (float)r.z / 6.0F) * Math.min(1.0F, (95.0F - (float)r.z) / 14.0F);
         c.push();
         c.alpha(a);
         this.lesson(c, 78.0F, Icon.BACK, Icon.FORWARD, Tx.t("Lane", "Spur"));
         this.lesson(c, 195.0F, Icon.UP, null, Tx.t("Jump", "Springen"));
         this.lesson(c, 312.0F, Icon.DOWN, null, Tx.t("Slide", "Rutschen"));
         c.pop();
      }

      if (this.wait > 0.0F && this.page == Page.RUN) {
         int n = (int)Math.ceil(this.wait / 0.6F);
         float k = this.wait / 0.6F % 1.0F;
         c.push();
         c.alpha(Math.min(1.0F, k * 3.0F));
         c.scale(1.0F + k * 0.35F, Canvas.W * 0.5F, 360.0F);
         c.centered(Face.BOLD, 92.0F, Integer.toString(n), Canvas.W * 0.5F, 360.0F, Look.WHITE);
         c.pop();
      }
   }

   private void lesson(Canvas c, float cx, Icon one, Icon two, String text) {
      c.rect(cx - 50.0F, 690.0F, 100.0F, 78.0F, 20.0F, 0x99060410);
      if (two == null) {
         c.icon(one, cx, 716.0F, 28.0F, 0xFFD9C6FF);
      } else {
         c.icon(one, cx - 15.0F, 716.0F, 26.0F, 0xFFD9C6FF);
         c.icon(two, cx + 15.0F, 716.0F, 26.0F, 0xFFD9C6FF);
      }

      c.centered(Face.BOLD, 13.5F, text, cx, 748.0F, Look.WHITE);
   }

   private void pausePage(Ui ui) {
      Canvas c = ui.c;
      ui.block(Ui.id("voidway-veil"), 0.0F, 0.0F, Canvas.W, Canvas.H - 26.0F);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0xB805030F);
      title(c, "PAUSE", 34.0F, 4.0F, 94.0F, Look.WHITE, World.at(this.run.world()).accent);
      c.centered(Face.BOLD, 14.5F, Tx.number((long)this.run.score) + "  ·  " + Tx.number(Math.round(this.run.z)) + " m  ·  ×" + this.run.times(), Canvas.W * 0.5F, 128.0F, 0xCCFFFFFF);
      this.tiles(c, 152.0F, 33.0F, 0.0F);
      c.centered(Face.TEXT, 12.5F, this.wordNote(), Canvas.W * 0.5F, 201.0F, 0xB3FFFFFF);

      for (int i = 0; i < Tasks.COUNT; i++) {
         this.taskCard(ui, i, this.run, 28.0F, 224.0F + i * 70.0F, 334.0F, 62.0F, false);
      }

      c.centered(Face.TEXT, 13.0F, this.levelNote(), Canvas.W * 0.5F, 448.0F, 0xB3FFFFFF);
      if (this.wide(ui, "-on", Icon.PLAY, Tx.t("Continue", "Weiter"), 476.0F, true)) {
         this.resume();
      } else if (this.wide(ui, "-again", Icon.REPEAT, Tx.t("Restart", "Neu starten"), 544.0F, false)) {
         this.finish();
         this.cheer(ui, this.rewarded);
         this.start();
      } else if (this.wide(ui, "-quit", Icon.HOME, Tx.t("End run", "Lauf beenden"), 612.0F, false)) {
         this.finish();
         this.cheer(ui, this.rewarded);
         this.home();
      }
   }

   private String levelNote() {
      int f = this.tasks.factor();
      return f >= Tasks.MOST
         ? Tx.t("All points count ×" + f, "Alle Punkte zählen ×" + f)
         : Tx.t("All three done: every point ×" + (f + 1), "Alle drei geschafft: jeder Punkt ×" + (f + 1));
   }

   private void endPage(Ui ui) {
      Canvas c = ui.c;
      if (this.endFor == 0.0F && (this.record || this.rewarded > 0)) {
         Sounds.effect(Sounds.RECORD_BEST, 0.7F, 1.0F);
      }

      this.endFor += ui.dt;
      float in = 1.0F - (float)Math.pow(1.0F - Math.min(1.0F, this.endFor / 0.45F), 3.0);
      ui.block(Ui.id("voidway-veil"), 0.0F, 0.0F, Canvas.W, Canvas.H - 26.0F);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.alpha(0xFF05030F, 0.62F * in));
      c.push();
      c.translate(0.0F, (1.0F - in) * 90.0F);
      c.alpha(in);
      int glow = this.record ? 0xFFFFD66B : World.at(this.run.world()).accent;
      boolean rails = World.at(this.run.world()).rails;
      String head = this.record ? Tx.t("NEW BEST", "NEUER REKORD") : !this.run.fell ? Tx.t("CAUGHT", "ERWISCHT") : rails ? Tx.t("FELL IN", "REINGEFALLEN") : Tx.t("INTO THE VOID", "INS LEERE");
      title(c, head, 31.0F, 2.5F, 124.0F, Look.WHITE, glow);
      c.rect(28.0F, 158.0F, 334.0F, 264.0F, 30.0F, 0xB3130C28);
      c.stroke(28.0F, 158.0F, 334.0F, 264.0F, 30.0F, 1.0F, 0x26FFFFFF);
      c.centered(Face.BOLD, 13.0F, Tx.t("SCORE", "PUNKTE"), 195.0F, 186.0F, 0x99FFFFFF);
      float up = Ui.ease(this.endFor / 0.9F);
      c.centered(Face.BOLD, 54.0F, Tx.number((long)(this.run.score * up + 1.0E-6)), 195.0F, 228.0F, Look.WHITE);
      this.fact(c, 0, Icon.FLAG, Tx.number((long)this.run.z) + " m", Tx.t("Distance", "Strecke"));
      this.fact(c, 1, Icon.CRYSTAL, "+" + Tx.number(this.run.gathered), Tx.t("Shards", "Splitter"));
      this.fact(c, 2, Icon.TROPHY, Tx.number(this.stored("best")), Tx.t("Best", "Rekord"));
      long has = shards();
      int price = this.price();
      boolean can = this.revived < 2 && has >= price;
      int id = Ui.id("voidway-revive");
      boolean revive = can && ui.tap(id, 48.0F, 352.0F, 294.0F, 50.0F);
      c.push();
      if (!can) {
         c.alpha(0.4F);
      }

      c.scale(1.0F - ui.press(id) * 0.04F, 195.0F, 377.0F);
      c.rect(48.0F, 352.0F, 294.0F, 50.0F, 25.0F, 0x2EFFFFFF);
      String text = this.revived >= 2 ? Tx.t("No more continues", "Kein Weiterlaufen mehr") : Tx.t("Keep running", "Weiterlaufen");
      String cost = this.revived >= 2 ? "" : Tx.number(price);
      float tw = Type.width(Face.BOLD, 15.5F, text) + (cost.isEmpty() ? 0.0F : Type.width(Face.BOLD, 15.5F, cost) + 32.0F);
      float at = 195.0F - tw * 0.5F;
      at += c.bold(15.5F, text, at, 382.5F, Look.WHITE);
      if (!cost.isEmpty()) {
         c.icon(Icon.CRYSTAL, at + 18.0F, 377.0F, 17.0F, 0xFF8FF0FF);
         c.bold(15.5F, cost, at + 31.0F, 382.5F, Look.WHITE);
      }

      c.pop();
      this.goals(ui);
      if (this.wide(ui, "-again", Icon.REPEAT, Tx.t("Again", "Nochmal"), 642.0F, true)) {
         this.start();
      } else if (this.wide(ui, "-quit", Icon.HOME, Tx.t("Home", "Zur Startseite"), 710.0F, false)) {
         this.home();
      } else if (revive && pay(price)) {
         this.revived++;
         this.ended = false;
         this.rewarded = 0;
         this.run.base = this.tasks.factor();
         this.run.revive();
         this.road.reset(this.run);
         this.resume();
         Sounds.effect(Sounds.POWER, 0.7F, 1.0F);
      }

      c.pop();
      purse(c, has, 374.0F, 62.0F, 0.0F);
   }

   /** Kurze Liste der Aufgaben unter dem Ergebnis; nach einer geschafften Stufe stehen hier schon die neuen. */
   private void goals(Ui ui) {
      Canvas c = ui.c;
      float y = 438.0F;
      c.rect(28.0F, y, 334.0F, 188.0F, 26.0F, this.rewarded > 0 ? 0xC2433109 : 0xB3130C28);
      if (this.rewarded > 0) {
         c.stroke(28.0F, y, 334.0F, 188.0F, 26.0F, 1.5F, GOLD);
      }

      String head = this.rewarded > 0
         ? Tx.t("Level " + this.tasks.level + "! Every point ×" + this.tasks.factor(), "Stufe " + this.tasks.level + "! Jeder Punkt ×" + this.tasks.factor())
         : Tx.t("Tasks · level ", "Aufgaben · Stufe ") + this.tasks.level;
      c.bold(15.0F, head, 48.0F, y + 31.0F, this.rewarded > 0 ? 0xFFFFDF7A : Look.WHITE);
      if (this.rewarded > 0) {
         String more = "+" + Tx.number(this.rewarded);
         float w = Type.width(Face.BOLD, 15.0F, more);
         c.bold(15.0F, more, 342.0F - w, y + 31.0F, Look.WHITE);
         c.icon(Icon.CRYSTAL, 342.0F - w - 12.0F, y + 25.6F, 16.0F, 0xFF8FF0FF);
      }

      for (int i = 0; i < Tasks.COUNT; i++) {
         float at = y + 64.0F + i * 42.0F;
         long goal = this.tasks.goal(i);
         long now = this.tasks.progress(this.run, i);
         boolean done = now >= goal;
         c.icon(done ? Icon.CHECK : this.tasks.icon(i), 58.0F, at, 18.0F, done ? 0xFF6FE08A : 0xFFD9C6FF);
         String part = Tx.number(now) + " / " + Tx.number(goal);
         float pw = Type.width(Face.BOLD, 12.5F, part);
         c.text(14.0F, Type.fit(Face.TEXT, 14.0F, this.tasks.text(i), 342.0F - pw - 86.0F), 78.0F, at + 2.0F, Look.WHITE);
         c.bold(12.5F, part, 342.0F - pw, at + 2.0F, done ? 0xFF8FF0A8 : 0xB3FFFFFF);
         c.rect(78.0F, at + 9.0F, 264.0F, 4.0F, 2.0F, 0x26FFFFFF);
         float full = 264.0F * now / goal;
         if (full > 0.5F) {
            c.rect(78.0F, at + 9.0F, Math.max(4.0F, full), 4.0F, 2.0F, done ? 0xFF6FE08A : GOLD);
         }
      }
   }

   private void fact(Canvas c, int index, Icon icon, String value, String label) {
      float cx = 28.0F + 334.0F * (index + 0.5F) / 3.0F;
      c.icon(icon, cx, 277.0F, 20.0F, index == 0 ? 0xFFD9C6FF : index == 1 ? 0xFF8FF0FF : 0xFFFFD66B);
      c.centered(Face.BOLD, 16.0F, value, cx, 302.0F, Look.WHITE);
      c.centered(Face.TEXT, 12.0F, label, cx, 321.0F, 0x99FFFFFF);
   }

   private void shopPage(Ui ui) {
      Canvas c = ui.c;
      ui.block(Ui.id("voidway-shop-veil"), 0.0F, 0.0F, Canvas.W, Canvas.H - 26.0F);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0x9905030F);
      float y = 176.0F;
      c.rect(0.0F, y, Canvas.W, Canvas.H - y + 40.0F, 34.0F, 0xF2140D2B);
      c.bold(24.0F, this.shopTab == TASKS ? Tx.t("Tasks", "Aufgaben") : this.shopTab == KIT ? Tx.t("Powers", "Kräfte") : Tx.t("Glow trails", "Leuchtspuren"), 24.0F, y + 44.0F, Look.WHITE);
      if (ui.iconButton(Ui.id("voidway-shop-close"), Icon.CLOSE, Canvas.W - 38.0F, y + 36.0F, 34.0F, Look.WHITE, 0x26FFFFFF)) {
         this.shop = false;
      }

      this.shopTab = ui.segments(Ui.id("voidway-shop-tabs"), new String[]{Tx.t("Tasks", "Aufgaben"), Tx.t("Powers", "Kräfte"), Tx.t("Trails", "Spuren")}, this.shopTab, 20.0F, y + 66.0F, Canvas.W - 40.0F);
      purse(c, shards(), 374.0F, 62.0F, 0.0F);
      float at = y + 122.0F;
      if (this.shopTab == TASKS) {
         this.taskPage(ui, at);
      } else if (this.shopTab == KIT) {
         for (int i = 0; i < Run.POWERS; i++) {
            this.powerRow(ui, i, at);
            at += 100.0F;
         }
      } else {
         for (Trail t : Trail.values()) {
            this.trailRow(ui, t, at);
            at += 78.0F;
         }
      }
   }

   private void taskPage(Ui ui, float y) {
      Canvas c = ui.c;
      this.refresh();
      int f = this.tasks.factor();
      c.rect(16.0F, y, Canvas.W - 32.0F, 74.0F, 22.0F, 0x24FFC63A);
      c.vertical(30.0F, y + 12.0F, 50.0F, 50.0F, 16.0F, 0xFFFFDF7A, 0xFFFFA92E);
      c.centered(Face.BOLD, 21.0F, "×" + f, 55.0F, y + 37.0F, 0xFF3A2100);
      c.bold(17.0F, Tx.t("Level ", "Stufe ") + this.tasks.level, 94.0F, y + 32.0F, Look.WHITE);
      c.text(13.0F, f >= Tasks.MOST ? Tx.t("All points count ×" + f, "Alle Punkte zählen ×" + f) : Tx.t("Next: ×" + (f + 1) + " and ", "Danach: ×" + (f + 1) + " und ") + Tx.number(this.tasks.reward()) + Tx.t(" shards", " Splitter"), 94.0F, y + 52.0F, 0xB3FFFFFF);

      for (int i = 0; i < Tasks.COUNT; i++) {
         this.taskCard(ui, i, null, 16.0F, y + 84.0F + i * 84.0F, Canvas.W - 32.0F, 76.0F, true);
      }

      float at = y + 340.0F;
      c.rect(16.0F, at, Canvas.W - 32.0F, 148.0F, 22.0F, 0x14FFFFFF);
      c.centered(Face.BOLD, 16.0F, Tx.t("Word of the day", "Wort des Tages"), Canvas.W * 0.5F, at + 27.0F, Look.WHITE);
      this.tiles(c, at + 46.0F, 38.0F, 0.0F);
      c.centered(Face.TEXT, 12.5F, this.daily.done() ? this.wordNote() : Tx.t("Pick up the letters on the track, one by one", "Sammle die Buchstaben der Reihe nach ein"), Canvas.W * 0.5F, at + 106.0F, 0xB3FFFFFF);
      if (!this.daily.done()) {
         c.centered(Face.BOLD, 13.0F, Tx.t("Reward ", "Belohnung ") + Tx.number(this.daily.reward()) + Tx.t(" shards, more every day in a row", " Splitter, jeden Tag in Folge mehr"), Canvas.W * 0.5F, at + 127.0F, 0xFFFFDF7A);
      }
   }

   private void powerRow(Ui ui, int i, float y) {
      Canvas c = ui.c;
      int level = this.level(i);
      c.rect(16.0F, y, Canvas.W - 32.0F, 92.0F, 22.0F, 0x14FFFFFF);
      c.rect(30.0F, y + 12.0F, 50.0F, 50.0F, 15.0F, Look.alpha(Road.ITEM_COLORS[i], 0.2F));
      item(c, i, 39.0F, y + 21.0F, 32.0F);
      c.bold(16.5F, power(i), 94.0F, y + 28.0F, Look.WHITE);
      c.text(13.0F, powerText(i), 94.0F, y + 46.0F, 0x99FFFFFF);
      c.bold(13.0F, Tx.t("Lasts ", "Dauer ") + Math.round(SECONDS[i] * LONGER[level]) + " s", 94.0F, y + 63.0F, Road.ITEM_COLORS[i]);

      for (int k = 0; k < PRICES.length; k++) {
         c.rect(30.0F + k * 37.0F, y + 75.0F, 32.0F, 5.0F, 2.5F, k < level ? Road.ITEM_COLORS[i] : 0x26FFFFFF);
      }

      if (level >= PRICES.length) {
         c.right(Face.BOLD, 14.0F, Tx.t("Full", "Voll"), Canvas.W - 34.0F, y + 82.0F, Look.GREEN);
      } else if (this.buy(ui, "voidway-buy-" + i, PRICES[level], y + 50.0F) && pay(PRICES[level])) {
         this.store("power" + i, level + 1);
         Sounds.effect(Sounds.POWER, 0.7F, 1.0F);
      }
   }

   private boolean buy(Ui ui, String key, int price, float y) {
      Canvas c = ui.c;
      int id = Ui.id(key);
      boolean can = shards() >= price;
      boolean hit = ui.tap(id, Canvas.W - 130.0F, y - 4.0F, 104.0F, 42.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.05F, Canvas.W - 78.0F, y + 17.0F);
      if (can) {
         c.horizontal(Canvas.W - 126.0F, y, 96.0F, 34.0F, 17.0F, 0xFF9A63FF, 0xFF5BC8FF);
      } else {
         c.rect(Canvas.W - 126.0F, y, 96.0F, 34.0F, 17.0F, 0x1FFFFFFF);
         c.alpha(0.6F);
      }

      String s = Tx.number(price);
      float w = Type.width(Face.BOLD, 14.5F, s) + 21.0F;
      c.icon(Icon.CRYSTAL, Canvas.W - 78.0F - w * 0.5F + 7.0F, y + 17.0F, 15.0F, can ? Look.WHITE : 0xFF8FF0FF);
      c.bold(14.5F, s, Canvas.W - 78.0F - w * 0.5F + 21.0F, y + 22.2F, Look.WHITE);
      c.pop();
      if (hit && !can) {
         ui.toast(Tx.t("You need more shards", "Dafür brauchst du mehr Splitter"));
      }

      return hit && can;
   }

   private void trailRow(Ui ui, Trail t, float y) {
      Canvas c = ui.c;
      boolean mine = owns(t);
      boolean on = trail() == t;
      int id = Ui.id("voidway-trail-" + t);
      boolean hit = mine && ui.tap(id, 16.0F, y, Canvas.W - 32.0F, 68.0F);
      c.rect(16.0F, y, Canvas.W - 32.0F, 68.0F, 20.0F, on ? 0x2EFFFFFF : 0x14FFFFFF);
      if (on) {
         c.stroke(16.0F, y, Canvas.W - 32.0F, 68.0F, 20.0F, 1.5F, 0xFFB48CFF);
      }

      World w = World.at(0);

      for (int i = 0; i < 24; i++) {
         float k = i / 24.0F;
         float wave = (float)Math.sin(ui.time * 3.0F + k * 5.0F) * 4.0F * (1.0F - k);
         float h = 26.0F * (1.0F - k) + 2.0F;
         c.rect(108.0F - i * 3.4F, y + 34.0F - h * 0.5F + wave, 3.6F, h, 0.0F, Look.alpha(t.color(w, k, ui.time), 1.0F - k));
      }

      c.bold(16.5F, t.title(), 128.0F, y + 40.0F, Look.WHITE);
      if (!mine) {
         if (this.buy(ui, "voidway-buy-" + t, t.price, y + 17.0F) && pay(t.price)) {
            unlock(t);
            trail(t);
            Sounds.effect(Sounds.POWER, 0.7F, 1.0F);
         }
      } else if (on) {
         c.icon(Icon.CHECK, Canvas.W - 44.0F, y + 34.0F, 22.0F, 0xFFB48CFF);
      }

      if (hit && !on) {
         trail(t);
         Sounds.play(Sounds.TICK);
      }
   }

   @Override
   public float toastBottom() {
      return this.shop ? 806.0F : 640.0F;
   }
}
