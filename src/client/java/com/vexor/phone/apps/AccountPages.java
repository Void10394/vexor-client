package com.vexor.phone.apps;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Me;
import com.vexor.phone.Phone;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Call;
import com.vexor.phone.net.Cloud;
import com.vexor.phone.net.Person;
import com.vexor.phone.net.Social;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Rows;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

/** Die Seiten der Einstellungen, die das Vexor-Konto betreffen. */
final class AccountPages {
   private record Device(String id, String name, long used, boolean here) {
   }

   private static final int GREY = 0xFF6B7280;
   private final SettingsApp app;
   private final Field bio = new Field("", 120).many();
   private final Field old = new Field("", 64).secret();
   private final Field fresh = new Field("", 64).secret();
   private final Field again = new Field("", 64).secret();
   private String wrong = "";
   /** Was in den Feldern stand, als der Fehler kam; sobald jemand weitertippt, ist er erledigt. */
   private String wrongFor;
   private String code = "";
   private boolean busy;
   private float bioHigh = 23.0F;
   private List<Device> devices;
   private List<Person> blocked;

   AccountPages(SettingsApp app) {
      this.app = app;
      this.old.next = this.fresh;
      this.fresh.next = this.again;
      this.again.next = this.old;
   }

   private void open(String page) {
      this.wrong = "";
      this.old.set("");
      this.fresh.set("");
      this.again.set("");
      Phone.os.ui.focus(null);
      this.app.account(page);
   }

   // ------------------------------------------------------------ Karte ganz oben

   void head(Ui ui, Rows r) {
      Canvas c = ui.c;
      float y = r.y();
      boolean in = Cloud.signedIn();
      int id = Ui.id("set-me");
      if (ui.tap(id, 16.0F, y, Canvas.W - 32.0F, 84.0F)) {
         if (in) {
            this.open("ACCOUNT");
         } else {
            SetupApp.account();
         }
      }

      c.rect(16.0F, y, Canvas.W - 32.0F, 84.0F, 22.0F, Canvas.mix(Look.card(), Look.raised(), ui.press(id)));
      c.face(Me.texture(Me.skin()), 30.0F, y + 14.0F, 56.0F, 17.0F);
      float w = c.bold(18.5F, Type.fit(Face.BOLD, 18.5F, in ? Cloud.name() : Me.name(), 210.0F), 102.0F, y + 38.0F, Look.text());
      if (in) {
         Parts.mark(c, Social.me.proven, Social.me.staff, 18.5F, 102.0F + w, y + 38.0F);
      }

      String line = in
         ? Tx.t("Account, password, devices", "Konto, Passwort, Geräte")
         : Cloud.built() ? Tx.t("Sign in or create account", "Anmelden oder Konto erstellen") : Tx.t("Progress is stored on this PC", "Fortschritt liegt auf diesem PC");
      c.text(14.0F, line, 102.0F, y + 60.0F, in || !Cloud.built() ? Look.sub() : Look.accent);
      c.icon(Icon.FORWARD, Canvas.W - 36.0F, y + 42.0F, 14.0F, Look.faint());
      r.space(84.0F + 18.0F);
   }

   // ------------------------------------------------------------ Konto

   void account(Ui ui, Rows r) {
      Canvas c = ui.c;
      Social.Self me = Social.me;
      float cx = Canvas.W * 0.5F;
      float y = r.y();
      c.face(Me.texture(Me.skin()), cx - 44.0F, y + 6.0F, 88.0F, 26.0F);
      String name = Cloud.name();
      float w = Type.width(Face.BOLD, 23.0F, name);
      c.bold(23.0F, name, cx - w * 0.5F, y + 126.0F, Look.text());
      Parts.mark(c, me.proven, me.staff, 23.0F, cx + w * 0.5F, y + 126.0F);
      boolean online = Cloud.online();
      boolean saved = Cloud.saved();
      String s = !online
         ? Tx.t("No connection. Your progress waits on this PC.", "Keine Verbindung. Dein Fortschritt wartet auf diesem PC.")
         : saved ? Tx.t("Your progress is saved", "Dein Fortschritt ist gesichert") : Tx.t("Saving your progress …", "Dein Fortschritt wird gesichert …");
      float sw = Type.width(Face.TEXT, 13.5F, s) + 22.0F;
      c.icon(online ? saved ? Icon.CHECK : Icon.CLOUD : Icon.OFFLINE, cx - sw * 0.5F + 7.0F, y + 146.0F, 15.0F, saved ? Look.GREEN : Look.sub());
      c.text(13.5F, s, cx - sw * 0.5F + 22.0F, y + 151.0F, Look.sub());
      r.space(172.0F);
      r.group(2);
      if (r.row(Icon.TEXT, Look.BLUE, Tx.t("About me", "Über mich"), me.bio.isBlank() ? Tx.t("empty", "leer") : me.bio.replace('\n', ' '))) {
         this.bio.set(me.bio);
         this.open("BIO");
      }

      if (r.toggle(Icon.EYE_OFF, 0xFF4F46E5, Tx.t("Hide online status", "Online-Status verbergen"), me.hidden)) {
         me.hidden = !me.hidden;
         Social.change(Cloud.body("quiet", me.hidden));
      }

      r.note(
         me.proven
            ? Tx.t("Your Minecraft account ", "Dein Minecraft-Konto ") + me.minecraftName + Tx.t(" is confirmed. Others see the blue tick.", " ist bestätigt. Andere sehen den blauen Haken.")
            : Tx.t("Your Minecraft account is not confirmed yet. That happens on its own when you start the game with a real account.", "Dein Minecraft-Konto ist noch nicht bestätigt. Das passiert von selbst, wenn du das Spiel mit einem echten Konto startest.")
      );
      r.space(6.0F);
      r.group(4);
      if (r.row(Icon.LOCK, 0xFF22B573, Tx.t("Change password", "Passwort ändern"), "")) {
         this.open("PASSWORD");
      }

      if (r.row(Icon.STAR, 0xFFF59E0B, Tx.t("New emergency card", "Neue Notfall-Karte"), "")) {
         this.open("CARD");
      }

      if (r.row(Icon.SCREEN, GREY, Tx.t("Signed-in devices", "Angemeldete Geräte"), "")) {
         this.devices = null;
         this.open("DEVICES");
         this.loadDevices();
      }

      if (r.row(Icon.BLOCK, GREY, Tx.t("Blocked players", "Blockierte Spieler"), "")) {
         this.blocked = null;
         this.open("BLOCKED");
         this.loadBlocked();
      }

      r.space(18.0F);
      r.group(2);
      if (r.action(Icon.LOGOUT, Tx.t("Sign out", "Abmelden"), true)) {
         Phone.os.ask(
            Modal.ask(
                  Tx.t("Sign out?", "Abmelden?"),
                  Tx.t("Your progress stays in the account. On this PC the phone starts empty until you sign in again.", "Dein Fortschritt bleibt im Konto. Auf diesem PC beginnt das Handy leer, bis du dich wieder anmeldest.")
               )
               .add(Tx.t("Cancel", "Abbrechen"), null)
               .add(Tx.t("Sign out", "Abmelden"), null, true, () -> {
                  Cloud.signOut();
                  this.app.root();
               })
         );
      }

      if (r.action(Icon.TRASH, Tx.t("Delete account", "Konto löschen"), true)) {
         this.open("DELETE");
      }
   }

   void bio(Ui ui, Rows r) {
      Canvas c = ui.c;
      this.bio.hint = Tx.t("Tell others something about you", "Erzähl anderen etwas über dich");
      float y = r.y();
      float h = Math.max(106.0F, this.bioHigh + 48.0F);
      c.rect(16.0F, y, Canvas.W - 32.0F, h, 20.0F, Look.card());
      this.bioHigh = ui.area(this.bio, Ui.id("set-bio"), 34.0F, y + 16.0F, Canvas.W - 68.0F, h - 48.0F, 16.0F, 23.0F);
      c.right(Face.TEXT, 12.0F, this.bio.text().length() + " / 120", Canvas.W - 32.0F, y + h - 11.0F, Look.faint());
      r.space(h);
      r.note(Tx.t("Everyone can read this. Do not write your real name, address or age.", "Das kann jeder lesen. Schreib nicht deinen echten Namen, deine Adresse oder dein Alter hinein."));
      r.space(12.0F);
      if (ui.button(Ui.id("set-bio-save"), Tx.t("Save", "Speichern"), null, 16.0F, r.y(), Canvas.W - 32.0F, 52.0F, Ui.PRIMARY, Cloud.online())) {
         ui.focus(null);
         Social.change(Cloud.body("bio", this.bio.text().strip()));
         this.app.back();
      }

      r.space(70.0F);
   }

   // ------------------------------------------------------------ Passwort und Karte

   private void field(Ui ui, Rows r, Field f, String hint, String id) {
      f.hint = hint;
      ui.field(f, Ui.id("set-" + id), 16.0F, r.y(), Canvas.W - 32.0F, 50.0F, Icon.LOCK);
      r.space(60.0F);
   }

   private boolean send(Ui ui, Rows r, String label, int style) {
      String now = this.old.text() + '\n' + this.fresh.text() + '\n' + this.again.text();
      if (this.wrongFor != null && !this.wrongFor.equals(now)) {
         this.wrong = "";
      }

      this.wrongFor = this.wrong.isEmpty() ? null : now;
      if (!this.wrong.isEmpty()) {
         r.space(ui.c.paragraph(Face.TEXT, 14.0F, this.wrong, 24.0F, r.y() + 12.0F, Canvas.W - 48.0F, 19.0F, Look.RED, false) + 14.0F);
      }

      boolean hit = ui.button(Ui.id("set-send"), this.busy ? "" : label, null, 16.0F, r.y(), Canvas.W - 32.0F, 52.0F, style, !this.busy);
      if (this.busy) {
         ui.spinner(Canvas.W * 0.5F, r.y() + 26.0F, 12.0F, Look.WHITE);
      }

      r.space(70.0F);
      return hit;
   }

   void password(Ui ui, Rows r) {
      this.field(ui, r, this.old, Tx.t("Current password", "Jetziges Passwort"), "old");
      this.field(ui, r, this.fresh, Tx.t("New password (8 or more)", "Neues Passwort (ab 8 Zeichen)"), "fresh");
      this.field(ui, r, this.again, Tx.t("Repeat new password", "Neues Passwort wiederholen"), "again");
      this.old.enter = () -> ui.focus(this.fresh);
      this.fresh.enter = () -> ui.focus(this.again);
      this.again.enter = this::savePassword;
      if (this.send(ui, r, Tx.t("Save password", "Passwort speichern"), Ui.PRIMARY)) {
         this.savePassword();
      }

      r.note(Tx.t("All other devices are signed out and you get a new emergency card.", "Alle anderen Geräte werden abgemeldet, und du bekommst eine neue Notfall-Karte."));
   }

   private void savePassword() {
      if (this.busy) {
         return;
      }

      String p = this.fresh.text();
      this.wrong = p.length() < 8
         ? Tx.t("The new password needs at least 8 characters.", "Das neue Passwort braucht mindestens 8 Zeichen.")
         : !p.equals(this.again.text()) ? Tx.t("The two new passwords are different.", "Die beiden neuen Passwörter sind verschieden.") : "";
      if (this.wrong.isEmpty()) {
         this.busy = true;
         Phone.os.ui.focus(null);
         Cloud.password(this.old.text(), p, this::renewed);
      }
   }

   private void renewed(JsonElement ok, Cloud.No no) {
      this.busy = false;
      if (no != null) {
         this.wrong = no.is("wrong") ? Tx.t("The password is not right.", "Das Passwort stimmt nicht.") : Cloud.say(no);
         return;
      }

      this.app.back();
      this.open("CODE");
      this.code = Data.text(ok.getAsJsonObject(), "code", "");
      Sounds.play(Sounds.POWER);
   }

   void card(Ui ui, Rows r) {
      r.note(Tx.t("With the emergency card you get back in if you forget your password. As soon as you make a new one, the old one is no longer valid.", "Mit der Notfall-Karte kommst du wieder hinein, wenn du dein Passwort vergisst. Sobald du eine neue machst, gilt die alte nicht mehr."));
      r.space(12.0F);
      this.field(ui, r, this.old, Tx.t("Your password", "Dein Passwort"), "sure");
      this.old.enter = this::newCard;
      if (this.send(ui, r, Tx.t("Make a new card", "Neue Karte machen"), Ui.PRIMARY)) {
         this.newCard();
      }
   }

   private void newCard() {
      if (!this.busy) {
         this.busy = true;
         this.wrong = "";
         Phone.os.ui.focus(null);
         Cloud.sure("me.code", this.old.text(), this::renewed);
      }
   }

   void code(Ui ui, Rows r) {
      SetupApp.drawCard(ui.c, Cloud.name(), this.code, r.y() + 6.0F);
      r.space(224.0F);
      r.note(Tx.t("Write this code down or copy it to a safe place. It is only shown now. Nobody from the Vexor team will ever ask for it.", "Schreib diesen Code auf oder kopiere ihn an einen sicheren Ort. Er wird nur jetzt gezeigt. Niemand vom Vexor-Team fragt dich je danach."));
      r.space(14.0F);
      if (ui.button(Ui.id("set-copy"), Tx.t("Copy code", "Code kopieren"), Icon.COPY, 16.0F, r.y(), Canvas.W - 32.0F, 52.0F, Ui.PRIMARY, true)) {
         Minecraft.getInstance().keyboardHandler.setClipboard("Vexor Phone, " + Cloud.name() + ": " + this.code);
         ui.toast(Tx.t("Copied", "Kopiert"));
      }

      r.space(66.0F);
   }

   // ------------------------------------------------------------ Geraete

   private void loadDevices() {
      Cloud.ask("me.sessions", null, (ok, no) -> {
         this.devices = new ArrayList<>();
         if (ok == null) {
            Phone.os.ui.toast(Cloud.say(no));
            return;
         }

         for (JsonElement e : ok.getAsJsonArray()) {
            JsonObject o = e.getAsJsonObject();
            this.devices.add(new Device(Data.text(o, "id", ""), Data.text(o, "device", "Minecraft"), Data.number(o, "used", 0L), Data.flag(o, "here", false)));
         }
      });
   }

   void devices(Ui ui, Rows r) {
      if (this.devices == null) {
         ui.spinner(Canvas.W * 0.5F, r.y() + 60.0F, 13.0F, Look.accent);
         r.space(140.0F);
         return;
      }

      r.title(Tx.t("Your account is open here", "Hier ist dein Konto offen"));
      r.group(this.devices.size());
      for (Device d : this.devices) {
         if (d.here) {
            r.info(Icon.SCREEN, 0xFF22B573, Type.fit(Face.TEXT, 16.0F, d.name, 180.0F), Tx.t("this PC", "dieser PC"));
         } else if (r.row(Icon.SCREEN, GREY, Type.fit(Face.TEXT, 16.0F, d.name, 170.0F), Tx.when(d.used))) {
            Phone.os.ask(
               Modal.ask(Tx.t("Sign out this device?", "Dieses Gerät abmelden?"), d.name + " · " + Tx.moment(d.used))
                  .add(Tx.t("Cancel", "Abbrechen"), null)
                  .add(Tx.t("Sign out", "Abmelden"), null, true, () -> this.out(Cloud.body("id", d.id)))
            );
         }
      }

      r.note(Tx.t("If you do not recognize a device, sign it out and change your password.", "Kennst du ein Gerät nicht, melde es ab und ändere dein Passwort."));
      if (this.devices.size() > 1) {
         r.space(6.0F);
         r.group(1);
         if (r.action(Icon.LOGOUT, Tx.t("Sign out all others", "Alle anderen abmelden"), true)) {
            this.out(Cloud.body("others", true));
         }
      }
   }

   private void out(JsonObject which) {
      Cloud.ask("me.out", which, (ok, no) -> {
         if (no != null) {
            Phone.os.ui.toast(Cloud.say(no));
         } else {
            this.loadDevices();
         }
      });
   }

   // ------------------------------------------------------------ Blockierte

   private void loadBlocked() {
      Cloud.ask("blocked", null, (ok, no) -> {
         this.blocked = ok == null ? List.of() : Social.people(ok);
         if (no != null) {
            Phone.os.ui.toast(Cloud.say(no));
         }
      });
   }

   void blocked(Ui ui, Rows r) {
      if (this.blocked == null) {
         ui.spinner(Canvas.W * 0.5F, r.y() + 60.0F, 13.0F, Look.accent);
         r.space(140.0F);
         return;
      }

      if (this.blocked.isEmpty()) {
         ui.empty(Icon.BLOCK, Tx.t("Nobody is blocked", "Niemand ist blockiert"), Tx.t("Blocked players cannot write, call or find you.", "Blockierte Spieler können dir nicht schreiben, dich nicht anrufen und nicht finden."), r.y() + 170.0F);
         r.space(300.0F);
         return;
      }

      for (Person p : List.copyOf(this.blocked)) {
         float y = r.y();
         Parts.row(ui, Ui.id("set-blocked", (int)p.id), p, Tx.t("blocked", "blockiert"), Look.sub(), y, 130.0F);
         if (ui.button(Ui.id("set-unblock", (int)p.id), Tx.t("Unblock", "Freigeben"), Canvas.W - 126.0F, y + 17.0F, 110.0F, 36.0F, Ui.SECONDARY)) {
            Social.block(p, false, this::loadBlocked);
         }

         r.space(Parts.ROW);
      }
   }

   // ------------------------------------------------------------ Loeschen

   void delete(Ui ui, Rows r) {
      Canvas c = ui.c;
      c.circle(Canvas.W * 0.5F, r.y() + 40.0F, 34.0F, Look.alpha(Look.RED, 0.15F));
      c.icon(Icon.TRASH, Canvas.W * 0.5F, r.y() + 40.0F, 32.0F, Look.RED);
      r.space(96.0F);
      r.space(
         c.paragraph(
            Face.TEXT, 15.0F,
            Tx.t(
               "Your account, your progress, friends, messages, pictures and comments are deleted for good. Nobody can bring them back.",
               "Dein Konto, dein Fortschritt, deine Freunde, Nachrichten, Bilder und Kommentare werden für immer gelöscht. Niemand kann sie zurückholen."
            ),
            30.0F, r.y(), Canvas.W - 60.0F, 21.0F, Look.text(), true
         ) + 10.0F
      );
      this.field(ui, r, this.old, Tx.t("Your password", "Dein Passwort"), "delete");
      this.old.enter = null;
      if (this.send(ui, r, Tx.t("Delete account for good", "Konto endgültig löschen"), Ui.DANGER)) {
         Phone.os.ask(
            Modal.ask(Tx.t("Really delete?", "Wirklich löschen?"), Tx.t("This cannot be undone.", "Das lässt sich nicht rückgängig machen."))
               .add(Tx.t("Cancel", "Abbrechen"), null)
               .add(Tx.t("Delete", "Löschen"), null, true, this::erase)
         );
      }
   }

   private void erase() {
      if (Call.busy()) {
         Call.now().hangUp();
      }

      this.busy = true;
      this.wrong = "";
      Cloud.sure("me.delete", this.old.text(), (ok, no) -> {
         this.busy = false;
         if (no != null) {
            this.wrong = no.is("wrong") ? Tx.t("The password is not right.", "Das Passwort stimmt nicht.") : Cloud.say(no);
         } else {
            Cloud.deleted();
            this.app.root();
            Phone.os.ui.toast(Tx.t("Your account is deleted.", "Dein Konto ist gelöscht."));
         }
      });
   }
}
