package com.vexor.fpsoverview;

import net.vexor.client.addon.VexorAddon;
import net.vexor.client.module.ModuleRegistry;

public class FpsOverviewAddon extends VexorAddon {
   @Override
   public void onInitialize() {
      ModuleRegistry.add(new FpsOverviewModule());
   }

   @Override
   public String getPackage() {
      return "com.vexor.fpsoverview";
   }
}
