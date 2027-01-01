package net.vexor.client.module.impl.render;

import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleCategory;

public final class CleanFullscreenModule extends ClientModule {
   public static volatile boolean active;

   public CleanFullscreenModule() {
      super("clean-fullscreen", "Clean F11", "No Vexor logo and name on screen while you play in F11 fullscreen.", ModuleCategory.VISUALS);
   }

   @Override
   protected void onEnable() {
      active = true;
   }

   @Override
   protected void onDisable() {
      active = false;
   }
}
