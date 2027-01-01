package com.vexor.phone.apps;

import com.vexor.phone.Battery;
import com.vexor.phone.Data;
import com.vexor.phone.Me;
import com.vexor.phone.Phone;
import com.vexor.phone.PhoneView;
import com.vexor.phone.Prefs;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Cloud;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Nav;
import com.vexor.phone.ui.Rows;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.nio.file.Path;
import java.util.List;

/** Einstellungen des Handys. */
public final class SettingsApp extends App {
   private static final int GREY = 0xFF6B7280;
   private static final int ORANGE = 0xFFFF8A3D;
   private static final int PURPLE = 0xFF8B5CF6;

   private enum Id {
      ROOT, DISPLAY, WALLPAPER, COLORS, SOUND, MIC, HAND, BATTERY, LANGUAGE, ABOUT, ACCOUNT, BIO, PASSWORD, CARD, CODE, DEVICES, BLOCKED, DELETE
   }

   private static final class Page {
      final Id id;
      final Scroll scroll = new Scroll();
      float height = 900.0F;

      Page(Id id) {
         this.id = id;
      }
   }

   private final Nav<Page> nav = new Nav<>(new Page(Id.ROOT));
   private final WallPages walls = new WallPages(this);
   private final AccountPages account = new AccountPages(this);
   private final MicTest test = new MicTest();
   private boolean testing;

   public SettingsApp() {
      super("settings");
   }

   @Override
   public String name() {
      return Tx.t("Settings", "Einstellungen");
   }

   @Override
   public boolean fixed() {
      return true;
   }

   @Override
   public String category() {
      return Tx.t("System", "System");
   }

   @Override
   public String about() {
      return Tx.t("Wallpaper, colors, sounds, account and how you hold your phone.", "Hintergrund, Farben, Töne, Konto und wie du dein Handy hältst.");
   }

   @Override
   public boolean back() {
      if (this.walls.cropping()) {
         this.walls.cancel();
         return true;
      }

      this.testing = false;
      return this.nav.pop();
   }

   @Override
   public void closed() {
      this.testing = false;
      this.walls.leave();
   }

   @Override
   public boolean fullscreen() {
      return this.walls.cropping();
   }

   @Override
   public boolean wheel(float steps) {
      return this.walls.wheel(steps);
   }

   @Override
   public boolean drop(List<Path> files) {
      if (this.nav.top().id != Id.WALLPAPER) {
         return false;
      }

      List<Path> good = Pick.pictures(files);
      if (!good.isEmpty()) {
         this.walls.edit(good.get(0));
      }

      return true;
   }

   /** Rueckt dieses Bild als Hintergrund zurecht, egal wo der Spieler gerade ist. */
   public void wallpaper(Path picture) {
      if (this.nav.top().id != Id.WALLPAPER) {
         this.nav.reset(new Page(Id.ROOT));
         this.nav.lay(new Page(Id.WALLPAPER));
      }

      Phone.os.open(this);
      this.walls.edit(picture);
   }

   /** Von der Mitteilung ueber ein neues Update: gleich auf die Seite, auf der es steht. */
   /** Oeffnet die Seite mit den selbst gemischten Farben. */
   void colors() {
      this.go(Id.COLORS);
   }

   private void go(Id id) {
      this.nav.push(new Page(id));
   }

   /** Oeffnet eine Kontoseite. */
   void account(String page) {
      this.go(Id.valueOf(page));
   }

   /** Zurueck zur ersten Seite, zum Beispiel nach dem Abmelden. */
   void root() {
      this.nav.reset(new Page(Id.ROOT));
   }

   @Override
   public void draw(Ui ui) {
      if (this.nav.top().id.ordinal() >= Id.ACCOUNT.ordinal() && !Cloud.signedIn()) {
         // Von einem anderen Geraet aus abgemeldet: hier gibt es kein Konto mehr.
         this.root();
      }

      boolean was = ui.passive;
      ui.passive = was || this.walls.cropping();
      this.nav.draw(ui, p -> this.page(ui, p));
      ui.passive = was;
      this.walls.overlay(ui);
   }

   private void page(Ui ui, Page p) {
      Canvas c = ui.c;
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
      ui.beginScroll(p.scroll, 0.0F, 98.0F, Canvas.W, Canvas.H - 98.0F, p.height + 40.0F);
      Rows r = new Rows(ui, "set-" + p.id, 16.0F);
      switch (p.id) {
         case ROOT -> this.root(ui, r);
         case DISPLAY -> this.display(ui, r);
         case WALLPAPER -> this.walls.main(ui, r);
         case COLORS -> this.walls.colors(ui, r);
         case SOUND -> this.sound(r);
         case MIC -> this.microphone(ui, r);
         case HAND -> this.hand(ui, r);
         case BATTERY -> this.battery(r);
         case LANGUAGE -> this.language(r);
         case ABOUT -> this.about(r);
         case ACCOUNT -> this.account.account(ui, r);
         case BIO -> this.account.bio(ui, r);
         case PASSWORD -> this.account.password(ui, r);
         case CARD -> this.account.card(ui, r);
         case CODE -> this.account.code(ui, r);
         case DEVICES -> this.account.devices(ui, r);
         case BLOCKED -> this.account.blocked(ui, r);
         case DELETE -> this.account.delete(ui, r);
      }

      p.height = r.y() + ui.keyboard;
      ui.endScroll();
      if (ui.header(this.title(p.id), p.id != Id.ROOT)) {
         this.back();
      }
   }

   private String title(Id id) {
      return switch (id) {
         case ROOT -> this.name();
         case DISPLAY -> Tx.t("Display", "Anzeige");
         case WALLPAPER -> Tx.t("Wallpaper", "Hintergrund");
         case COLORS -> Tx.t("Your own colors", "Eigene Farben");
         case SOUND -> Tx.t("Sounds & notifications", "Töne & Mitteilungen");
         case MIC -> Tx.t("Microphone", "Mikrofon");
         case HAND -> Tx.t("Phone in hand", "Handy in der Hand");
         case BATTERY -> Tx.t("Battery", "Akku");
         case LANGUAGE -> Tx.t("Language", "Sprache");
         case ABOUT -> Tx.t("About this phone", "Über dieses Handy");
         case ACCOUNT -> Tx.t("Account", "Konto");
         case BIO -> Tx.t("About me", "Über mich");
         case PASSWORD -> Tx.t("Change password", "Passwort ändern");
         case CARD, CODE -> Tx.t("Emergency card", "Notfall-Karte");
         case DEVICES -> Tx.t("Signed-in devices", "Angemeldete Geräte");
         case BLOCKED -> Tx.t("Blocked players", "Blockierte Spieler");
         case DELETE -> Tx.t("Delete account", "Konto löschen");
      };
   }

   private void root(Ui ui, Rows r) {
      this.account.head(ui, r);
      r.group(2);
      if (r.row(Icon.SUN, Look.BLUE, Tx.t("Display", "Anzeige"), "")) {
         this.go(Id.DISPLAY);
      }

      if (r.row(Icon.IMAGE, 0xFF22B8A6, Tx.t("Wallpaper", "Hintergrund"), "")) {
         this.go(Id.WALLPAPER);
      }

      r.space(18.0F);
      r.group(4);
      if (r.row(Icon.BELL, Look.RED, Tx.t("Sounds & notifications", "Töne & Mitteilungen"), "")) {
         this.go(Id.SOUND);
      }

      if (r.row(Icon.HAND, ORANGE, Tx.t("Phone in hand", "Handy in der Hand"), "")) {
         this.go(Id.HAND);
      }

      if (r.row(Icon.BOLT, Look.GREEN, Tx.t("Battery", "Akku"), Battery.percent() + "%")) {
         this.go(Id.BATTERY);
      }

      if (r.row(Icon.GLOBE, PURPLE, Tx.t("Language", "Sprache"), Tx.german ? "Deutsch" : "English")) {
         this.go(Id.LANGUAGE);
      }

      r.space(18.0F);
      r.group(1);
      if (r.row(Icon.INFO, GREY, Tx.t("About this phone", "Über dieses Handy"), "")) {
         this.go(Id.ABOUT);
      }
   }

   private void display(Ui ui, Rows r) {
      Canvas c = ui.c;
      r.title(Tx.t("Look", "Aussehen"));
      r.group(2);
      if (r.toggle(Icon.MOON, 0xFF4F46E5, Tx.t("Dark mode", "Dunkles Design"), Prefs.dark)) {
         Prefs.set("dark", !Prefs.dark);
      }

      Prefs.brightness = 0.25F + 0.75F * r.slider(Icon.SUN, (Prefs.brightness - 0.25F) / 0.75F);
      if (r.settled()) {
         Prefs.setHere("brightness", Math.round(Prefs.brightness * 100.0F) / 100.0F);
      }

      r.title(Tx.t("Accent color", "Akzentfarbe"));
      int pick = this.dots(ui, "accent", r.y(), Look.ACCENTS, Prefs.accent);
      if (pick != Prefs.accent) {
         Prefs.set("accent", pick);
         Sounds.play(Sounds.TICK);
      }

      r.space(76.0F);
      r.title(Tx.t("Case color", "Gehäusefarbe"));
      int[][] bodies = new int[PhoneView.BODIES.length][];
      for (int i = 0; i < bodies.length; i++) {
         bodies[i] = new int[]{0xFF000000 | PhoneView.BODIES[i][0], 0xFF000000 | PhoneView.BODIES[i][1]};
      }

      pick = this.dots(ui, "body", r.y(), bodies, Prefs.body);
      if (pick != Prefs.body) {
         Prefs.set("body", pick);
         Sounds.play(Sounds.TICK);
      }

      r.space(76.0F);
   }

   private int dots(Ui ui, String name, float y, int[][] colors, int on) {
      Canvas c = ui.c;
      c.rect(16.0F, y, Canvas.W - 32.0F, 72.0F, 20.0F, Look.card());
      float each = (Canvas.W - 48.0F) / colors.length;

      for (int i = 0; i < colors.length; i++) {
         float cx = 24.0F + (i + 0.5F) * each;
         float cy = y + 36.0F;
         int id = Ui.id("dot-" + name, i);
         if (ui.tap(id, cx - each * 0.5F, y, each, 72.0F)) {
            on = i;
         }

         float t = ui.anim(id + 2, i == on ? 1.0F : 0.0F, 18.0F);
         c.diagonal(cx - 17.0F, cy - 17.0F, 34.0F, 34.0F, 17.0F, colors[i][0], colors[i][1]);
         c.stroke(cx - 17.0F, cy - 17.0F, 34.0F, 34.0F, 17.0F, 1.0F, 0x33FFFFFF);
         if (t > 0.01F) {
            c.ring(cx, cy, 22.0F, 2.5F, 0.0F, 1.0F, Look.alpha(Look.text(), t));
         }
      }

      return on;
   }


   private void sound(Rows r) {
      r.title(Tx.t("Volume", "Lautstärke"));
      r.group(2);
      Prefs.volume = r.slider(Icon.VOLUME, Prefs.volume);
      if (r.settled()) {
         Prefs.setHere("volume", Math.round(Prefs.volume * 100.0F) / 100.0F);
         Sounds.play(Sounds.NOTE);
      }

      if (r.toggle(Icon.BELL, Look.RED, Tx.t("Interface sounds", "Bedienklänge"), Prefs.sounds)) {
         Prefs.setHere("sounds", !Prefs.sounds);
      }

      r.note(Tx.t("The master volume of Minecraft applies on top of this.", "Zusätzlich gilt die Gesamtlautstärke von Minecraft."));
      r.group(1);
      if (r.row(Icon.MIC, ORANGE, Tx.t("Microphone", "Mikrofon"), Prefs.mic.isEmpty() ? "Windows" : MicTest.pretty(Prefs.mic))) {
         this.test.look();
         this.go(Id.MIC);
      }

      r.space(18.0F);
      r.group(1);
      if (r.toggle(Icon.MOON, 0xFF4F46E5, Tx.t("Quiet mode", "Ruhemodus"), Prefs.quiet)) {
         Prefs.set("quiet", !Prefs.quiet);
      }

      r.note(Tx.t("Messages and calls arrive silently and do not pop up.", "Nachrichten und Anrufe kommen lautlos an und blenden sich nicht ein."));
   }

   private void microphone(Ui ui, Rows r) {
      r.title(Tx.t("For calls", "Für Anrufe"));
      List<String> all = this.test.names();
      r.group(all.size() + 1);
      if (r.choice(Tx.t("As set in Windows", "Wie in Windows eingestellt"), Prefs.mic.isEmpty())) {
         Prefs.setHere("mic", "");
      }

      for (String n : all) {
         if (r.choice(Type.fit(Face.TEXT, 16.0F, MicTest.pretty(n), 290.0F), Prefs.mic.equals(n))) {
            Prefs.setHere("mic", n);
         }
      }

      r.note(
         this.test.looked()
            ? Tx.t("With a headset nobody hears an echo.", "Mit einem Headset hört niemand ein Echo.")
            : Tx.t("Looking for microphones …", "Suche Mikrofone …")
      );
      r.title(Tx.t("Test", "Ausprobieren"));
      r.group(this.testing ? 2 : 1);
      if (r.toggle(Icon.MIC, ORANGE, Tx.t("Listen in", "Kurz hineinhören"), this.testing)) {
         this.testing = !this.testing;
      }

      if (this.testing) {
         float level = ui.anim(Ui.id("set-level"), this.test.level(Prefs.mic), 20.0F);
         Canvas c = ui.c;
         float y = r.y();
         float each = (Canvas.W - 72.0F) / 24.0F;
         for (int i = 0; i < 24; i++) {
            boolean on = level * 24.0F > i + 0.3F;
            c.rect(36.0F + i * each, y + 17.0F, each - 4.0F, 20.0F, 3.0F, on ? i > 20 ? Look.RED : i > 16 ? Look.YELLOW : Look.GREEN : Look.raised());
         }

         r.space(54.0F);
      }

      r.note(
         this.testing && this.test.none()
            ? Tx.t("No microphone answers. In Windows check Settings › Privacy › Microphone.", "Kein Mikrofon antwortet. Prüfe in Windows: Einstellungen › Datenschutz › Mikrofon.")
            : Tx.t("Say something: the bar must move. Nothing is recorded or sent.", "Sag etwas: Der Balken muss sich bewegen. Es wird nichts aufgenommen und nichts verschickt.")
      );
   }

   private void hand(Ui ui, Rows r) {
      r.title(Tx.t("Keys", "Tasten"));
      String pages = Phone.pageKeys();
      r.group(pages.isEmpty() ? 2 : 3);
      r.info(Icon.KEYBOARD, GREY, Tx.t("Open / put away", "Öffnen / wegstecken"), Phone.keyName(false));
      r.info(Icon.HAND, GREY, Tx.t("Keep in hand", "In der Hand behalten"), Phone.keyName(true));
      if (!pages.isEmpty()) {
         r.info(Icon.DOWN, GREY, Tx.t("Scroll", "Scrollen"), pages);
      }

      r.note(
         Tx.t(
            "Scrolling also works while you play with the phone in your hand, for example from one TikTok to the next. Change the keys under Options › Controls › Key Binds › Vexor Phone. With the phone open: right mouse button = back, Esc = put away, click next to it = keep playing with the phone in hand.",
            "Scrollen geht auch, während du mit dem Handy in der Hand spielst, zum Beispiel von einem TikTok zum nächsten. Die Tasten änderst du unter Optionen › Steuerung › Tastenbelegung › Vexor Phone. Bei offenem Handy: rechte Maustaste = zurück, Esc = wegstecken, daneben klicken = mit dem Handy in der Hand weiterspielen."
         )
      );
      r.title(Tx.t("Position", "Position"));
      r.group(2);
      if (r.toggle(Icon.MOVE, ORANGE, Tx.t("Other hand", "Andere Hand"), Prefs.rightSide)) {
         Prefs.setHere("rightSide", !Prefs.rightSide);
      }

      Prefs.size = r.slider(Icon.DEVICE, Prefs.size);
      if (r.settled()) {
         Prefs.setHere("size", Math.round(Prefs.size * 100.0F) / 100.0F);
      }

      r.note(Tx.t("Size of the phone while you hold it and keep playing.", "Größe des Handys, während du es hältst und weiterspielst."));
      r.title(Tx.t("Lock", "Sperren"));
      r.group(3);
      int now = (int)Data.number(Data.section(Data.here, "settings"), "lockAfter", 0L);
      String[] names = {Tx.t("Immediately", "Sofort"), Tx.t("After 2 minutes", "Nach 2 Minuten"), Tx.t("Never", "Nie")};
      for (int i = 0; i < 3; i++) {
         if (r.choice(names[i], now == i)) {
            Data.putHere("settings", "lockAfter", i);
         }
      }

      r.note(Tx.t("How soon the phone locks after you put it away. You unlock it with a click, there is no code.", "Wie schnell sich das Handy nach dem Wegstecken sperrt. Du entsperrst es mit einem Klick, einen Code gibt es nicht."));
   }

   private void battery(Rows r) {
      r.group(3);
      r.info(Icon.BOLT, Look.GREEN, Tx.t("Charge", "Ladung"), Battery.percent() + "%" + (Battery.charging() ? Tx.t(" · charging", " · lädt") : ""));
      if (r.toggle(null, 0, Tx.t("Show percentage", "Prozent anzeigen"), Prefs.percent)) {
         Prefs.set("percent", !Prefs.percent);
      }

      if (r.toggle(null, 0, Tx.t("Battery of this PC", "Akku dieses PCs"), Prefs.realBattery)) {
         Prefs.setHere("realBattery", !Prefs.realBattery);
      }

      r.note(
         Prefs.realBattery && !Battery.real()
            ? Tx.t("This PC reports no battery, so the phone keeps using its own.", "Dieser PC meldet keinen Akku, deshalb nutzt das Handy seinen eigenen.")
            : Tx.t(
               "The phone has its own battery: it drains slowly while you use it and charges in your pocket. It never runs completely empty.",
               "Das Handy hat einen eigenen Akku: Er sinkt langsam, während du es benutzt, und lädt in der Tasche. Ganz leer wird er nie."
            )
      );
   }

   private void language(Rows r) {
      r.group(3);
      String now = Data.text(Data.section(Data.here, "settings"), "language", "auto");
      String[] ids = {"auto", "de", "en"};
      String[] names = {Tx.t("Automatic", "Automatisch"), "Deutsch", "English"};
      for (int i = 0; i < 3; i++) {
         if (r.choice(names[i], now.equals(ids[i]))) {
            Phone.language(ids[i]);
         }
      }

      r.note(Tx.t("Automatic follows the language of Minecraft.", "Automatisch richtet sich nach der Sprache von Minecraft."));
   }

   private void about(Rows r) {
      r.group(4);
      r.info(Icon.VEXOR, Look.accent, Tx.t("Model", "Modell"), "VEXOR PHONE");
      r.info(Icon.USER, Look.BLUE, Tx.t("Player", "Spieler"), Type.fit(Face.TEXT, 15.0F, Me.name(), 170.0F));
      r.info(Icon.INFO, GREY, "Vexor", Phone.version());
      r.info(Icon.DOWNLOAD, Look.GREEN, "Update", com.vexor.phone.Updates.state());
      r.note(
         Tx.t(
            "The phone tells you when there is a new version. You download it yourself on vexorclient.pages.dev.",
            "Das Handy sagt dir Bescheid, wenn es eine neue Version gibt. Herunterladen tust du sie selbst auf vexorclient.pages.dev."
         )
      );
      r.note(
         Tx.t(
            "The phone never sends anything to the Minecraft server you play on and gives no advantage in the game. Calls, messages and pictures run over the Vexor server.",
            "Das Handy schickt nichts an den Minecraft-Server, auf dem du spielst, und bringt keinen Vorteil im Spiel. Anrufe, Nachrichten und Bilder laufen über den Vexor-Server."
         )
      );
   }
}
