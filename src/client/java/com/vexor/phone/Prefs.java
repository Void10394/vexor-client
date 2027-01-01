package com.vexor.phone;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.ui.Look;
import java.util.LinkedHashSet;
import java.util.Set;

/** Einstellungen des Handys als einfache Felder; {@link #apply} liest sie neu, die Setter schreiben sofort zurueck. */
public final class Prefs {
   public static int wallpaper;
   /** Pfad eines eigenen Bildes oder leer; bleibt auf diesem PC. */
   public static String photo = "";
   public static int accent;
   public static boolean dark = true;
   public static float brightness = 0.9F;
   public static float volume = 0.6F;
   public static boolean sounds = true;
   public static boolean quiet;
   public static boolean percent = true;
   public static boolean realBattery;
   public static boolean rightSide;
   public static float size = 0.5F;
   public static boolean setUp;
   /** Farbe des Gehaeuses. */
   public static int body;
   /** Name des Mikrofons; leer = das in Windows eingestellte. */
   public static String mic = "";

   private Prefs() {
   }

   public static void apply() {
      JsonObject s = Data.section(Data.mine, "settings");
      wallpaper = (int)Data.number(s, "wallpaper", 0L);
      accent = (int)Math.max(0L, Math.min(Look.ACCENTS.length - 1, Data.number(s, "accent", 0L)));
      dark = Data.flag(s, "dark", true);
      percent = Data.flag(s, "percent", true);
      quiet = Data.flag(s, "quiet", false);
      setUp = Data.flag(s, "setUp", false);
      body = (int)Data.number(s, "body", 0L);
      JsonObject h = Data.section(Data.here, "settings");
      photo = Data.text(h, "photo", "");
      mic = Data.text(h, "mic", "");
      brightness = limit(Data.decimal(h, "brightness", 0.9F), 0.25F, 1.0F);
      volume = limit(Data.decimal(h, "volume", 0.6F), 0.0F, 1.0F);
      sounds = Data.flag(h, "sounds", true);
      realBattery = Data.flag(h, "realBattery", false);
      rightSide = Data.flag(h, "rightSide", false);
      size = limit(Data.decimal(h, "size", 0.5F), 0.0F, 1.0F);
      Look.dark = dark;
      Look.accent = Look.ACCENTS[accent][0];
      Look.accent2 = Look.ACCENTS[accent][1];
   }

   private static float limit(float v, float low, float high) {
      return Float.isNaN(v) ? high : Math.max(low, Math.min(high, v));
   }

   /** Gehoert zum Konto. */
   public static void set(String key, Object value) {
      Data.put("settings", key, value);
      apply();
   }

   /** Gilt nur auf diesem PC. */
   public static void setHere(String key, Object value) {
      Data.putHere("settings", key, value);
      apply();
   }

   // ------------------------------------------------------------ Apps

   /** Was am Anfang schon auf der Startseite liegt; alles andere holt man sich im App Store. */
   private static final Set<String> FIRST = Set.of("insta", "youtube", "clips", "snap", "music");
   /** Spaeter dazugekommen: liegt bei allen einmal auf der Startseite, auch wenn das Handy schon eingerichtet war. */
   private static final java.util.List<String> LATER = java.util.List.of("upshaft", "brewblade", "nightpost", "golemtoss", "chess", "riftkeep");

   public static Set<String> installed() {
      Set<String> out = new LinkedHashSet<>();
      JsonElement e = Data.section(Data.mine, "settings").get("apps");
      if (e == null) {
         out.addAll(FIRST);
      } else if (e.isJsonArray()) {
         for (JsonElement a : e.getAsJsonArray()) {
            out.add(a.getAsString());
         }
      }

      if (Data.number(Data.section(Data.mine, "settings"), "known", 0L) < 1L) {
         out.addAll(LATER);
      }

      return out;
   }

   public static void install(String app, boolean on) {
      Set<String> all = installed();
      if (on ? all.add(app) : all.remove(app)) {
         JsonArray list = new JsonArray();
         all.forEach(list::add);
         Data.put("settings", "apps", list);
         Data.put("settings", "known", 1);
      }
   }
}
