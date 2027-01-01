package com.vexor.phone.games;

import com.vexor.phone.Phone;
import com.vexor.phone.audio.Music;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;

/** SKYHOP: mit dem eigenen Skin und leuchtenden Fluegeln durch schwebende Tore. Gespielt wird mit einem einzigen Finger. */
public final class SkyhopApp extends GameApp {
   private enum Page {
      HOME, FLY, PAUSE, END
   }

   private record Medal(int from, String en, String de, int light, int dark) {
   }

   private static final Medal[] MEDALS = {
      new Medal(10, "Copper", "Kupfer", 0xFFFFB38A, 0xFFB0532F),
      new Medal(20, "Iron", "Eisen", 0xFFFFFFFF, 0xFF8D96A8),
      new Medal(35, "Gold", "Gold", 0xFFFFF0A0, 0xFFE09A1E),
      new Medal(50, "Diamond", "Diamant", 0xFFC9FFFA, 0xFF27B5C2),
      new Medal(75, "Netherite", "Netherit", 0xFF9C8FA8, 0xFF2D2530),
   };
   private static final int FINGER = Ui.id("skyhop-finger");
   private final Sky sky = new Sky();
   private Hop hop = new Hop(5L);
   private Page page = Page.HOME;
   private int before;
   private boolean record;
   private boolean ended;
   private float endFor;
   private float bump;
   private float wait;
   private String banner = "";
   private int bannerColor;
   private float bannerFor = 9.0F;
   private boolean held;

   public SkyhopApp() {
      super("skyhop", Music.SKYHOP);
   }

   @Override
   public String name() {
      return "Skyhop";
   }

   @Override
   public String category() {
      return Tx.t("Game · Skill", "Spiel · Geschick");
   }

   @Override
   public String about() {
      return Tx.t(
         "One tap, one wing beat. Fly your own skin through floating gates, collect shards and win medals. After every ten gates a new world begins, and later the gates start to move.",
         "Einmal tippen, ein Flügelschlag. Flieg mit deinem eigenen Skin durch schwebende Tore, sammle Splitter und hol dir Medaillen. Nach je zehn Toren beginnt eine neue Welt, und später bewegen sich die Tore."
      );
   }

   // ------------------------------------------------------------ Ablauf

   @Override
   public void closed() {
      super.closed();
      this.sky.close();
   }

   @Override
   float loud() {
      return this.page == Page.FLY ? 0.44F : this.page == Page.HOME ? 0.36F : 0.18F;
   }

   @Override
   void pause() {
      if (this.page == Page.FLY && !this.hop.over) {
         if (this.hop.started) {
            this.page = Page.PAUSE;
         } else {
            this.home();
         }
      }
   }

   @Override
   void forget() {
      this.home();
   }

   private void start() {
      this.hop = new Hop(System.nanoTime());
      this.sky.reset(this.hop);
      this.page = Page.FLY;
      this.before = 0;
      this.record = false;
      this.ended = false;
      this.endFor = 0.0F;
      this.wait = 0.0F;
      this.bannerFor = 9.0F;
      this.held = true;
      Sounds.effect(Sounds.START, 0.6F, 1.15F);
   }

   private void home() {
      this.page = Page.HOME;
      this.hop = new Hop(5L);
      this.sky.reset(this.hop);
   }

   private void flap() {
      if (this.page == Page.FLY && this.wait <= 0.0F) {
         this.hop.flap();
      }
   }

   @Override
   public boolean key(int scancode, boolean pressed) {
      boolean flap = scancode == 44 || scancode == 26 || scancode == 82;
      boolean go = scancode == 44 || scancode == 40 || scancode == 88;
      if (!flap && !go && scancode != 19) {
         return false;
      }

      if (!pressed) {
         return true;
      }

      if (this.page == Page.FLY) {
         if (scancode == 19) {
            this.pause();
         } else if (flap) {
            this.flap();
         }
      } else if (go) {
         if (this.page == Page.PAUSE) {
            this.resume();
         } else if (this.page == Page.HOME || this.endFor > 0.7F) {
            this.start();
         }
      }

      return true;
   }

   private void resume() {
      this.page = Page.FLY;
      this.wait = 1.8F;
      this.held = true;
   }

   @Override
   public boolean back() {
      if (this.page == Page.HOME) {
         return false;
      }

      if (this.page == Page.FLY) {
         this.pause();
      } else {
         this.home();
      }

      return true;
   }

   // ------------------------------------------------------------ Bild

   @Override
   public void draw(Ui ui) {
      this.music();
      Canvas c = ui.c;
      float dt = ui.dt;
      if (this.page == Page.FLY) {
         this.finger(ui);
         if (this.wait > 0.0F) {
            this.wait = Math.max(0.0F, this.wait - dt);
         } else if (Phone.open()) {
            this.hop.step(dt);
            this.events();
         }
      } else if (this.page == Page.HOME) {
         this.hop.step(dt);
      } else if (this.page == Page.END && this.hop.y > -8.0F) {
         this.hop.step(dt);
      }

      float moving = this.page == Page.PAUSE || this.wait > 0.0F ? 0.0F : dt;
      Tex picture = this.sky.draw(this.hop, moving, trail());
      this.sky.sky(c, this.hop);
      if (Blocks.texture() != null) {
         c.layer(picture, 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, -1);
      } else {
         ui.spinner(195.0F, 400.0F, 16.0F, Look.WHITE);
      }

      this.drawFlash(ui);
      switch (this.page) {
         case HOME -> this.homePage(ui);
         case FLY -> {
            this.hud(ui);
            if (this.hop.over) {
               this.finish();
               if (this.hop.overFor > 0.75F) {
                  this.page = Page.END;
                  this.endFor = 0.0F;
               }
            }
         }
         case PAUSE -> {
            this.hud(ui);
            this.pausePage(ui);
         }
         case END -> this.endPage(ui);
      }
   }

   /** Schlag beim Aufsetzen des Fingers, nicht erst beim Loslassen. */
   private void finger(Ui ui) {
      boolean down = ui.drag(FINGER, 0.0F, 0.0F, Canvas.W, Canvas.H);
      if (down && !this.held) {
         this.flap();
      }

      this.held = down;
   }

   private void events() {
      Hop h = this.hop;
      int e = h.events;
      h.events = 0;
      World w = World.sky(h.world());
      if ((e & Hop.FLAPPED) != 0) {
         Sounds.effect(Sounds.FLAP, 0.5F, 0.94F + this.sky.random.nextFloat() * 0.12F);
         this.sky.burst(-0.25F, h.y - 0.1F, 0.0F, 6, 1.7F, 0.45F, 0.035F, 3.0F, trail().color(w, 0.1F, 0.0F), 0xFFFFFFFF);
      }

      if ((e & Hop.PASSED) != 0) {
         Sounds.effect(Sounds.POINT, 0.5F, (float)Math.pow(2.0, h.score % Hop.WORLD / 12.0));
         this.bump = 1.0F;
      }

      if ((e & Hop.SHARD) != 0) {
         Sounds.effect(Sounds.SHARD, 0.4F, 1.0F);
         this.sky.burst(0.2F, h.y, 0.0F, 12, 2.6F, 0.5F, 0.045F, 3.0F, w.accent2, 0xFFFFFFFF);
      }

      if ((e & Hop.CROSSED) != 0) {
         Sounds.effect(Sounds.POWER, 0.6F, 0.75F);
         this.flash(w.accent, 0.8F);
         this.banner = w.name();
         this.bannerColor = w.accent;
         this.bannerFor = 0.0F;
      }

      if ((e & Hop.HIT) != 0) {
         Sounds.effect(Sounds.CRASH, 0.8F, 1.1F);
         this.sky.shake(1.7F);
         this.sky.burst(0.2F, h.y, 0.2F, 40, 4.2F, 0.8F, 0.06F, 9.0F, 0xFFFF7A7A, w.accent);
         this.flash(0xFFFFFFFF, 0.75F);
         Phone.rumble(1.0F);
      }

      if ((e & Hop.FELL) != 0) {
         Sounds.effect(Sounds.SLIDE, 0.7F, 0.6F);
         Phone.rumble(0.6F);
      }
   }

   private void finish() {
      if (this.ended) {
         return;
      }

      this.ended = true;
      earn(this.hop.gathered);
      this.before = (int)this.stored("best");
      this.record = this.hop.score > this.before;
      if (this.record) {
         this.store("best", this.hop.score);
      }

      this.store("flights", this.stored("flights") + 1L);
   }

   // ------------------------------------------------------------ Seiten

   private void homePage(Ui ui) {
      Canvas c = ui.c;
      World w = World.sky(0);
      c.vertical(0.0F, 0.0F, Canvas.W, 250.0F, 0.0F, 0x8C05030F, 0x0005030F);
      c.vertical(0.0F, 560.0F, Canvas.W, 284.0F, 0.0F, 0x0005030F, 0xD905030F);
      title(c, "SKYHOP", 54.0F, 5.0F, 142.0F, Look.WHITE, 0xFF5CC8FF);
      long best = this.stored("best");
      if (best > 0L) {
         best(c, Tx.t("Best ", "Rekord ") + Tx.number(best), 184.0F);
      } else {
         c.centered(Face.TEXT, 15.0F, Tx.t("Tap or press space to beat your wings", "Tippen oder Leertaste zum Flügelschlagen"), Canvas.W * 0.5F, 184.0F, 0xCCFFFFFF);
      }

      purse(c, shards(), 374.0F, 62.0F, 0.0F);
      this.musicButton(ui);
      boolean go = this.startButton(ui, Tx.t("Fly", "Fliegen"), w.accent);
      if (this.small(ui, "-wings", Icon.STAR, Tx.t("Wing color: ", "Flügelfarbe: ") + trail().title(), 40.0F, 310.0F)) {
         this.nextTrail(ui);
      }

      if (go) {
         this.start();
      }
   }

   /** Schaltet durch die Farben, die dem Spieler schon gehoeren; neue gibt es fuer Splitter im Laufspiel. */
   private void nextTrail(Ui ui) {
      Trail[] all = Trail.values();
      Trail now = trail();

      for (int i = 1; i <= all.length; i++) {
         Trail t = all[(now.ordinal() + i) % all.length];
         if (owns(t)) {
            if (t == now) {
               ui.toast(Tx.t("Get more colors for shards in Voidway", "Mehr Farben gibt es für Splitter in Voidway"));
            }

            trail(t);
            Sounds.play(Sounds.TICK);
            return;
         }
      }
   }

   private void hud(Ui ui) {
      Canvas c = ui.c;
      Hop h = this.hop;
      this.bump = Math.max(0.0F, this.bump - ui.dt * 5.0F);
      c.vertical(0.0F, 0.0F, Canvas.W, 190.0F, 0.0F, 0x7305030F, 0x0005030F);
      if (this.page == Page.FLY && h.started && !h.over && ui.iconButton(Ui.id("skyhop-pause"), Icon.PAUSE, 34.0F, 78.0F, 36.0F, Look.WHITE, 0x66060410)) {
         this.pause();
      }

      purse(c, h.gathered, 374.0F, 62.0F, 0.0F);
      if (h.started) {
         c.push();
         c.scale(1.0F + this.bump * this.bump * 0.22F, 195.0F, 104.0F);
         String s = Integer.toString(h.score);
         c.shadow(160.0F, 84.0F, 70.0F, 40.0F, 20.0F, 42.0F, 0x80060410);
         c.centered(Face.BOLD, 66.0F, s, 195.0F, 104.0F, Look.WHITE);
         c.pop();
      } else {
         float a = 0.65F + 0.35F * (float)Math.sin(ui.time * 4.0F);
         title(c, Tx.t("READY?", "BEREIT?"), 38.0F, 3.0F, 206.0F, Look.WHITE, World.sky(0).accent);
         c.icon(Icon.HAND, 195.0F, 560.0F, 46.0F, Look.alpha(0xFFFFFFFF, a));
         caption(c, Tx.t("Tap to beat your wings", "Tippen für einen Flügelschlag"), 15.5F, 606.0F, Look.alpha(0xFFFFFFFF, 0.6F + a * 0.4F));
      }

      this.bannerFor += ui.dt;
      if (this.bannerFor < 2.0F) {
         float in = Ui.ease(this.bannerFor / 0.22F);
         float out = 1.0F - Ui.ease((this.bannerFor - 1.55F) / 0.45F);
         c.push();
         c.alpha(in * out);
         c.scale(1.18F - 0.18F * in, 195.0F, 190.0F);
         title(c, this.banner.toUpperCase(Tx.locale()), 32.0F, 3.0F, 190.0F, Look.WHITE, this.bannerColor);
         c.pop();
      }

      if (this.wait > 0.0F && this.page == Page.FLY) {
         int n = (int)Math.ceil(this.wait / 0.6F);
         float k = this.wait / 0.6F % 1.0F;
         c.push();
         c.alpha(Math.min(1.0F, k * 3.0F));
         c.scale(1.0F + k * 0.35F, 195.0F, 300.0F);
         c.centered(Face.BOLD, 92.0F, Integer.toString(n), 195.0F, 300.0F, Look.WHITE);
         c.pop();
      }
   }

   private void pausePage(Ui ui) {
      Canvas c = ui.c;
      ui.block(Ui.id("skyhop-veil"), 0.0F, 0.0F, Canvas.W, Canvas.H - 26.0F);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0xA805030F);
      title(c, "PAUSE", 40.0F, 4.0F, 300.0F, Look.WHITE, World.sky(this.hop.world()).accent);
      if (this.wide(ui, "-on", Icon.PLAY, Tx.t("Continue", "Weiter"), 372.0F, true)) {
         this.resume();
      }

      if (this.wide(ui, "-again", Icon.REPEAT, Tx.t("Restart", "Neu starten"), 440.0F, false)) {
         this.start();
      }

      if (this.wide(ui, "-quit", Icon.HOME, Tx.t("Quit flight", "Flug beenden"), 508.0F, false)) {
         this.finish();
         this.home();
      }
   }

   private static Medal medal(int score) {
      Medal best = null;

      for (Medal m : MEDALS) {
         if (score >= m.from) {
            best = m;
         }
      }

      return best;
   }

   private void endPage(Ui ui) {
      Canvas c = ui.c;
      if (this.endFor == 0.0F && this.record) {
         Sounds.effect(Sounds.RECORD_BEST, 0.7F, 1.0F);
      }

      this.endFor += ui.dt;
      float in = 1.0F - (float)Math.pow(1.0F - Math.min(1.0F, this.endFor / 0.45F), 3.0);
      ui.block(Ui.id("skyhop-veil"), 0.0F, 0.0F, Canvas.W, Canvas.H - 26.0F);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.alpha(0xFF05030F, 0.58F * in));
      c.push();
      c.translate(0.0F, (1.0F - in) * 90.0F);
      c.alpha(in);
      int score = this.hop.score;
      title(c, this.record ? Tx.t("NEW BEST", "NEUER REKORD") : Tx.t("FLIGHT OVER", "FLUG VORBEI"), 31.0F, 2.5F, 176.0F, Look.WHITE, this.record ? 0xFFFFD66B : World.sky(this.hop.world()).accent);
      c.rect(28.0F, 214.0F, 334.0F, 236.0F, 30.0F, 0xB3130C28);
      c.stroke(28.0F, 214.0F, 334.0F, 236.0F, 30.0F, 1.0F, 0x26FFFFFF);
      Medal medal = medal(score);
      this.medal(c, medal, 112.0F, 304.0F, 54.0F, ui.time);
      c.centered(Face.BOLD, 14.0F, medal == null ? Tx.t("No medal yet", "Noch keine Medaille") : Tx.t(medal.en, medal.de), 112.0F, 382.0F, medal == null ? 0x80FFFFFF : Look.WHITE);
      Medal next = null;
      for (Medal m : MEDALS) {
         if (score < m.from) {
            next = m;
            break;
         }
      }

      String more = next == null ? Tx.t("Highest medal", "Höchste Medaille") : Tx.t(next.en + " at " + next.from, next.de + " ab " + next.from);
      c.centered(Face.TEXT, 12.5F, more, 112.0F, 402.0F, 0x99FFFFFF);
      c.centered(Face.BOLD, 13.0F, Tx.t("GATES", "TORE"), 268.0F, 246.0F, 0x99FFFFFF);
      c.centered(Face.BOLD, 52.0F, Integer.toString(Math.round(score * Ui.ease(this.endFor / 0.7F))), 268.0F, 286.0F, Look.WHITE);
      c.centered(Face.BOLD, 13.0F, Tx.t("BEST", "REKORD"), 268.0F, 336.0F, 0x99FFFFFF);
      c.centered(Face.BOLD, 26.0F, Tx.number(this.stored("best")), 268.0F, 360.0F, 0xFFFFD66B);
      c.icon(Icon.CRYSTAL, 250.0F, 404.0F, 17.0F, 0xFF8FF0FF);
      c.bold(15.0F, "+" + this.hop.gathered, 262.0F, 409.4F, Look.WHITE);
      if (this.wide(ui, "-again", Icon.REPEAT, Tx.t("Again", "Nochmal"), 478.0F, true)) {
         this.start();
      } else if (this.wide(ui, "-quit", Icon.HOME, Tx.t("Home", "Zur Startseite"), 546.0F, false)) {
         this.home();
      }

      c.pop();
      purse(c, shards(), 374.0F, 62.0F, 0.0F);
   }

   private void medal(Canvas c, Medal m, float cx, float cy, float r, float time) {
      if (m == null) {
         c.circle(cx, cy, r, 0x1AFFFFFF);
         c.ring(cx, cy, r - 1.5F, 3.0F, 0.0F, 1.0F, 0x33FFFFFF);
         c.icon(Icon.TROPHY, cx, cy, r * 0.8F, 0x40FFFFFF);
         return;
      }

      float shine = 0.5F + 0.5F * (float)Math.sin(time * 2.4F);
      c.shadow(cx - r, cy - r, r * 2.0F, r * 2.0F, r, 26.0F + shine * 12.0F, Look.alpha(m.light, 0.45F));
      c.diagonal(cx - r, cy - r, r * 2.0F, r * 2.0F, r, m.light, m.dark);
      c.diagonal(cx - r * 0.8F, cy - r * 0.8F, r * 1.6F, r * 1.6F, r * 0.8F, m.dark, m.light);
      c.icon(Icon.TROPHY, cx, cy + 1.5F, r * 0.86F, 0x66000000);
      c.icon(Icon.TROPHY, cx, cy, r * 0.86F, Look.WHITE);
   }

   @Override
   public float toastBottom() {
      return 640.0F;
   }
}
