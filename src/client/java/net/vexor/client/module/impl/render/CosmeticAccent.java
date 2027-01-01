package net.vexor.client.module.impl.render;

import net.vexor.client.config.ThemeStore;
import net.vexor.client.gui.ThemeTint;
import net.vexor.client.module.ModuleRegistry;
import net.vexor.client.module.impl.client.HudModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class CosmeticAccent {
   private CosmeticAccent() {
   }

   static int argb() {
      HudModule hud = ModuleRegistry.get(HudModule.class);
      int argb = hud != null && hud.customAccent() ? hud.accentArgb() : ThemeStore.get().accent.argb();
      return ThemeTint.accent(argb) | 0xFF000000;
   }
}
