package com.vexor.phone.ui;

import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import java.util.ArrayList;
import java.util.List;

/** Rueckfrage in der Mitte oder Auswahl von unten. Liegt ueber der App, bis sie beantwortet ist. */
public final class Modal {
   private record Choice(String label, Icon icon, boolean danger, Runnable run) {
   }

   private final String title;
   private final String text;
   private final boolean sheet;
   private final List<Choice> choices = new ArrayList<>();
   /** Eingabefeld unter dem Text, falls etwas geschrieben werden soll. */
   Field field;
   private float shown;
   boolean closing;

   private Modal(String title, String text, boolean sheet) {
      this.title = title;
      this.text = text;
      this.sheet = sheet;
   }

   public static Modal ask(String title, String text) {
      return new Modal(title, text, false);
   }

   public static Modal sheet(String title) {
      return new Modal(title, "", true);
   }

   /** Mit einem Text darueber, der sich ueber mehrere Zeilen verteilen darf; auch die Ueberschrift wird nie abgeschnitten. */
   public static Modal sheet(String title, String text) {
      return new Modal(title, text, true);
   }

   public Modal add(String label, Icon icon, boolean danger, Runnable run) {
      this.choices.add(new Choice(label, icon, danger, run));
      return this;
   }

   public Modal add(String label, Runnable run) {
      return this.add(label, null, false, run);
   }

   public Modal field(Field f) {
      this.field = f;
      return this;
   }

   /** @return false, sobald sie ganz verschwunden ist */
   boolean draw(Ui ui) {
      this.shown += ((this.closing ? 0.0F : 1.0F) - this.shown) * (1.0F - (float)Math.exp(-ui.dt * 18.0F));
      if (this.closing && this.shown < 0.02F) {
         return false;
      }

      if (this.closing && this.field != null && ui.focus() == this.field) {
         ui.focus(null);
      }

      ui.passive = this.closing;
      Canvas c = ui.c;
      // Die Bildschirmtastatur bleibt frei, wenn hier geschrieben wird.
      float room = this.field == null ? Canvas.H : Canvas.H - ui.keyboard;
      boolean outside = ui.block(Ui.id("modal-back"), 0.0F, 0.0F, Canvas.W, room);
      c.rect(0.0F, 0.0F, Canvas.W, room, 0.0F, Look.alpha(0xFF000000, 0.55F * this.shown));
      c.push();
      if (this.sheet) {
         this.sheet(ui);
      } else {
         this.box(ui);
      }

      c.pop();
      ui.passive = false;
      if (outside && !this.closing) {
         this.closing = true;
      }

      return true;
   }

   private void box(Ui ui) {
      Canvas c = ui.c;
      float w = 310.0F;
      float x = (Canvas.W - w) * 0.5F;
      int lines = this.text.isEmpty() ? 0 : Type.wrap(Face.TEXT, 14.5F, this.text, w - 48.0F).size();
      boolean stacked = this.choices.size() > 2;
      float h = 74.0F + lines * 20.0F + (lines > 0 ? 8.0F : 0.0F) + (this.field == null ? 0.0F : 58.0F) + (stacked ? this.choices.size() * 54.0F : 56.0F) + 8.0F;
      float y = (Canvas.H - (this.field == null ? 0.0F : ui.keyboard) - h) * 0.5F;
      c.alpha(this.shown);
      c.scale(0.92F + 0.08F * this.shown, Canvas.W * 0.5F, Canvas.H * 0.5F);
      ui.block(Ui.id("modal-box"), x, y, w, h);
      c.shadow(x, y + 10.0F, w, h, 28.0F, 34.0F, 0x99000000);
      c.rect(x, y, w, h, 28.0F, Look.card());
      c.stroke(x, y, w, h, 28.0F, 1.0F, Look.line());
      c.centered(Face.BOLD, 18.0F, Type.fit(Face.BOLD, 18.0F, this.title, w - 40.0F), Canvas.W * 0.5F, y + 38.0F, Look.text());
      c.paragraph(Face.TEXT, 14.5F, this.text, x + 24.0F, y + 72.0F, w - 48.0F, 20.0F, Look.sub(), true);
      float by = y + h - 8.0F - (stacked ? this.choices.size() * 54.0F : 56.0F);
      if (this.field != null) {
         ui.field(this.field, Ui.id("modal-field"), x + 16.0F, by - 58.0F, w - 32.0F, 46.0F, null);
      }

      for (int i = 0; i < this.choices.size(); i++) {
         Choice ch = this.choices.get(i);
         float bw = stacked || this.choices.size() == 1 ? w - 32.0F : (w - 42.0F) * 0.5F;
         float bx = x + 16.0F + (stacked ? 0.0F : i * (bw + 10.0F));
         int style = ch.danger ? Ui.DANGER : i == this.choices.size() - 1 ? Ui.PRIMARY : Ui.SECONDARY;
         if (ui.button(Ui.id("modal", i), ch.label, ch.icon, bx, by + (stacked ? i * 54.0F : 0.0F), bw, 46.0F, style, true)) {
            this.pick(ch);
         }
      }
   }

   private void sheet(Ui ui) {
      Canvas c = ui.c;
      float room = Canvas.W - 60.0F;
      int lines = this.text.isEmpty() ? 0 : Type.wrap(Face.BOLD, 18.0F, this.title, room).size();
      int more = this.text.isEmpty() ? 0 : Type.wrap(Face.TEXT, 14.5F, this.text, room).size();
      float head = lines > 0 ? 40.0F + lines * 23.0F + more * 20.0F : this.title.isEmpty() ? 26.0F : 56.0F;
      float h = head + this.choices.size() * 56.0F + 66.0F + 26.0F;
      float y = Canvas.H - h * this.shown;
      ui.block(Ui.id("modal-box"), 0.0F, y, Canvas.W, h);
      c.rect(0.0F, y, Canvas.W, h + 40.0F, 30.0F, Look.card());
      c.rect(Canvas.W * 0.5F - 20.0F, y + 9.0F, 40.0F, 4.5F, 2.25F, Look.faint());
      if (lines > 0) {
         c.paragraph(Face.BOLD, 18.0F, this.title, 30.0F, y + 43.0F, room, 23.0F, Look.text(), true);
         c.paragraph(Face.TEXT, 14.5F, this.text, 30.0F, y + 42.0F + lines * 23.0F, room, 20.0F, Look.sub(), true);
      } else if (!this.title.isEmpty()) {
         c.centered(Face.BOLD, 15.0F, Type.fit(Face.BOLD, 15.0F, this.title, 320.0F), Canvas.W * 0.5F, y + 36.0F, Look.sub());
      }

      for (int i = 0; i < this.choices.size(); i++) {
         Choice ch = this.choices.get(i);
         float ry = y + head + i * 56.0F;
         int id = Ui.id("modal", i);
         boolean hit = ui.tap(id, 14.0F, ry, Canvas.W - 28.0F, 52.0F);
         c.rect(14.0F, ry, Canvas.W - 28.0F, 52.0F, 16.0F, Canvas.mix(Look.raised(), Look.accent, ui.press(id) * 0.35F));
         int color = ch.danger ? Look.RED : Look.text();
         if (ch.icon != null) {
            c.icon(ch.icon, 42.0F, ry + 26.0F, 21.0F, color);
         }

         c.text(Face.TEXT, 16.0F, ch.label, ch.icon != null ? 66.0F : 32.0F, ry + 31.7F, color);
         if (hit) {
            this.pick(ch);
         }
      }

      if (ui.button(Ui.id("modal-cancel"), Tx.t("Cancel", "Abbrechen"), 14.0F, y + h - 26.0F - 60.0F, Canvas.W - 28.0F, 50.0F, Ui.GHOST)) {
         this.closing = true;
      }
   }

   private void pick(Choice ch) {
      this.closing = true;
      if (ch.run != null) {
         ch.run.run();
      }
   }
}
