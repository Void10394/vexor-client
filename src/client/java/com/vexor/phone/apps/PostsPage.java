package com.vexor.phone.apps;

import com.vexor.phone.net.Feed;
import com.vexor.phone.net.Feed.Item;
import com.vexor.phone.ui.Ui;

/** Fotos einer Person oder ein einzelnes, von der angetippten Vorschau aus. */
final class PostsPage implements Leaf {
   private final String title;
   private final PostList list;

   PostsPage(String title, Feed feed, Item start) {
      this.title = title;
      this.list = new PostList(feed, start);
   }

   boolean page(int by) {
      return this.list.page(by);
   }

   @Override
   public void draw(Ui ui, Place place) {
      boolean some = this.list.draw(ui, place, 98.0F, 40.0F);
      if (ui.header(this.title, true) || !some) {
         // Auch das letzte Foto ist weg: hier gibt es nichts mehr zu sehen.
         place.back();
      }
   }
}
