package com.vexor.phone.apps;

import com.vexor.phone.Phone;
import com.vexor.phone.PhoneApps;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Cloud;
import com.vexor.phone.net.Feed;
import com.vexor.phone.net.Feed.Item;
import com.vexor.phone.net.Person;
import com.vexor.phone.net.Profile;
import com.vexor.phone.net.Social;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.List;

/** Seite eines Spielers: Gesicht, Zahlen, Folgen und alles, was er gezeigt hat. */
final class ProfilePage implements Leaf {
   private static final float X = 12.0F;
   private static final float W = Canvas.W - 24.0F;
   private final Profile of;
   /** Liegt ganz unten im Reiter und nicht ueber einer anderen Seite. */
   private final boolean first;
   private final Scroll scroll = new Scroll();
   private int kind;
   private float content = 800.0F;

   ProfilePage(Person who) {
      this(who, false);
   }

   ProfilePage(Person who, boolean first) {
      this.of = new Profile(who);
      this.first = first;
   }

   Profile profile() {
      return this.of;
   }

   private Feed feed() {
      return this.kind == 0 ? this.of.posts : this.of.clips;
   }

   /** Zeigt die Seite schon laenger an derselben Stelle: noch einmal nachsehen. */
   void visit() {
      this.of.refresh();
      this.of.posts.visit();
      this.of.clips.visit();
   }

   @Override
   public void draw(Ui ui, Place place) {
      Canvas c = ui.c;
      this.of.look();
      float top = this.first ? 46.0F : 98.0F;
      ui.beginScroll(this.scroll, 0.0F, top, Canvas.W, Canvas.H - top, this.content + (this.first ? 120.0F : 44.0F));
      float y = 10.0F;
      y += this.card(ui, place, y) + 14.0F;
      this.kind = ui.segments(Ui.id("profile-kind"), new String[]{named(Tx.t("Pictures", "Bilder"), this.of.postCount), named("Videos", this.of.clipCount)}, this.kind, X, y, W);
      y += 50.0F;
      Feed f = this.feed();
      f.look();
      if (!f.items.isEmpty()) {
         Item hit = Tiles.draw(ui, "profile", f, y);
         y += Tiles.high(f);
         if (hit != null) {
            this.show(place, f, hit);
         }
      } else {
         y += this.empty(ui, f, y);
      }

      this.content = y;
      ui.endScroll();
      if (!this.first) {
         Person p = this.of.who;
         if (ui.header(p.name, true)) {
            place.back();
         }

         if (!this.of.mine() && ui.iconButton(Ui.id("profile-menu"), Icon.MORE, Canvas.W - 30.0F, 74.0F, 23.0F, Look.accent, 0)) {
            Deeds.menu(p, place::back);
         }
      }
   }

   private static String named(String s, int n) {
      return n == 0 ? s : s + "  " + Tx.count(n);
   }

   private void show(Place place, Feed f, Item i) {
      if (i.kind == Feed.POST) {
         place.open(new PostsPage(this.of.who.name, f, i));
      } else {
         PhoneApps.CLIPS.show(f, i);
      }
   }

   private float empty(Ui ui, Feed f, float y) {
      if (!PostList.waiting(ui, f, y + 90.0F)) {
         return 200.0F;
      }

      boolean mine = this.of.mine();
      if (this.kind == 0) {
         ui.empty(
            Icon.IMAGE,
            Tx.t("No pictures yet", "Noch keine Bilder"),
            mine ? Tx.t("Show the others what you built or found.", "Zeig den anderen, was du gebaut oder gefunden hast.") : Tx.t("Once there is something to see, it shows up here.", "Sobald es etwas zu sehen gibt, steht es hier."),
            y + 98.0F,
            Deeds.PINK
         );
      } else {
         ui.empty(
            Icon.PLAY,
            Tx.t("No videos yet", "Noch keine Videos"),
            mine ? Tx.t("Share TikToks you like with the plus in the TikTok app.", "Teile TikToks, die dir gefallen, mit dem Plus in der TikTok-App.") : Tx.t("Once there is something to see, it shows up here.", "Sobald es etwas zu sehen gibt, steht es hier."),
            y + 98.0F,
            Deeds.PINK
         );
      }

      return 220.0F;
   }

   // ------------------------------------------------------------ Karte

   private float card(Ui ui, Place place, float y) {
      Canvas c = ui.c;
      Person p = this.of.who;
      boolean mine = this.of.mine();
      String bio = mine ? Social.me.bio : this.of.bio;
      List<String> about = bio.isBlank() ? List.of() : Type.wrap(Face.TEXT, 14.5F, bio, W - 56.0F);
      float bioHigh = about.isEmpty() ? 0.0F : about.size() * 20.0F + 10.0F;
      float h = 172.0F + bioHigh + 60.0F + 62.0F;
      float cx = Canvas.W * 0.5F;
      c.vertical(X, y, W, h, 27.0F, Canvas.mix(Look.card(), Deeds.PINK, Look.dark ? 0.32F : 0.24F), Look.card());
      c.shadow(cx - 46.0F, y + 26.0F, 92.0F, 92.0F, 28.0F, 26.0F, 0x59000000);
      c.face(p.face(), cx - 46.0F, y + 20.0F, 92.0F, 27.0F);
      Parts.title(c, p, 23.0F, cx, y + 143.0F, W - 40.0F, Look.text());
      String under = !this.of.trouble().isEmpty() && !this.of.loaded()
         ? this.of.trouble()
         : mine ? Tx.t("That's you", "Das bist du") : Social.friend(p) ? p.status() : !this.of.minecraft.isEmpty() ? "Minecraft: " + this.of.minecraft : Tx.t("Vexor player", "Vexor-Spieler");
      c.centered(Face.TEXT, 13.5F, Type.fit(Face.TEXT, 13.5F, under, W - 40.0F), cx, y + 158.0F, !mine && p.on && Social.friend(p) ? Look.GREEN : Look.sub());
      float at = y + 176.0F;
      for (String s : about) {
         c.centered(Face.TEXT, 14.5F, s, cx, at + 8.0F, Look.text());
         at += 20.0F;
      }

      at = y + 172.0F + bioHigh;
      this.count(ui, place, 0, this.of.postCount + this.of.clipCount, Tx.t("Shared", "Geteilt"), at);
      this.count(ui, place, 1, this.of.followers, Tx.t("Followers", "Follower"), at);
      this.count(ui, place, 2, this.of.following, Tx.t("Following", "Folgt"), at);
      this.buttons(ui, p, mine, at + 62.0F);
      return h;
   }

   private void count(Ui ui, Place place, int index, int n, String label, float y) {
      Canvas c = ui.c;
      float w = (W - 20.0F) / 3.0F;
      float x = X + 10.0F + index * w;
      if (index > 0) {
         int id = Ui.id("profile-count", index);
         if (ui.tap(id, x, y, w, 54.0F)) {
            place.open(new PeoplePage(this.of.who, index == 1));
         }

         c.rect(x + 4.0F, y + 2.0F, w - 8.0F, 50.0F, 15.0F, Look.alpha(Look.dark ? 0xFFFFFFFF : 0xFF000000, ui.press(id) * 0.07F));
      }

      c.centered(Face.BOLD, 19.0F, this.of.loaded() ? Tx.count(n) : "–", x + w * 0.5F, y + 17.0F, Look.text());
      c.centered(Face.TEXT, 12.5F, label, x + w * 0.5F, y + 38.0F, Look.sub());
   }

   private void buttons(Ui ui, Person p, boolean mine, float y) {
      float w = (W - 38.0F) * 0.5F;
      float left = X + 14.0F;
      float right = left + w + 10.0F;
      if (mine) {
         if (ui.button(Ui.id("profile-bio"), Tx.t("Edit profile", "Profil ändern"), left, y, w, 46.0F, Ui.SECONDARY)) {
            edit();
         }

         if (pink(ui, Ui.id("profile-new"), Tx.t("New picture", "Neues Bild"), Icon.PLUS, right, y, w)) {
            PhoneApps.INSTA.add();
         }

         return;
      }

      String tie = Parts.tie(p, this.of.state);
      if (tie.equals("blocked")) {
         if (ui.button(Ui.id("profile-free"), Tx.t("Unblock", "Freigeben"), left, y, W - 28.0F, 46.0F, Ui.SECONDARY)) {
            Social.block(p, false, this.of::refresh);
         }

         return;
      }

      if (this.of.follows) {
         if (ui.button(Ui.id("profile-follow"), Tx.t("Following", "Gefolgt"), Icon.CHECK, left, y, w, 46.0F, Ui.SECONDARY, Cloud.online())) {
            this.of.follow(false);
         }
      } else if (pink(ui, Ui.id("profile-follow"), Tx.t("Follow", "Folgen"), Icon.PLUS, left, y, w) && this.of.loaded()) {
         this.of.follow(true);
      }

      int id = Ui.id("profile-tie");
      switch (tie) {
         case "friend" -> {
            if (ui.button(id, Tx.t("Message", "Schreiben"), Icon.COMMENT, right, y, w, 46.0F, Ui.SECONDARY, true)) {
               MessagesApp.show(Phone.os, p);
            }
         }
         case "asked" -> ui.button(id, Tx.t("Request sent", "Angefragt"), null, right, y, w, 46.0F, Ui.SECONDARY, false);
         case "asks" -> {
            if (ui.button(id, Tx.t("Accept friend", "Annehmen"), Icon.USER_ADD, right, y, w, 46.0F, Ui.SECONDARY, Cloud.online())) {
               Social.accept(p);
            }
         }
         default -> {
            if (ui.button(id, Tx.t("Add friend", "Anfreunden"), Icon.USER_ADD, right, y, w, 46.0F, Ui.SECONDARY, Cloud.online())) {
               Social.ask(p);
            }
         }
      }
   }

   /** Der wichtigste Knopf in den Farben von Instacraft. */
   static boolean pink(Ui ui, int id, String label, Icon icon, float x, float y, float w) {
      Canvas c = ui.c;
      boolean hit = ui.tap(id, x, y, w, 46.0F);
      float p = ui.press(id);
      c.push();
      c.scale(1.0F - p * 0.035F, x + w * 0.5F, y + 23.0F);
      c.rect(x, y, w, 46.0F, 12.0F, 0xFFE1455F);
      if (p > 0.01F) {
         c.rect(x, y, w, 46.0F, 18.0F, Look.alpha(0xFF000000, p * 0.16F));
      }

      float tw = Type.width(Face.BOLD, 16.0F, label);
      float at = x + (w - tw - (icon == null ? 0.0F : 25.0F)) * 0.5F;
      if (icon != null) {
         c.icon(icon, at + 8.5F, y + 23.0F, 19.0F, Look.WHITE);
         at += 25.0F;
      }

      c.bold(16.0F, label, at, y + 28.7F, Look.WHITE);
      c.pop();
      return hit;
   }

   private static void edit() {
      Field f = new Field(Tx.t("Something about you", "Etwas über dich"), 120);
      f.set(Social.me.bio.replace('\n', ' '));
      Runnable save = () -> Social.change(Cloud.body("bio", f.text().strip()));
      f.onEnter(() -> {
         save.run();
         Phone.os.back();
      });
      Phone.os.ask(
         Modal.ask(Tx.t("About me", "Über mich"), Tx.t("Your picture comes from your Minecraft skin.", "Dein Bild kommt von deinem Minecraft-Skin."))
            .field(f)
            .add(Tx.t("Cancel", "Abbrechen"), null)
            .add(Tx.t("Save", "Speichern"), save)
      );
   }
}
