package com.vexor.phone;

import com.sun.jna.Function;
import com.sun.jna.Memory;

/**
 * Der Akku des Handys. Er sinkt beim Benutzen und laedt in der Tasche; ganz leer wird er nie, das waere nur laestig.
 * Auf Wunsch zeigt er stattdessen den echten Akku eines Laptops.
 */
public final class Battery {
   private static float level = 100.0F;
   private static boolean real;
   private static boolean charging;
   private static long checked;

   private Battery() {
   }

   static void load() {
      level = Math.max(5.0F, Math.min(100.0F, Data.decimal(Data.section(Data.here, "battery"), "level", 96.0F)));
      long since = System.currentTimeMillis() - Data.number(Data.section(Data.here, "battery"), "at", System.currentTimeMillis());
      level = Math.min(100.0F, level + Math.max(0L, since) / 30_000.0F);
   }

   /** Jede Sekunde. */
   static void second(boolean open, boolean out) {
      long now = System.currentTimeMillis();
      real = false;
      if (Prefs.realBattery) {
         if (now - checked > 20_000L) {
            checked = now;
            readPc();
         }

         if (pc >= 0) {
            real = true;
            level = pc;
            charging = pcCharging;
            return;
         }
      }

      charging = !out && level < 100.0F;
      level = Math.max(4.0F, Math.min(100.0F, level + (open ? -1.0F / 170.0F : out ? -1.0F / 400.0F : 1.0F / 25.0F)));
      if (now / 1000L % 30L == 0L) {
         Data.putHere("battery", "level", Math.round(level * 10.0F) / 10.0F);
         Data.putHere("battery", "at", now);
      }
   }

   private static int pc = -1;
   private static boolean pcCharging;

   private static void readPc() {
      try {
         // SYSTEM_POWER_STATUS: Netzteil, Zustand, Prozent, ... (12 Bytes)
         Memory s = new Memory(12L);
         if (Function.getFunction("kernel32", "GetSystemPowerStatus").invokeInt(new Object[]{s}) != 0) {
            int percent = s.getByte(2L) & 255;
            pc = percent <= 100 ? percent : -1;
            pcCharging = s.getByte(0L) == 1;
         }
      } catch (Throwable e) {
         pc = -1;
      }
   }

   public static int percent() {
      return Math.round(level);
   }

   public static boolean charging() {
      return charging;
   }

   /** true = Wert des PC, false = der eigene Akku des Handys. */
   public static boolean real() {
      return real;
   }
}
