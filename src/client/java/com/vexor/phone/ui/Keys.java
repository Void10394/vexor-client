package com.vexor.phone.ui;

import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type.Face;

/** Bildschirmtastatur. Erscheint, sobald ein Textfeld offen ist; die echte Tastatur funktioniert gleichzeitig. */
final class Keys {
   static final float HEIGHT = 286.0F;
   private static final String[] LETTERS_DE = {"qwertzuiopü", "asdfghjklöä", "yxcvbnm"};
   private static final String[] LETTERS_EN = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
   private static final String[] NUMBERS = {"1234567890", "-/:;()€&@\"", ".,?!'_#"};
   private static final String[] MORE = {"[]{}#%^*+=", "_\\|~<>$£§°", ".,?!'•…"};
   private int page;
   private boolean shift;

   void draw(Ui ui) {
      Field f = ui.focus();
      float t = ui.anim(Ui.id("keyboard"), f != null ? 1.0F : 0.0F, 16.0F);
      ui.keyboard = t * HEIGHT;
      if (t < 0.005F) {
         this.page = 0;
         this.shift = false;
         return;
      }

      Canvas c = ui.c;
      float top = Canvas.H - HEIGHT * t;
      c.push();
      c.translate(0.0F, top);
      ui.block(Ui.id("keys-back"), 0.0F, 0.0F, Canvas.W, HEIGHT);
      c.rect(0.0F, 0.0F, Canvas.W, HEIGHT + 2.0F, 0.0F, Look.dark ? 0xFF1A1C26 : 0xFFD3D6E0);
      c.rect(0.0F, 0.0F, Canvas.W, 0.75F, 0.0F, Look.line());
      String[] rows = this.page == 0 ? Tx.german ? LETTERS_DE : LETTERS_EN : this.page == 1 ? NUMBERS : MORE;

      for (int r = 0; r < 3; r++) {
         String row = rows[r];
         boolean third = r == 2;
         float left = third ? 51.0F : 4.0F;
         float right = Canvas.W - left;
         float w = Math.min(third ? 46.0F : 38.0F, (right - left) / row.length());
         float at = (Canvas.W - w * row.length()) * 0.5F;

         for (int i = 0; i < row.length(); i++) {
            char k = row.charAt(i);
            String s = this.shift && this.page == 0 ? String.valueOf(k).toUpperCase(Tx.locale()) : String.valueOf(k);
            if (this.key(ui, Ui.id("k" + this.page + k), s, null, at + i * w, 10.0F + r * 54.0F, w, false)) {
               ui.typed(s.codePointAt(0));
               this.shift = false;
            }
         }
      }

      float y3 = 10.0F + 2 * 54.0F;
      if (this.page == 0) {
         if (this.key(ui, Ui.id("k-shift"), "", this.shift ? Icon.SHIFT_ON : Icon.SHIFT, 4.0F, y3, 46.0F, true)) {
            this.shift = !this.shift;
         }
      } else if (this.key(ui, Ui.id("k-more"), this.page == 1 ? "#+=" : "123", null, 4.0F, y3, 46.0F, true)) {
         this.page = 3 - this.page;
      }

      if (this.key(ui, Ui.id("k-back"), "", Icon.BACKSPACE, Canvas.W - 50.0F, y3, 46.0F, true) && f != null) {
         f.backspace(false);
      }

      float y4 = 10.0F + 3 * 54.0F;
      if (this.key(ui, Ui.id("k-page"), this.page == 0 ? "123" : "ABC", null, 4.0F, y4, 58.0F, true)) {
         this.page = this.page == 0 ? 1 : 0;
      }

      if (this.key(ui, Ui.id("k-hide"), "", Icon.KEYBOARD, 62.0F, y4, 48.0F, true)) {
         ui.focus(null);
      }

      if (this.key(ui, Ui.id("k-space"), Tx.t("space", "Leerzeichen"), null, 110.0F, y4, 188.0F, false)) {
         ui.typed(' ');
      }

      if (this.key(ui, Ui.id("k-enter"), "", Icon.ENTER, 298.0F, y4, 88.0F, true)) {
         ui.enter();
      }

      c.pop();
   }

   private boolean key(Ui ui, int id, String label, Icon icon, float x, float y, float w, boolean dim) {
      boolean hit = ui.tap(id, x, y - 3.0F, w, 54.0F);
      float p = ui.press(id);
      Canvas c = ui.c;
      int base = Look.dark ? dim ? 0xFF2A2D3A : 0xFF3B3F4F : dim ? 0xFFB4B9C8 : Look.WHITE;
      c.rect(x + 3.0F, y + 1.2F, w - 6.0F, 44.0F, 8.0F, 0x40000000);
      c.rect(x + 3.0F, y, w - 6.0F, 44.0F, 8.0F, Canvas.mix(base, Look.accent, p * 0.75F));
      if (icon != null) {
         c.icon(icon, x + w * 0.5F, y + 22.0F, 21.0F, Look.text());
      } else {
         c.centered(Face.TEXT, label.length() > 1 ? 15.0F : 21.0F, label, x + w * 0.5F, y + 22.0F, Look.text());
      }

      return hit;
   }
}
