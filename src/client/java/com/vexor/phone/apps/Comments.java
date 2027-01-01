package com.vexor.phone.apps;

import com.vexor.phone.Me;
import com.vexor.phone.Phone;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Feed;
import com.vexor.phone.net.Feed.Item;
import com.vexor.phone.net.Person;
import com.vexor.phone.net.Social;
import com.vexor.phone.net.Talk;
import com.vexor.phone.net.Talk.Note;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Spring;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

/** Kommentare unter einem Beitrag oder Video: ein Blatt, das von unten ueber die App steigt. */
final class Comments {
   private static final int SHEET = Ui.id("comments");
   private static final float TOP = 126.0F;
   private static final float HEAD = 58.0F;
   private static final float SIZE = 15.0F;
   private static final float LINE = 20.0F;
   private static final float TEXT = 66.0F;
   private final Spring rise = new Spring(0.0F);
   private final Scroll scroll = new Scroll();
   private final Scroll writeScroll = new Scroll();
   private final Field write = new Field("", 300).many();
   private Talk talk;
   private boolean shown;
   private boolean sending;
   private float pull;
   private float written = LINE;
   private float content = 400.0F;

   Comments() {
      this.write.enter = this::send;
   }

   void open(Item i) {
      if (this.talk == null || this.talk.item != i) {
         this.write.set("");
      }

      this.talk = new Talk(i);
      this.sending = false;
      this.scroll.top();
      this.pull = 0.0F;
      this.shown = true;
      Sounds.play(Sounds.TICK);
   }

   boolean shown() {
      return this.shown;
   }

   /** @return true, wenn es etwas zu schliessen gab */
   boolean close() {
      boolean was = this.shown;
      this.shown = false;
      if (Phone.os.ui.focus() == this.write) {
         Phone.os.ui.focus(null);
      }

      return was;
   }

   void vanish() {
      this.close();
      this.rise.jump(0.0F);
      this.talk = null;
   }

   private void send() {
      String s = this.write.text().strip();
      if (s.isEmpty() || this.sending || this.talk == null) {
         return;
      }

      Talk t = this.talk;
      this.sending = true;
      t.add(s, good -> {
         if (this.talk == t) {
            this.sending = false;
            if (good) {
               this.write.set("");
               this.scroll.to(0.0F);
            }
         }
      });
   }

   /** Liegt ueber allem, was die App vorher gezeichnet hat. @param profile oeffnet die Seite eines Spielers */
   void draw(Ui ui, Consumer<Person> profile) {
      this.rise.step(this.shown ? 1.0F : 0.0F, 18.0F, ui.dt);
      if (this.talk == null || !this.shown && this.rise.pos < 0.01F) {
         return;
      }

      if (this.talk.item.gone && this.shown) {
         ui.toast(Tx.t("That is no longer there.", "Das gibt es nicht mehr."));
         this.close();
      }

      Canvas c = ui.c;
      boolean was = ui.passive;
      ui.passive = was || !this.shown;
      if (ui.block(SHEET, 0.0F, 0.0F, Canvas.W, Canvas.H)) {
         this.close();
      }

      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.alpha(0xFF000000, 0.5F * this.rise.pos));
      float top = TOP + (Canvas.H - TOP + 20.0F) * (1.0F - this.rise.pos) + this.pull;
      ui.block(SHEET + 2, 0.0F, top, Canvas.W, Canvas.H - top);
      c.shadow(0.0F, top, Canvas.W, Canvas.H, 30.0F, 30.0F, 0x80000000);
      c.rect(0.0F, top, Canvas.W, Canvas.H - top + 40.0F, 30.0F, Look.card());
      this.head(ui, top);
      float low = this.composer(ui, top);
      this.list(ui, top + HEAD, low, profile);
      ui.passive = was;
   }

   private void head(Ui ui, float top) {
      Canvas c = ui.c;
      boolean held = ui.drag(SHEET + 4, 0.0F, top, Canvas.W, HEAD);
      if (held && ui.dragging()) {
         this.pull = Math.max(0.0F, ui.dragY());
      } else {
         this.pull *= (float)Math.exp(-ui.dt * 16.0F);
      }

      if (ui.dropped(SHEET + 4) && (ui.dragY() > 120.0F || ui.dragY() > 20.0F && ui.dropSpeedY() > 700.0F)) {
         this.close();
      }

      c.rect(Canvas.W * 0.5F - 20.0F, top + 9.0F, 40.0F, 4.5F, 2.25F, Look.faint());
      int n = this.talk.item.comments;
      String s = Tx.t("Comments", "Kommentare");
      String count = n == 0 ? "" : Tx.count(n);
      float w = Type.width(Face.BOLD, 16.5F, s) + (n == 0 ? 0.0F : 7.0F + Type.width(Face.TEXT, 16.5F, count));
      float x = c.bold(16.5F, s, (Canvas.W - w) * 0.5F, top + 40.0F, Look.text()) + (Canvas.W - w) * 0.5F;
      c.text(16.5F, count, x + 7.0F, top + 40.0F, Look.sub());
      if (ui.iconButton(Ui.id("comments-close"), Icon.CLOSE, Canvas.W - 32.0F, top + 34.0F, 30.0F, Look.sub(), Look.raised())) {
         this.close();
      }
   }

   // ------------------------------------------------------------ Liste

   private void list(Ui ui, float top, float low, Consumer<Person> profile) {
      Canvas c = ui.c;
      Talk t = this.talk;
      t.look();
      float view = Math.max(1.0F, low - top);
      ui.beginScroll(this.scroll, 0.0F, top, Canvas.W, view, this.content);
      float y = 0.0F;
      for (Note n : List.copyOf(t.list)) {
         if (n.lines == null) {
            n.lines = Type.wrap(Face.TEXT, SIZE, n.text, Canvas.W - TEXT - 62.0F);
         }

         float h = 34.0F + n.lines.size() * LINE + 10.0F;
         if (c.shows(0.0F, y, Canvas.W, h)) {
            this.note(ui, n, y, h, profile);
         }

         y += h;
      }

      if (t.list.isEmpty()) {
         if (!t.loaded()) {
            ui.spinner(Canvas.W * 0.5F, 90.0F, 13.0F, Deeds.PINK);
         } else {
            ui.empty(Icon.COMMENT, Tx.t("No comments yet", "Noch keine Kommentare"), Tx.t("Write the first one.", "Schreib den ersten."), 130.0F, Deeds.PINK);
         }

         y = 200.0F;
      } else if (t.more()) {
         ui.spinner(Canvas.W * 0.5F, y + 24.0F, 10.0F, Look.faint());
         y += 48.0F;
         if (this.scroll.pos > y - view - 400.0F) {
            t.further();
         }
      }

      this.content = y + 14.0F;
      ui.endScroll();
   }

   private void note(Ui ui, Note n, float y, float h, Consumer<Person> profile) {
      Canvas c = ui.c;
      int id = Ui.id("comment", (int)n.id);
      ui.tap(id, 0.0F, y, Canvas.W, h);
      float press = ui.press(id);
      if (press > 0.01F) {
         c.rect(8.0F, y + 2.0F, Canvas.W - 16.0F, h - 4.0F, 16.0F, Look.alpha(Look.dark ? 0xFFFFFFFF : 0xFF000000, press * 0.06F));
      }

      Parts.face(c, n.who, 16.0F, y + 9.0F, 38.0F, Look.card());
      float w = Parts.name(c, n.who, 13.5F, TEXT, y + 24.0F, 200.0F, Look.sub());
      if (ui.tap(id + 2, TEXT - 8.0F, y + 6.0F, w + 14.0F, 24.0F) | ui.tap(id + 4, 10.0F, y + 4.0F, 50.0F, 48.0F)) {
         profile.accept(n.who);
      }

      if (ui.held(id) | ui.held(id + 2) | ui.held(id + 4)) {
         Sounds.play(Sounds.TICK);
         this.menu(n);
      }

      c.text(12.5F, Tx.ago(n.at), TEXT + w + 8.0F, y + 24.0F, Look.faint());
      for (int i = 0; i < n.lines.size(); i++) {
         c.text(SIZE, n.lines.get(i), TEXT, y + 44.0F + i * LINE, Look.text());
      }

      boolean hit = ui.iconButton(id + 6, n.liked ? Icon.HEART : Icon.HEART_LINE, Canvas.W - 30.0F, y + (n.likes > 0 ? 24.0F : 31.0F), 18.0F, n.liked ? Deeds.PINK : Look.faint(), 0);
      if (n.likes > 0) {
         c.centered(Face.TEXT, 11.5F, Tx.count(n.likes), Canvas.W - 30.0F, y + 42.0F, n.liked ? Deeds.PINK : Look.faint());
      }

      if (hit) {
         this.talk.like(n);
      }
   }

   private void menu(Note n) {
      Talk t = this.talk;
      Modal m = Modal.sheet(n.who.name).add(Tx.t("Copy", "Kopieren"), Icon.COPY, false, () -> {
         Minecraft.getInstance().keyboardHandler.setClipboard(n.text);
         Phone.os.ui.toast(Tx.t("Copied", "Kopiert"));
      });
      if (n.who.id != Social.me.id) {
         m.add(Tx.t("Report", "Melden"), Icon.FLAG, true, () -> Parts.report(Feed.NOTE, n.id, () -> t.hide(n)));
      }

      if (n.can) {
         m.add(Tx.t("Delete", "Löschen"), Icon.TRASH, true, () -> t.drop(n));
      }

      Phone.os.ask(m);
   }

   // ------------------------------------------------------------ Schreiben

   /** @return Oberkante der Schreibzeile */
   private float composer(Ui ui, float top) {
      Canvas c = ui.c;
      this.write.hint = Tx.t("Add a comment", "Kommentieren");
      float low = Canvas.H - Math.max(24.0F, ui.keyboard) + Math.max(0.0F, top - TOP);
      float rows = Math.max(1.0F, Math.min(4.0F, this.written / LINE));
      float box = ui.anim(SHEET + 6, rows * LINE + 20.0F, 24.0F);
      float y = low - box - 9.0F;
      c.rect(0.0F, y - 9.0F, Canvas.W, 0.75F, 0.0F, Look.line());
      c.face(Me.texture(Me.skin()), 14.0F, low - 46.0F, 34.0F, 10.0F);
      c.rect(TEXT - 8.0F, y, Canvas.W - TEXT - 6.0F, box, 20.0F, Look.raised());
      float room = Canvas.W - TEXT - 64.0F;
      ui.beginScroll(this.writeScroll, TEXT - 2.0F, y + 1.0F, room + 10.0F, box - 2.0F, this.written + 18.0F);
      float was = this.written;
      this.written = ui.area(this.write, Ui.id("comments-write"), TEXT + 6.0F, 9.0F, room - 8.0F, box - 19.0F, SIZE, LINE);
      ui.endScroll();
      if (this.write.caret() == this.write.text().length() && (was != this.written || this.written > 4.0F * LINE)) {
         this.writeScroll.bottom();
      }

      if (this.sending) {
         ui.spinner(Canvas.W - 34.0F, low - 29.0F, 10.0F, Deeds.PINK);
      } else {
         float k = ui.anim(SHEET + 8, this.write.text().isBlank() ? 0.0F : 1.0F, 22.0F);
         if (k > 0.02F) {
            c.push();
            c.alpha(k);
            c.scale(0.7F + 0.3F * k, Canvas.W - 34.0F, low - 29.0F);
            if (ui.iconButton(Ui.id("comments-send"), Icon.SEND, Canvas.W - 34.0F, low - 29.0F, 32.0F, Look.WHITE, Deeds.PINK)) {
               this.send();
            }

            c.pop();
         }
      }

      return y - 9.0F;
   }
}
