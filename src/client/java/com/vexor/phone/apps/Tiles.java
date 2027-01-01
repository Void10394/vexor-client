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
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.List;

/** Vorschau in drei Spalten: Fotos oder geteilte Videos. */
final class Tiles {
   private static final float X = 12.0F;
   private static final float GAP = 6.0F;
   private static final float SIDE = (Canvas.W - 2.0F * X - 2.0F * GAP) / 3.0F;
   private static final int SMALL = 400;

   private Tiles() {
   }

   private static float tall(Feed feed) {
      return feed.items.isEmpty() || feed.items.get(0).kind == Feed.POST ? SIDE : SIDE * 1.36F;
   }

   static float high(Feed feed) {
      int rows = (feed.items.size() + 2) / 3;
      return rows * (tall(feed) + GAP) + (feed.more() ? 44.0F : 0.0F);
   }

   /** @return was angetippt wurde, oder null */
   static Item draw(Ui ui, String name, Feed feed, float y) {
      Canvas c = ui.c;
      Item hit = null;
      float h = tall(feed);
      List<Item> all = List.copyOf(feed.items);
      for (int i = 0; i < all.size(); i++) {
         float x = X + i % 3 * (SIDE + GAP);
         float at = y + i / 3 * (h + GAP);
         if (!c.shows(x, at, SIDE, h)) {
            continue;
         }

         Item t = all.get(i);
         int id = Ui.id("tile-" + name, (int)t.id);
         if (ui.tap(id, x, at, SIDE, h)) {
            hit = t;
         }

         c.push();
         c.scale(1.0F - ui.press(id) * 0.04F, x + SIDE * 0.5F, at + h * 0.5F);
         if (t.kind == Feed.POST) {
            photo(ui, t, id, x, at, h);
         } else {
            clip(c, t, x, at, h);
         }

         c.pop();
      }

      if (feed.more()) {
         float end = y + high(feed) - 22.0F;
         ui.spinner(Canvas.W * 0.5F, end, 10.0F, Look.faint());
         if (c.outY(0.0F, end) < Canvas.H + 700.0F) {
            feed.further();
         }
      }

      return hit;
   }

   private static void photo(Ui ui, Item t, int id, float x, float y, float h) {
      Canvas c = ui.c;
      Tex p = Remote.photo(t.media, SMALL);
      c.rect(x, y, SIDE, h, 15.0F, Look.raised());
      float a = ui.anim(id + 2, p == null ? 0.0F : 1.0F, 12.0F);
      if (p != null) {
         c.push();
         c.alpha(a);
         c.cover(p, x, y, SIDE, h, 15.0F, true);
         c.pop();
      }

      if (t.hidden) {
         c.rect(x, y, SIDE, h, 15.0F, 0x80000000);
         c.icon(Icon.EYE_OFF, x + SIDE * 0.5F, y + h * 0.5F, 24.0F, Look.WHITE);
      }
   }

   private static void clip(Canvas c, Item t, float x, float y, float h) {
      c.vertical(x, y, SIDE, h, 15.0F, 0xFF2B2E3A, 0xFF0B0C11);
      c.circle(x + SIDE * 0.5F, y + h * 0.4F, 21.0F, 0x26FFFFFF);
      c.icon(Icon.PLAY, x + SIDE * 0.5F + 1.5F, y + h * 0.4F, 22.0F, Look.WHITE);
      c.centered(Face.BOLD, 12.0F, Type.fit(Face.BOLD, 12.0F, "@" + t.author, SIDE - 16.0F), x + SIDE * 0.5F, y + h - 36.0F, Look.WHITE);
      String s = t.likes == 0 ? Tx.ago(t.at) : Tx.count(t.likes);
      float room = t.likes == 0 ? 0.0F : 15.0F;
      float left = x + (SIDE - room - Type.width(Face.TEXT, 11.5F, s)) * 0.5F;
      if (room > 0.0F) {
         c.icon(Icon.HEART, left + 5.5F, y + h - 19.0F, 11.0F, Deeds.PINK);
      }

      c.text(11.5F, s, left + room, y + h - 15.0F, 0xA6FFFFFF);
   }
}
