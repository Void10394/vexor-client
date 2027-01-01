package com.vexor.phone.net;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.net.Feed.Item;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Die Kommentare unter einem Beitrag oder Video, neueste zuerst. */
public final class Talk {
   public static final class Note {
      public final long id;
      public final Person who;
      public final long at;
      public final String text;
      public int likes;
      public boolean liked;
      /** Darf ich ihn loeschen? Eigene, und alle unter eigenen Beitraegen. */
      public final boolean can;
      /** Umgebrochener Text, vom Zeichnen gemerkt. */
      public List<String> lines;

      private Note(long id, Person who, JsonObject o) {
         this.id = id;
         this.who = who;
         this.at = Data.number(o, "at", 0L);
         this.text = Data.text(o, "text", "");
         this.likes = (int)Data.number(o, "likes", 0L);
         this.liked = Data.flag(o, "liked", false);
         this.can = Data.flag(o, "can", false);
      }
   }

   /** So oft wird bei offener Liste nachgesehen, ob jemand etwas dazugeschrieben hat. */
   private static final long AGAIN = 15_000L;
   public final Item item;
   public final List<Note> list = new ArrayList<>();
   private boolean loaded;
   private boolean loading;
   private long next;
   private long askedAt;
   private long failedAt;
   /** So viele neue Kommentare waren dem Beitrag schon gemeldet, als diese Liste geholt wurde. */
   private int heard;

   public Talk(Item item) {
      this.item = item;
   }

   public boolean loaded() {
      return this.loaded;
   }

   public boolean more() {
      return this.next > 0L;
   }

   private static Note note(JsonElement e) {
      if (e == null || !e.isJsonObject()) {
         return null;
      }

      JsonObject o = e.getAsJsonObject();
      Person who = Social.person(o.get("who"));
      long id = Data.number(o, "id", 0L);
      return who == null || id <= 0L ? null : new Note(id, who, o);
   }

   /** In jedem Bild aufrufen, solange die Liste zu sehen ist. */
   public void look() {
      if (!this.loaded || this.heard != this.item.heard || System.currentTimeMillis() - this.askedAt > AGAIN) {
         this.load(false);
      }
   }

   public void further() {
      if (this.loaded && this.next > 0L) {
         this.load(true);
      }
   }

   private void load(boolean older) {
      if (this.loading || !Cloud.online() || System.currentTimeMillis() - this.failedAt < 4_000L) {
         return;
      }

      this.loading = true;
      this.askedAt = System.currentTimeMillis();
      int heard = this.item.heard;
      Cloud.ask("note.list", Cloud.body("kind", this.item.kind, "id", this.item.id, "before", older ? this.next : null), (ok, no) -> {
         this.loading = false;
         if (ok == null) {
            this.failedAt = System.currentTimeMillis();
            if (no.is("gone")) {
               this.item.gone = true;
            }

            return;
         }

         JsonObject o = ok.getAsJsonObject();
         // Neu hinzugekommene gehoeren nach oben, aeltere ans Ende.
         int at = older ? this.list.size() : 0;
         for (JsonElement e : Cloud.list(o.get("list"))) {
            Note n = note(e);
            if (n == null) {
               continue;
            }

            Note had = this.list.stream().filter(x -> x.id == n.id).findFirst().orElse(null);
            if (had == null) {
               this.list.add(at++, n);
            } else if (had.liked == n.liked) {
               had.likes = n.likes;
            }
         }

         if (older || !this.loaded) {
            this.next = Data.number(o, "next", 0L);
         }

         this.heard = older ? this.heard : heard;
         this.loaded = true;
         this.item.comments = this.more() ? Math.max(this.item.comments, this.list.size()) : this.list.size();
      });
   }

   /** @param done bekommt false, wenn der Text stehen bleiben soll */
   public void add(String text, Consumer<Boolean> done) {
      Cloud.ask("note.add", Cloud.body("kind", this.item.kind, "id", this.item.id, "text", text), (ok, no) -> {
         Note n = note(ok);
         if (n == null) {
            Phone.os.ui.toast(Cloud.say(no == null ? new Cloud.No("data") : no));
            done.accept(false);
            return;
         }

         this.list.add(0, n);
         this.item.comments++;
         Sounds.play(Sounds.SENT);
         done.accept(true);
      });
   }

   public void like(Note n) {
      boolean on = !n.liked;
      n.liked = on;
      n.likes = Math.max(0, n.likes + (on ? 1 : -1));
      Sounds.play(on ? Sounds.LIKE : Sounds.TICK);
      Cloud.ask("like", Cloud.body("kind", Feed.NOTE, "id", n.id, "on", on), (ok, no) -> {
         if (ok == null && n.liked == on) {
            n.liked = !on;
            n.likes = Math.max(0, n.likes + (on ? -1 : 1));
            Phone.os.ui.toast(Cloud.say(no));
         }
      });
   }

   public void drop(Note n) {
      Cloud.ask("drop", Cloud.body("kind", Feed.NOTE, "id", n.id), (ok, no) -> {
         if (no != null && !no.is("gone")) {
            Phone.os.ui.toast(Cloud.say(no));
         } else {
            this.hide(n);
         }
      });
   }

   /** Nimmt einen Kommentar aus der Liste: geloescht oder selbst gemeldet. */
   public void hide(Note n) {
      if (this.list.remove(n)) {
         this.item.comments = Math.max(0, this.item.comments - 1);
      }
   }
}
