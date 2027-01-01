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
import com.vexor.phone.net.Social;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import com.vexor.phone.web.Pane;

/** Was man mit einem Beitrag oder Video tun kann: Herz, Kommentare, Teilen und das Menue. */
final class Deeds {
   static final int PINK = 0xFFFF4D7D;

   private Deeds() {
   }

   private static int id(Item i) {
      return Ui.id("deeds", (int)(i.id * 4L + i.kind));
   }

   /** Herz an oder aus; das Zeichen huepft dabei kurz. */
   static void like(Ui ui, Item i, boolean on) {
      if (on) {
         ui.set(id(i) + 8, 1.55F);
      }

      Feed.like(i, on);
   }

   // ------------------------------------------------------------ Knoepfe

   /** Drei Knoepfe mit Zahl nebeneinander, unter einem Foto. */
   static void row(Ui ui, Item i, float x, float cy, Comments comments) {
      int id = id(i);
      int ink = i.liked ? PINK : Look.text();
      if (pill(ui, id, i.liked ? Icon.HEART : Icon.HEART_LINE, i.likes, ink, i.liked ? Look.alpha(PINK, 0.15F) : Look.raised(), x, cy)) {
         like(ui, i, !i.liked);
      }

      x += wide(i.likes) + 8.0F;
      if (pill(ui, id + 2, Icon.COMMENT_LINE, i.comments, Look.text(), Look.raised(), x, cy)) {
         comments.open(i);
      }

      x += wide(i.comments) + 8.0F;
      if (pill(ui, id + 4, Icon.SEND, 0, Look.text(), Look.raised(), x, cy)) {
         share(i);
      }
   }

   private static float wide(int n) {
      return n == 0 ? 46.0F : 50.0F + Type.width(Face.BOLD, 14.0F, Tx.count(n));
   }

   private static boolean pill(Ui ui, int id, Icon icon, int n, int ink, int ground, float x, float cy) {
      Canvas c = ui.c;
      float w = wide(n);
      boolean hit = ui.tap(id, x, cy - 20.0F, w, 40.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.06F, x + w * 0.5F, cy);
      c.rect(x, cy - 17.0F, w, 34.0F, 17.0F, ground);
      symbol(ui, id, icon, x + 23.0F, cy, 19.0F, ink);
      if (n > 0) {
         c.bold(14.0F, Tx.count(n), x + 37.0F, cy + 5.0F, ink);
      }

      c.pop();
      return hit;
   }

   private static void symbol(Ui ui, int id, Icon icon, float cx, float cy, float size, int ink) {
      Canvas c = ui.c;
      c.push();
      c.scale(ui.anim(id + 8, 1.0F, 10.0F), cx, cy);
      c.icon(icon, cx, cy, size, ink);
      c.pop();
   }

   /** Dieselben auf schwarzem Grund, mit der Zahl darunter, dazu das Menue. @param right Mitte des letzten Zeichens */
   static void columns(Ui ui, Item i, float right, float cy, Comments comments) {
      int id = id(i);
      if (column(ui, id, i.liked ? Icon.HEART : Icon.HEART_LINE, Tx.count(i.likes), i.liked ? PINK : Look.WHITE, right - 138.0F, cy)) {
         like(ui, i, !i.liked);
      }

      if (column(ui, id + 2, Icon.COMMENT_LINE, Tx.count(i.comments), Look.WHITE, right - 92.0F, cy)) {
         comments.open(i);
      }

      if (column(ui, id + 4, Icon.SEND, Tx.t("Send", "Senden"), Look.WHITE, right - 46.0F, cy)) {
         share(i);
      }

      if (column(ui, id + 6, Icon.MORE, Tx.t("More", "Mehr"), Look.WHITE, right, cy)) {
         menu(i);
      }
   }

   private static boolean column(Ui ui, int id, Icon icon, String label, int ink, float cx, float cy) {
      Canvas c = ui.c;
      boolean hit = ui.tap(id, cx - 23.0F, cy - 28.0F, 46.0F, 56.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.1F, cx, cy);
      symbol(ui, id, icon, cx, cy - 8.0F, 25.0F, ink);
      c.centered(Face.TEXT, 11.0F, label, cx, cy + 17.0F, 0xCCFFFFFF);
      c.pop();
      return hit;
   }

   // ------------------------------------------------------------ Teilen und Menue

   static void share(Item i) {
      MessagesApp.share(
         chat -> {
            if (i.kind == Feed.POST) {
               Social.share(chat, Social.POST, Cloud.body("item", i.id), Cloud.body("id", i.id, "m", i.media, "w", i.width, "h", i.height, "by", i.who.name));
            } else {
               Social.share(chat, Social.CLIP, Cloud.body("item", i.id), Cloud.body("id", i.id, "video", i.video, "author", i.author, "title", i.text));
            }
         }
      );
   }

   static String link(Item i) {
      return "https://www.tiktok.com/@" + i.author + "/video/" + i.video;
   }

   static void menu(Item i) {
      Modal m = Modal.sheet(i.who.name);
      if (i.kind == Feed.CLIP) {
         m.add(Tx.t("Open on TikTok", "Bei TikTok öffnen"), Icon.PLAY, false, () -> PhoneApps.CLIPS.visit(link(i)));
         m.add(Tx.t("Copy link", "Link kopieren"), Icon.COPY, false, () -> Site.copy(link(i)));
         m.add(Tx.t("Open on PC", "Am PC öffnen"), Icon.ARROW_OUT, false, () -> Pane.outside(link(i)));
      }

      if (!i.mine()) {
         m.add(Tx.t("Report", "Melden"), Icon.FLAG, true, () -> Parts.report(i.kind, i.id, () -> i.gone = true));
      }

      if (i.mine() || Social.me.staff) {
         m.add(Tx.t("Delete", "Löschen"), Icon.TRASH, true, () -> drop(i));
      }

      Phone.os.ask(m);
   }

   private static void drop(Item i) {
      boolean post = i.kind == Feed.POST;
      Phone.os.ask(
         Modal.ask(
               post ? Tx.t("Delete this picture?", "Dieses Bild löschen?") : Tx.t("Remove this video?", "Dieses Video entfernen?"),
               post
                  ? Tx.t("It disappears for everyone, with all likes and comments.", "Es verschwindet für alle, mit allen Herzen und Kommentaren.")
                  : Tx.t("It disappears from “Players”, with all likes and comments. On TikTok it stays.", "Es verschwindet aus „Spieler“, mit allen Herzen und Kommentaren. Bei TikTok bleibt es.")
            )
            .add(Tx.t("Cancel", "Abbrechen"), null)
            .add(Tx.t("Delete", "Löschen"), null, true, () -> Feed.drop(i))
      );
   }

   /** Menue eines anderen Spielers. */
   static void menu(Person p, Runnable gone) {
      Phone.os.ask(
         Modal.sheet(p.name)
            .add(Tx.t("Report", "Melden"), Icon.FLAG, true, () -> Parts.report(4, p.id, null))
            .add(Tx.t("Block", "Blockieren"), Icon.BLOCK, true, () -> Parts.askBlock(p, gone))
      );
   }
}
