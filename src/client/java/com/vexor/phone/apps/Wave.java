package com.vexor.phone.apps;

import com.vexor.phone.audio.Memo;
import com.vexor.phone.audio.Player;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;

/** Eine Sprachnachricht als Reihe von Balken. Sie zeigen, wie weit sie abgespielt ist; ein Tipp oder Ziehen springt an die Stelle. */
final class Wave {
   private static final float[] STILL = new float[Memo.BARS];
   final Memo memo;
   final Player player;
   private float part;

   Wave(Memo memo) {
      this.memo = memo;
      this.player = new Player(memo);
   }

   /** Spielt sie gerade? Sagt auch, warum nichts zu hoeren ist. */
   boolean playing(Ui ui) {
      boolean on = this.player.playing();
      if (this.player.silent()) {
         ui.toast(Tx.t("No speakers or headphones found.", "Keine Lautsprecher oder Kopfhörer gefunden."));
      }

      return on;
   }

   /**
    * @param on Farbe des Teils, der schon zu hoeren war
    * @param off Farbe des Rests
    */
   void draw(Ui ui, int id, float x, float y, float w, float h, int on, int off) {
      boolean held = ui.drag(id, x - 6.0F, y, w + 12.0F, h);
      this.part = this.player.part();
      if (held || ui.dropped(id)) {
         float left = ui.c.outX(x, y);
         this.part = Math.max(0.0F, Math.min(1.0F, (ui.pointerX() - left) / (ui.c.outX(x + w, y) - left)));
         if (!held) {
            this.player.seek(this.part);
         }
      }

      bars(ui.c, this.memo.shape, this.part, x, y, w, h, on, off);
   }

   /** Platzhalter, solange der Ton noch unterwegs ist. */
   static void still(Canvas c, float x, float y, float w, float h, int color) {
      bars(c, STILL, 0.0F, x, y, w, h, color, color);
   }

   private static void bars(Canvas c, float[] shape, float part, float x, float y, float w, float h, int on, int off) {
      float step = w / shape.length;
      float thick = step * 0.56F;
      for (int i = 0; i < shape.length; i++) {
         float tall = Math.max(thick, h * shape[i]);
         float k = Math.max(0.0F, Math.min(1.0F, part * shape.length - i));
         c.rect(x + i * step + (step - thick) * 0.5F, y + (h - tall) * 0.5F, thick, tall, thick * 0.5F, Canvas.mix(off, on, k));
      }
   }

   /** Wo sie gerade steht, zum Beispiel 0:03. */
   String now() {
      return Tx.duration((long)(this.part * this.memo.seconds() + 0.05F));
   }

   String length() {
      return length(this.memo.seconds());
   }

   static String length(float seconds) {
      return Tx.duration(Math.max(1, Math.round(seconds)));
   }
}
