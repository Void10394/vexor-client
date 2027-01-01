package com.vexor.phone.net;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.net.Cloud.No;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Eine Liste von Spotify, Seite fuer Seite geladen, und zwar erst, wenn jemand sie ansieht. */
public final class Shelf<T> {
   private static final long FRESH = 300_000L;
   public final List<T> items = new ArrayList<>();
   private final String path;
   private final String inside;
   private final int page;
   private final int most;
   private final Function<JsonElement, T> read;
   private final int round = Spotify.round();
   private int offset;
   private int total = -1;
   private boolean more = true;
   private boolean loading;
   private boolean loaded;
   private long at;
   private long retryAt;
   private No trouble;

   /**
    * @param path Adresse ohne limit und offset
    * @param inside Feld, in dem die Seite steckt (bei der Suche), sonst leer
    * @param page so viele auf einmal
    * @param most mehr zeigt die Liste nie
    */
   Shelf(String path, String inside, int page, int most, Function<JsonElement, T> read) {
      this.path = path;
      this.inside = inside;
      this.page = page;
      this.most = most;
      this.read = read;
   }

   // ------------------------------------------------------------ Die Listen, die es gibt

   public static Shelf<Disc> playlists() {
      return new Shelf<>("/me/playlists", "", 50, 2_000, Disc::playlist);
   }

   public static Shelf<Disc> albums() {
      return new Shelf<>("/me/albums", "", 50, 2_000, e -> Disc.album(either(e, "album", "item")));
   }

   public static Shelf<Song> liked() {
      return new Shelf<>("/me/tracks", "", 50, 5_000, e -> Song.read(either(e, "track", "item"), null));
   }

   public static Shelf<Song> songs(Disc d) {
      return d.list()
         ? new Shelf<>("/playlists/" + Spotify.encode(d.id()) + "/items?additional_types=track,episode", "", 100, 10_000, e -> Song.read(either(e, "item", "track"), null))
         : new Shelf<>("/albums/" + Spotify.encode(d.id()) + "/tracks", "", 50, 500, e -> Song.read(e, d));
   }

   /** Suchen: hoechstens zwanzig Treffer je Art, danach geht es bei Spotify weiter. Mehr als zehn auf einmal gibt Spotify nicht her. */
   public static Shelf<Song> findSongs(String q) {
      return new Shelf<>("/search?type=track&q=" + Spotify.encode(q), "tracks", 10, 20, e -> Song.read(e, null));
   }

   public static Shelf<Disc> findAlbums(String q) {
      return new Shelf<>("/search?type=album&q=" + Spotify.encode(q), "albums", 10, 20, Disc::album);
   }

   public static Shelf<Disc> findPlaylists(String q) {
      return new Shelf<>("/search?type=playlist&q=" + Spotify.encode(q), "playlists", 10, 20, Disc::playlist);
   }

   /** Spotify hat Felder umbenannt; so versteht das Handy beide Namen. */
   private static JsonElement either(JsonElement e, String one, String two) {
      if (!(e instanceof JsonObject o)) {
         return null;
      }

      JsonElement first = o.get(one);
      return first instanceof JsonObject ? first : o.get(two);
   }

   // ------------------------------------------------------------ Zustand

   public boolean loaded() {
      return this.loaded;
   }

   public boolean loading() {
      return this.loading;
   }

   /** Warum nichts kommt; null = alles gut. */
   public No trouble() {
      return this.trouble;
   }

   public boolean more() {
      return this.more;
   }

   /** Zahl aller Eintraege bei Spotify oder -1. */
   public int total() {
      return this.total;
   }

   /** Gehoert die Liste noch zum verbundenen Konto? */
   public boolean valid() {
      return this.round == Spotify.round();
   }

   // ------------------------------------------------------------ Laden

   /** In jedem Bild, in dem die Liste zu sehen ist: holt die erste Seite, sobald es geht. */
   public void look() {
      if (!this.loaded && !this.loading && System.currentTimeMillis() >= this.retryAt) {
         this.load(true);
      }
   }

   /** Beim Oeffnen der Seite: nach fuenf Minuten lohnt sich ein neuer Blick. */
   public void visit() {
      if (this.loaded && System.currentTimeMillis() - this.at > FRESH) {
         this.load(true);
      }
   }

   public void refresh() {
      this.retryAt = 0L;
      this.load(true);
   }

   /** Das Ende der Liste kommt in Sicht. */
   public void further() {
      if (this.loaded && this.more && System.currentTimeMillis() >= this.retryAt) {
         this.load(false);
      }
   }

   private void load(boolean first) {
      if (this.loading || !this.valid()) {
         return;
      }

      this.loading = true;
      int from = first ? 0 : this.offset;
      Spotify.get(this.path + (this.path.contains("?") ? "&" : "?") + "limit=" + this.page + "&offset=" + from, (ok, no) -> {
         this.loading = false;
         if (!(ok instanceof JsonObject o)) {
            this.trouble = no == null ? new No("broken") : no;
            this.retryAt = System.currentTimeMillis() + Math.max(8_000L, this.trouble.number() * 1000L);
            return;
         }

         JsonObject got = this.inside.isEmpty() ? o : Spotify.child(o, this.inside);
         this.trouble = null;
         this.loaded = true;
         this.at = System.currentTimeMillis();
         if (first) {
            this.items.clear();
         }

         int n = 0;
         for (JsonElement e : Spotify.list(got, "items")) {
            n++;
            // Geloeschte und gesperrte Eintraege liefert Spotify leer.
            T t = this.read.apply(e);
            if (t != null && this.items.size() < this.most) {
               this.items.add(t);
            }
         }

         this.offset = from + this.page;
         this.total = (int)Data.number(got, "total", -1L);
         this.more = n > 0 && this.offset < this.most && (this.total >= 0 ? this.offset < this.total : n == this.page);
      });
   }
}
