package com.vexor.phone.apps;

import com.vexor.phone.Phone;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Feed;
import com.vexor.phone.net.Feed.Item;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.nio.file.Path;
import java.util.function.Consumer;

/** Neuer Beitrag: Foto zurechtruecken, Format waehlen, etwas dazu schreiben. */
final class ComposePage implements Leaf {
   /** Breite und Hoehe der Vorschau und des fertigen Fotos je Format: quadratisch, hoch, quer. */
   private static final float[][] SHAPES = {{350.0F, 350.0F, 1280.0F, 1280.0F}, {320.0F, 400.0F, 1280.0F, 1600.0F}, {362.0F, 203.6F, 1600.0F, 900.0F}};
   private static final int SIDE = 2400;
   private static final int MOVE = Ui.id("compose-move");
   private static final float TOP = 110.0F;
   private static final float TALL = 400.0F;
   private final Path source;
   private final Consumer<Item> done;
   private final Field text = new Field("", 300).many();
   private int shape = -1;
   private float cx = 0.5F;
   private float cy = 0.5F;
   private float zoom = 1.0F;
   private float shown = 1.0F;
   private float grabX;
   private float grabY;
   private float textHigh = 21.0F;
   private boolean sending;
   private Tex picture;

   ComposePage(Path source, Consumer<Item> done) {
      this.source = source;
      this.done = done;
      this.text.enter = () -> Phone.os.ui.focus(null);
   }

   boolean busy() {
      return this.sending;
   }

   void wheel(float steps) {
      if (!this.sending) {
         this.zoom = Math.max(1.0F, Math.min(5.0F, this.zoom * (float)Math.pow(1.13, steps)));
      }
   }

   @Override
   public void draw(Ui ui, Place place) {
      Canvas c = ui.c;
      this.picture = Pictures.file(this.source, SIDE);
      Tex t = this.picture;
      if (t != null && this.shape < 0) {
         float a = t.width / (float)t.height;
         this.shape = a > 1.35F ? 2 : a < 0.9F ? 1 : 0;
      }

      // Solange die Tastatur offen ist, rutscht alles hoch, bis der Text darueber steht.
      float want = Math.max(0.0F, TOP + TALL + 74.0F + 112.0F + 12.0F - (Canvas.H - ui.keyboard));
      float up = ui.keyboard < 1.0F ? 0.0F : want;
      c.push();
      c.translate(0.0F, -up);
      if (t != null) {
         this.preview(ui, t);
      } else if (Pictures.failed(this.source.toString(), SIDE)) {
         ui.empty(Icon.IMAGE, Tx.t("Cannot read this picture", "Dieses Bild geht nicht auf"), Tx.t("Save it as PNG or JPG and try again.", "Speichere es als PNG oder JPG und versuch es noch einmal."), 330.0F, Deeds.PINK);
      } else {
         ui.spinner(Canvas.W * 0.5F, TOP + TALL * 0.5F, 14.0F, Deeds.PINK);
      }

      float y = TOP + TALL + 18.0F;
      int now = Math.max(0, this.shape);
      int next = ui.segments(Ui.id("compose-shape"), new String[]{Tx.t("Square", "Quadrat"), Tx.t("Portrait", "Hoch"), Tx.t("Landscape", "Quer")}, now, 14.0F, y, Canvas.W - 28.0F);
      if (next != now && t != null && !this.sending) {
         this.shape = next;
      }

      this.caption(ui, y + 56.0F);
      c.pop();
      this.share(ui, t);
      if (ui.header(Tx.t("New picture", "Neues Bild"), true) && !this.sending) {
         place.back();
      }
   }

   private void preview(Ui ui, Tex t) {
      Canvas c = ui.c;
      float[] s = SHAPES[this.shape];
      float w = ui.anim(MOVE + 2, s[0], 16.0F);
      float h = ui.anim(MOVE + 4, s[1], 16.0F);
      float x = (Canvas.W - w) * 0.5F;
      float y = TOP + (TALL - h) * 0.5F;
      this.shown += (this.zoom - this.shown) * (1.0F - (float)Math.exp(-ui.dt * 18.0F));
      float k = Math.max(w / t.width, h / t.height) * this.shown;
      float vw = Math.min(1.0F, w / (t.width * k));
      float vh = Math.min(1.0F, h / (t.height * k));
      boolean held = ui.drag(MOVE, x, y, w, h) && !this.sending;
      if (held && ui.dragging()) {
         this.cx -= (ui.dragX() - this.grabX) / (t.width * k);
         this.cy -= (ui.dragY() - this.grabY) / (t.height * k);
      }

      this.grabX = held ? ui.dragX() : 0.0F;
      this.grabY = held ? ui.dragY() : 0.0F;
      this.cx = Math.max(vw * 0.5F, Math.min(1.0F - vw * 0.5F, this.cx));
      this.cy = Math.max(vh * 0.5F, Math.min(1.0F - vh * 0.5F, this.cy));
      c.shadow(x, y + 8.0F, w, h, 24.0F, 26.0F, Look.dark ? 0x80000000 : 0x33101426);
      c.opaque(t, x, y, w, h, 24.0F, this.cx - vw * 0.5F, this.cy - vh * 0.5F, this.cx + vw * 0.5F, this.cy + vh * 0.5F, -1);
      float lines = ui.anim(MOVE + 6, held && ui.dragging() ? 0.5F : 0.0F, 14.0F);
      if (lines > 0.01F) {
         int color = Look.alpha(Look.WHITE, lines);
         for (int i = 1; i < 3; i++) {
            c.rect(x + w * i / 3.0F, y, 1.0F, h, 0.0F, color);
            c.rect(x, y + h * i / 3.0F, w, 1.0F, 0.0F, color);
         }
      }
   }

   private void caption(Ui ui, float y) {
      Canvas c = ui.c;
      this.text.hint = Tx.t("Say something about it (optional)", "Schreib etwas dazu (wenn du magst)");
      c.rect(14.0F, y, Canvas.W - 28.0F, 112.0F, 21.0F, Look.card());
      c.clip(14.0F, y + 10.0F, Canvas.W - 28.0F, 80.0F);
      // Laengere Texte schieben sich nach oben, damit man sieht, was man gerade schreibt.
      float lift = Math.max(0.0F, this.textHigh - 78.0F);
      this.textHigh = ui.area(this.text, Ui.id("compose-text"), 32.0F, y + 12.0F - lift, Canvas.W - 64.0F, 78.0F, 15.5F, 21.0F);
      c.unclip();
      c.right(Face.TEXT, 11.5F, this.text.text().length() + " / 300", Canvas.W - 32.0F, y + 104.0F, Look.faint());
   }

   private void share(Ui ui, Tex t) {
      float y = Canvas.H - 88.0F;
      if (ui.keyboard > 1.0F) {
         return;
      }

      if (this.sending) {
         ui.spinner(Canvas.W * 0.5F - 58.0F, y + 23.0F, 11.0F, Deeds.PINK);
         ui.c.centered(Face.BOLD, 15.5F, Tx.t("Sharing …", "Wird geteilt …"), Canvas.W * 0.5F + 14.0F, y + 23.0F, Look.sub());
      } else if (ProfilePage.pink(ui, Ui.id("compose-go"), Tx.t("Share", "Teilen"), Icon.SEND, 14.0F, y, Canvas.W - 28.0F) && t != null) {
         this.send(t);
      }
   }

   private void send(Tex t) {
      float[] s = SHAPES[this.shape];
      float k = Math.max(s[0] / t.width, s[1] / t.height) * this.zoom;
      // Nie groesser, als das Foto selbst hergibt.
      float real = Math.max(256.0F, Math.min(s[2], s[0] / k));
      int w = Math.round(real);
      int h = Math.round(real * s[3] / s[2]);
      this.sending = true;
      Phone.os.ui.focus(null);
      Feed.publish(this.source, this.cx, this.cy, this.zoom, w, h, this.text.text().strip(), i -> {
         this.sending = false;
         if (i != null) {
            Sounds.play(Sounds.SENT);
            this.done.accept(i);
         }
      });
   }
}
