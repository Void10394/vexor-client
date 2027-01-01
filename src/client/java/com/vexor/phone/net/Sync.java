package com.vexor.phone.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.vexor.phone.Data;
import com.vexor.phone.Prefs;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;

/**
 * Sichert Spielstaende, Notizen, Apps und Aussehen im Konto. Gesendet wird nur, wenn sich etwas geaendert hat und danach zwanzig
 * Sekunden Ruhe war. Haben zwei PCs gleichzeitig weitergespielt, werden beide Staende zusammengefuehrt: es geht nie einer verloren.
 */
final class Sync {
   private static final long QUIET = 20_000L;
   private static final long LATEST = 120_000L;
   private static final String[] GAMES = {"voidway", "skyhop", "orefuse"};
   private static long seen;
   private static long firstAt;
   private static long lastAt;
   private static long pauseUntil;
   private static long scoresAt;
   private static boolean busy;
   private static boolean ready;

   private Sync() {
   }

   // ------------------------------------------------------------ Wem gehoert der Stand?

   /** Jemand hat sich angemeldet. War vorher ein anderes Konto auf diesem Handy, wird dessen Stand zur Seite gelegt. */
   static void adopt(long id) {
      JsonObject a = Cloud.account();
      long owner = Data.number(a, "owner", 0L);
      if (owner != id) {
         if (owner != 0L) {
            Data.park(owner);
            Data.replace(fresh());
         }

         // Was vor dem Anmelden auf diesem Handy entstanden ist, kommt mit ins Konto.
         JsonObject own = Data.unpark(id);
         if (own != null) {
            Data.replace(Merge.both(own, Data.mine, true));
         }

         Prefs.apply();
         Data.here.remove("scores");
      }

      Data.putHere("account", "owner", id);
      Data.putHere("account", "rev", -1L);
      Data.putHere("account", "hash", "");
      ready = false;
      busy = false;
   }

   /**
    * Abgemeldet: der Stand gehoert dem Konto und verschwindet von hier.
    *
    * @param saved alles ist im Konto; sonst bleibt der Rest in einer eigenen Datei liegen, bis sich derselbe Spieler wieder anmeldet
    */
   static void release(boolean saved) {
      long owner = Data.number(Cloud.account(), "owner", 0L);
      if (owner != 0L && !saved && changed(Data.json())) {
         Data.park(owner);
      }

      forget();
   }

   static void forget() {
      Data.replace(fresh());
      Data.here.remove("scores");
      Data.putHere("account", "owner", null);
      Data.putHere("account", "rev", null);
      Data.putHere("account", "hash", null);
      Data.putHere("account", "id", null);
      Data.putHere("account", "name", null);
      Prefs.apply();
      ready = false;
      busy = false;
      firstAt = 0L;
   }

   /** Ein leerer Stand, bei dem nur das Aussehen bleibt, wie es war. */
   private static JsonObject fresh() {
      JsonObject keep = new JsonObject();
      JsonObject old = Data.section(Data.mine, "settings");

      for (String k : new String[]{"wallpaper", "accent", "dark", "percent", "body", "setUp"}) {
         if (old.has(k)) {
            keep.add(k, old.get(k));
         }
      }

      JsonObject out = new JsonObject();
      out.add("settings", keep);
      return out;
   }

   // ------------------------------------------------------------ Abgleich

   private static long rev() {
      return Data.number(Cloud.account(), "rev", -1L);
   }

   private static void keep(long rev, String hash) {
      Data.putHere("account", "rev", rev);
      Data.putHere("account", "hash", hash);
   }

   /** Haben sich hier seit dem letzten Sichern Dinge geaendert? */
   private static boolean changed(String json) {
      return !hash(json).equals(Data.text(Cloud.account(), "hash", ""));
   }

   static void hello(long rev) {
      busy = false;
      ready = false;
      pauseUntil = 0L;
      scoresAt = 0L;
      if (rev == rev()) {
         ready = true;
         touch();
      } else if (rev == 0L) {
         keep(0L, "");
         ready = true;
         touch();
      } else {
         fetch();
      }
   }

   /** Ein anderes Geraet desselben Kontos hat gesichert. */
   static void pushed(long rev) {
      if (ready && !busy && rev > rev()) {
         fetch();
      }
   }

   private static void fetch() {
      busy = true;
      Cloud.ask("state.get", null, (ok, no) -> {
         busy = false;
         if (ok != null) {
            take(ok);
            ready = true;
         } else {
            pauseUntil = System.currentTimeMillis() + 30_000L;
         }
      });
   }

   /** Der Stand des Servers ist neuer als der, den dieses Handy zuletzt gesehen hat. */
   private static void take(JsonElement answer) {
      JsonObject a = answer.getAsJsonObject();
      String text = Data.text(a, "data", "{}");
      JsonObject server = JsonParser.parseString(text).getAsJsonObject();
      String local = Data.json();
      boolean first = rev() < 0L;
      if (!local.equals(text)) {
         Data.replace(!first && !changed(local) ? server : Merge.both(server, JsonParser.parseString(local).getAsJsonObject(), first));
         Prefs.apply();
      }

      keep(Data.number(a, "rev", 0L), hash(text));
      touch();
   }

   private static void touch() {
      seen = Data.revision();
      if (changed(Data.json())) {
         firstAt = lastAt = System.currentTimeMillis();
      } else {
         firstAt = 0L;
      }
   }

   static void tick(long now) {
      if (!ready) {
         if (!busy && now > pauseUntil) {
            fetch();
         }

         return;
      }

      long r = Data.revision();
      if (r != seen) {
         seen = r;
         lastAt = now;
         if (firstAt == 0L) {
            firstAt = now;
         }
      }

      if (firstAt != 0L && !busy && now > pauseUntil && (now - lastAt > QUIET || now - firstAt > LATEST)) {
         save();
      }

      if (now > scoresAt) {
         scoresAt = now + 10_000L;
         scores();
      }
   }

   private static void save() {
      String json = Data.json();
      if (!changed(json)) {
         firstAt = 0L;
         return;
      }

      long at = Data.revision();
      busy = true;
      Cloud.ask("state.put", Cloud.body("rev", Math.max(0L, rev()), "data", json), (ok, no) -> {
         busy = false;
         if (ok != null) {
            keep(Data.number(ok.getAsJsonObject(), "rev", 0L), hash(json));
            if (Data.revision() == at) {
               firstAt = 0L;
            }
         } else if (no.is("older")) {
            take(no.more());
            lastAt = 0L;
         } else if (no.is("big") || no.is("data")) {
            Data.LOG.warn("[Vexor] Handy: der Stand ist zu gross zum Sichern ({} Zeichen)", json.length());
            firstAt = 0L;
         } else {
            pauseUntil = System.currentTimeMillis() + 30_000L;
         }
      });
   }

   /** Beim Beenden oder Abmelden sofort senden, was noch offen ist. @return true, wenn etwas unterwegs ist */
   static boolean last() {
      if (!ready || !changed(Data.json())) {
         return false;
      }

      firstAt = 0L;
      save();
      return true;
   }

   static boolean saved() {
      return ready && !busy && firstAt == 0L;
   }

   private static void scores() {
      for (String game : GAMES) {
         long best = Data.number(Data.section(Data.mine, game), "best", 0L);
         if (best > Data.number(Data.section(Data.here, "scores"), game, 0L)) {
            Cloud.ask("score.put", Cloud.body("game", game, "best", best), (ok, no) -> {
               if (no == null || !no.is("offline") && !no.is("slow")) {
                  Data.putHere("scores", game, best);
               }
            });
         }
      }
   }

   private static String hash(String s) {
      try {
         return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)), 0, 16);
      } catch (NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }
   }

   // ------------------------------------------------------------ Zusammenfuehren

   /** Regeln, nach denen zwei Staende einer werden. Ohne Spiel und Netz pruefbar. */
   static final class Merge {
      private Merge() {
      }

      /**
       * @param serverLeads beim ersten Anmelden auf einem PC gelten Aussehen und Wahl aus dem Konto, sonst die von hier
       */
      static JsonObject both(JsonObject server, JsonObject local, boolean serverLeads) {
         JsonObject lead = serverLeads ? server : local;
         JsonObject other = serverLeads ? local : server;
         JsonObject out = new JsonObject();
         Set<String> names = new HashSet<>(server.keySet());
         names.addAll(local.keySet());

         // Reihenfolge wie beim fuehrenden Stand, damit gleiche Inhalte gleichen Text ergeben.
         for (JsonObject side : new JsonObject[]{lead, other}) {
            for (String k : side.keySet()) {
               if (names.remove(k)) {
                  out.add(k, section(k, lead.get(k), other.get(k)));
               }
            }
         }

         return out;
      }

      private static JsonElement section(String name, JsonElement lead, JsonElement other) {
         if (lead == null || !lead.isJsonObject()) {
            return other == null || lead != null && !other.isJsonObject() ? lead : other;
         }

         if (other == null || !other.isJsonObject()) {
            return lead;
         }

         JsonObject a = lead.getAsJsonObject();
         JsonObject b = other.getAsJsonObject();
         return switch (name) {
            case "settings" -> settings(a, b);
            case "notes" -> notes(a, b);
            case "orefuse" -> orefuse(a, b);
            default -> progress(a, b);
         };
      }

      /** Aussehen: der fuehrende Stand gilt, die Apps beider Seiten bleiben. */
      private static JsonObject settings(JsonObject lead, JsonObject other) {
         JsonObject out = lead.deepCopy();
         for (Map.Entry<String, JsonElement> e : other.entrySet()) {
            if (!out.has(e.getKey())) {
               out.add(e.getKey(), e.getValue());
            } else if (e.getKey().equals("apps") && e.getValue().isJsonArray() && out.get("apps").isJsonArray()) {
               JsonArray apps = out.getAsJsonArray("apps");
               for (JsonElement app : e.getValue().getAsJsonArray()) {
                  if (!apps.contains(app)) {
                     apps.add(app);
                  }
               }
            }
         }

         return out;
      }

      /** Spielstaende: Zahlen sind Rekorde, Stufen und Guthaben, da gilt immer die groessere. */
      private static JsonObject progress(JsonObject lead, JsonObject other) {
         JsonObject out = lead.deepCopy();
         for (Map.Entry<String, JsonElement> e : other.entrySet()) {
            String k = e.getKey();
            JsonElement mine = out.get(k);
            if (mine == null) {
               out.add(k, e.getValue());
            } else if (number(mine) && number(e.getValue())) {
               long a = mine.getAsLong();
               long b = e.getValue().getAsLong();
               if (k.equals("trails")) {
                  // Jedes Bit ist eine gekaufte Spur.
                  out.addProperty(k, a | b);
               } else if (!k.equals("trail") && b > a) {
                  out.add(k, e.getValue());
               }
            }
         }

         return out;
      }

      /** Brett, Punkte und naechster Stein gehoeren zusammen: es bleibt das Spiel, das weiter ist. */
      private static JsonObject orefuse(JsonObject lead, JsonObject other) {
         boolean further = Data.number(other, "score", 0L) > Data.number(lead, "score", 0L);
         JsonObject out = (further ? other : lead).deepCopy();
         for (String k : new String[]{"best", "top", "games"}) {
            long most = Math.max(Data.number(lead, k, 0L), Data.number(other, k, 0L));
            if (most > 0L) {
               out.addProperty(k, most);
            }
         }

         return out;
      }

      /** Notizen: alle von beiden Seiten; bei derselben die zuletzt geaenderte. */
      private static JsonObject notes(JsonObject lead, JsonObject other) {
         java.util.List<JsonObject> all = new java.util.ArrayList<>();
         for (JsonObject side : new JsonObject[]{lead, other}) {
            JsonElement l = side.get("list");
            if (l != null && l.isJsonArray()) {
               for (JsonElement e : l.getAsJsonArray()) {
                  if (e.isJsonObject()) {
                     JsonObject n = e.getAsJsonObject();
                     long id = Data.number(n, "id", 0L);
                     JsonObject twin = all.stream().filter(o -> Data.number(o, "id", 0L) == id).findFirst().orElse(null);
                     if (twin == null) {
                        all.add(n);
                     } else if (Data.number(n, "at", 0L) > Data.number(twin, "at", 0L)) {
                        all.set(all.indexOf(twin), n);
                     }
                  }
               }
            }
         }

         all.sort((a, b) -> Long.compare(Data.number(b, "at", 0L), Data.number(a, "at", 0L)));
         JsonArray list = new JsonArray();
         all.stream().limit(40L).forEach(list::add);
         JsonObject out = lead.deepCopy();
         out.add("list", list);
         return out;
      }

      private static boolean number(JsonElement e) {
         return e.isJsonPrimitive() && ((JsonPrimitive)e).isNumber();
      }
   }
}
