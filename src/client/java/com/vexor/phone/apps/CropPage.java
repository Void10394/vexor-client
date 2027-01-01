package com.vexor.phone.apps;

import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import com.vexor.phone.ui.Walls;
import java.nio.file.Path;
import org.joml.Vector4f;

/** Rueckt ein Bild fuer den Hintergrund zurecht: ziehen, vergroessern, weichzeichnen, abdunkeln. Die Uhr liegt schon darueber. */
final class CropPage {
   private static final Vector4f BLACK = new Vector4f(0.0F, 0.0F, 0.0F, 1.0F);
   private static final int SIDE = 2400;
   private static final int MOVE = Ui.id("crop-move");
   private static final float PANEL = 640.0F;
   final Path source;
   private final Canvas helper;
   private Tex sharp;
   private Tex soft;
   /** Mitte des Ausschnitts, 0 bis 1 ueber das ganze Bild. */
   private float cx = 0.5F;
   private float cy = 0.5F;
   private float zoom = 1.0F;
   private float shown = 1.0F;
   private float grabX;
   private float grabY;
   private boolean blur;
   private boolean dim;
   private boolean saving;

   CropPage(Path source, Canvas helper) {
      this.source = source;
      this.helper = helper;
   }

   /** Was die Seite vom Spieler will. */
   interface Result {
      void set(CropPage page);

      void cancel();
   }

   float x() {
      return this.cx;
   }

   float y() {
      return this.cy;
   }

   float zoom() {
      return this.zoom;
   }

   boolean blur() {
      return this.blur;
   }

   boolean dim() {
      return this.dim;
   }

   void saving(boolean on) {
      this.saving = on;
   }

   boolean saving() {
      return this.saving;
   }

   void wheel(float steps) {
      if (!this.saving) {
         this.zoom = Math.max(1.0F, Math.min(5.0F, this.zoom * (float)Math.pow(1.13, steps)));
      }
   }

   void close() {
      if (this.sharp != null) {
         this.sharp.close();
         this.soft.close();
         this.sharp = null;
         this.soft = null;
      }
   }

   void draw(Ui ui, Result out) {
      Canvas c = ui.c;
      ui.block(MOVE + 2, 0.0F, 0.0F, Canvas.W, Canvas.H);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0xFF000000);
      Tex t = Pictures.file(this.source, SIDE);
      boolean failed = t == null && Pictures.failed(this.source.toString(), SIDE);
      if (t != null) {
         this.picture(ui, t);
      } else if (failed) {
         c.icon(Icon.IMAGE, Canvas.W * 0.5F, 350.0F, 44.0F, 0x8CFFFFFF);
         c.centered(Face.BOLD, 18.0F, Tx.t("Cannot read this picture", "Dieses Bild geht nicht auf"), Canvas.W * 0.5F, 404.0F, Look.WHITE);
         c.paragraph(
            Face.TEXT, 14.5F, Tx.t("Save it as PNG or JPG and try again.", "Speichere es als PNG oder JPG und versuch es noch einmal."),
            50.0F, 436.0F, Canvas.W - 100.0F, 20.0F, 0xB3FFFFFF, true
         );
      } else {
         ui.spinner(Canvas.W * 0.5F, 420.0F, 15.0F, 0xCCFFFFFF);
      }

      this.controls(ui, t != null, out);
   }

   private void picture(Ui ui, Tex t) {
      Canvas c = ui.c;
      this.shown += (this.zoom - this.shown) * (1.0F - (float)Math.exp(-ui.dt * 18.0F));
      float s = Math.max(Canvas.W / t.width, Canvas.H / t.height) * this.shown;
      float vw = Canvas.W / (t.width * s);
      float vh = Canvas.H / (t.height * s);
      boolean held = ui.drag(MOVE, 0.0F, 44.0F, Canvas.W, PANEL - 44.0F) && !this.saving;
      if (held && ui.dragging()) {
         this.cx -= (ui.dragX() - this.grabX) / (t.width * s);
         this.cy -= (ui.dragY() - this.grabY) / (t.height * s);
      }

      this.grabX = held ? ui.dragX() : 0.0F;
      this.grabY = held ? ui.dragY() : 0.0F;
      this.cx = Math.max(vw * 0.5F, Math.min(1.0F - vw * 0.5F, this.cx));
      this.cy = Math.max(vh * 0.5F, Math.min(1.0F - vh * 0.5F, this.cy));
      if (this.sharp == null) {
         this.sharp = Tex.target("crop", (int)Canvas.W * Canvas.SCALE, (int)Canvas.H * Canvas.SCALE, false);
         this.soft = Tex.target("crop soft", (int)Canvas.W / 2, (int)Canvas.H / 2, false);
      }

      this.helper.begin(this.sharp);
      this.helper.image(t, 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, this.cx - vw * 0.5F, this.cy - vh * 0.5F, this.cx + vw * 0.5F, this.cy + vh * 0.5F, -1);
      if (this.dim) {
         this.helper.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Walls.DIM);
      }

      this.helper.end(BLACK);
      if (this.blur) {
         this.helper.begin(this.soft);
         this.helper.wallpaper(100, -1, 0, 0.0F, this.sharp);
         this.helper.end(BLACK);
      }

      c.opaque(this.blur ? this.soft : this.sharp, 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, -1);
      // So liegt spaeter die Uhr darauf.
      float away = ui.anim(MOVE + 4, held && ui.dragging() ? 0.35F : 1.0F, 12.0F);
      c.push();
      c.alpha(away);
      c.centered(Face.TEXT, 18.0F, Tx.today(), Canvas.W * 0.5F, 122.0F, 0xF2FFFFFF);
      c.centered(Face.CLOCK, 104.0F, Tx.clock(), Canvas.W * 0.5F, 190.0F, Look.WHITE);
      c.pop();
   }

   private void controls(Ui ui, boolean ready, Result out) {
      Canvas c = ui.c;
      c.vertical(0.0F, PANEL - 90.0F, Canvas.W, 90.0F, 0.0F, 0x00000000, 0xA6000000);
      c.vertical(0.0F, PANEL, Canvas.W, Canvas.H - PANEL, 0.0F, 0xA6000000, 0xD9000000);
      if (ready) {
         c.centered(Face.TEXT, 14.0F, Tx.t("Drag to move, mouse wheel to zoom", "Ziehen zum Verschieben, Mausrad zum Vergrößern"), Canvas.W * 0.5F, PANEL + 2.0F, 0xD9FFFFFF);
         if (this.option(ui, 0, Icon.CLOUD, Tx.t("Blur", "Weich"), this.blur)) {
            this.blur = !this.blur;
         }

         if (this.option(ui, 1, Icon.MOON, Tx.t("Darker", "Dunkler"), this.dim)) {
            this.dim = !this.dim;
         }
      }

      if (ui.button(Ui.id("crop-no"), Tx.t("Cancel", "Abbrechen"), 20.0F, 760.0F, 168.0F, 48.0F, Ui.SECONDARY) && !this.saving) {
         out.cancel();
      }

      if (this.saving) {
         ui.spinner(286.0F, 784.0F, 12.0F, Look.WHITE);
      } else if (ui.button(Ui.id("crop-yes"), Tx.t("Use picture", "Festlegen"), null, 202.0F, 760.0F, 168.0F, 48.0F, Ui.PRIMARY, ready)) {
         out.set(this);
      }
   }

   private boolean option(Ui ui, int index, Icon icon, String name, boolean on) {
      Canvas c = ui.c;
      float x = 20.0F + index * 182.0F;
      float y = PANEL + 34.0F;
      int id = Ui.id("crop-option", index);
      boolean hit = ui.tap(id, x, y, 168.0F, 52.0F) && !this.saving;
      float t = ui.anim(id + 2, on ? 1.0F : 0.0F, 18.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.04F, x + 84.0F, y + 26.0F);
      c.rect(x, y, 168.0F, 52.0F, 17.0F, Canvas.mix(0x33FFFFFF, 0xF2FFFFFF, t));
      int ink = t > 0.5F ? 0xFF14161F : Look.WHITE;
      c.icon(icon, x + 34.0F, y + 26.0F, 21.0F, ink);
      c.bold(15.5F, name, x + 54.0F, y + 31.6F, ink);
      c.pop();
      return hit;
   }
}
