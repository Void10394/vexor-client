package net.vexor.client.util;

import net.vexor.client.module.impl.render.CleanFullscreenModule;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;

/**
 * Window title. Clean F11: while the module is on, the title is empty (no "Minecraft 26.3", no "Vexor Client"),
 * in fullscreen and in windowed mode alike.
 * 26.3 port: the window is SDL now, so GLFW.glfwSetWindowTitle on its handle did nothing; Window.setTitle is used, and
 * the state is checked every tick (not only while the HUD logo is drawn).
 */
public final class PlainTitle {
   private static int last = -1;

   private PlainTitle() {
   }

   public static boolean clean() {
      return CleanFullscreenModule.active;
   }

   public static String title(String version) {
      return clean() ? "" : "Minecraft " + version + " - Vexor Client";
   }

   /** Called every client tick (MixinMinecraft) and by the HUD. */
   public static void refresh() {
      int clean = clean() ? 1 : 0;
      if (clean != last) {
         last = clean;

         try {
            Minecraft.getInstance().getWindow().setTitle(title(SharedConstants.getCurrentVersion().name()));
         } catch (Throwable t) {
            last = -1;
         }
      }
   }

   public static boolean hideLogo(boolean logo) {
      refresh();
      return logo && last != 1;
   }
}
