package com.vexor.phone.apps;

import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Feed;
import com.vexor.phone.net.Feed.Item;
import com.vexor.phone.net.Remote;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.List;

/** Fotos untereinander: Herz, Kommentare, Teilen, Doppeltipp, Nachladen und Auffrischen durch Ziehen. */
final class PostList {
   private static final float X = 12.0F;
   private static final float W = Canvas.W - 24.0F;
   private static final float PICTURE = W - 16.0F;
   private static final float HEAD = 56.0F;
   private static final float SIZE = 14.5F;
   private static final float LINE = 20.0F;
   private static final long TWICE = 300_000_000L;
   /** Laenger her: der Spieler war inzwischen woanders und will das Foto nicht mehr gross sehen. */
   private static final long PAST = 1_500_000_000L;
   private static final float LOVE = 0.85F;
   final Feed feed;
   final Scroll scroll = new Scroll();
   /** Bei diesem beginnen. */
   private Item start;
   private boolean pulled;
   private boolean renewing;
   /** Einmal angetippt: kommt gleich ein zweiter Tipp, ist es ein Herz, sonst geht das Foto gross auf. */
   private Item tapped;
   private long tappedAt;
   private Item loved;
   private long lovedAt;
   private float loveX;
   private float loveY;

   PostList(Feed feed, Item start) {
      this.feed = feed;
      this.start = start;
   }

   private static float picture(Item i) {
      return PICTURE * Math.max(0.53F, Math.min(1.25F, i.height / (float)i.width));
   }

   private static float high(Item i) {
      if (i.lines == null) {
         i.lines = i.text.isBlank() ? List.of() : Type.wrap(Face.TEXT, SIZE, i.text, W - 36.0F);
      }

      return HEAD + picture(i) + 58.0F + (i.lines.isEmpty() ? 0.0F : i.lines.size() * LINE + 8.0F) + (i.hidden ? 28.0F : 0.0F);
   }

   /**
    * @param low so viel bleibt unter dem letzten Foto frei
    * @return false, wenn es hier noch gar nichts gibt; dann sagt die App, was man tun kann
    */
   boolean draw(Ui ui, Leaf.Place place, float top, float low) {
      Canvas c = ui.c;
      this.feed.look();
      if (this.feed.items.isEmpty()) {
         return !waiting(ui, this.feed, 380.0F);
      }

      float view = Canvas.H - top;
      float y = 10.0F;
      for (Item i : this.feed.items) {
         if (i == this.start) {
            this.scroll.jump(Math.max(0.0F, y - 10.0F));
         }

         y += high(i) + 14.0F;
      }

      this.start = null;
      float content = Math.max(view, y + (this.feed.more() ? 44.0F : 0.0F) + low);
      this.pull(ui, top);
      float hold = ui.anim(Ui.id("posts-hold", System.identityHashCode(this)), this.renewing ? 46.0F : 0.0F, 14.0F);
      ui.beginScroll(this.scroll, 0.0F, top, Canvas.W, view, content);
      c.translate(0.0F, hold);
      y = 10.0F;
      for (Item i : List.copyOf(this.feed.items)) {
         float h = high(i);
         if (c.shows(0.0F, y, Canvas.W, h)) {
            this.card(ui, place, i, y, h);
         }

         y += h + 14.0F;
      }

      if (this.feed.more()) {
         ui.spinner(Canvas.W * 0.5F, y + 18.0F, 11.0F, Look.faint());
         if (this.scroll.pos > y - view - 900.0F) {
            this.feed.further();
         }
      }

      this.heart(c);
      ui.endScroll();
      return true;
   }

   /** Genau zum naechsten (1) oder vorigen Foto (-1). @return false, wenn hier keine stehen */
   boolean page(int by) {
      if (this.feed.items.isEmpty()) {
         return false;
      }

      float from = this.scroll.aim();
      float to = by > 0 ? Float.MAX_VALUE : 0.0F;
      float y = 0.0F;
      for (Item i : this.feed.items) {
         if (by > 0 && y > from + 6.0F) {
            to = y;
            break;
         }

         if (by < 0 && y < from - 6.0F) {
            to = y;
         }

         y += high(i) + 14.0F;
      }

      this.scroll.toward(to);
      return true;
   }

   /** Noch nichts zu zeigen: es laedt, oder hier steht, warum nicht. @return true, wenn die Liste wirklich leer ist */
   static boolean waiting(Ui ui, Feed feed, float cy) {
      if (feed.loaded()) {
         return true;
      }

      if (feed.trouble().isEmpty()) {
         Parts.loading(ui, cy);
      } else {
         ui.empty(Icon.OFFLINE, Tx.t("Could not load", "Konnte nicht laden"), feed.trouble(), cy, Deeds.PINK);
      }

      return false;
   }

   /** Weit genug ueber den Anfang gezogen und losgelassen: neu laden. */
   private void pull(Ui ui, float top) {
      float over = -this.scroll.pos;
      if (ui.pointerDown()) {
         this.pulled = over > 52.0F;
      } else if (this.pulled) {
         this.pulled = false;
         this.renewing = true;
         this.feed.refresh();
      }

      if (this.renewing && !this.feed.loading()) {
         this.renewing = false;
      }

      float a = this.renewing ? 1.0F : Math.min(1.0F, over / 52.0F);
      if (a > 0.05F) {
         Canvas c = ui.c;
         float cy = top + 26.0F;
         if (this.renewing) {
            ui.spinner(Canvas.W * 0.5F, cy, 12.0F, Deeds.PINK);
         } else {
            c.ring(Canvas.W * 0.5F, cy, 12.0F, 2.4F, 0.0F, a, Look.alpha(Deeds.PINK, a));
         }
      }
   }

   private void card(Ui ui, Leaf.Place place, Item i, float y, float h) {
      Canvas c = ui.c;
      int id = Ui.id("post", (int)i.id);
      i.look();
      c.rect(X, y, W, h, 25.0F, Look.card());
      if (ui.tap(id, X, y, W - 56.0F, HEAD)) {
         place.open(new ProfilePage(i.who));
      }

      Parts.face(c, i.who, X + 12.0F, y + 10.0F, 36.0F, Look.card());
      Parts.name(c, i.who, 15.0F, X + 58.0F, y + 25.0F, W - 120.0F, Look.text());
      c.text(12.5F, Tx.ago(i.at), X + 58.0F, y + 42.5F, Look.sub());
      if (ui.iconButton(id + 2, Icon.MORE, X + W - 28.0F, y + 28.0F, 21.0F, Look.sub(), 0)) {
         Deeds.menu(i);
      }

      float ph = picture(i);
      this.photo(ui, place, i, id + 4, y + HEAD, ph);
      float at = y + HEAD + ph;
      Deeds.row(ui, i, X + 10.0F, at + 29.0F, place.comments());
      at += 58.0F;
      for (String s : i.lines) {
         c.text(SIZE, s, X + 18.0F, at + 13.0F, Look.text());
         at += LINE;
      }

      if (i.hidden) {
         at += i.lines.isEmpty() ? 0.0F : 8.0F;
         c.icon(Icon.EYE_OFF, X + 26.0F, at + 9.0F, 15.0F, Look.YELLOW);
         c.text(12.5F, Tx.t("Only you see this until it has been checked.", "Nur du siehst das, bis es geprüft ist."), X + 40.0F, at + 13.5F, Look.sub());
      }
   }

   private void photo(Ui ui, Leaf.Place place, Item i, int id, float y, float h) {
      Canvas c = ui.c;
      float x = X + 8.0F;
      Tex t = Remote.photo(i.media, 900);
      c.rect(x, y, PICTURE, h, 18.0F, Look.raised());
      float a = ui.anim(id + 2, t == null ? 0.0F : 1.0F, 12.0F);
      if (t != null) {
         c.push();
         c.alpha(a);
         c.cover(t, x, y, PICTURE, h, 18.0F, true);
         c.pop();
      } else if (Remote.gone(i.media)) {
         c.icon(Icon.IMAGE, x + PICTURE * 0.5F, y + h * 0.5F, 34.0F, Look.faint());
      } else {
         ui.spinner(x + PICTURE * 0.5F, y + h * 0.5F, 13.0F, Look.faint());
      }

      long now = System.nanoTime();
      if (ui.tap(id, x, y, PICTURE, h)) {
         if (this.tapped == i && now - this.tappedAt < TWICE) {
            this.tapped = null;
            this.loved = i;
            this.lovedAt = now;
            this.loveX = Math.max(x + 60.0F, Math.min(x + PICTURE - 60.0F, ui.pointerX()));
            this.loveY = Math.max(y + 60.0F, Math.min(y + h - 60.0F, ui.pointerY() - c.outY(0.0F, 0.0F)));
            Deeds.like(ui, i, true);
         } else {
            this.tapped = i;
            this.tappedAt = now;
         }
      }

      if (this.tapped == i && now - this.tappedAt >= TWICE) {
         this.tapped = null;
         if (now - this.tappedAt < PAST) {
            place.viewer().open(i.media, null, i.who.name + " · " + Tx.when(i.at), x, c.outY(0.0F, y), PICTURE, h);
         }
      }
   }

   /** Das grosse Herz nach einem Doppeltipp. */
   private void heart(Canvas c) {
      float t = (System.nanoTime() - this.lovedAt) / 1.0E9F / LOVE;
      if (this.loved == null || t >= 1.0F) {
         this.loved = null;
         return;
      }

      float grow = Ui.ease(t / 0.22F);
      float back = Ui.ease((t - 0.22F) / 0.2F);
      float fade = Ui.ease((t - 0.62F) / 0.38F);
      c.push();
      c.alpha(1.0F - fade);
      c.scale(0.3F + 0.9F * grow - 0.2F * back + fade * 0.25F, this.loveX, this.loveY);
      c.rotate(-9.0F, this.loveX, this.loveY);
      c.icon(Icon.HEART, this.loveX, this.loveY + 3.0F, 104.0F, 0x40000000);
      c.icon(Icon.HEART, this.loveX, this.loveY, 104.0F, Deeds.PINK);
      c.pop();
   }
}
