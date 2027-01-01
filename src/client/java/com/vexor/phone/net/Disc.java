package com.vexor.phone.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.Data;

/**
 * Eine Playlist oder ein Album.
 *
 * @param count Zahl der Lieder, -1 = Spotify nennt sie nicht
 * @param open gibt Spotify die Lieder heraus? Bei fremden Playlists tut es das nicht
 */
public record Disc(boolean list, String id, String uri, String name, String by, String small, String big, String link, int count, boolean open) {
   static Disc playlist(JsonElement e) {
      if (!(e instanceof JsonObject o) || Data.text(o, "id", "").isEmpty()) {
         return null;
      }

      JsonObject owner = Spotify.child(o, "owner");
      // Frueher hiess das Feld tracks, seit 2026 items.
      JsonObject songs = Spotify.child(o, "items") == null ? Spotify.child(o, "tracks") : Spotify.child(o, "items");
      return make(
         true,
         o,
         Data.text(owner, "display_name", ""),
         (int)Data.number(songs, "total", -1L),
         Data.text(owner, "id", "?").equals(Spotify.id()) || Data.flag(o, "collaborative", false)
      );
   }

   static Disc album(JsonElement e) {
      return e instanceof JsonObject o && !Data.text(o, "id", "").isEmpty() ? make(false, o, Song.names(o), (int)Data.number(o, "total_tracks", -1L), true) : null;
   }

   private static Disc make(boolean list, JsonObject o, String by, int count, boolean open) {
      JsonArray images = Spotify.list(o, "images");
      return new Disc(
         list,
         Data.text(o, "id", ""),
         Data.text(o, "uri", ""),
         Data.text(o, "name", ""),
         by,
         Song.picture(images, 128L),
         Song.picture(images, 600L),
         Data.text(Spotify.child(o, "external_urls"), "spotify", ""),
         count,
         open
      );
   }
}
