package com.vexor.phone.net;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.ui.Tx;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Eine Reihe von Beitraegen aus Instacraft oder von geteilten Videos; sie laedt Seite fuer Seite nach. */
public final class Feed {
   public static final int POST = 1;
   public static final int CLIP = 2;
   public static final int NOTE = 3;
   private static final int KNOWN = 600;
   private static final long AGAIN = 4_000L;

   /** Ein Beitrag oder ein geteiltes Video. Jeden gibt es nur einmal, damit ein Herz ueberall gleich aussieht. */
   public static final class Item {
      public final int kind;
      public final long id;
      public Person who;
      public long at;
      /** Kennung des Fotos. */
      public String media = "";
      public int width;
      public int height;
      public String text = "";
      /** Nummer des Videos bei TikTok und wer es dort gemacht hat. */
      public String video = "";
      public String author = "";
      public int likes;
      public int comments;
      public boolean liked;
      /** Oft gemeldet: Bis das Vexor-Team nachgesehen hat, sieht ihn nur noch der Besitzer. */
      public boolean hidden;
      public boolean gone;
      /** Umgebrochener Text, vom Zeichnen gemerkt. */
      public List<String> lines;
      /** Zaehlt mit, wie oft der Server hier einen neuen Kommentar gemeldet hat. */
      int heard;
      private boolean stale;
      private long askedAt;

      private Item(int kind, long id) {
         this.kind = kind;
         this.id = id;
      }

      public boolean mine() {
         return this.who.id == Social.me.id;
      }

      /** In jedem Bild aufrufen, in dem er zu sehen ist: Hat jemand etwas daran geaendert, holt er sich den neuen Stand. */
      public void look() {
         long now = System.currentTimeMillis();
         if (this.stale && now - this.askedAt > 2_500L && Cloud.online()) {
            this.stale = false;
            this.askedAt = now;
            Cloud.ask(this.kind == POST ? "post.get" : "clip.get", Cloud.body("id", this.id), (ok, no) -> {
               item(this.kind, ok);
               this.gone |= no != null && no.is("gone");
            });
         }
      }
   }

   private static final Map<Long, Item> ITEMS = new LinkedHashMap<>(64, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<Long, Item> e) {
         return this.size() > KNOWN;
      }
   };

   /** Was gerade zu sehen ist, neueste zuerst. */
   public final List<Item> items = new ArrayList<>();
   private final int kind;
   private final JsonObject ask;
   private boolean loaded;
   private boolean loading;
   private long next;
   private long loadedAt;
   private long failedAt;
   private String trouble = "";

   private Feed(int kind, JsonObject ask) {
      this.kind = kind;
      this.ask = ask;
   }

   /** Beitraege von allen (new), von Freunden und Gefolgten (home) oder von einer Person. */
   public static Feed posts(String from, Person who) {
      return new Feed(POST, Cloud.body("from", from, "id", who == null ? null : who.id));
   }

   /** Geteilte Videos von allen oder von einer Person. */
   public static Feed clips(Person who) {
      return new Feed(CLIP, Cloud.body("id", who == null ? null : who.id));
   }

   /** Nur dieser eine. */
   public static Feed of(Item i) {
      Feed f = new Feed(i.kind, null);
      f.items.add(i);
      f.loaded = true;
      return f;
   }

   // ------------------------------------------------------------ Laden

   /** Liest einen Beitrag oder ein Video vom Server; null bei Unsinn. */
   static Item item(int kind, JsonElement card) {
      if (card == null || !card.isJsonObject()) {
         return null;
      }

      JsonObject o = card.getAsJsonObject();
      long id = Data.number(o, "id", 0L);
      Person who = Social.person(o.get("who"));
      if (id <= 0L || who == null) {
         return null;
      }

      Item i = ITEMS.computeIfAbsent(id * 4L + kind, k -> new Item(kind, id));
      i.who = who;
      i.at = Data.number(o, "at", 0L);
      i.media = Data.text(o, "m", "");
      i.width = (int)Math.max(1L, Data.number(o, "w", 1L));
      i.height = (int)Math.max(1L, Data.number(o, "h", 1L));
      i.text = Data.text(o, kind == POST ? "text" : "title", "");
      i.video = Data.text(o, "video", "");
      i.author = Data.text(o, "author", "");
      i.likes = (int)Data.number(o, "likes", 0L);
      i.comments = (int)Data.number(o, "comments", 0L);
      i.liked = Data.flag(o, "liked", false);
      i.hidden = Data.flag(o, "hidden", false);
      i.lines = null;
      return i;
   }

   public boolean loaded() {
      return this.loaded;
   }

   public boolean loading() {
      return this.loading;
   }

   /** Kommt weiter unten noch etwas? */
   public boolean more() {
      return this.next > 0L;
   }

   /** Warum nichts da ist; leer, solange alles gut ist. */
   public String trouble() {
      return this.loaded ? "" : this.trouble;
   }

   /** In jedem Bild aufrufen: laedt beim ersten Mal und wirft Geloeschtes hinaus. */
   public void look() {
      this.items.removeIf(i -> i.gone);
      if (!this.loaded && System.currentTimeMillis() - this.failedAt > AGAIN) {
         this.load(false);
      }
   }

   /** Gerade selbst geteilt: steht sofort ganz oben. */
   public void put(Item i) {
      if (this.loaded && !this.items.contains(i)) {
         this.items.add(0, i);
      }
   }

   /** Von vorn; was schon da ist, bleibt bis zur Antwort stehen. */
   public void refresh() {
      this.load(false);
   }

   /** Wie {@link #refresh}, aber nur, wenn der Stand schon eine Weile alt ist. */
   public void visit() {
      if (this.loaded && System.currentTimeMillis() - this.loadedAt > 30_000L) {
         this.load(false);
      }
   }

   public void further() {
      if (this.loaded && this.next > 0L && System.currentTimeMillis() - this.failedAt > AGAIN) {
         this.load(true);
      }
   }

   private void load(boolean older) {
      if (this.loading || this.ask == null || !Cloud.online()) {
         return;
      }

      this.loading = true;
      JsonObject q = this.ask.deepCopy();
      if (older) {
         q.addProperty("before", this.next);
      }

      Cloud.ask(this.kind == POST ? "post.list" : "clip.list", q, (ok, no) -> {
         this.loading = false;
         if (ok == null) {
            this.failedAt = System.currentTimeMillis();
            this.trouble = Cloud.say(no);
            return;
         }

         if (!older) {
            this.items.clear();
         }

         JsonObject o = ok.getAsJsonObject();
         for (JsonElement e : Cloud.list(o.get("list"))) {
            Item i = item(this.kind, e);
            if (i != null && !i.gone && !this.items.contains(i)) {
               this.items.add(i);
            }
         }

         this.next = Data.number(o, "next", 0L);
         this.loaded = true;
         this.loadedAt = System.currentTimeMillis();
      });
   }

   /** Holt einen einzelnen, zum Beispiel aus einem Gespraech; null, wenn es ihn nicht mehr gibt. */
   public static void get(int kind, long id, Consumer<Item> done) {
      Cloud.ask(kind == POST ? "post.get" : "clip.get", Cloud.body("id", id), (ok, no) -> {
         Item i = item(kind, ok);
         if (i == null) {
            Phone.os.ui.toast(no != null ? Cloud.say(no) : Tx.t("That is gone.", "Das gibt es nicht mehr."));
         }

         done.accept(i);
      });
   }

   // ------------------------------------------------------------ Aendern

   /** Das Herz springt sofort um; sagt der Server Nein, springt es zurueck. */
   public static void like(Item i, boolean on) {
      if (i.liked == on || i.gone) {
         return;
      }

      i.liked = on;
      i.likes = Math.max(0, i.likes + (on ? 1 : -1));
      Sounds.play(on ? Sounds.LIKE : Sounds.TICK);
      Cloud.ask("like", Cloud.body("kind", i.kind, "id", i.id, "on", on), (ok, no) -> {
         if (i.liked != on) {
            // Inzwischen noch einmal getippt: die naechste Antwort zaehlt.
            return;
         }

         if (ok != null) {
            i.likes = (int)Data.number(ok.getAsJsonObject(), "likes", i.likes);
         } else {
            i.liked = !on;
            i.likes = Math.max(0, i.likes + (on ? -1 : 1));
            i.gone |= no.is("gone");
            Phone.os.ui.toast(Cloud.say(no));
         }
      });
   }

   public static void drop(Item i) {
      Cloud.ask("drop", Cloud.body("kind", i.kind, "id", i.id), (ok, no) -> {
         if (no != null && !no.is("gone")) {
            Phone.os.ui.toast(Cloud.say(no));
         } else {
            i.gone = true;
            Phone.os.ui.toast(Tx.t("Deleted", "Gelöscht"));
         }
      });
   }

   /**
    * Schneidet ein Foto zu, laedt es hoch und veroeffentlicht es.
    *
    * @param cx Mitte des Ausschnitts, 0 bis 1 ueber das ganze Foto
    * @param done bekommt null, wenn es nicht ging; der Grund steht dann schon auf dem Bildschirm
    */
   public static void publish(Path file, float cx, float cy, float zoom, int w, int h, String text, Consumer<Item> done) {
      Pictures.background(() -> {
         byte[] small = null;

         try {
            BufferedImage cut = Pictures.crop(Files.readAllBytes(file), cx, cy, zoom, w, h);
            small = cut == null ? null : Social.pack(cut);
         } catch (IOException | RuntimeException e) {
            Data.LOG.warn("[Vexor] Handy: Foto {} geht nicht: {}", file.getFileName(), e.toString());
         }

         byte[] jpeg = small;
         Cloud.game(() -> {
            if (jpeg == null) {
               Phone.os.ui.toast(Cloud.say(new Cloud.No("image")));
               done.accept(null);
               return;
            }

            Cloud.upload("media", jpeg, (ok, no) -> {
               if (ok == null) {
                  Phone.os.ui.toast(Cloud.say(no));
                  done.accept(null);
               } else {
                  add("post.add", POST, Cloud.body("media", Data.text(ok.getAsJsonObject(), "id", ""), "text", text), done);
               }
            });
         });
      });
   }

   /** Teilt ein TikTok-Video. Hat es schon jemand geteilt, kommt dessen Eintrag zurueck. */
   public static void clip(String url, Consumer<Item> done) {
      add("clip.add", CLIP, Cloud.body("url", url), done);
   }

   private static void add(String op, int kind, JsonObject body, Consumer<Item> done) {
      Cloud.ask(op, body, (ok, no) -> {
         Item i = item(kind, ok);
         if (i == null) {
            Phone.os.ui.toast(Cloud.say(no == null ? new Cloud.No("data") : no));
         }

         done.accept(i);
      });
   }

   // ------------------------------------------------------------ Neuigkeiten

   /** Der Server meldet, dass jemand diesem Beitrag ein Herz gegeben oder ihn kommentiert hat. */
   public static void changed(int kind, long id, boolean comment) {
      Item i = ITEMS.get(id * 4L + kind);
      if (i != null) {
         i.stale = true;
         i.heard += comment ? 1 : 0;
      }
   }

   /** Jemand hat etwas mit mir zu tun gehabt; kind wie beim Server: 1 bis 7. */
   public record Event(long id, Person who, int kind, long item, long at, boolean fresh, String media) {
      public String text() {
         return Feed.told(this.kind);
      }
   }

   /** Der Satz hinter dem Namen. */
   public static String told(int kind) {
      return switch (kind) {
         case 1 -> Tx.t("liked your picture", "gefällt dein Bild");
         case 2 -> Tx.t("commented on your picture", "hat dein Bild kommentiert");
         case 3 -> Tx.t("follows you now", "folgt dir jetzt");
         case 4 -> Tx.t("liked your video", "gefällt dein Video");
         case 5 -> Tx.t("commented on your video", "hat dein Video kommentiert");
         case 6 -> Tx.t("liked your comment", "gefällt dein Kommentar");
         case 7 -> Tx.t("is your friend now", "ist jetzt dein Freund");
         default -> "";
      };
   }

   /** Holt die Neuigkeiten; danach gelten sie als gesehen. */
   public static void news(Consumer<List<Event>> done) {
      Cloud.ask("news", new JsonObject(), (ok, no) -> {
         if (ok == null) {
            done.accept(null);
            return;
         }

         List<Event> out = new ArrayList<>();
         for (JsonElement e : Cloud.list(ok)) {
            JsonObject o = e.getAsJsonObject();
            Person who = Social.person(o.get("who"));
            if (who != null) {
               out.add(
                  new Event(
                     Data.number(o, "id", 0L),
                     who,
                     (int)Data.number(o, "kind", 0L),
                     Data.number(o, "item", 0L),
                     Data.number(o, "at", 0L),
                     Data.flag(o, "fresh", false),
                     Data.text(o, "m", "")
                  )
               );
            }
         }

         Social.news = 0;
         done.accept(out);
      });
   }

   /** Abgemeldet: nichts bleibt im Speicher. */
   static void empty() {
      ITEMS.clear();
   }
}
