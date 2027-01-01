package com.vexor.phone.games;

import com.vexor.phone.apps.SetupApp;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Cloud;
import com.vexor.phone.net.Duel;
import com.vexor.phone.net.Person;
import com.vexor.phone.net.Social;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.List;

/** Die Seite „Gegen einen Freund“: einen Freund aussuchen, einladen, warten, annehmen. Dieselbe fuer alle Spiele. */
final class Rivals {
   private static final float ROW = 72.0F;
   private final String game;
   private final Scroll scroll = new Scroll();

   Rivals(String game) {
      this.game = game;
   }

   /** @return true, wenn es losgehen kann */
   boolean draw(Ui ui, int accent) {
      Canvas c = ui.c;
      Duel d = Duel.of(this.game);
      if (d != null) {
         switch (d.state()) {
            case PLAY -> {
               return true;
            }
            case ASKING, LINK, ASKED, OVER -> {
               this.one(ui, d, accent);
               return false;
            }
         }
      }

      if (!Cloud.signedIn()) {
         c.icon(Icon.USERS, 195.0F, 300.0F, 54.0F, 0x99FFFFFF);
         c.centered(Face.BOLD, 21.0F, Tx.t("Play against friends", "Gegen Freunde spielen"), 195.0F, 366.0F, Look.WHITE);
         c.paragraph(Face.TEXT, 14.5F, Tx.t("For that you need your free Vexor account, the same one as for calls and messages.", "Dafür brauchst du dein kostenloses Vexor-Konto, dasselbe wie für Anrufe und Nachrichten."), 46.0F, 398.0F, 298.0F, 20.0F, 0xB3FFFFFF, true);
         if (Cloud.built() && ui.button(Ui.id(this.game + "-rival-in"), Tx.t("Sign in", "Anmelden"), 60.0F, 480.0F, 270.0F, 52.0F, Ui.PRIMARY)) {
            SetupApp.account();
         }

         return false;
      }

      List<Person> all = Social.sorted(Social.friends);
      if (all.isEmpty()) {
         c.icon(Icon.USER_ADD, 195.0F, 300.0F, 54.0F, 0x99FFFFFF);
         c.centered(Face.BOLD, 21.0F, Tx.t("No friends yet", "Noch keine Freunde"), 195.0F, 366.0F, Look.WHITE);
         c.paragraph(Face.TEXT, 14.5F, Tx.t("Add friends in the phone app. As soon as they accept, you can challenge them here.", "Füge in der Telefon-App Freunde hinzu. Sobald sie annehmen, kannst du sie hier herausfordern."), 46.0F, 398.0F, 298.0F, 20.0F, 0xB3FFFFFF, true);
         return false;
      }

      c.centered(Face.TEXT, 14.0F, Cloud.online() ? Tx.t("You can play even on different servers.", "Ihr könnt auch auf verschiedenen Servern sein.") : Tx.t("No connection. Trying again …", "Keine Verbindung. Neuer Versuch läuft …"), 195.0F, 128.0F, 0xA6FFFFFF);
      ui.beginScroll(this.scroll, 0.0F, 150.0F, Canvas.W, Canvas.H - 150.0F, all.size() * ROW + 60.0F);
      float y = 4.0F;
      for (Person p : all) {
         if (c.shows(0.0F, y, Canvas.W, ROW)) {
            c.rect(20.0F, y, 350.0F, ROW - 8.0F, 20.0F, p.on ? 0x1FFFFFFF : 0x0FFFFFFF);
            c.alpha(p.on ? 1.0F : 0.5F);
            c.face(p.face(), 32.0F, y + 11.0F, 42.0F, 12.0F);
            c.bold(16.0F, Type.fit(Face.BOLD, 16.0F, p.name, 120.0F), 86.0F, y + 29.0F, Look.WHITE);
            c.text(13.0F, Type.fit(Face.TEXT, 13.0F, p.status(), 130.0F), 86.0F, y + 48.0F, p.on ? 0xFF5BE584 : 0x99FFFFFF);
            c.alpha(1.0F);
            if (p.on) {
               int id = Ui.id(this.game + "-rival", (int)p.id);
               boolean hit = ui.tap(id, 222.0F, y + 11.0F, 136.0F, 42.0F);
               c.push();
               c.scale(1.0F - ui.press(id) * 0.05F, 290.0F, y + 32.0F);
               c.rect(222.0F, y + 12.0F, 136.0F, 40.0F, 20.0F, accent);
               c.centered(Face.BOLD, 14.5F, Tx.t("Challenge", "Herausfordern"), 290.0F, y + 32.0F, Look.WHITE);
               c.pop();
               if (hit) {
                  Duel.ask(p, this.game);
               }
            }
         }

         y += ROW;
      }

      ui.endScroll();
      return false;
   }

   private void one(Ui ui, Duel d, int accent) {
      Canvas c = ui.c;
      float pulse = (ui.time * 0.55F) % 1.0F;
      boolean waits = d.state() != Duel.State.OVER;
      if (waits) {
         for (int i = 0; i < 2; i++) {
            float k = (pulse + i * 0.5F) % 1.0F;
            c.ring(195.0F, 300.0F, 62.0F + k * 46.0F, 2.0F, 0.0F, 1.0F, Look.alpha(accent, 0.7F * (1.0F - k)));
         }
      }

      c.face(d.who.face(), 143.0F, 248.0F, 104.0F, 30.0F);
      c.centered(Face.BOLD, 24.0F, Type.fit(Face.BOLD, 24.0F, d.who.name, 320.0F), 195.0F, 400.0F, Look.WHITE);
      String line = switch (d.state()) {
         case ASKING -> Tx.t("The invitation is out. Waiting for an answer …", "Die Einladung ist raus. Warte auf Antwort …");
         case ASKED -> Tx.t("challenges you", "fordert dich heraus");
         case LINK -> Tx.t("Connecting …", "Verbinden …");
         default -> d.text().isEmpty() ? Tx.t("The game is over.", "Das Spiel ist vorbei.") : d.text();
      };
      c.paragraph(Face.TEXT, 15.0F, line, 46.0F, 434.0F, 298.0F, 20.0F, 0xB3FFFFFF, true);
      if (d.state() == Duel.State.ASKED) {
         if (ui.button(Ui.id(this.game + "-rival-yes"), Tx.t("Play", "Spielen"), 40.0F, 506.0F, 150.0F, 52.0F, Ui.PRIMARY)) {
            d.accept();
         } else if (ui.button(Ui.id(this.game + "-rival-no"), Tx.t("Not now", "Jetzt nicht"), 200.0F, 506.0F, 150.0F, 52.0F, Ui.GHOST)) {
            d.leave();
         }
      } else if (d.state() == Duel.State.OVER) {
         if (ui.button(Ui.id(this.game + "-rival-again"), Tx.t("Ask again", "Noch einmal fragen"), null, 75.0F, 506.0F, 240.0F, 52.0F, Ui.PRIMARY, d.who.on)) {
            Duel.ask(d.who, this.game);
         } else if (ui.button(Ui.id(this.game + "-rival-ok"), Tx.t("Back to the list", "Zurück zur Liste"), 75.0F, 570.0F, 240.0F, 48.0F, Ui.GHOST)) {
            d.leave();
         }
      } else if (ui.button(Ui.id(this.game + "-rival-cancel"), Tx.t("Cancel", "Abbrechen"), 110.0F, 506.0F, 170.0F, 50.0F, Ui.GHOST)) {
         d.leave();
      }
   }
}
