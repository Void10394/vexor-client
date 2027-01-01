package com.vexor.phone.apps;

import com.vexor.phone.Phone;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Call;
import com.vexor.phone.net.Mailbox;
import com.vexor.phone.net.Mailbox.Mail;
import com.vexor.phone.net.Social;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;

/** Die Mailbox im Telefon: Sprachnachrichten von Freunden anhoeren, beantworten und loeschen. */
final class MailboxPage {
   /** So viel hoeher ist die Zeile der aufgeklappten Nachricht. */
   private static final float MORE = 152.0F;
   private Mail open;
   private Wave wave;
   /** Soll klingen, sobald der Ton geholt ist. */
   private boolean eager;

   /** Haelt die Wiedergabe an. */
   void hush() {
      this.eager = false;
      if (this.wave != null) {
         this.wave.player.pause();
      }
   }

   private void show(Mail m) {
      this.hush();
      this.open = m;
      this.wave = null;
      if (m != null) {
         Mailbox.open(m);
      }
   }

   private void toggle(Mail m) {
      if (this.open != m) {
         this.show(m);
         this.eager = true;
      } else if (this.wave == null) {
         this.eager = !this.eager;
         Mailbox.open(m);
      } else if (this.wave.player.playing()) {
         this.wave.player.pause();
      } else {
         this.play();
      }
   }

   private void play() {
      this.eager = false;
      if (Call.busy()) {
         Phone.os.ui.toast(Tx.t("Not during a call.", "Nicht während eines Anrufs."));
      } else {
         this.wave.player.play();
         Mailbox.heard(this.open);
      }
   }

   /** @return Hoehe des Inhalts */
   float draw(Ui ui) {
      if (this.open != null && !Mailbox.list().contains(this.open)) {
         // Hier oder auf einem anderen PC geloescht.
         this.show(null);
      }

      if (this.open != null && this.wave == null && this.open.memo != null) {
         this.wave = new Wave(this.open.memo);
         if (this.eager) {
            this.play();
         }
      }

      float y = 0.0F;
      for (Mail m : Mailbox.list()) {
         float more = ui.anim(Ui.id("mail-more", (int)m.id), m == this.open ? 1.0F : 0.0F, 17.0F);
         float h = Parts.ROW + MORE * more;
         if (ui.c.shows(0.0F, y, Canvas.W, h)) {
            this.row(ui, m, y, more);
         }

         y += h;
      }

      if (Mailbox.list().isEmpty()) {
         if (Mailbox.known()) {
            ui.empty(
               Icon.VOICEMAIL,
               Tx.t("No voicemails", "Keine Sprachnachrichten"),
               Tx.t("If you do not pick up, your friends can leave you a voicemail. You will find it here.", "Gehst du nicht ran, können dir deine Freunde etwas aufsprechen. Hier findest du es dann."),
               190.0F
            );
         } else {
            ui.spinner(Canvas.W * 0.5F, 120.0F, 13.0F, Look.accent);
         }

         y = 300.0F;
      }

      return y;
   }

   private void row(Ui ui, Mail m, float y, float more) {
      Canvas c = ui.c;
      int id = Ui.id("mail", (int)m.id);
      if (more > 0.01F) {
         c.rect(8.0F, y + 2.0F, Canvas.W - 16.0F, Parts.ROW + MORE * more - 6.0F, 20.0F, Look.alpha(Look.card(), more));
      }

      if (Parts.row(ui, id, m.who, Tx.t("Voicemail · ", "Sprachnachricht · ") + Wave.length(m.seconds), m.heard ? Look.sub() : Look.text(), y, 118.0F)) {
         this.show(this.open == m ? null : m);
      }

      if (!m.heard) {
         c.circle(9.0F, y + 35.0F, 4.5F, Look.BLUE);
      }

      c.right(Face.TEXT, 13.0F, Tx.when(m.at), Canvas.W - 66.0F, y + 40.0F, m.heard ? Look.faint() : Look.sub());
      boolean mine = this.open == m;
      boolean on = mine && this.wave != null && this.wave.playing(ui);
      if (mine && this.eager) {
         c.circle(Canvas.W - 38.0F, y + 35.0F, 20.0F, Look.raised());
         ui.spinner(Canvas.W - 38.0F, y + 35.0F, 10.0F, Look.accent);
         ui.tap(id + 2, Canvas.W - 60.0F, y + 13.0F, 44.0F, 44.0F);
      } else if (ui.iconButton(id + 2, on ? Icon.PAUSE : Icon.PLAY, Canvas.W - 38.0F, y + 35.0F, 40.0F, Look.onAccent(), Look.accent)) {
         this.toggle(m);
      }

      if (more > 0.01F) {
         c.clip(0.0F, y + Parts.ROW, Canvas.W, MORE * more);
         c.push();
         c.alpha(more);
         this.inside(ui, m, id, y + Parts.ROW);
         c.pop();
         c.unclip();
      } else {
         Parts.line(c, y);
      }
   }

   private void inside(Ui ui, Mail m, int id, float y) {
      Canvas c = ui.c;
      if (m.gone) {
         c.centered(Face.TEXT, 14.0F, Tx.t("This voicemail is no longer there.", "Diese Sprachnachricht gibt es nicht mehr."), Canvas.W * 0.5F, y + 30.0F, Look.sub());
      } else if (this.wave != null && this.open == m) {
         this.wave.draw(ui, id + 4, 26.0F, y + 2.0F, Canvas.W - 52.0F, 46.0F, Look.accent, Look.dark ? 0xFF55555A : 0xFFC6C6CC);
         c.text(12.5F, this.wave.now(), 26.0F, y + 66.0F, Look.sub());
         c.right(Face.TEXT, 12.5F, this.wave.length(), Canvas.W - 26.0F, y + 66.0F, Look.sub());
      } else {
         Wave.still(c, 26.0F, y + 2.0F, Canvas.W - 52.0F, 46.0F, Look.dark ? 0xFF55555A : 0xFFC6C6CC);
         if (m.loading) {
            c.centered(Face.TEXT, 12.5F, Tx.t("Loading …", "Wird geladen …"), Canvas.W * 0.5F, y + 61.5F, Look.sub());
         }
      }

      // Zurueckrufen und schreiben geht nur unter Freunden.
      boolean friend = Social.friend(m.who);
      int n = friend ? 4 : 2;
      int i = 0;
      if (friend && this.action(ui, id + 6, Icon.PHONE, Tx.t("Call back", "Zurückrufen"), i++, n, y, Look.accent)) {
         this.hush();
         Call.start(m.who, false);
      }

      if (friend && this.action(ui, id + 8, Icon.COMMENT, Tx.t("Write", "Schreiben"), i++, n, y, Look.accent)) {
         this.hush();
         MessagesApp.show(Phone.os, m.who);
      }

      if (this.action(ui, id + 10, Icon.FLAG, Tx.t("Report", "Melden"), i++, n, y, Look.sub())) {
         this.hush();
         Parts.report(6, m.id, null);
      }

      if (this.action(ui, id + 12, Icon.TRASH, Tx.t("Delete", "Löschen"), i, n, y, Look.RED)) {
         this.hush();
         Phone.os.ask(
            Modal.ask(Tx.t("Delete voicemail?", "Sprachnachricht löschen?"), Tx.t("It cannot be brought back.", "Sie lässt sich nicht zurückholen."))
               .add(Tx.t("Cancel", "Abbrechen"), null)
               .add(Tx.t("Delete", "Löschen"), null, true, () -> Mailbox.drop(m))
         );
      }
   }

   private boolean action(Ui ui, int id, Icon icon, String label, int index, int n, float y, int color) {
      Canvas c = ui.c;
      float w = (Canvas.W - 44.0F - (n - 1) * 8.0F) / n;
      float x = 22.0F + index * (w + 8.0F);
      float top = y + 82.0F;
      boolean hit = ui.tap(id, x, top, w, 54.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.04F, x + w * 0.5F, top + 27.0F);
      c.rect(x, top, w, 54.0F, 15.0F, Look.raised());
      c.icon(icon, x + w * 0.5F, top + 20.0F, 19.0F, color);
      c.centered(Face.TEXT, 11.5F, Type.fit(Face.TEXT, 11.5F, label, w - 6.0F), x + w * 0.5F, top + 41.0F, Look.text());
      c.pop();
      return hit;
   }
}
