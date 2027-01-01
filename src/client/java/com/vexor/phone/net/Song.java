package com.vexor.phone.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.Data;

/**
 * Ein Lied oder eine Folge eines Podcasts, so wie Spotify es beschreibt.
 *
 * @param uri leer, wenn nur das Programm auf dem PC davon erzaehlt
 * @param small Adresse eines kleinen Titelbilds, {@code big} die eines grossen
 * @param local eine Datei des Spielers, die Spotify nur in seinem eigenen Programm abspielt
 */
public record Song(
   String uri, String title, String artist, String album, String albumId, String small, String big, String link, long ms, boolean explicit, boolean episode, boolean local, boolean playable
) {
   /** @param in das Album, aus dessen Liste das Lied stammt: dort fehlen Album und Bild */
   static Song read(JsonElement e, Disc in) {
      if (!(e instanceof JsonObject o)) {
         return null;
      }

      String title = Data.text(o, "name", "");
      if (title.isEmpty()) {
         return null;
      }

      boolean episode = Data.text(o, "type", "track").equals("episode");
      JsonObject album = Spotify.child(o, episode ? "show" : "album");
      JsonArray images = Spotify.list(o, "images");
      if (images.isEmpty()) {
         images = Spotify.list(album, "images");
      }

      String artist = episode ? Data.text(album, "name", "") : names(o);
      boolean local = Data.flag(o, "is_local", false);
      return new Song(
         Data.text(o, "uri", ""),
         title,
         artist.isEmpty() && in != null ? in.by() : artist,
         album == null ? in == null ? "" : in.name() : Data.text(album, "name", ""),
         album == null || episode ? in == null ? "" : in.id() : Data.text(album, "id", ""),
         images.isEmpty() && in != null ? in.small() : picture(images, 128),
         images.isEmpty() && in != null ? in.big() : picture(images, 600),
         Data.text(Spotify.child(o, "external_urls"), "spotify", ""),
         Data.number(o, "duration_ms", 0L),
         Data.flag(o, "explicit", false),
         episode,
         local,
         !local && Data.flag(o, "is_playable", true)
      );
   }

   /** Was nur das Programm auf diesem PC weiss. */
   static Song here(String title, String artist, String album, long ms) {
      return new Song("", title, artist, album, "", "", "", "", ms, false, false, false, true);
   }

   static String names(JsonObject o) {
      StringBuilder b = new StringBuilder();
      for (JsonElement a : Spotify.list(o, "artists")) {
         String n = a instanceof JsonObject x ? Data.text(x, "name", "") : "";
         if (!n.isEmpty()) {
            b.append(b.isEmpty() ? "" : ", ").append(n);
         }
      }

      return b.toString();
   }

   /** Das kleinste Bild, das mindestens so gross ist wie gewuenscht, sonst das groesste. */
   static String picture(JsonArray images, long want) {
      String best = "";
      long size = 0L;
      for (JsonElement e : images) {
         if (e instanceof JsonObject o) {
            // Selbst gewaehlte Bilder von Playlists nennen keine Groesse.
            long w = Data.number(o, "width", want);
            boolean better = best.isEmpty() || (size < want ? w > size : w >= want && w < size);
            if (better) {
               best = Data.text(o, "url", "");
               size = w;
            }
         }
      }

      return best;
   }
}
