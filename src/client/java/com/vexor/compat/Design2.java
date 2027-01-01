package com.vexor.compat;

import java.lang.reflect.Field;
import net.vexor.client.config.ThemeStore;
import net.vexor.client.gui.GuiPalette;
import net.vexor.client.module.setting.ColorSetting;

/** Ersetzt den alten Standard-Akzent durch das Violett von Design 2.0. Eigene Farben bleiben. */
public final class Design2 {
   private static final int OLD_DEFAULT = -13338378;
   private static final int NEW_ACCENT = -7643914;
   private static final int NEW_ACCENT_HOVER = -5138436;

   private Design2() {
   }

   /** Laeuft bei jedem Neuaufbau der Oberflaeche; im Normalfall bleibt es bei einem Farbvergleich. */
   public static void apply() {
      ColorSetting accent = ThemeStore.get().accent;
      if ((accent.argb() | 0xFF000000) != OLD_DEFAULT) {
         return;
      }

      accent.setArgb(NEW_ACCENT);

      try {
         set("accent", GuiPalette.abgr(NEW_ACCENT));
         set("accentHover", GuiPalette.abgr(NEW_ACCENT_HOVER));
      } catch (ReflectiveOperationException e) {
         Q.p("[Vexor 26.3] Design 2.0 Fehler: " + e);
      }
   }

   private static void set(String name, int value) throws ReflectiveOperationException {
      Field field = GuiPalette.class.getDeclaredField(name);
      field.setAccessible(true);
      field.setInt(null, value);
   }
}
