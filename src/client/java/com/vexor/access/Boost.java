package com.vexor.access;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Locale;
import java.util.function.Function;
import net.vexor.client.module.ModuleRegistry;
import net.vexor.client.module.impl.client.PerformanceModule;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

/**
 * FPS BOOST: schaltet das Performance-Modul ein und stellt teure Minecraft-Einstellungen sparsamer. Die alten Werte werden gemerkt und beim
 * Ausschalten zurueckgesetzt, aber nur dort, wo der Spieler seitdem nichts selbst geaendert hat. Auf Notebooks mit eingebauter
 * Grafik geht der Boost weiter (Sichtweite, Wolken, Partikel).
 */
public final class Boost {
   private Boost() {
   }

   /** Rechnet die Grafik im Prozessor mit (typisch fuer Notebooks)? */
   public static boolean integratedGraphics() {
      try {
         String n = RenderSystem.getDevice().getDeviceInfo().name().toLowerCase(Locale.ROOT);
         if (n.contains("nvidia") || n.contains("geforce") || n.contains(" rx ") || n.contains("arc(tm) a") || n.contains("arc(tm) b") || n.contains("radeon pro w")) {
            return false;
         }

         return n.contains("intel") || n.contains("uhd") || n.contains("iris") || n.contains("vega") || n.contains("radeon") && n.contains("graphics")
            || n.contains("radeon") && n.matches(".*\\b[678]\\d0m\\b.*") || n.contains("adreno") || n.contains("apple");
      } catch (Throwable unknown) {
         return false;
      }
   }

   static void set(boolean on) {
      if (on) {
         apply();
      } else {
         restore();
      }
   }

   private static void apply() {
      Setup s = Setup.get();
      Options o = Minecraft.getInstance().options;
      if (o == null) {
         return;
      }

      if (Setup.bool(s.vanilla, "applied", false)) {
         freeLimit(s, o);
         return;
      }

      PerformanceModule module = ModuleRegistry.get(PerformanceModule.class);
      if (module != null && !module.isEnabled()) {
         module.setEnabled(true);
      }

      boolean weak = integratedGraphics();
      if (module != null) {
         module.enableCrowdMode(weak);
      }

      JsonObject saved = new JsonObject();
      saved.addProperty("applied", true);
      change(saved, "vsync", o.enableVsync(), false);
      change(saved, "limit", o.framerateLimit(), unlimited(o.framerateLimit()));
      change(saved, "shadows", o.entityShadows(), false);
      change(saved, "transparency", o.improvedTransparency(), false);
      change(saved, "clouds", o.cloudStatus(), weak ? CloudStatus.OFF : o.cloudStatus().get() == CloudStatus.OFF ? CloudStatus.OFF : CloudStatus.FAST);
      change(saved, "biome", o.biomeBlendRadius(), Math.min(o.biomeBlendRadius().get(), weak ? 0 : 2));
      if (weak) {
         change(saved, "distance", o.renderDistance(), Math.min(o.renderDistance().get(), 8));
         change(saved, "simulation", o.simulationDistance(), Math.min(o.simulationDistance().get(), 6));
         change(saved, "entities", o.entityDistanceScaling(), Math.min(o.entityDistanceScaling().get(), 0.75));
         change(saved, "particles", o.particles(), o.particles().get() == ParticleStatus.ALL ? ParticleStatus.DECREASED : o.particles().get());
      }

      s.vanilla = saved;
      s.save();
      o.save();
      Access.LOG.info("[Vexor] FPS Boost an{}", weak ? " (Notebook-Modus)" : "");
   }

   /** "Unbegrenzt" ist in Minecraft 260, mit Polydium aber 1500; dort waere 260 eine echte Bremse. Also den hoechsten Wert des Reglers nehmen. */
   static int unlimited(OptionInstance<Integer> limit) {
      if (limit.values() instanceof OptionInstance.SliderableValueSet<Integer> slider) {
         return Math.max(260, slider.fromSliderValue(1.0));
      }

      return Math.max(260, limit.get());
   }

   /** Fruehere Fassungen haben immer 260 gesetzt: das loesen, solange der Spieler den Wert nicht selbst geaendert hat. */
   private static void freeLimit(Setup s, Options o) {
      int top = unlimited(o.framerateLimit());
      if (top > 260 && o.framerateLimit().get() == 260 && s.vanilla.get("limit") instanceof JsonObject entry && "260".equals(entry.get("set").getAsString())) {
         o.framerateLimit().set(top);
         entry.addProperty("set", text(o.framerateLimit().get()));
         s.save();
         o.save();
         Access.LOG.info("[Vexor] FPS-Limit geloest: {}", o.framerateLimit().get());
      }
   }

   private static void restore() {
      Setup s = Setup.get();
      Options o = Minecraft.getInstance().options;
      JsonObject saved = s.vanilla;
      if (o == null || !Setup.bool(saved, "applied", false)) {
         return;
      }

      back(saved, "vsync", o.enableVsync(), Boolean::valueOf);
      back(saved, "limit", o.framerateLimit(), Integer::valueOf);
      back(saved, "shadows", o.entityShadows(), Boolean::valueOf);
      back(saved, "transparency", o.improvedTransparency(), Boolean::valueOf);
      back(saved, "clouds", o.cloudStatus(), CloudStatus::valueOf);
      back(saved, "biome", o.biomeBlendRadius(), Integer::valueOf);
      back(saved, "distance", o.renderDistance(), Integer::valueOf);
      back(saved, "simulation", o.simulationDistance(), Integer::valueOf);
      back(saved, "entities", o.entityDistanceScaling(), Double::valueOf);
      back(saved, "particles", o.particles(), ParticleStatus::valueOf);
      s.vanilla = new JsonObject();
      s.save();
      o.save();
   }

   static <T> void change(JsonObject saved, String name, OptionInstance<T> option, T target) {
      T now = option.get();
      if (!now.equals(target)) {
         option.set(target);
         JsonObject entry = new JsonObject();
         entry.addProperty("was", text(now));
         entry.addProperty("set", text(option.get()));
         saved.add(name, entry);
      }
   }

   static <T> void back(JsonObject saved, String name, OptionInstance<T> option, Function<String, T> parse) {
      if (saved.get(name) instanceof JsonObject entry && text(option.get()).equals(entry.get("set").getAsString())) {
         try {
            option.set(parse.apply(entry.get("was").getAsString()));
         } catch (RuntimeException unknownValue) {
            // Wert gibt es nicht mehr: so lassen
         }
      }
   }

   private static String text(Object value) {
      return value instanceof Enum<?> e ? e.name() : String.valueOf(value);
   }
}
