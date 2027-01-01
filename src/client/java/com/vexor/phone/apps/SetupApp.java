package com.vexor.phone.apps;

import com.google.gson.JsonElement;
import com.vexor.phone.Me;
import com.vexor.phone.Phone;
import com.vexor.phone.Prefs;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Cloud;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Nav;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import net.minecraft.client.Minecraft;

/**
 * Einrichtung beim ersten Oeffnen: Konto anlegen oder anmelden, danach nie wieder. Liegt ueber allem anderen.
 * Aus den Einstellungen heraus beginnt sie gleich bei der Wahl des Kontos.
 */
public final class SetupApp extends App {
   private enum Page {
      WELCOME, ACCOUNT, JOIN, LOGIN, FORGOT, CARD, KEYS
   }

   private static final int LEAST = 8;
   private final boolean first;
   private final Nav<Page> nav;
   private final Scroll scroll = new Scroll();
   private final Field name = new Field("", 16).only(cp -> cp < 128 && (Character.isLetterOrDigit(cp) || cp == '_'));
   private final Field password = new Field("", 64).secret();
   private final Field again = new Field("", 64).secret();
   private final Field card = new Field("", 24).only(cp -> cp < 128 && (Character.isLetterOrDigit(cp) || cp == '-'));
   private String wrong = "";
   /** Was in den Feldern stand, als der Fehler kam; sobald jemand weitertippt, ist er erledigt. */
   private String wrongFor;
   private boolean busy;
   private String code = "";
   private boolean copied;
   private float high = 700.0F;

   /** Ist der Name noch frei? Gefragt wird kurz nach dem letzten Buchstaben. */
   private String checked = "";
   private String seen = "";
   private long changedAt;
   private Boolean free;
   private boolean asking;

   private SetupApp(boolean first) {
      super("setup");
      this.first = first;
      this.nav = new Nav<>(first ? Page.WELCOME : Page.ACCOUNT);
      // Aus der Ferne abgemeldet: dann ist es fast immer dasselbe Konto wie zuvor.
      String name = Cloud.name().isEmpty() ? Me.name() : Cloud.name();
      if (name.matches("[A-Za-z0-9_]{3,16}")) {
         this.name.set(name);
      }

      this.name.next = this.password;
      this.password.next = this.again;
      this.again.next = this.name;
      this.card.next = this.password;
   }

   /** Beim allerersten Oeffnen des Handys. */
   public static void first() {
      if (!Phone.os.settingUp()) {
         Phone.os.setup(new SetupApp(true));
      }
   }

   /** Nur das Konto: aus den Einstellungen oder einer App, die eines braucht. */
   public static void account() {
      Phone.os.unlock();
      Phone.os.setup(new SetupApp(false));
   }

   @Override
   public String name() {
      return Tx.t("Setup", "Einrichtung");
   }

   @Override
   public boolean back() {
      if (this.busy || this.nav.top() == Page.CARD) {
         return true;
      }

      Ui ui = Phone.os.ui;
      if (ui.focus() != null) {
         ui.focus(null);
         return true;
      }

      this.wrong = "";
      if (this.nav.pop()) {
         return true;
      }

      if (!this.first) {
         this.done();
      }

      return true;
   }

   @Override
   public boolean key(int scancode, boolean down) {
      if (down && (scancode == 40 || scancode == 88) && this.nav.top() == Page.WELCOME) {
         this.go(Page.ACCOUNT);
         return true;
      }

      return false;
   }

   private void go(Page p) {
      this.wrong = "";
      this.scroll.top();
      Phone.os.ui.focus(null);
      this.nav.push(p);
   }

   private void done() {
      Prefs.set("setUp", true);
      Phone.os.ui.focus(null);
      Phone.os.setup(null);
      Phone.os.unlock();
   }

   // ------------------------------------------------------------ Bild

   @Override
   public void draw(Ui ui) {
      ui.c.opaque(Phone.os.walls.soft(), 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, -1);
      this.nav.draw(ui, p -> {
         Canvas c = ui.c;
         c.opaque(Phone.os.walls.soft(), 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, -1);
         c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.alpha(Look.bg(), Look.dark ? 0.72F : 0.82F));
         switch (p) {
            case WELCOME -> this.welcome(ui);
            case ACCOUNT -> this.choose(ui);
            case JOIN -> this.join(ui);
            case LOGIN -> this.login(ui);
            case FORGOT -> this.forgot(ui);
            case CARD -> this.card(ui);
            case KEYS -> this.keys(ui);
         }

         if (p != Page.CARD && (this.nav.depth() > 1 || !this.first) && p != Page.KEYS && !this.busy) {
            if (ui.iconButton(Ui.id("setup-back"), this.nav.depth() > 1 ? Icon.BACK : Icon.CLOSE, 28.0F, 78.0F, 24.0F, Look.text(), 0)) {
               this.back();
            }
         }
      });
   }

   private void welcome(Ui ui) {
      Canvas c = ui.c;
      float cx = Canvas.W * 0.5F;
      float in = Ui.ease(ui.anim(Ui.id("setup-in"), 1.0F, 4.0F));
      c.diagonal(cx - 62.0F, 208.0F, 124.0F, 124.0F, 36.0F, Look.accent, Look.accent2);
      c.stroke(cx - 62.0F, 208.0F, 124.0F, 124.0F, 36.0F, 1.0F, 0x40FFFFFF);
      c.icon(Icon.VEXOR, cx, 270.0F, 74.0F, Look.onAccent());
      c.push();
      c.alpha(in);
      c.centered(Face.BOLD, 34.0F, "VEXOR PHONE", cx, 400.0F, Look.text());
      c.paragraph(
         Face.TEXT, 16.0F,
         Tx.t("Your phone in Minecraft. Always with you, on every server.", "Dein Handy in Minecraft. Immer dabei, auf jedem Server."),
         50.0F, 444.0F, Canvas.W - 100.0F, 23.0F, Look.sub(), true
      );
      c.pop();
      String[][] what = {
         {"Call and text your friends", "Freunde anrufen und ihnen schreiben"},
         {"Shoot photos and videos", "Fotos und Videos aufnehmen"},
         {"Play games with your own skin", "Spiele mit deinem eigenen Skin"}
      };
      Icon[] icons = {Icon.VIDEO, Icon.CAMERA, Icon.GAMEPAD};
      for (int i = 0; i < 3; i++) {
         float y = 524.0F + i * 46.0F;
         c.circle(57.0F, y, 17.0F, Look.alpha(Look.accent, 0.18F));
         c.icon(icons[i], 57.0F, y, 18.0F, Look.accent);
         c.text(15.5F, Tx.t(what[i][0], what[i][1]), 86.0F, y + 5.5F, Look.text());
      }

      int now = Tx.german ? 1 : 0;
      int to = ui.segments(Ui.id("setup-language"), new String[]{"English", "Deutsch"}, now, cx - 100.0F, 88.0F, 200.0F);
      if (to != now) {
         Phone.language(to == 1 ? "de" : "en");
         Sounds.play(Sounds.TICK);
      }

      if (ui.button(Ui.id("setup-start"), Tx.t("Let's go", "Los geht's"), 40.0F, 726.0F, Canvas.W - 80.0F, 54.0F, Ui.PRIMARY)) {
         this.go(Cloud.signedIn() ? Page.KEYS : Page.ACCOUNT);
      }
   }

   private void title(Ui ui, Icon icon, String title, String text) {
      Canvas c = ui.c;
      c.circle(Canvas.W * 0.5F, 150.0F, 38.0F, Look.alpha(Look.accent, 0.16F));
      c.icon(icon, Canvas.W * 0.5F, 150.0F, 36.0F, Look.accent);
      c.centered(Face.BOLD, 26.0F, title, Canvas.W * 0.5F, 220.0F, Look.text());
      c.paragraph(Face.TEXT, 15.0F, text, 36.0F, 256.0F, Canvas.W - 72.0F, 21.0F, Look.sub(), true);
   }

   private void choose(Ui ui) {
      if (!Cloud.built()) {
         this.title(
            ui, Icon.CLOUD, Tx.t("Your account comes later", "Dein Konto kommt später"),
            Tx.t(
               "The Vexor server is not set up in this version yet. Camera, games, notes and everything else already work. Your progress is stored on this PC.",
               "Der Vexor-Server ist in dieser Version noch nicht eingerichtet. Kamera, Spiele, Notizen und alles andere gehen schon. Dein Fortschritt liegt auf diesem PC."
            )
         );
         if (ui.button(Ui.id("setup-later"), Tx.t("Continue", "Weiter"), 40.0F, 726.0F, Canvas.W - 80.0F, 54.0F, Ui.PRIMARY)) {
            this.finish();
         }

         return;
      }

      this.title(
         ui, Icon.USER, Tx.t("Your Vexor account", "Dein Vexor-Konto"),
         Tx.t(
            "You sign in once and never again. Your progress, notes and friends are kept safe, even if you change your PC.",
            "Du meldest dich einmal an und dann nie wieder. Dein Fortschritt, deine Notizen und Freunde bleiben sicher, auch wenn du den PC wechselst."
         )
      );
      if (ui.button(Ui.id("setup-new"), Tx.t("Create account", "Konto erstellen"), 40.0F, 400.0F, Canvas.W - 80.0F, 54.0F, Ui.PRIMARY)) {
         this.go(Page.JOIN);
      }

      if (ui.button(Ui.id("setup-old"), Tx.t("I already have one", "Ich habe schon eins"), 40.0F, 466.0F, Canvas.W - 80.0F, 54.0F, Ui.SECONDARY)) {
         this.go(Page.LOGIN);
      }

      ui.c.paragraph(
         Face.TEXT, 13.0F,
         Tx.t("Without an account, calls, messages and Instacraft do not work and your progress stays only on this PC.", "Ohne Konto gehen Anrufe, Nachrichten und Instacraft nicht, und dein Fortschritt liegt nur auf diesem PC."),
         44.0F, 566.0F, Canvas.W - 88.0F, 18.0F, Look.faint(), true
      );
      if (this.first && ui.button(Ui.id("setup-later"), Tx.t("Later", "Später"), 120.0F, 736.0F, Canvas.W - 240.0F, 44.0F, Ui.GHOST)) {
         this.finish();
      }
   }

   private void finish() {
      if (this.first) {
         this.go(Page.KEYS);
      } else {
         this.done();
      }
   }

   // ------------------------------------------------------------ Formulare

   /** Beginnt ein Formular; mit Tastatur rutscht es so weit hoch, dass alles erreichbar bleibt. */
   private void form(Ui ui, Runnable inside) {
      ui.beginScroll(this.scroll, 0.0F, 100.0F, Canvas.W, Canvas.H - 100.0F - ui.keyboard, this.high);
      inside.run();
      ui.endScroll();
   }

   private void field(Ui ui, Field f, String hint, Icon icon, float y) {
      f.hint = hint;
      ui.field(f, Ui.id("setup-" + icon + (int)y), 32.0F, y, Canvas.W - 64.0F, 50.0F, icon);
   }

   private void eye(Ui ui, float y) {
      if (ui.iconButton(Ui.id("setup-eye"), this.password.secret ? Icon.EYE : Icon.EYE_OFF, Canvas.W - 54.0F, y + 25.0F, 20.0F, Look.sub(), 0)) {
         boolean s = !this.password.secret;
         this.password.secret = s;
         this.again.secret = s;
      }
   }

   private float trouble(Ui ui, float y) {
      String now = this.name.text() + '\n' + this.password.text() + '\n' + this.again.text() + '\n' + this.card.text();
      if (this.wrongFor != null && !this.wrongFor.equals(now)) {
         this.wrong = "";
      }

      this.wrongFor = this.wrong.isEmpty() ? null : now;
      if (this.wrong.isEmpty()) {
         return 0.0F;
      }

      Canvas c = ui.c;
      int lines = Type.wrap(Face.TEXT, 14.0F, this.wrong, Canvas.W - 128.0F).size();
      float h = lines * 19.0F + 20.0F;
      c.rect(32.0F, y, Canvas.W - 64.0F, h, 15.0F, Look.alpha(Look.RED, 0.14F));
      c.icon(Icon.INFO, 54.0F, y + h * 0.5F, 18.0F, Look.RED);
      c.paragraph(Face.TEXT, 14.0F, this.wrong, 76.0F, y + 24.0F, Canvas.W - 128.0F, 19.0F, Look.text(), false);
      return h + 12.0F;
   }

   private boolean send(Ui ui, String label, float y, boolean ready) {
      boolean hit = ui.button(Ui.id("setup-send"), this.busy ? "" : label, null, 32.0F, y, Canvas.W - 64.0F, 54.0F, Ui.PRIMARY, ready && !this.busy);
      if (this.busy) {
         ui.spinner(Canvas.W * 0.5F, y + 27.0F, 12.0F, Look.onAccent());
      }

      return hit;
   }

   private void head(Ui ui, String title) {
      ui.c.bold(28.0F, title, 32.0F, 34.0F, Look.text());
   }

   private void join(Ui ui) {
      this.form(ui, () -> {
         Canvas c = ui.c;
         this.head(ui, Tx.t("Create account", "Konto erstellen"));
         this.field(ui, this.name, Tx.t("User name", "Benutzername"), Icon.USER, 62.0F);
         String say = this.available(ui);
         c.text(13.0F, say, 46.0F, 132.0F, this.free != null && this.free && this.valid() ? Look.GREEN : this.free != null && !this.free ? Look.RED : Look.faint());
         this.field(ui, this.password, Tx.t("Password (8 characters or more)", "Passwort (ab 8 Zeichen)"), Icon.LOCK, 148.0F);
         this.eye(ui, 148.0F);
         this.field(ui, this.again, Tx.t("Repeat password", "Passwort wiederholen"), Icon.LOCK, 208.0F);
         float y = 274.0F;
         y += this.trouble(ui, y);
         this.name.enter = () -> ui.focus(this.password);
         this.password.enter = () -> ui.focus(this.again);
         this.again.enter = this::create;
         if (this.send(ui, Tx.t("Create account", "Konto erstellen"), y, true)) {
            this.create();
         }

         y += 78.0F;
         y += this.hint(ui, Icon.LOCK, Tx.t("Do not use your Minecraft or e-mail password.", "Nimm nicht dein Minecraft- oder E-Mail-Passwort."), y);
         y += this.hint(ui, Icon.EYE, Tx.t("Others see your user name and your skin. Do not use your real name.", "Andere sehen deinen Benutzernamen und deinen Skin. Nimm nicht deinen echten Namen."), y);
         y += this.hint(ui, Icon.CLOUD, Tx.t("Your progress so far moves into the account.", "Dein bisheriger Fortschritt zieht mit ins Konto um."), y);
         this.high = y + 30.0F;
      });
   }

   private float hint(Ui ui, Icon icon, String s, float y) {
      ui.c.icon(icon, 48.0F, y + 9.0F, 17.0F, Look.faint());
      return ui.c.paragraph(Face.TEXT, 13.0F, s, 70.0F, y + 13.5F, Canvas.W - 108.0F, 18.0F, Look.sub(), false) + 12.0F;
   }

   private boolean valid() {
      return this.name.text().matches("[A-Za-z0-9_]{3,16}");
   }

   /** Fragt nach, ob der Name noch zu haben ist, und sagt es in Worten. */
   private String available(Ui ui) {
      String n = this.name.text();
      long now = System.currentTimeMillis();
      if (!n.equals(this.seen)) {
         this.seen = n;
         this.changedAt = now;
         this.free = null;
      }

      if (!this.valid()) {
         return Tx.t("3 to 16 letters, digits or _", "3 bis 16 Buchstaben, Ziffern oder _");
      }

      if (this.free == null && !this.asking && now - this.changedAt > 450L && !(n.equals(this.checked) && now - this.changedAt < 4_000L)) {
         this.asking = true;
         this.checked = n;
         Cloud.free(n, is -> {
            this.asking = false;
            if (n.equals(this.name.text())) {
               this.free = is;
               this.changedAt = System.currentTimeMillis();
            }
         });
      }

      return this.free == null
         ? Tx.t("Checking the name …", "Name wird geprüft …")
         : this.free ? n + Tx.t(" is available", " ist frei") : n + Tx.t(" is already taken", " gibt es schon");
   }

   /** @return was am neuen Passwort nicht stimmt, oder leer */
   private String weak() {
      String p = this.password.text();
      if (p.length() < LEAST) {
         return Tx.t("The password needs at least 8 characters.", "Das Passwort braucht mindestens 8 Zeichen.");
      }

      if (p.equalsIgnoreCase(this.name.text()) || p.chars().distinct().count() < 4L || p.toLowerCase(java.util.Locale.ROOT).startsWith("passwor") || p.startsWith("12345678")) {
         return Tx.t("This password is too easy to guess.", "Dieses Passwort ist zu leicht zu erraten.");
      }

      return p.equals(this.again.text()) ? "" : Tx.t("The two passwords are different.", "Die beiden Passwörter sind verschieden.");
   }

   private void create() {
      if (this.busy) {
         return;
      }

      this.wrong = !this.valid() ? Tx.t("The name needs 3 to 16 letters, digits or _.", "Der Name braucht 3 bis 16 Buchstaben, Ziffern oder _.") : this.weak();
      if (this.wrong.isEmpty()) {
         this.start();
         Cloud.join(this.name.text(), this.password.text(), this::entered);
      }
   }

   private void start() {
      this.busy = true;
      Phone.os.ui.focus(null);
   }

   private void entered(JsonElement ok, Cloud.No no) {
      this.busy = false;
      if (no != null) {
         this.wrong = Cloud.say(no);
         if (no.is("taken")) {
            this.free = false;
         }

         return;
      }

      this.password.set("");
      this.again.set("");
      this.card.set("");
      Sounds.play(Sounds.POWER);
      if (ok.isJsonPrimitive()) {
         this.code = ok.getAsString();
         this.copied = false;
         this.go(Page.CARD);
      } else {
         if (!this.first) {
            // Beim allerersten Einrichten laege der Hinweis genau auf dem Knopf "Start".
            Phone.os.ui.toast(Tx.t("Welcome back, ", "Willkommen zurück, ") + Cloud.name() + "!");
         }

         this.finish();
      }
   }

   private void login(Ui ui) {
      this.form(ui, () -> {
         this.head(ui, Tx.t("Sign in", "Anmelden"));
         this.field(ui, this.name, Tx.t("User name", "Benutzername"), Icon.USER, 62.0F);
         this.field(ui, this.password, Tx.t("Password", "Passwort"), Icon.LOCK, 124.0F);
         this.eye(ui, 124.0F);
         float y = 190.0F;
         y += this.trouble(ui, y);
         this.name.enter = () -> ui.focus(this.password);
         this.password.enter = this::enter;
         if (this.send(ui, Tx.t("Sign in", "Anmelden"), y, true)) {
            this.enter();
         }

         if (ui.button(Ui.id("setup-forgot"), Tx.t("Forgot password?", "Passwort vergessen?"), 90.0F, y + 68.0F, Canvas.W - 180.0F, 40.0F, Ui.GHOST) && !this.busy) {
            this.password.set("");
            this.go(Page.FORGOT);
         }

         this.high = y + 130.0F;
      });
   }

   private void enter() {
      if (this.busy) {
         return;
      }

      if (!this.valid() || this.password.text().isEmpty()) {
         this.wrong = Tx.t("Please enter your user name and password.", "Bitte gib Benutzername und Passwort ein.");
         return;
      }

      this.wrong = "";
      this.start();
      Cloud.login(this.name.text(), this.password.text(), this::entered);
   }

   private void forgot(Ui ui) {
      this.form(ui, () -> {
         Canvas c = ui.c;
         this.head(ui, Tx.t("New password", "Neues Passwort"));
         float y = 58.0F;
         y += c.paragraph(
            Face.TEXT, 14.0F,
            Tx.t(
               "Enter the code from your emergency card. If you have lost it, leave the field empty: then your Minecraft account proves that it is you.",
               "Gib den Code von deiner Notfall-Karte ein. Hast du sie nicht mehr, lass das Feld leer: Dann beweist dein Minecraft-Konto, dass du es bist."
            ),
            32.0F, y + 6.0F, Canvas.W - 64.0F, 19.0F, Look.sub(), false
         ) + 16.0F;
         this.field(ui, this.name, Tx.t("User name", "Benutzername"), Icon.USER, y);
         this.field(ui, this.card, "XXXX-XXXX-XXXX-XXXX", Icon.STAR, y + 60.0F);
         this.field(ui, this.password, Tx.t("New password (8 or more)", "Neues Passwort (ab 8 Zeichen)"), Icon.LOCK, y + 120.0F);
         this.eye(ui, y + 120.0F);
         this.field(ui, this.again, Tx.t("Repeat password", "Passwort wiederholen"), Icon.LOCK, y + 180.0F);
         y += 246.0F;
         y += this.trouble(ui, y);
         this.name.enter = () -> ui.focus(this.card);
         this.card.enter = () -> ui.focus(this.password);
         this.password.enter = () -> ui.focus(this.again);
         this.again.enter = this::renew;
         if (this.send(ui, Tx.t("Save password", "Passwort speichern"), y, true)) {
            this.renew();
         }

         this.high = y + 90.0F;
      });
   }

   private void renew() {
      if (this.busy) {
         return;
      }

      this.wrong = !this.valid() ? Tx.t("Please enter your user name.", "Bitte gib deinen Benutzernamen ein.") : this.weak();
      if (this.wrong.isEmpty()) {
         this.start();
         Cloud.reset(this.name.text(), this.password.text(), this.card.text(), (ok, no) -> {
            this.entered(ok, no);
            if (no != null && no.is("wrong")) {
               this.wrong = Tx.t("Name and card do not match.", "Name und Karte passen nicht zusammen.");
            }
         });
      }
   }

   // ------------------------------------------------------------ Notfall-Karte

   /** Die Karte mit dem Code; auch die Einstellungen zeigen sie. */
   static void drawCard(Canvas c, String name, String code, float y) {
      c.shadow(28.0F, y + 10.0F, Canvas.W - 56.0F, 196.0F, 24.0F, 22.0F, 0x80000000);
      c.vertical(28.0F, y, Canvas.W - 56.0F, 196.0F, 18.0F, 0xFF3A3A3F, 0xFF1F1F22);
      c.rect(28.0F, y + 34.0F, Canvas.W - 56.0F, 34.0F, 0.0F, 0x2E000000);
      c.icon(Icon.VEXOR, 60.0F, y + 100.0F, 26.0F, Look.WHITE);
      c.bold(14.0F, Tx.t("EMERGENCY CARD", "NOTFALL-KARTE"), 80.0F, y + 105.0F, Look.WHITE);
      c.centered(Face.BOLD, 22.5F, code, Canvas.W * 0.5F, y + 140.0F, Look.WHITE);
      c.text(13.5F, name, 50.0F, y + 178.0F, 0xE6FFFFFF);
      c.right(Face.TEXT, 13.5F, "Vexor Phone", Canvas.W - 50.0F, y + 178.0F, 0xB3FFFFFF);
   }

   private void card(Ui ui) {
      Canvas c = ui.c;
      c.centered(Face.BOLD, 26.0F, Tx.t("Keep this card safe", "Heb diese Karte gut auf"), Canvas.W * 0.5F, 130.0F, Look.text());
      drawCard(c, Cloud.name(), this.code, 176.0F);
      c.paragraph(
         Face.TEXT, 14.5F,
         Tx.t(
            "If you ever forget your password, you get back into your account with this code. Nobody else may know it, not even the Vexor team will ask for it.",
            "Falls du dein Passwort vergisst, kommst du mit diesem Code wieder in dein Konto. Niemand sonst darf ihn kennen, auch das Vexor-Team fragt nie danach."
         ),
         36.0F, 420.0F, Canvas.W - 72.0F, 21.0F, Look.sub(), true
      );
      if (ui.button(Ui.id("setup-copy"), this.copied ? Tx.t("Copied", "Kopiert") : Tx.t("Copy code", "Code kopieren"), this.copied ? Icon.CHECK : Icon.COPY, 40.0F, 560.0F, Canvas.W - 80.0F, 52.0F, Ui.SECONDARY, true)) {
         Minecraft.getInstance().keyboardHandler.setClipboard("Vexor Phone, " + Cloud.name() + ": " + this.code);
         this.copied = true;
         ui.toast(Tx.t("Paste it somewhere safe, for example in a text file.", "Füge ihn an einem sicheren Ort ein, zum Beispiel in einer Textdatei."));
      }

      if (ui.button(Ui.id("setup-kept"), Tx.t("I have saved it", "Ich habe sie gesichert"), 40.0F, 726.0F, Canvas.W - 80.0F, 54.0F, Ui.PRIMARY)) {
         this.code = "";
         this.finish();
      }
   }

   // ------------------------------------------------------------ Tasten

   private void keys(Ui ui) {
      Canvas c = ui.c;
      this.title(ui, Icon.KEYBOARD, Tx.t("All set!", "Alles bereit!"), Tx.t("Your phone is always one key away:", "So kommst du jederzeit an dein Handy:"));
      this.line(c, Phone.keyName(false), Tx.t("Open or put away", "Öffnen oder wegstecken"), 330.0F);
      this.line(c, Phone.keyName(true), Tx.t("Keep it in your hand and play on", "In der Hand behalten und weiterspielen"), 402.0F);
      this.line(c, Tx.t("Right click", "Rechtsklick"), Tx.t("Back", "Zurück"), 474.0F);
      String pages = Phone.pageKeys();
      if (!pages.isEmpty()) {
         this.line(c, pages, Tx.t("Scroll, even while you play", "Scrollen, auch beim Spielen"), 546.0F);
      }

      c.paragraph(
         Face.TEXT, 13.0F,
         Tx.t("You can change the keys in Minecraft under Options › Controls › Key Binds › Vexor Phone.", "Die Tasten änderst du in Minecraft unter Optionen › Steuerung › Tastenbelegung › Vexor Phone."),
         44.0F, 644.0F, Canvas.W - 88.0F, 18.0F, Look.faint(), true
      );
      if (ui.button(Ui.id("setup-done"), Tx.t("Start", "Loslegen"), 40.0F, 726.0F, Canvas.W - 80.0F, 54.0F, Ui.PRIMARY)) {
         this.done();
      }
   }

   private void line(Canvas c, String key, String what, float y) {
      c.rect(24.0F, y, Canvas.W - 48.0F, 62.0F, 20.0F, Look.alpha(Look.card(), 0.9F));
      float w = Math.max(40.0F, Type.width(Face.BOLD, 14.0F, key) + 22.0F);
      c.rect(40.0F, y + 15.0F, w, 34.0F, 9.0F, Look.alpha(0xFF000000, 0.35F));
      c.rect(40.0F, y + 13.0F, w, 33.0F, 9.0F, Look.dark ? 0xFF55555A : Look.WHITE);
      c.centered(Face.BOLD, 14.0F, key, 40.0F + w * 0.5F, y + 29.5F, Look.text());
      c.paragraph(Face.TEXT, 14.0F, what, 54.0F + w, y + (Type.width(Face.TEXT, 14.0F, what) > Canvas.W - 94.0F - w ? 27.0F : 35.5F), Canvas.W - 94.0F - w, 17.0F, Look.text(), false);
   }
}
