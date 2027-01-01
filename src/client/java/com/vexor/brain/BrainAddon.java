package com.vexor.brain;

import net.vexor.client.addon.VexorAddon;
import net.vexor.client.module.ModuleRegistry;

public final class BrainAddon extends VexorAddon {
   @Override
   public void onInitialize() {
      ModuleRegistry.add(new BrainReportModule());
   }

   @Override
   public String getPackage() {
      return "com.vexor.brain";
   }
}
