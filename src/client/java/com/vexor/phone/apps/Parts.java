package com.vexor.phone.apps;

import com.vexor.phone.Phone;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Call;
import com.vexor.phone.net.Cloud;
import com.vexor.phone.net.Person;
import com.vexor.phone.net.Social;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;

/** Bausteine fuer alle Apps, in denen andere Spieler vorkommen. */
final class Parts {
   static final float ROW = 70.0F;
   private static long offSince;

   private Parts() {
   }

   /** Gesicht aus dem Skin; der gruene Punkt heisst online. */
   static void face(Canvas c, Person p, float x, float y, float size, int ground) {
      c.face(p.face(), x, y, size, size * 0.3F);
      if (p.on) {
         float r = Math.max(5.0F, size * 0.125F);
         float at = size - r * 0.6F;
         c.circle(x + at, y + at, r + 2.4F, ground);
         c.circle(x + at, y + at, r, Look.GREEN);
      }
   }

   /** Zeichen hinter dem Namen: Haken = bewiesenes Minecraft-Konto, V = Vexor-Team. @return Breite */
   static float mark(Canvas c, boolean proven, boolean staff, float size, float x, float base) {
      if (!proven && !staff) {
         return 0.0F;
      }

      float r = size * 0.45F;
      float cy = base - size * 0.345F;
      c.circle(x + 4.0F + r, cy, r, staff ? Look.accent : Look.BLUE);
      c.icon(staff ? Icon.VEXOR : Icon.CHECK, x + 4.0F + r, cy, size * 0.62F, staff ? Look.onAccent() : Look.WHITE);
      return 4.0F + r * 2.0F;
   }

   static float name(Canvas c, Person p, float size, float x, float base, float max, int color) {
      float extra = p.proven || p.staff ? 4.0F + size * 0.9F : 0.0F;
      float w = c.bold(size, Type.fit(Face.BOLD, size, p.name, max - extra), x, base, color);
      return w + mark(c, p.proven, p.staff, size, x + w, base);
   }

   /** Name in der Mitte. */
   static void title(Canvas c, Person p, float size, float cx, float base, float max, int color) {
      float extra = p.proven || p.staff ? 4.0F + size * 0.9F : 0.0F;
      float w = Math.min(max - extra, Type.width(Face.BOLD, size, p.name)) + extra;
      name(c, p, size, cx - w * 0.5F, base, max, color);
   }

   /**
    * Zeile mit Gesicht, Name und einer Zeile darunter.
    *
    * @param right so viel Platz bleibt rechts fuer Knoepfe; sie muessen nach der Zeile gezeichnet werden
    */
   static boolean row(Ui ui, int id, Person p, String line, int color, float y, float right) {
      Canvas c = ui.c;
      boolean hit = ui.tap(id, 0.0F, y, Canvas.W, ROW);
      float press = ui.press(id);
      if (press > 0.01F) {
         c.rect(8.0F, y + 2.0F, Canvas.W - 16.0F, ROW - 4.0F, 18.0F, Look.alpha(Look.dark ? 0xFFFFFFFF : 0xFF000000, press * 0.07F));
      }

      face(c, p, 18.0F, y + 11.0F, 48.0F, Look.bg());
      float room = Canvas.W - 80.0F - 18.0F - right;
      name(c, p, 16.5F, 80.0F, y + 32.0F, room, Look.text());
      c.text(14.0F, Type.fit(Face.TEXT, 14.0F, line, room), 80.0F, y + 53.0F, color);
      return hit;
   }

   static void line(Canvas c, float y) {
      c.rect(80.0F, y + ROW - 0.75F, Canvas.W - 80.0F, 0.75F, 0.0F, Look.line());
   }

   /** Ueberschrift einer Gruppe in der Liste. @return ihre Hoehe */
   static float section(Canvas c, String s, float y) {
      c.bold(13.5F, s, 20.0F, y + 24.0F, Look.sub());
      return 34.0F;
   }

   /** Wie stehen wir zueinander? Eigene Listen wissen mehr als eine alte Antwort des Servers. */
   static String tie(Person p, String told) {
      if (Social.friend(p)) {
         return "friend";
      }

      if (Social.asks.contains(p)) {
         return "asks";
      }

      if (Social.asked.contains(p)) {
         return "asked";
      }

      return p.blocked != null ? p.blocked ? "blocked" : "none" : told.equals("blocked") ? told : "none";
   }

   /** Annehmen und Ablehnen einer Anfrage am rechten Rand der Zeile. */
   static void answer(Ui ui, Person p, float y) {
      int id = Ui.id("parts-ask", (int)p.id);
      if (ui.iconButton(id, Icon.CLOSE, Canvas.W - 88.0F, y + ROW * 0.5F, 38.0F, Look.text(), Look.raised())) {
         Social.leave(p);
      }

      if (ui.iconButton(id + 2, Icon.CHECK, Canvas.W - 38.0F, y + ROW * 0.5F, 38.0F, Look.WHITE, 0xFF22B573)) {
         Social.accept(p);
      }
   }

   // ------------------------------------------------------------ Verbindung

   /**
    * Ohne Konto oder ohne je verbunden gewesen zu sein gibt es nichts zu zeigen; dann steht hier, warum, und was hilft.
    *
    * @return true, wenn die App nichts weiter zeichnen soll
    */
   static boolean gate(Ui ui, float cy) {
      return gate(ui, cy, Tx.t("With your Vexor account you can write and call your friends, no matter which server they play on.", "Mit deinem Vexor-Konto schreibst du deinen Freunden und rufst sie an, egal auf welchem Server sie spielen."));
   }

   /** @param why wozu man hier ein Konto braucht */
   static boolean gate(Ui ui, float cy, String why) {
      switch (Cloud.state()) {
         case ONLINE -> {
            return false;
         }
         case NONE -> {
            ui.empty(
               Icon.CLOUD,
               Tx.t("Server not set up yet", "Server noch nicht eingerichtet"),
               Tx.t("Calls, messages and pictures run over the Vexor server. This version does not know its address yet.", "Anrufe, Nachrichten und Bilder laufen über den Vexor-Server. Diese Version kennt seine Adresse noch nicht."),
               cy
            );
            return true;
         }
         case OUT -> {
            ui.empty(
               Icon.USER,
               Tx.t("Sign in to continue", "Melde dich an"),
               why,
               cy
            );
            if (ui.button(Ui.id("parts-sign-in"), Tx.t("Sign in or create account", "Anmelden oder Konto erstellen"), 45.0F, cy + 112.0F, 300.0F, 50.0F, Ui.PRIMARY)) {
               SetupApp.account();
            }

            return true;
         }
         default -> {
            if (Social.known) {
               return false;
            }

            ui.spinner(Canvas.W * 0.5F, cy - 40.0F, 15.0F, Look.accent);
            ui.c.centered(Face.TEXT, 15.0F, Tx.t("Connecting to the Vexor server …", "Verbinde mit dem Vexor-Server …"), Canvas.W * 0.5F, cy, Look.sub());
            return true;
         }
      }
   }

   /** Schmaler Streifen, solange die Verbindung fehlt. @return seine Hoehe */
   static float offline(Ui ui, float y) {
      boolean off = Social.known && Cloud.signedIn() && !Cloud.online();
      long now = System.currentTimeMillis();
      if (!off) {
         offSince = now;
      }

      float h = ui.anim(Ui.id("parts-offline"), now - offSince > 1_500L ? 30.0F : 0.0F, 14.0F);
      if (h > 0.5F) {
         Canvas c = ui.c;
         String s = Tx.t("No connection. Trying again …", "Keine Verbindung. Neuer Versuch läuft …");
         float w = Type.width(Face.TEXT, 13.0F, s) + 24.0F;
         c.clip(0.0F, y, Canvas.W, h);
         c.rect(0.0F, y, Canvas.W, 30.0F, 0.0F, Look.alpha(Look.YELLOW, 0.15F));
         c.icon(Icon.OFFLINE, (Canvas.W - w) * 0.5F + 8.0F, y + 15.0F, 15.0F, Look.YELLOW);
         c.text(13.0F, s, (Canvas.W - w) * 0.5F + 24.0F, y + 19.6F, Look.dark ? Look.YELLOW : 0xFF8A6100);
         c.unclip();
      }

      return h;
   }

   /** Es laedt noch. Fehlt die Verbindung, steht das darunter. */
   static void loading(Ui ui, float cy) {
      ui.spinner(Canvas.W * 0.5F, cy, 14.0F, Deeds.PINK);
      if (!Cloud.online()) {
         ui.c.centered(Face.TEXT, 14.0F, Tx.t("No connection. Trying again …", "Keine Verbindung. Neuer Versuch läuft …"), Canvas.W * 0.5F, cy + 46.0F, Look.sub());
      }
   }

   // ------------------------------------------------------------ Fragen

   /**
    * Meldet etwas an das Vexor-Team; vorher wird nach dem Grund gefragt.
    *
    * @param done laeuft danach, zum Beispiel um das Gemeldete wegzunehmen; darf fehlen
    */
   static void report(int kind, long id, Runnable done) {
      Modal m = Modal.sheet(Tx.t("What is wrong?", "Was stimmt nicht?"));
      String[][] why = {
         {"Insult or bullying", "Beleidigung oder Mobbing"},
         {"Not suitable for children", "Nicht für Kinder geeignet"},
         {"Spam or fraud", "Spam oder Betrug"},
         {"Something else", "Etwas anderes"}
      };

      for (String[] w : why) {
         m.add(Tx.t(w[0], w[1]), () -> Social.report(kind, id, w[1], done));
      }

      Phone.os.ask(m);
   }

   static void askBlock(Person p, Runnable done) {
      Phone.os.ask(
         Modal.ask(
               Tx.t("Block " + p.name + "?", p.name + " blockieren?"),
               Tx.t("You will no longer be friends and cannot write, call or find each other. You can undo this in Settings.", "Ihr seid dann keine Freunde mehr und könnt euch nicht mehr schreiben, anrufen oder finden. In den Einstellungen kannst du es zurücknehmen.")
            )
            .add(Tx.t("Cancel", "Abbrechen"), null)
            .add(Tx.t("Block", "Blockieren"), null, true, () -> Social.block(p, true, done))
      );
   }

   /** Anrufen, mit Knoepfen am rechten Rand einer Zeile. @param video welche Art; null = beide nebeneinander */
   static void callButtons(Ui ui, Person p, Boolean video, float y) {
      int id = Ui.id("parts-call", (int)p.id);
      boolean both = video == null;
      if ((both || !video) && ui.iconButton(id, Icon.PHONE, Canvas.W - (both ? 88.0F : 38.0F), y + ROW * 0.5F, 40.0F, both ? Look.accent : Look.WHITE, both ? Look.raised() : 0xFF22B573)) {
         Call.start(p, false);
      }

      if ((both || video) && ui.iconButton(id + 2, Icon.VIDEO, Canvas.W - 38.0F, y + ROW * 0.5F, 40.0F, both ? Look.accent : Look.WHITE, both ? Look.raised() : 0xFF22B573)) {
         Call.start(p, true);
      }
   }
}
