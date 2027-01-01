package com.vexor.access;

import java.util.List;
import net.vexor.client.config.ThemeStore;

/** Farbwelten fuer die Vexor-Menues (VIP+). Gleiche Namen wie auf der Website und im Backend. */
public record Themes(String id, String name, int accent, int second, int panel, int card) {
   public static final List<Themes> ALL = List.of(
      new Themes("vexor", "VEXOR", 0xFF7B5CF6, 0xFF5865F2, 0xFF101525, 0xFF0B0E19),
      new Themes("violet", "Violet", 0xFFA855F7, 0xFFE879F9, 0xFF17101F, 0xFF110B18),
      new Themes("gold", "Royal Gold", 0xFFD4AF5A, 0xFF8B5CF6, 0xFF17140D, 0xFF100E09),
      new Themes("emerald", "Emerald", 0xFF10B981, 0xFF22D3EE, 0xFF0D1917, 0xFF091211),
      new Themes("crimson", "Crimson", 0xFFEF4461, 0xFFF97316, 0xFF1A0F14, 0xFF120A0E),
      new Themes("ice", "Ice", 0xFF38BDF8, 0xFF93C5FD, 0xFF0D1620, 0xFF091018)
   );

   public static Themes of(String id) {
      for (Themes t : ALL) {
         if (t.id.equals(id)) {
            return t;
         }
      }

      return ALL.get(0);
   }

   /** Das Farbschema, das gerade gilt. Ohne VIP+ immer das normale. */
   public static Themes current() {
      return Access.vip() ? of(Setup.get().theme) : ALL.get(0);
   }

   public void apply() {
      ThemeStore store = ThemeStore.get();
      store.applyPreset(new ThemeStore.Preset(this.name, this.accent, this.panel, this.card));
      store.save();
   }
}
