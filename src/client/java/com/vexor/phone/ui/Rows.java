package com.vexor.phone.ui;

import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;

/** Gruppen von Zeilen, wie sie Einstellungen brauchen. Zaehlt die Hoehe selbst mit. */
public final class Rows {
   private static final float X = 16.0F;
   private static final float W = Canvas.W - 32.0F;
   private static final float ROW = 54.0F;
   private final Ui ui;
   private final Canvas c;
   private final String name;
   private float y;
   private int left;
   private int index;

   public Rows(Ui ui, String name, float y) {
      this.ui = ui;
      this.c = ui.c;
      this.name = name;
      this.y = y;
   }

   public float y() {
      return this.y;
   }

   public void space(float h) {
      this.y += h;
   }

   public void title(String s) {
      this.y += 14.0F;
      this.c.bold(13.5F, s, X + 6.0F, this.y + 13.0F, Look.sub());
      this.y += 24.0F;
   }

   /** Kleiner grauer Text unter einer Gruppe. */
   public void note(String s) {
      this.y += 8.0F;
      this.y += this.c.paragraph(Face.TEXT, 12.5F, s, X + 6.0F, this.y + 10.0F, W - 12.0F, 17.0F, Look.faint(), false) + 6.0F;
   }

   /** Beginnt eine Karte mit so vielen Zeilen. */
   public void group(int rows) {
      this.c.rect(X, this.y, W, rows * ROW, 20.0F, Look.card());
      this.left = rows;
   }

   private int id() {
      return Ui.id(this.name, this.index);
   }

   private float base(Icon icon, int color, String label, int textColor) {
      float at = this.y;
      this.index++;
      float tx = X + 18.0F;
      if (icon != null) {
         this.c.tile(X + 14.0F, at + 12.0F, 30.0F, 30.0F, 9.0F, Canvas.mix(color, 0xFFFFFFFF, 0.18F), color);
         this.c.icon(icon, X + 29.0F, at + 27.0F, 18.0F, 0xFFFFFFFF);
         tx = X + 56.0F;
      }

      this.c.text(16.0F, label, tx, at + 32.7F, textColor);
      if (--this.left > 0) {
         this.c.rect(tx, at + ROW - 0.75F, X + W - tx, 0.75F, 0.0F, Look.line());
      }

      this.y += ROW;
      return at;
   }

   private void press(int id, float at) {
      float p = this.ui.press(id);
      if (p > 0.01F) {
         this.c.rect(X + 4.0F, at + 4.0F, W - 8.0F, ROW - 8.0F, 16.0F, Look.alpha(Look.dark ? 0xFFFFFFFF : 0xFF000000, p * 0.07F));
      }
   }

   /** Zeile mit Wert und Pfeil; liefert true beim Antippen. */
   public boolean row(Icon icon, int color, String label, String value) {
      int id = this.id();
      float at = this.y;
      boolean hit = this.ui.tap(id, X, at, W, ROW);
      this.press(id, at);
      this.base(icon, color, label, Look.text());
      this.c.icon(Icon.FORWARD, X + W - 20.0F, at + 27.0F, 14.0F, Look.faint());
      if (value != null && !value.isEmpty()) {
         float room = W - 120.0F - Type.width(Face.TEXT, 16.0F, label);
         this.c.right(Face.TEXT, 15.0F, Type.fit(Face.TEXT, 15.0F, value, Math.max(60.0F, room)), X + W - 34.0F, at + 32.4F, Look.sub());
      }

      return hit;
   }

   /** Zeile, die nur etwas zeigt. */
   public void info(Icon icon, int color, String label, String value) {
      float at = this.base(icon, color, label, Look.text());
      this.c.right(Face.TEXT, 15.0F, value, X + W - 18.0F, at + 32.4F, Look.sub());
   }

   public boolean toggle(Icon icon, int color, String label, boolean on) {
      int id = this.id();
      float at = this.y;
      boolean hit = this.ui.tap(id, X, at, W - 66.0F, ROW);
      this.press(id, at);
      this.base(icon, color, label, Look.text());
      return hit | this.ui.toggle(id + 40, on, X + W - 64.0F, at + 12.0F);
   }

   /** Zeile mit Regler auf ganzer Breite; der Wert liegt zwischen 0 und 1. */
   public float slider(Icon icon, float value) {
      int id = this.id();
      this.index++;
      float at = this.y;
      this.c.icon(icon, X + 27.0F, at + 27.0F, 20.0F, Look.sub());
      value = this.ui.slider(id, value, X + 58.0F, at + 24.0F, W - 84.0F);
      if (--this.left > 0) {
         this.c.rect(X + 18.0F, at + ROW - 0.75F, W - 18.0F, 0.75F, 0.0F, Look.line());
      }

      this.y += ROW;
      return value;
   }

   /** Wurde der letzte Regler gerade losgelassen? */
   public boolean settled() {
      int id = Ui.id(this.name, this.index - 1);
      return this.ui.dropped(id) || this.ui.tappedOn(id);
   }

   public boolean action(Icon icon, String label, boolean danger) {
      int id = this.id();
      float at = this.y;
      boolean hit = this.ui.tap(id, X, at, W, ROW);
      this.press(id, at);
      this.index++;
      int color = danger ? Look.RED : Look.accent;
      if (icon != null) {
         this.c.icon(icon, X + 29.0F, at + 27.0F, 21.0F, color);
      }

      this.c.text(16.0F, label, X + (icon == null ? 18.0F : 56.0F), at + 32.7F, color);
      if (--this.left > 0) {
         this.c.rect(X + 56.0F, at + ROW - 0.75F, W - 56.0F, 0.75F, 0.0F, Look.line());
      }

      this.y += ROW;
      return hit;
   }

   /** Auswahlzeile mit Haken. */
   public boolean choice(String label, boolean on) {
      int id = this.id();
      float at = this.y;
      boolean hit = this.ui.tap(id, X, at, W, ROW);
      this.press(id, at);
      this.base(null, 0, label, Look.text());
      if (on) {
         this.c.icon(Icon.CHECK, X + W - 24.0F, at + 27.0F, 19.0F, Look.accent);
      }

      return hit;
   }
}
