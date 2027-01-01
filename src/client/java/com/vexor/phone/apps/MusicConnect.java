package com.vexor.phone.apps;

import com.vexor.phone.Phone;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Cloud.No;
import com.vexor.phone.net.Spotify;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Rows;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;

/** Erklaert die App, fuehrt durch das Verbinden mit dem eigenen Spotify-Konto und zeigt, was verbunden ist. */
final class MusicConnect {
   private static final Pattern CLIENT = Pattern.compile("(?<![0-9a-fA-F])[0-9a-fA-F]{32}(?![0-9a-fA-F])");
   private final MusicApp app;
   final MusicApp.Page page = this::connect;
   private final Field client = new Field("", 32).only(c -> c >= '0' && c <= '9' || c >= 'a' && c <= 'f' || c >= 'A' && c <= 'F');
   private final Scroll scroll = new Scroll();
   private float high = Canvas.H;
   /** Dieser Build hat eine eigene Kennung, der Spieler will aber seine benutzen. */
   private boolean own;
   private boolean filled;
   /** Der Spieler hat hier gerade auf „Verbinden" getippt; klappt es nicht, steht der Grund bei diesem Knopf. */
   private boolean tried;
   private No told;

   MusicConnect(MusicApp app) {
      this.app = app;
   }

   // ------------------------------------------------------------ Vor dem ersten Mal

   void hello(Ui ui) {
      Canvas c = ui.c;
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
      c.shadow(Canvas.W * 0.5F - 48.0F, 116.0F, 96.0F, 96.0F, 26.0F, 24.0F, Look.dark ? 0x80000000 : 0x40101426);
      this.app.icon(c, Canvas.W * 0.5F - 48.0F, 106.0F, 96.0F);
      c.centered(Face.BOLD, 27.0F, this.app.name(), Canvas.W * 0.5F, 242.0F, Look.text());
      float y = 296.0F;
      y = point(c, Icon.PLAY, 0xFFF2602E, y, Tx.t("Works right away", "Geht sofort"), Tx.t("See what Spotify plays on this PC. Pause and skip without leaving Minecraft.", "Sieh, was Spotify auf diesem PC spielt. Pause und Weiter, ohne Minecraft zu verlassen."));
      y = point(
         c,
         Icon.USER,
         Look.BLUE,
         y,
         Tx.t("Your own account", "Dein eigenes Konto"),
         Tx.t("Connect it for playlists, liked songs and search. You sign in on Spotify's own page, Vexor never sees your password.", "Verbinde es für Playlists, Lieblingssongs und Suche. Du meldest dich auf der Seite von Spotify an, Vexor sieht dein Passwort nie.")
      );
      point(
         c,
         Icon.VOLUME,
         0xFF8B5CF6,
         y,
         Tx.t("The sound stays in Spotify", "Der Ton bleibt bei Spotify"),
         Tx.t("The phone is the remote control. Spotify itself plays the music.", "Das Handy ist die Fernbedienung. Die Musik spielt Spotify selbst.")
      );
      if (ui.button(Ui.id("music-go"), Tx.t("Continue", "Weiter"), 24.0F, 730.0F, Canvas.W - 48.0F, 52.0F, Ui.PRIMARY)) {
         MusicApp.begin();
      }
   }

   private static float point(Canvas c, Icon icon, int color, float y, String title, String text) {
      c.tile(30.0F, y, 44.0F, 44.0F, 13.0F, Canvas.mix(color, 0xFFFFFFFF, 0.18F), color);
      c.icon(icon, 52.0F, y + 22.0F, 25.0F, Look.WHITE);
      c.bold(17.0F, title, 92.0F, y + 15.0F, Look.text());
      return y + 38.0F + c.paragraph(Face.TEXT, 14.5F, text, 92.0F, y + 36.0F, Canvas.W - 122.0F, 20.0F, Look.sub(), false) + 14.0F;
   }

   // ------------------------------------------------------------ Verbinden

   /** Die Seite geht neu auf. */
   void fresh() {
      this.tried = false;
      this.own = false;
      this.scroll.top();
   }

   /** @return true, wenn der Schritt zurueck innerhalb dieser Seite blieb */
   boolean back() {
      if (Spotify.state() == Spotify.State.ASKING) {
         Spotify.cancel();
         return true;
      }

      if (this.own) {
         this.own = false;
         return true;
      }

      Spotify.forgive();
      this.tried = false;
      return false;
   }

   private void connect(Ui ui) {
      Canvas c = ui.c;
      if (Spotify.state() == Spotify.State.ASKING) {
         this.waiting(ui);
      } else if (!this.own && (Spotify.proven() || Spotify.built() && Spotify.own().isEmpty())) {
         this.simple(ui);
      } else {
         this.steps(ui);
      }

      c.rect(0.0F, 0.0F, Canvas.W, 98.0F, 0.0F, Look.alpha(Look.bg(), 0.95F));
      if (ui.iconButton(Ui.id("connect-back"), Icon.BACK, 26.0F, 74.0F, 24.0F, Look.text(), 0) && !this.back()) {
         this.app.close();
      }

      c.centered(Face.BOLD, 17.0F, Tx.t("Connect Spotify", "Spotify verbinden"), Canvas.W * 0.5F, 74.0F, Look.text());
   }

   private float trouble(Canvas c, float y) {
      if (Spotify.trouble() == null) {
         return y;
      }

      String s = Spotify.say(Spotify.trouble());
      float h = 26.0F + Type.wrap(Face.TEXT, 14.5F, s, Canvas.W - 92.0F).size() * 20.0F;
      c.rect(16.0F, y, Canvas.W - 32.0F, h, 18.0F, Look.alpha(Look.YELLOW, 0.15F));
      c.icon(Icon.INFO, 40.0F, y + 24.0F, 20.0F, Look.dark ? Look.YELLOW : 0xFF8A6100);
      c.paragraph(Face.TEXT, 14.5F, s, 60.0F, y + 28.0F, Canvas.W - 92.0F, 20.0F, Look.text(), false);
      return y + h + 14.0F;
   }

   /** Mit der Kennung dieses Builds oder einer, die schon einmal ging, reicht ein Knopf. */
   private void simple(Ui ui) {
      Canvas c = ui.c;
      float y = this.trouble(c, 116.0F) + 40.0F;
      this.app.icon(c, Canvas.W * 0.5F - 40.0F, y, 80.0F);
      y += 124.0F;
      c.centered(Face.BOLD, 22.0F, Tx.t("One tap and one sign-in", "Ein Tipp und eine Anmeldung"), Canvas.W * 0.5F, y, Look.text());
      y += 34.0F;
      y += c.paragraph(
         Face.TEXT,
         15.0F,
         Tx.t(
            "The sign-in page of Spotify opens in the browser of your PC. Say yes there and come back to Minecraft.",
            "Im Browser deines PCs öffnet sich die Anmeldung von Spotify. Stimm dort zu und komm zurück zu Minecraft."
         ),
         36.0F,
         y,
         Canvas.W - 72.0F,
         21.0F,
         Look.sub(),
         true
      ) + 22.0F;
      if (ui.button(Ui.id("connect-go"), Tx.t("Sign in at Spotify", "Bei Spotify anmelden"), 24.0F, y, Canvas.W - 48.0F, 52.0F, Ui.PRIMARY)) {
         Spotify.connect();
      }

      String other = Spotify.own().isEmpty() ? Tx.t("Use my own Client ID", "Eigene Client ID benutzen") : Tx.t("Use another Client ID", "Andere Client ID benutzen");
      if (ui.button(Ui.id("connect-own"), other, 24.0F, y + 62.0F, Canvas.W - 48.0F, 44.0F, Ui.GHOST)) {
         this.own = true;
         Spotify.forgive();
      }

      privacy(c, 700.0F);
   }

   private static float privacy(Canvas c, float y) {
      return y + c.paragraph(
         Face.TEXT,
         12.5F,
         Tx.t(
            "The phone may then see and control what plays, read your playlists and saved music, and add liked songs. Your access stays encrypted on this PC. You can disconnect at any time.",
            "Das Handy darf dann sehen und steuern, was läuft, deine Playlists und gemerkte Musik lesen und Lieblingssongs hinzufügen. Dein Zugang bleibt verschlüsselt auf diesem PC. Trennen kannst du jederzeit."
         ),
         30.0F,
         y,
         Canvas.W - 60.0F,
         17.0F,
         Look.faint(),
         true
      );
   }

   /** Ohne Kennung im Build macht sich jeder Spieler einmal seine eigene; so verlangt es Spotify fuer kleine Apps. */
   private void steps(Ui ui) {
      Canvas c = ui.c;
      if (!this.filled) {
         this.filled = true;
         this.client.set(Spotify.own());
      }

      ui.beginScroll(this.scroll, 0.0F, 0.0F, Canvas.W, Canvas.H - ui.keyboard, this.high);
      float y = this.tried ? 114.0F : this.trouble(c, 114.0F);
      y += c.paragraph(
         Face.TEXT,
         14.5F,
         Tx.t(
            "Spotify gives small apps no shared key. So you make your own once: it takes about three minutes and costs nothing. Spotify requires Premium for it.",
            "Spotify gibt kleinen Apps keinen gemeinsamen Schlüssel. Deshalb machst du dir einmal deinen eigenen: Das dauert etwa drei Minuten und kostet nichts. Spotify verlangt dafür Premium."
         ),
         22.0F,
         y + 12.0F,
         Canvas.W - 44.0F,
         20.0F,
         Look.sub(),
         false
      ) + 12.0F;
      y = this.step(
         ui, 1, y, Tx.t("Open Spotify's page for developers and sign in with your normal account.", "Öffne die Entwickler-Seite von Spotify und melde dich mit deinem normalen Konto an."), Tx.t("Open page", "Seite öffnen"), Icon.ARROW_OUT, () -> Spotify.visit(Spotify.DASHBOARD)
      );
      y = this.step(
         ui, 2, y, Tx.t("Choose “Create app”. Name and description are up to you, for example “My phone”. The word Spotify is not allowed in the name.", "Wähl „Create app“. Name und Beschreibung sind egal, zum Beispiel „Mein Handy“. Nur das Wort Spotify darf im Namen nicht vorkommen."), null, null, null
      );
      y = this.step(ui, 3, y, Tx.t("Put this address under “Redirect URI” and choose “Add”:\n", "Trag diese Adresse unter „Redirect URI“ ein und wähl „Add“:\n") + Spotify.BACK, Tx.t("Copy address", "Adresse kopieren"), Icon.COPY, () -> {
         Minecraft.getInstance().keyboardHandler.setClipboard(Spotify.BACK);
         Phone.os.ui.toast(Tx.t("Address copied", "Adresse kopiert"));
      });
      y = this.step(ui, 4, y, Tx.t("Tick “Web API”, accept the terms and choose “Save”.", "Kreuz „Web API“ an, stimm den Bedingungen zu und wähl „Save“."), null, null, null);
      y = this.step(ui, 5, y, Tx.t("Copy the “Client ID” of your new app and paste it here:", "Kopier die „Client ID“ deiner neuen App und füg sie hier ein:"), Tx.t("Paste", "Einfügen"), Icon.COPY, this::paste);
      this.client.hint = "Client ID";
      ui.field(this.client, Ui.id("connect-client"), 16.0F, y, Canvas.W - 32.0F, 48.0F, Icon.LINK);
      y += 60.0F;
      if (this.tried) {
         y = this.trouble(c, y);
      }

      String id = this.client.text().toLowerCase(java.util.Locale.ROOT);
      if (ui.button(Ui.id("connect-start"), Tx.t("Connect", "Verbinden"), null, 16.0F, y, Canvas.W - 32.0F, 52.0F, Ui.PRIMARY, Spotify.good(id))) {
         ui.focus(null);
         this.tried = true;
         this.told = null;
         Spotify.own(id);
         Spotify.connect();
      }

      y = privacy(c, y + 76.0F);
      this.high = y + 40.0F;
      ui.endScroll();
      if (this.tried && this.told != Spotify.trouble()) {
         this.told = Spotify.trouble();
         this.scroll.to(Math.max(0.0F, this.high - Canvas.H));
      }
   }

   private float step(Ui ui, int n, float y, String text, String button, Icon icon, Runnable run) {
      Canvas c = ui.c;
      float room = Canvas.W - 98.0F;
      float lines = Type.wrap(Face.TEXT, 14.5F, text, room).size() * 20.0F;
      float h = 26.0F + lines + (button == null ? 0.0F : 50.0F);
      c.rect(16.0F, y, Canvas.W - 32.0F, h, 18.0F, Look.card());
      c.circle(40.0F, y + 24.0F, 13.0F, Look.accent);
      c.centered(Face.BOLD, 14.0F, Integer.toString(n), 40.0F, y + 24.0F, Look.onAccent());
      c.paragraph(Face.TEXT, 14.5F, text, 64.0F, y + 29.0F, room, 20.0F, Look.text(), false);
      if (button != null && ui.button(Ui.id("connect-step", n), button, icon, 64.0F, y + h - 52.0F, 190.0F, 40.0F, Ui.SECONDARY, true)) {
         run.run();
      }

      return y + h + 10.0F;
   }

   private void paste() {
      String s = Minecraft.getInstance().keyboardHandler.getClipboard();
      Matcher m = CLIENT.matcher(s == null ? "" : s);
      if (m.find()) {
         this.client.set(m.group().toLowerCase(java.util.Locale.ROOT));
      } else {
         Phone.os.ui.toast(Tx.t("There is no Client ID in your clipboard. It has 32 letters and digits.", "In deiner Zwischenablage ist keine Client ID. Sie hat 32 Buchstaben und Ziffern."));
      }
   }

   private void waiting(Ui ui) {
      Canvas c = ui.c;
      ui.spinner(Canvas.W * 0.5F, 270.0F, 19.0F, Look.text());
      c.centered(Face.BOLD, 21.0F, Tx.t("Continue in your browser", "Weiter in deinem Browser"), Canvas.W * 0.5F, 332.0F, Look.text());
      c.paragraph(
         Face.TEXT,
         15.0F,
         Tx.t(
            "Say yes on Spotify's page, then come back. This page goes on by itself.",
            "Stimm auf der Seite von Spotify zu und komm dann zurück. Hier geht es von selbst weiter."
         ),
         40.0F,
         366.0F,
         Canvas.W - 80.0F,
         21.0F,
         Look.sub(),
         true
      );
      if (ui.button(Ui.id("connect-again"), Tx.t("Open the page again", "Seite noch einmal öffnen"), 60.0F, 452.0F, Canvas.W - 120.0F, 46.0F, Ui.SECONDARY)) {
         Spotify.again();
      }

      if (ui.button(Ui.id("connect-stop"), Tx.t("Cancel", "Abbrechen"), 60.0F, 506.0F, Canvas.W - 120.0F, 44.0F, Ui.GHOST)) {
         Spotify.cancel();
      }

      c.paragraph(
         Face.TEXT,
         13.0F,
         Tx.t(
            "Does Spotify show an error instead? Then compare the Client ID and the Redirect URI, every character counts.",
            "Zeigt Spotify stattdessen einen Fehler? Dann vergleich die Client ID und die Redirect URI, jedes Zeichen zählt."
         ),
         40.0F,
         620.0F,
         Canvas.W - 80.0F,
         18.0F,
         Look.faint(),
         true
      );
   }

   // ------------------------------------------------------------ Verbunden

   void me(Ui ui) {
      Canvas c = ui.c;
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
      c.bold(30.0F, Tx.t("Account", "Konto"), 18.0F, 88.0F, Look.text());
      String name = Spotify.name();
      c.circle(Canvas.W * 0.5F, 156.0F, 39.0F, Look.raised());
      c.centered(Face.BOLD, 34.0F, name.isEmpty() ? "?" : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Tx.locale()), Canvas.W * 0.5F, 156.0F, Look.text());
      c.centered(Face.BOLD, 20.0F, Type.fit(Face.BOLD, 20.0F, name, 300.0F), Canvas.W * 0.5F, 220.0F, Look.text());
      c.centered(Face.TEXT, 14.0F, Tx.t("Connected with Spotify", "Mit Spotify verbunden"), Canvas.W * 0.5F, 243.0F, Look.sub());
      Rows r = new Rows(ui, "music-me", 268.0F);
      r.group(3);
      r.info(Icon.CLOCK, Look.BLUE, Tx.t("Signed in until", "Angemeldet bis"), Tx.date(Spotify.until()));
      String id = Spotify.own();
      r.info(Icon.LINK, 0xFF8B5CF6, "Client ID", id.isEmpty() ? Tx.t("from Vexor", "von Vexor") : id.substring(0, 6) + " … " + id.substring(26));
      if (r.row(Icon.DEVICE, 0xFFF2602E, Tx.t("Devices", "Geräte"), "")) {
         this.app.devices();
      }

      r.note(Tx.t("Spotify asks everyone to sign in again after half a year.", "Nach einem halben Jahr verlangt Spotify von jedem eine neue Anmeldung."));
      r.space(8.0F);
      r.group(2);
      if (r.action(Icon.ARROW_OUT, Tx.t("Manage at Spotify", "Bei Spotify verwalten"), false)) {
         Spotify.visit(Spotify.GRANTS);
      }

      if (r.action(Icon.LOGOUT, Tx.t("Disconnect", "Verbindung trennen"), true)) {
         Phone.os.ask(
            Modal.ask(
                  Tx.t("Disconnect Spotify?", "Spotify trennen?"),
                  Tx.t(
                     "The phone deletes your access and everything it loaded. Your music at Spotify stays as it is.",
                     "Das Handy löscht deinen Zugang und alles, was es geladen hat. An deiner Musik bei Spotify ändert sich nichts."
                  )
               )
               .add(Tx.t("Cancel", "Abbrechen"), null)
               .add(Tx.t("Disconnect", "Trennen"), null, true, Spotify::disconnect)
         );
      }

      r.note(Tx.t("Songs, titles and pictures come from Spotify. Vexor Phone is not made or checked by Spotify.", "Lieder, Titel und Bilder kommen von Spotify. Vexor Phone ist nicht von Spotify gemacht oder geprüft."));
   }
}
