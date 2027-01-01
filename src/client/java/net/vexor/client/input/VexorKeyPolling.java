package net.vexor.client.input;

import com.mojang.blaze3d.platform.Window;
import com.vexor.compat.Compat;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class VexorKeyPolling {
   private VexorKeyPolling() {
   }

   public static boolean isKeyDown(Window window, int key) {
      return Compat.isKeyDown(window, key);
   }
}
