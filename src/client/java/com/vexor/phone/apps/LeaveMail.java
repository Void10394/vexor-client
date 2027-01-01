package com.vexor.phone.apps;

import com.vexor.phone.Phone;
import com.vexor.phone.Prefs;
import com.vexor.phone.audio.Memo;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.audio.Take;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Cloud;
import com.vexor.phone.net.Mailbox;
import com.vexor.phone.net.Person;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Spring;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;

/**
 * Eine Sprachnachricht aufsprechen: nach dem Ton reden, anhoeren, abschicken. Das Mikrofon ist nur offen, solange der rote Punkt
 * zu sehen ist; wer das Handy wegsteckt, beendet damit die Aufnahme, verliert sie aber nicht.
 */
final class LeaveMail {
   private enum Step {
      /** Das Mikrofon geht auf, gleich kommt der Ton. */
      TONE,
      RECORD,
      /** Die Aufnahme wird geschnitten. */
      WORK,
      /** Fertig zum Anhoeren und Senden. */
      CHECK,
      SENDING,
      SENT,
      /** Es gibt nichts zu senden; der Text sagt, warum. */
      NOTHING
   }

   private static final float BEEP_AT = 0.6F;
   private static final float FROM = 1.05F;
   private static final int CALM = 0x33FFFFFF;
   private static final int WHITE = Look.WHITE;
   final Person who;
   private final Runnable closed;
   private Step step;
   private long since;
   private boolean beeped;
   private Take take;
   private Wave wave;
   private Mailbox.Out out;
   private String text = "";
   /** Noch einmal aufnehmen hilft hier nicht. */
   private boolean hopeless;
   /** Warum das Senden nicht ging. */
   private String trouble = "";
   private float head;
   private final Spring pop = new Spring(0.0F);

   /** @param closed laeuft, wenn die Seite wieder verschwinden soll */
   LeaveMail(Person who, Runnable closed) {
      this.who = who;
      this.closed = closed;
      this.begin();
      // Vorher fragen, ob noch Platz ist, statt jemanden umsonst reden zu lassen.
      Cloud.ask("mail.room", Cloud.body("id", who.id), (ok, no) -> {
         if (no != null && !no.is("offline") && !no.is("op") && this.step != Step.SENT && this.step != Step.SENDING) {
            this.nothing(Cloud.say(no), true);
         }
      });
   }

   private void go(Step s) {
      this.step = s;
      this.since = System.nanoTime();
   }

   private float seconds() {
      return (System.nanoTime() - this.since) / 1.0E9F;
   }

   private void begin() {
      this.hush();
      this.wave = null;
      this.out = null;
      this.trouble = "";
      this.beeped = false;
      this.head = 0.0F;
      this.take = Take.start(Prefs.mic, FROM);
      this.go(Step.TONE);
   }

   private void nothing(String why, boolean hopeless) {
      this.stop();
      this.hush();
      this.wave = null;
      this.text = why;
      this.hopeless = hopeless;
      this.go(Step.NOTHING);
   }

   /** Mikrofon zu, und was es gehoert hat, verfaellt. */
   private void stop() {
      if (this.take != null) {
         this.take.cancel();
      }
   }

   private void hush() {
      if (this.wave != null) {
         this.wave.player.pause();
      }
   }

   // ------------------------------------------------------------ Fuer die App

   /** Ist das Mikrofon offen? */
   boolean recording() {
      return this.step == Step.TONE || this.step == Step.RECORD;
   }

   /** Liegt hier etwas, das noch nicht verschickt ist? */
   boolean holds() {
      return this.step == Step.RECORD || this.step == Step.WORK || this.step == Step.CHECK || this.step == Step.SENDING;
   }

   /** Alles aus: abgemeldet, oder jemand anderes ist dran. */
   void vanish() {
      this.stop();
      this.hush();
   }

   /** Jemand ruft an, oder das Handy ist weg: was schon gesagt ist, bleibt. */
   void interrupt() {
      if (this.step == Step.TONE) {
         this.nothing(Tx.t("The recording was interrupted.", "Die Aufnahme wurde unterbrochen."), false);
      } else if (this.step == Step.RECORD) {
         this.finish();
      } else {
         this.hush();
      }
   }

   private void finish() {
      this.take.stop();
      this.go(Step.WORK);
   }

   /** Zwanzigmal je Sekunde. */
   void tick() {
      switch (this.step) {
         case TONE -> {
            if (this.take.none()) {
               this.nothing(Tx.t("No microphone found. Check Windows: Privacy › Microphone.", "Kein Mikrofon gefunden. Prüfe in Windows: Datenschutz › Mikrofon."), false);
            } else if (this.seconds() >= FROM) {
               this.go(Step.RECORD);
            } else if (!this.beeped && this.seconds() >= BEEP_AT) {
               this.beeped = true;
               Sounds.effect(Sounds.BEEP, 1.0F, 1.0F);
            }
         }
         case RECORD, WORK -> {
            if (this.take.done()) {
               Memo memo = this.take.memo();
               this.take = null;
               if (memo == null) {
                  this.nothing(Tx.t("There was nothing to hear. Speak a little louder, or choose another microphone in Settings.", "Es war nichts zu hören. Sprich etwas lauter oder wähle in den Einstellungen ein anderes Mikrofon."), false);
               } else {
                  this.wave = new Wave(memo);
                  this.go(Step.CHECK);
               }
            }
         }
         case SENT -> {
            if (this.seconds() > 1.5F) {
               this.closed.run();
            }
         }
         default -> {
         }
      }
   }

   private void send() {
      this.hush();
      this.trouble = "";
      if (this.out == null) {
         this.out = new Mailbox.Out(this.who, this.wave.memo);
      }

      this.go(Step.SENDING);
      this.out.send(no -> {
         if (this.step != Step.SENDING) {
            return;
         }

         if (no == null) {
            this.pop.jump(0.0F);
            this.go(Step.SENT);
            Sounds.play(Sounds.SENT);
         } else {
            this.trouble = Cloud.say(no);
            this.go(Step.CHECK);
         }
      });
   }

   private void discard() {
      this.vanish();
      this.closed.run();
   }

   /** Der Zurueck-Pfeil: eine fertige Aufnahme geht nicht aus Versehen verloren. */
   void back() {
      if (this.step == Step.SENDING) {
         return;
      }

      if (!this.holds()) {
         this.discard();
         return;
      }

      if (this.step == Step.RECORD) {
         this.finish();
      }

      this.hush();
      Phone.os.ask(
         Modal.ask(Tx.t("Discard voicemail?", "Nachricht verwerfen?"), Tx.t("Your recording is not sent yet.", "Deine Aufnahme ist noch nicht verschickt."))
            .add(Tx.t("Discard", "Verwerfen"), null, true, this::discard)
            .add(Tx.t("Keep", "Behalten"), null)
      );
   }

   boolean key(int scancode) {
      boolean enter = scancode == 40 || scancode == 88;
      boolean space = scancode == 44;
      if (!enter && !space) {
         return false;
      }

      switch (this.step) {
         case RECORD -> this.finish();
         case CHECK -> {
            if (enter) {
               this.send();
            } else {
               this.toggle();
            }
         }
         case NOTHING -> {
            if (this.hopeless) {
               this.discard();
            } else {
               this.begin();
            }
         }
         default -> {
         }
      }

      return true;
   }

   private void toggle() {
      if (this.wave.player.playing()) {
         this.wave.player.pause();
      } else {
         this.wave.player.play();
      }
   }

   // ------------------------------------------------------------ Zeichnen

   void draw(Ui ui) {
      Canvas c = ui.c;
      ui.block(Ui.id("leave-back"), 0.0F, 0.0F, Canvas.W, Canvas.H);
      c.vertical(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0xFF2A2A2E, 0xFF0A0A0B);
      c.push();
      c.alpha(0.07F);
      c.face(this.who.face(), -70.0F, 150.0F, 530.0F, 90.0F);
      c.pop();
      float cx = Canvas.W * 0.5F;
      c.shadow(cx - 48.0F, 130.0F, 96.0F, 96.0F, 28.0F, 34.0F, 0x80000000);
      c.face(this.who.face(), cx - 48.0F, 122.0F, 96.0F, 28.0F);
      Parts.title(c, this.who, 26.0F, cx, 262.0F, 330.0F, WHITE);
      c.centered(Face.TEXT, 15.0F, Tx.t("Voicemail", "Sprachnachricht"), cx, 282.0F, 0xB3FFFFFF);
      switch (this.step) {
         case TONE -> this.tone(ui, cx);
         case RECORD -> this.record(ui, cx);
         case WORK -> ui.spinner(cx, 420.0F, 17.0F, WHITE);
         case CHECK, SENDING -> this.check(ui, cx);
         case SENT -> this.sent(ui, cx);
         case NOTHING -> this.nothing(ui, cx);
      }

      if (this.step != Step.SENDING && this.step != Step.SENT && ui.iconButton(Ui.id("leave-close"), Icon.CLOSE, 32.0F, 74.0F, 22.0F, WHITE, 0)) {
         this.back();
      }
   }

   private void tone(Ui ui, float cx) {
      Canvas c = ui.c;
      float t = this.seconds();
      for (int i = 0; i < 3; i++) {
         float k = (t * 0.9F + i / 3.0F) % 1.0F;
         c.ring(cx, 420.0F, 34.0F + 42.0F * k, 2.0F, 0.0F, 1.0F, Look.alpha(WHITE, 0.32F * (1.0F - k)));
      }

      c.circle(cx, 420.0F, 34.0F, CALM);
      c.icon(Icon.MIC, cx, 420.0F, 30.0F, WHITE);
      c.centered(Face.BOLD, 19.0F, Tx.t("Speak after the tone", "Sprich nach dem Ton"), cx, 530.0F, WHITE);
   }

   private void record(Ui ui, float cx) {
      Canvas c = ui.c;
      float pulse = 0.6F + 0.4F * (float)Math.sin(ui.time * 5.0F);
      String s = Tx.t("Recording", "Aufnahme läuft");
      float w = Type.width(Face.BOLD, 16.0F, s);
      c.circle(cx - w * 0.5F - 7.0F, 344.5F, 5.0F, Look.alpha(Look.RED, pulse));
      c.bold(16.0F, s, cx - w * 0.5F + 6.0F, 350.0F, WHITE);
      // Der neueste Balken entsteht rechts, die aelteren wandern nach links.
      float want = this.take.seconds() / 0.06F;
      this.head += (want - this.head) * (1.0F - (float)Math.exp(-ui.dt * 24.0F));
      float right = Canvas.W - 32.0F;
      c.clip(32.0F, 370.0F, right - 32.0F, 100.0F);
      for (int i = this.take.bars() - 1; i >= 0; i--) {
         float x = right - (this.head - i) * 5.5F;
         if (x < 26.0F) {
            break;
         }

         float tall = 3.0F + 88.0F * this.take.bar(i);
         c.rect(x, 420.0F - tall * 0.5F, 3.0F, tall, 1.5F, Look.alpha(WHITE, Math.min(1.0F, (x - 26.0F) / 60.0F)));
      }

      c.unclip();
      c.centered(Face.CLOCK, 44.0F, Tx.duration((long)this.take.seconds()), cx, 530.0F, WHITE);
      c.centered(Face.TEXT, 14.0F, Tx.t("up to ", "bis ") + Tx.duration(Memo.MOST), cx, 562.0F, 0x99FFFFFF);
      if (this.round(ui, 0, Icon.TRASH, Tx.t("Discard", "Verwerfen"), 105.0F, CALM, WHITE)) {
         this.discard();
      } else if (this.round(ui, 1, Icon.STOP, Tx.t("Done", "Fertig"), 285.0F, Look.RED, WHITE)) {
         this.finish();
      }
   }

   private void check(Ui ui, float cx) {
      Canvas c = ui.c;
      boolean sending = this.step == Step.SENDING;
      boolean was = ui.passive;
      ui.passive = was || sending;
      boolean on = this.wave.playing(ui);
      if (ui.iconButton(Ui.id("leave-play"), on ? Icon.PAUSE : Icon.PLAY, 54.0F, 420.0F, 52.0F, 0xFF14161F, WHITE)) {
         this.toggle();
      }

      this.wave.draw(ui, Ui.id("leave-wave"), 94.0F, 380.0F, Canvas.W - 94.0F - 28.0F, 80.0F, WHITE, 0x59FFFFFF);
      c.text(13.0F, this.wave.now(), 94.0F, 482.0F, 0xB3FFFFFF);
      c.right(Face.TEXT, 13.0F, this.wave.length(), Canvas.W - 28.0F, 482.0F, 0xB3FFFFFF);
      if (!this.trouble.isEmpty()) {
         c.rect(24.0F, 556.0F, Canvas.W - 48.0F, 54.0F, 18.0F, 0x33FF4D5E);
         c.paragraph(Face.TEXT, 13.5F, this.trouble, 40.0F, 579.0F, Canvas.W - 80.0F, 18.0F, 0xFFFFB3BB, true);
      }

      if (this.round(ui, 0, Icon.TRASH, Tx.t("Discard", "Verwerfen"), 75.0F, CALM, WHITE)) {
         this.back();
      } else if (this.round(ui, 1, Icon.MIC, Tx.t("Again", "Neu"), 195.0F, CALM, WHITE)) {
         this.begin();
      } else if (this.round(ui, 2, sending ? null : Icon.SEND, sending ? Tx.t("Sending …", "Senden …") : Tx.t("Send", "Senden"), 315.0F, 0xFF22B573, WHITE)) {
         this.send();
      }

      ui.passive = was;
      if (sending) {
         ui.spinner(315.0F, 752.0F, 13.0F, WHITE);
      }
   }

   private void sent(Ui ui, float cx) {
      Canvas c = ui.c;
      float k = this.pop.step(1.0F, 14.0F, ui.dt);
      c.push();
      c.scale(0.6F + 0.4F * k, cx, 420.0F);
      c.alpha(Math.min(1.0F, k * 1.4F));
      c.circle(cx, 420.0F, 44.0F, 0xFF22B573);
      c.icon(Icon.CHECK, cx, 420.0F, 46.0F, WHITE);
      c.pop();
      c.centered(Face.BOLD, 19.0F, Tx.t("Sent", "Gesendet"), cx, 512.0F, Look.alpha(WHITE, k));
   }

   private void nothing(Ui ui, float cx) {
      Canvas c = ui.c;
      c.circle(cx, 400.0F, 34.0F, CALM);
      c.icon(this.hopeless ? Icon.VOICEMAIL : Icon.MIC_OFF, cx, 400.0F, 31.0F, WHITE);
      c.paragraph(Face.TEXT, 16.0F, this.text, 44.0F, 474.0F, Canvas.W - 88.0F, 23.0F, 0xE6FFFFFF, true);
      if (this.hopeless) {
         if (this.round(ui, 0, Icon.CLOSE, Tx.t("Close", "Schließen"), cx, CALM, WHITE)) {
            this.discard();
         }
      } else if (this.round(ui, 0, Icon.CLOSE, Tx.t("Cancel", "Abbrechen"), 105.0F, CALM, WHITE)) {
         this.discard();
      } else if (this.round(ui, 1, Icon.MIC, Tx.t("Try again", "Noch einmal"), 285.0F, 0xFF22B573, WHITE)) {
         this.begin();
      }
   }

   /** Runder Knopf wie auf der Anrufseite. @param icon null = nur die Flaeche */
   private boolean round(Ui ui, int index, Icon icon, String label, float cx, int ground, int color) {
      int id = Ui.id("leave-round", index);
      boolean hit = false;
      if (icon == null) {
         ui.c.circle(cx, 752.0F, 29.0F, ground);
      } else {
         hit = ui.iconButton(id, icon, cx, 752.0F, 58.0F, color, ground);
      }

      ui.c.centered(Face.TEXT, 11.5F, label, cx, 795.0F, 0xCCFFFFFF);
      return hit;
   }
}
