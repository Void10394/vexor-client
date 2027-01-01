package com.vexor.phone.games;

import com.vexor.phone.Phone;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;

/** Ablauf der schnellen Spiele: Startseite, Runde, Pause mit Anzaehlen, Ergebnis. Was darin passiert, sagt das Spiel selbst. */
abstract class Arcade extends GameApp {
   enum Page {
      HOME, PLAY, PAUSE, END
   }

   final int glow;
   Page page = Page.HOME;
   private float wait;
   private float endFor;
   private float overFor;
   private boolean ended;
   private boolean record;
   private boolean set;
   private String cheer = "";
   private float cheerFor = 9.0F;
   private int cheerColor;

   Arcade(String id, int song, int glow) {
      super(id, song);
      this.glow = glow;
   }

   /** Stellt alles fuer eine neue Runde auf. */
   abstract void reset();

   abstract void step(float dt);

   /** Zeichnet die Welt; dt ist 0, solange sie steht. */
   abstract void scene(Ui ui, float dt);

   abstract void hud(Ui ui);

   abstract boolean over();

   abstract long score();

   abstract long gathered();

   abstract String logo();

   /** Ein Satz auf der Startseite, solange es keinen Rekord gibt. */
   abstract String hint();

   /** Ueberschrift ueber der Punktzahl. */
   abstract String unit();

   /** Zeile unter der Punktzahl oder leer. */
   String detail() {
      return "";
   }

   /** Taste, die das Spiel selbst braucht. */
   boolean steer(int scancode, boolean down) {
      return false;
   }

   final boolean playing() {
      return this.page == Page.PLAY && this.wait <= 0.0F && !this.over();
   }

   final void cheer(String s, int color) {
      this.cheer = s;
      this.cheerColor = color;
      this.cheerFor = 0.0F;
   }

   // ------------------------------------------------------------ Ablauf

   private void start() {
      this.reset();
      this.page = Page.PLAY;
      this.wait = 0.0F;
      this.overFor = 0.0F;
      this.endFor = 0.0F;
      this.ended = false;
      this.record = false;
      this.cheerFor = 9.0F;
      Sounds.effect(Sounds.START, 0.6F, 1.1F);
   }

   private void home() {
      this.page = Page.HOME;
      this.cheerFor = 9.0F;
      this.reset();
   }

   private void resume() {
      this.page = Page.PLAY;
      this.wait = 1.8F;
   }

   @Override
   void pause() {
      if (this.page == Page.PLAY && !this.over()) {
         this.page = Page.PAUSE;
      }
   }

   @Override
   void forget() {
      this.home();
   }

   @Override
   float loud() {
      return this.page == Page.PLAY ? 0.40F : this.page == Page.HOME ? 0.34F : 0.18F;
   }

   private void finish() {
      if (this.ended) {
         return;
      }

      this.ended = true;
      earn(this.gathered());
      this.record = this.score() > this.stored("best");
      if (this.record) {
         this.store("best", this.score());
      }

      this.store("rounds", this.stored("rounds") + 1L);
   }

   @Override
   public boolean back() {
      if (this.page == Page.HOME) {
         return false;
      }

      if (this.page == Page.PLAY) {
         this.pause();
      } else {
         this.home();
      }

      return true;
   }

   @Override
   public boolean key(int scancode, boolean down) {
      if (this.page == Page.PLAY) {
         if (scancode == 19) {
            if (down) {
               this.pause();
            }

            return true;
         }

         return this.steer(scancode, down && this.wait <= 0.0F);
      }

      if (!down) {
         this.steer(scancode, false);
      }

      if (scancode != 44 && scancode != 40 && scancode != 88) {
         return false;
      }

      if (down) {
         if (this.page == Page.PAUSE) {
            this.resume();
         } else if (this.page == Page.HOME || this.endFor > 0.7F) {
            this.start();
         }
      }

      return true;
   }

   // ------------------------------------------------------------ Bild

   @Override
   public void draw(Ui ui) {
      if (!this.set) {
         this.set = true;
         this.reset();
      }

      this.music();
      float dt = Math.min(0.05F, ui.dt);
      float moving = 0.0F;
      if (this.page == Page.PLAY) {
         if (this.wait > 0.0F) {
            this.wait = Math.max(0.0F, this.wait - dt);
         } else if (Phone.open()) {
            moving = dt;
            this.step(dt);
         }

         if (this.over()) {
            this.finish();
            this.overFor += dt;
            if (this.overFor > 1.1F) {
               this.page = Page.END;
            }
         }
      } else if (this.page == Page.HOME) {
         moving = dt;
      }

      this.scene(ui, moving);
      this.drawFlash(ui);
      switch (this.page) {
         case HOME -> this.homePage(ui);
         case PLAY -> {
            this.hud(ui);
            this.over(ui);
         }
         case PAUSE -> {
            this.hud(ui);
            this.pausePage(ui);
         }
         case END -> this.endPage(ui);
      }
   }

   /** Zurufe und Anzaehlen ueber dem laufenden Spiel. */
   private void over(Ui ui) {
      Canvas c = ui.c;
      if (!this.over() && ui.iconButton(Ui.id(this.id + "-pause"), Icon.PAUSE, 34.0F, 78.0F, 36.0F, Look.WHITE, 0x66060410)) {
         this.pause();
      }

      this.cheerFor += ui.dt;
      if (this.cheerFor < 1.5F) {
         float in = Ui.ease(this.cheerFor / 0.18F);
         c.push();
         c.alpha(in * (1.0F - Ui.ease((this.cheerFor - 1.0F) / 0.5F)));
         c.scale(1.2F - 0.2F * in, 195.0F, 236.0F);
         title(c, this.cheer, 30.0F, 2.0F, 236.0F, Look.WHITE, this.cheerColor);
         c.pop();
      }

      if (this.wait > 0.0F) {
         float k = this.wait / 0.6F % 1.0F;
         c.push();
         c.alpha(Math.min(1.0F, k * 3.0F));
         c.scale(1.0F + k * 0.35F, 195.0F, 340.0F);
         c.centered(Face.BOLD, 92.0F, Integer.toString((int)Math.ceil(this.wait / 0.6F)), 195.0F, 340.0F, Look.WHITE);
         c.pop();
      }
   }

   private void homePage(Ui ui) {
      Canvas c = ui.c;
      c.vertical(0.0F, 0.0F, Canvas.W, 260.0F, 0.0F, 0xA605030F, 0x0005030F);
      c.vertical(0.0F, 560.0F, Canvas.W, 284.0F, 0.0F, 0x0005030F, 0xD905030F);
      title(c, this.logo(), 44.0F, 3.0F, 150.0F, Look.WHITE, this.glow);
      long best = this.stored("best");
      if (best > 0L) {
         best(c, Tx.t("Best ", "Rekord ") + Tx.number(best), 192.0F);
      }

      c.paragraph(Face.TEXT, 15.0F, this.hint(), 40.0F, best > 0L ? 224.0F : 198.0F, Canvas.W - 80.0F, 20.0F, 0xE6FFFFFF, true);
      purse(c, shards(), 374.0F, 62.0F, 0.0F);
      this.musicButton(ui);
      if (this.startButton(ui, Tx.t("Play", "Spielen"), this.glow)) {
         this.start();
      }
   }

   private void pausePage(Ui ui) {
      Canvas c = ui.c;
      ui.block(Ui.id(this.id + "-veil"), 0.0F, 0.0F, Canvas.W, Canvas.H - 26.0F);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0xA805030F);
      title(c, "PAUSE", 40.0F, 4.0F, 300.0F, Look.WHITE, this.glow);
      if (this.wide(ui, "-on", Icon.PLAY, Tx.t("Continue", "Weiter"), 372.0F, true)) {
         this.resume();
      } else if (this.wide(ui, "-again", Icon.REPEAT, Tx.t("Restart", "Neu starten"), 440.0F, false)) {
         this.start();
      } else if (this.wide(ui, "-quit", Icon.HOME, Tx.t("End round", "Runde beenden"), 508.0F, false)) {
         this.finish();
         this.home();
      }
   }

   private void endPage(Ui ui) {
      Canvas c = ui.c;
      if (this.endFor == 0.0F && this.record) {
         Sounds.effect(Sounds.RECORD_BEST, 0.7F, 1.0F);
      }

      this.endFor += ui.dt;
      float in = 1.0F - (float)Math.pow(1.0F - Math.min(1.0F, this.endFor / 0.45F), 3.0);
      ui.block(Ui.id(this.id + "-veil"), 0.0F, 0.0F, Canvas.W, Canvas.H - 26.0F);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.alpha(0xFF05030F, 0.62F * in));
      c.push();
      c.translate(0.0F, (1.0F - in) * 90.0F);
      c.alpha(in);
      title(c, this.record ? Tx.t("NEW BEST", "NEUER REKORD") : Tx.t("ROUND OVER", "RUNDE VORBEI"), 31.0F, 2.5F, 190.0F, Look.WHITE, this.record ? 0xFFFFD66B : this.glow);
      c.rect(40.0F, 228.0F, 310.0F, 214.0F, 30.0F, 0xB3130C28);
      c.stroke(40.0F, 228.0F, 310.0F, 214.0F, 30.0F, 1.0F, 0x26FFFFFF);
      c.centered(Face.BOLD, 13.0F, this.unit(), 195.0F, 262.0F, 0x99FFFFFF);
      c.centered(Face.BOLD, 64.0F, Tx.number(Math.round(this.score() * (double)Ui.ease(this.endFor / 0.7F))), 195.0F, 308.0F, Look.WHITE);
      c.centered(Face.TEXT, 14.0F, this.detail(), 195.0F, 356.0F, 0xB3FFFFFF);
      best(c, Tx.t("Best ", "Rekord ") + Tx.number(this.stored("best")), 384.0F);
      c.icon(Icon.CRYSTAL, 178.0F, 416.0F, 17.0F, 0xFF8FF0FF);
      c.bold(15.0F, "+" + this.gathered(), 190.0F, 421.4F, Look.WHITE);
      if (this.wide(ui, "-again", Icon.REPEAT, Tx.t("Again", "Nochmal"), 470.0F, true)) {
         this.start();
      } else if (this.wide(ui, "-quit", Icon.HOME, Tx.t("Home", "Zur Startseite"), 538.0F, false)) {
         this.home();
      }

      c.pop();
      purse(c, shards(), 374.0F, 62.0F, 0.0F);
   }

   // ------------------------------------------------------------ Bausteine

   static void points(Canvas c, String s, float bump) {
      c.push();
      c.scale(1.0F + bump * bump * 0.2F, 195.0F, 88.0F);
      float w = com.vexor.phone.gfx.Type.width(Face.BOLD, 46.0F, s);
      c.shadow(195.0F - w * 0.5F, 74.0F, w, 28.0F, 14.0F, 30.0F, 0x99060410);
      c.centered(Face.BOLD, 46.0F, s, 195.0F, 88.0F, Look.WHITE);
      c.pop();
   }

   /** Ein Block aus dem Texturenpaket als Quadrat. */
   static void block(Canvas c, Tex tex, int block, float x, float y, float s, float r, int color) {
      float u = Blocks.u(block, 0);
      float v = Blocks.v(block, 0);
      float half = Blocks.span() * 0.5F;
      c.image(tex, x, y, s, s, r, u, v, u + half, v + half, color);
   }

   @Override
   public float toastBottom() {
      return 640.0F;
   }
}
