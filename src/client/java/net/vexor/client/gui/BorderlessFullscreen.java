package net.vexor.client.gui;

import com.mojang.blaze3d.platform.Window;
import com.vexor.compat.Compat;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;

@Environment(EnvType.CLIENT)
public final class BorderlessFullscreen {
   private BorderlessFullscreen() {
   }

   public static boolean wanted() {
      return false;
   }

   public static void tick() {
      Window window = Minecraft.getInstance().getWindow();
      if (Compat.isFullscreen(window)) {
         BorderlessFullscreen.Switchable switchable = (BorderlessFullscreen.Switchable)(Object)window;
         if (wanted() != switchable.vexor$isBorderless()) {
            switchable.vexor$reapplyMode();
         }
      }
   }

   @Environment(EnvType.CLIENT)
   public interface Switchable {
      boolean vexor$isBorderless();

      void vexor$reapplyMode();
   }
}
