package com.vexor.phone.apps;

import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.PhoneApps;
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
import com.vexor.phone.ui.Rows;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;

/** Seite ueber einen anderen Spieler. Nachrichten und Anrufe zeigen dieselbe. */
final class Contact {
   final Person who;
   private final Scroll scroll = new Scroll();
   private String told = "none";
   private String bio = "";
   private String minecraft = "";
   private long born;
   private int posts;
   private String trouble = "";
   private float high = 500.0F;

   Contact(Person who) {
      this.who = who;
      this.load();
   }

   private void load() {
      Cloud.ask("who.get", Cloud.body("id", this.who.id), (ok, no) -> {
         if (ok == null) {
            this.trouble = Cloud.say(no);
            return;
         }

         JsonObject o = ok.getAsJsonObject();
         Social.person(o);
         this.trouble = "";
         this.told = Data.text(o, "state", "none");
         this.bio = Data.text(o, "bio", "");
         this.minecraft = Data.text(o, "mcn", "");
         this.born = Data.number(o, "born", 0L);
         this.posts = (int)Data.number(o, "posts", 0L);
      });
   }

   /** @param back was der Pfeil oben links tut */
   void draw(Ui ui, Runnable back) {
      Canvas c = ui.c;
      Person p = this.who;
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
      ui.beginScroll(this.scroll, 0.0F, 98.0F, Canvas.W, Canvas.H - 98.0F, this.high + 40.0F);
      float cx = Canvas.W * 0.5F;
      Parts.face(c, p, cx - 54.0F, 26.0F, 108.0F, Look.bg());
      Parts.title(c, p, 26.0F, cx, 172.0F, 330.0F, Look.text());
      String tie = Parts.tie(p, this.told);
      boolean friend = tie.equals("friend");
      c.centered(Face.TEXT, 14.5F, friend ? p.status() : p.on ? "online" : Tx.t("Vexor player", "Vexor-Spieler"), cx, 192.0F, p.on ? Look.GREEN : Look.sub());
      float y = 216.0F;
      y += this.actions(ui, p, tie, y);
      if (!this.trouble.isEmpty()) {
         c.paragraph(Face.TEXT, 13.5F, this.trouble, 40.0F, y + 14.0F, Canvas.W - 80.0F, 18.0F, Look.sub(), true);
         y += 34.0F;
      }

      if (!this.bio.isBlank()) {
         int lines = Type.wrap(Face.TEXT, 15.0F, this.bio, Canvas.W - 72.0F).size();
         float h = lines * 21.0F + 46.0F;
         c.rect(16.0F, y, Canvas.W - 32.0F, h, 20.0F, Look.card());
         c.bold(12.5F, Tx.t("About me", "Über mich"), 36.0F, y + 25.0F, Look.sub());
         c.paragraph(Face.TEXT, 15.0F, this.bio, 36.0F, y + 47.0F, Canvas.W - 72.0F, 21.0F, Look.text(), false);
         y += h + 12.0F;
      }

      Rows r = new Rows(ui, "contact-" + p.id, y);
      int facts = (this.minecraft.isEmpty() ? 0 : 1) + (this.born > 0L ? 1 : 0);
      if (facts > 0) {
         r.group(facts);
         if (!this.minecraft.isEmpty()) {
            r.info(Icon.GAMEPAD, 0xFF22B573, "Minecraft", this.minecraft);
         }

         if (this.born > 0L) {
            r.info(Icon.STAR, 0xFFF59E0B, Tx.t("Joined", "Dabei seit"), Tx.date(this.born));
         }

         if (!p.proven && !this.minecraft.isEmpty()) {
            r.note(Tx.t("This Minecraft name is not confirmed. The blue tick only appears after a check.", "Dieser Minecraft-Name ist nicht bestätigt. Den blauen Haken gibt es erst nach einer Prüfung."));
         }

         r.space(14.0F);
      }

      if (this.posts > 0 && Phone.os.has(PhoneApps.INSTA)) {
         r.group(1);
         if (r.row(Icon.IMAGE, 0xFFE9437F, "Instacraft", this.posts + (this.posts == 1 ? Tx.t(" picture", " Bild") : Tx.t(" pictures", " Bilder")))) {
            PhoneApps.INSTA.show(p);
         }

         r.space(14.0F);
      }

      this.danger(r, p, friend, tie, back);
      this.high = r.y();
      ui.endScroll();
      if (ui.header(Tx.t("Contact", "Kontakt"), true)) {
         back.run();
      }
   }

   private float actions(Ui ui, Person p, String tie, float y) {
      switch (tie) {
         case "friend" -> {
            if (this.tile(ui, 0, Icon.COMMENT, Tx.t("Message", "Nachricht"), y)) {
               MessagesApp.show(Phone.os, p);
            }

            if (this.tile(ui, 1, Icon.PHONE, Tx.t("Call", "Anrufen"), y)) {
               Call.start(p, false);
            }

            if (this.tile(ui, 2, Icon.VIDEO, "Video", y)) {
               Call.start(p, true);
            }

            if (this.tile(ui, 3, Icon.VOICEMAIL, Tx.t("Voicemail", "Aufsprechen"), y)) {
               CallsApp.leave(p);
            }

            return 88.0F;
         }
         case "asks" -> {
            if (ui.button(Ui.id("contact-no"), Tx.t("Decline", "Ablehnen"), 16.0F, y, 173.0F, 50.0F, Ui.SECONDARY)) {
               Social.leave(p);
            }

            if (ui.button(Ui.id("contact-yes"), Tx.t("Accept", "Annehmen"), 201.0F, y, 173.0F, 50.0F, Ui.PRIMARY)) {
               Social.accept(p);
            }

            return 68.0F;
         }
         case "asked" -> {
            if (ui.button(Ui.id("contact-undo"), Tx.t("Withdraw request", "Anfrage zurücknehmen"), 16.0F, y, Canvas.W - 32.0F, 50.0F, Ui.SECONDARY)) {
               Social.leave(p);
            }

            return 68.0F;
         }
         case "blocked" -> {
            if (ui.button(Ui.id("contact-unblock"), Tx.t("Unblock", "Freigeben"), 16.0F, y, Canvas.W - 32.0F, 50.0F, Ui.SECONDARY)) {
               Social.block(p, false, () -> this.told = "none");
            }

            return 68.0F;
         }
         default -> {
            if (ui.button(Ui.id("contact-add"), Tx.t("Add as friend", "Als Freund hinzufügen"), Icon.USER_ADD, 16.0F, y, Canvas.W - 32.0F, 50.0F, Ui.PRIMARY, Cloud.online())) {
               Social.ask(p);
            }

            return 68.0F;
         }
      }
   }

   private boolean tile(Ui ui, int index, Icon icon, String label, float y) {
      Canvas c = ui.c;
      float w = (Canvas.W - 32.0F - 24.0F) / 4.0F;
      float x = 16.0F + index * (w + 8.0F);
      int id = Ui.id("contact-tile", index);
      boolean hit = ui.tap(id, x, y, w, 72.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.04F, x + w * 0.5F, y + 36.0F);
      c.rect(x, y, w, 72.0F, 20.0F, Look.card());
      c.icon(icon, x + w * 0.5F, y + 28.0F, 25.0F, Look.accent);
      c.centered(Face.TEXT, 12.0F, Type.fit(Face.TEXT, 12.0F, label, w - 6.0F), x + w * 0.5F, y + 54.0F, Look.text());
      c.pop();
      return hit;
   }

   private void danger(Rows r, Person p, boolean friend, String tie, Runnable back) {
      boolean written = Social.chats.stream().anyMatch(x -> x.who == p && x.last != null);
      boolean blocked = tie.equals("blocked");
      r.group((written ? 1 : 0) + (friend ? 1 : 0) + (blocked ? 0 : 1) + 1);
      if (written && r.action(Icon.TRASH, Tx.t("Clear conversation", "Verlauf leeren"), false)) {
         Phone.os.ask(
            Modal.ask(Tx.t("Clear conversation?", "Verlauf leeren?"), Tx.t("It disappears only on your side.", "Er verschwindet nur auf deiner Seite."))
               .add(Tx.t("Cancel", "Abbrechen"), null)
               .add(Tx.t("Clear", "Leeren"), null, true, () -> Social.clear(Social.chat(p)))
         );
      }

      if (friend && r.action(Icon.USER, Tx.t("Remove friend", "Freund entfernen"), true)) {
         Phone.os.ask(
            Modal.ask(Tx.t("Remove " + p.name + "?", p.name + " entfernen?"), Tx.t("You can no longer write to or call each other until you are friends again.", "Ihr könnt euch erst wieder schreiben und anrufen, wenn ihr erneut Freunde seid."))
               .add(Tx.t("Cancel", "Abbrechen"), null)
               .add(Tx.t("Remove", "Entfernen"), null, true, () -> Social.leave(p))
         );
      }

      if (!blocked && r.action(Icon.BLOCK, Tx.t("Block", "Blockieren"), true)) {
         Parts.askBlock(p, back);
      }

      if (r.action(Icon.FLAG, Tx.t("Report", "Melden"), true)) {
         Parts.report(4, p.id, null);
      }
   }
}
