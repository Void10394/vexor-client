package com.vexor.phone.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Me;
import com.vexor.phone.ui.Tx;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

/**
 * Personen, die man vielleicht kennt: Vexor-Spieler, die gerade auf demselben Minecraft-Server sind, und Freunde von Freunden.
 * Gefragt wird nur, solange jemand die Liste ansieht.
 */
public final class Near {
   public record Hint(Person who, boolean here, int common) {
      public String line() {
         if (this.common > 0) {
            String s = this.common == 1 ? Tx.t("1 mutual friend", "1 gemeinsamer Freund") : Tx.t(this.common + " mutual friends", this.common + " gemeinsame Freunde");
            return this.here ? Tx.t("On your server · ", "Auf deinem Server · ") + s : s;
         }

         return Tx.t("Plays on your server", "Spielt auf deinem Server");
      }
   }

   private static final long AGAIN = 60_000L;
   private static List<Hint> hints = List.of();
   private static long owner;
   private static long askAt;
   private static int place;
   private static int circle;
   private static boolean busy;
   private static final List<String> names = new ArrayList<>();

   private Near() {
   }

   /** Wer hier stehen soll; fragt von selbst nach, wenn die Liste alt ist. */
   public static List<Hint> list() {
      long now = System.currentTimeMillis();
      if (owner != Social.me.id) {
         owner = Social.me.id;
         hints = List.of();
         askAt = 0L;
      }

      Minecraft mc = Minecraft.getInstance();
      int here = mc.getConnection() == null ? 0 : System.identityHashCode(mc.getConnection());
      if (here != place) {
         place = here;
         askAt = Math.min(askAt, now + 2_000L);
      }

      if (circle != Social.friends.size()) {
         circle = Social.friends.size();
         askAt = Math.min(askAt, now + 1_000L);
      }

      if (!busy && now >= askAt && Cloud.online() && Social.known) {
         askAt = now + AGAIN;
         ask();
      }

      List<Hint> out = new ArrayList<>();
      for (Hint h : hints) {
         if (!Social.friend(h.who) && !Social.asks.contains(h.who) && !Boolean.TRUE.equals(h.who.blocked) && !hidden(h.who)) {
            out.add(h);
         }
      }

      return out;
   }

   private static boolean hidden(Person p) {
      return Data.flag(Data.section(Data.mine, "near"), Long.toString(p.id), false);
   }

   /** Diesen Vorschlag nicht mehr zeigen. */
   public static void hide(Person p) {
      Data.put("near", Long.toString(p.id), true);
   }

   private static void ask() {
      Minecraft mc = Minecraft.getInstance();
      JsonArray ids = new JsonArray();
      names.clear();
      Map<String, UUID> here = new LinkedHashMap<>();
      if (mc.getConnection() != null) {
         for (PlayerInfo i : mc.getConnection().getOnlinePlayers()) {
            UUID u = i.getProfile().id();
            if (!u.equals(Me.uuid()) && ids.size() < 80) {
               ids.add(u.toString());
               here.put(i.getProfile().name(), u);
            }
         }
      }

      JsonObject q = new JsonObject();
      q.add("mc", ids);
      busy = true;
      Cloud.ask("who.near", q, (ok, no) -> {
         busy = false;
         if (ok != null) {
            List<Hint> out = new ArrayList<>();
            for (JsonElement e : Cloud.list(ok)) {
               Person p = Social.person(e);
               if (p != null) {
                  out.add(new Hint(p, Data.number(e.getAsJsonObject(), "near", 0L) == 1L, (int)Data.number(e.getAsJsonObject(), "common", 0L)));
               }
            }

            hints = out;
         } else if (no.is("op")) {
            // Der Server kennt die Frage noch nicht: dann die Spieler hier einzeln nach Namen suchen.
            one(new ArrayList<>(here.entrySet()), 0, new ArrayList<>());
         }
      });
   }

   private static void one(List<Map.Entry<String, UUID>> all, int i, List<Hint> out) {
      if (i >= Math.min(all.size(), 12) || !Cloud.online()) {
         hints = List.copyOf(out);
         askAt = System.currentTimeMillis() + AGAIN * 3L;
         return;
      }

      busy = true;
      Social.search(all.get(i).getKey(), found -> {
         busy = false;
         for (Person p : found.keySet()) {
            if (p.proven && all.get(i).getValue().equals(p.minecraft) && found.get(p).equals("none")) {
               out.add(new Hint(p, true, 0));
            }
         }

         one(all, i + 1, out);
      });
   }
}
