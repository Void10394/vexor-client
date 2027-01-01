package com.vexor.phone.apps;

import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.cam.Shots;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Remote;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Spring;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.Minecraft;

/** Ein Foto im ganzen Bild. Es waechst aus seiner Vorschau heraus; Mausrad zoomt, nach unten ziehen schliesst. */
final class Viewer {
   private static final int VIEW = Ui.id("viewer");
   private static final int SIDE = 1688;
   private final Spring grow = new Spring(0.0F);
   /** Kennung auf dem Vexor-Server oder leer. */
   private String id = "";
   private Path file;
   private String title = "";
   private boolean shown;
   private boolean bars = true;
   private float x;
   private float y;
   private float w;
   private float h;
   private float zoom = 1.0F;
   private float panX;
   private float panY;
   private float grabX;
   private float grabY;

   /** @param x Stelle der Vorschau auf dem Bildschirm */
   void open(String id, Path file, String title, float x, float y, float w, float h) {
      this.id = id;
      this.file = file;
      this.title = title;
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
      this.shown = true;
      this.bars = true;
      this.grow.jump(0.0F);
      this.reset();
   }

   private void reset() {
      this.zoom = 1.0F;
      this.panX = 0.0F;
      this.panY = 0.0F;
   }

   boolean shown() {
      return this.shown;
   }

   /** @return true, wenn es etwas zu schliessen gab */
   boolean close() {
      boolean was = this.shown;
      this.shown = false;
      this.reset();
      return was;
   }

   void vanish() {
      this.close();
      this.grow.jump(0.0F);
   }

   boolean wheel(float steps) {
      if (!this.shown) {
         return false;
      }

      this.zoom = Math.max(1.0F, Math.min(6.0F, this.zoom * (float)Math.pow(1.2, steps)));
      if (this.zoom < 1.05F) {
         this.reset();
      }

      return true;
   }

   private Tex picture(int side) {
      return this.file != null ? Pictures.file(this.file, side) : Remote.photo(this.id, side);
   }

   /** Liegt ueber allem, was die App vorher gezeichnet hat. */
   void draw(Ui ui) {
      this.grow.step(this.shown ? 1.0F : 0.0F, 18.0F, ui.dt);
      if (!this.shown && this.grow.pos < 0.01F) {
         return;
      }

      Canvas c = ui.c;
      float k = Ui.ease(this.grow.pos);
      boolean was = ui.passive;
      ui.passive = was || !this.shown;
      ui.block(VIEW + 2, 0.0F, 0.0F, Canvas.W, Canvas.H);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.alpha(0xFF000000, k));
      boolean held = ui.drag(VIEW, 0.0F, 40.0F, Canvas.W, Canvas.H - 66.0F);
      float fall = 0.0F;
      if (this.zoom > 1.0F) {
         if (held && ui.dragging()) {
            this.panX += ui.dragX() - this.grabX;
            this.panY += ui.dragY() - this.grabY;
         }

         this.grabX = held ? ui.dragX() : 0.0F;
         this.grabY = held ? ui.dragY() : 0.0F;
      } else if (held && ui.dragging()) {
         fall = Math.max(0.0F, ui.dragY());
      }

      if (ui.dropped(VIEW) && this.zoom <= 1.0F && ui.dragY() > 100.0F) {
         this.close();
      } else if (ui.tappedOn(VIEW)) {
         this.bars = !this.bars;
      }

      Tex big = this.picture(SIDE);
      Tex t = big != null ? big : this.picture(600);
      if (t != null) {
         float aspect = t.width / (float)t.height;
         float fw = Math.min(Canvas.W, (Canvas.H - 40.0F) * aspect);
         float fh = fw / aspect;
         float fx = (Canvas.W - fw) * 0.5F;
         float fy = (Canvas.H - fh) * 0.5F;
         c.push();
         c.translate(0.0F, fall * 0.8F);
         float z = ui.anim(VIEW + 4, this.zoom, 18.0F) * (1.0F - Math.min(0.25F, fall / 900.0F));
         if (this.zoom > 1.0F) {
            float mx = Math.max(0.0F, (fw * z - Canvas.W) * 0.5F);
            float my = Math.max(0.0F, (fh * z - Canvas.H) * 0.5F);
            this.panX = Math.max(-mx, Math.min(mx, this.panX));
            this.panY = Math.max(-my, Math.min(my, this.panY));
            c.translate(this.panX, this.panY);
         }

         c.scale(z, Canvas.W * 0.5F, Canvas.H * 0.5F);
         c.cover(t, this.x + (fx - this.x) * k, this.y + (fy - this.y) * k, this.w + (fw - this.w) * k, this.h + (fh - this.h) * k, 16.0F * (1.0F - k), true);
         c.pop();
      } else {
         ui.spinner(Canvas.W * 0.5F, Canvas.H * 0.5F, 14.0F, 0xB3FFFFFF);
      }

      float a = ui.anim(VIEW + 6, this.bars && this.shown && fall < 4.0F ? 1.0F : 0.0F, 16.0F) * k;
      if (a > 0.01F) {
         ui.passive = was || !this.shown || !this.bars;
         c.push();
         c.alpha(a);
         c.vertical(0.0F, 0.0F, Canvas.W, 118.0F, 0.0F, 0xB3000000, 0x00000000);
         if (ui.iconButton(VIEW + 8, Icon.BACK, 26.0F, 74.0F, 24.0F, Look.WHITE, 0)) {
            this.close();
         }

         c.centered(Face.BOLD, 15.0F, Type.fit(Face.BOLD, 15.0F, this.title, 240.0F), Canvas.W * 0.5F, 74.0F, Look.WHITE);
         if (this.file == null && ui.iconButton(VIEW + 10, Icon.DOWNLOAD, Canvas.W - 32.0F, 74.0F, 23.0F, Look.WHITE, 0)) {
            this.keep();
         }

         c.pop();
      }

      ui.passive = was;
   }

   /** Legt eine Kopie zu den eigenen Fotos. */
   private void keep() {
      Path from = Remote.file(this.id);
      if (from == null) {
         return;
      }

      String name = "Vexor " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH.mm.ss")) + ".jpg";
      Pictures.background(() -> {
         boolean done;

         try {
            Files.createDirectories(Shots.DIR);
            Files.copy(from, Shots.DIR.resolve(name));
            done = true;
         } catch (IOException e) {
            Data.LOG.warn("[Vexor] Handy: Foto laesst sich nicht sichern: {}", e.toString());
            done = false;
         }

         boolean good = done;
         Minecraft.getInstance().execute(() -> {
            Shots.refresh();
            Phone.os.ui.toast(good ? Tx.t("Saved to Photos", "In „Fotos“ gesichert") : Tx.t("Could not be saved", "Ließ sich nicht sichern"));
         });
      });
   }
}
