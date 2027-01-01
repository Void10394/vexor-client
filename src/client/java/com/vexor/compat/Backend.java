package com.vexor.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Locale;

/**
 * Erkennt das aktive Render-Backend (OpenGL oder Vulkan).
 * Das Ergebnis wird gecacht, sobald das GPU-Device existiert.
 */
public final class Backend {
   /** Notschalter: mit -Dvexor.oldgl=true zeichnet die Oberflaeche unter OpenGL wieder direkt in den Bildschirmpuffer. */
   private static final boolean OLD_GL = Boolean.getBoolean("vexor.oldgl");
   private static volatile int state;

   private Backend() {
   }

   /** true, wenn die Oberflaeche ueber die Grafik-API des Spiels laeuft: unter Vulkan immer, unter OpenGL als Standard. */
   public static boolean device() {
      return !OLD_GL || vulkan();
   }

   public static boolean vulkan() {
      int s = state;
      if (s == 0) {
         try {
            String name = RenderSystem.getDevice().getDeviceInfo().backendName();
            if (name == null) {
               return false;
            }

            s = name.toLowerCase(Locale.ROOT).contains("vulkan") ? 2 : 1;
            state = s;
         } catch (Throwable var2) {
            return false;
         }
      }

      return s == 2;
   }
}
