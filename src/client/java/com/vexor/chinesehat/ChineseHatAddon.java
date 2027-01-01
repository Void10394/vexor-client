package com.vexor.chinesehat;

import net.vexor.client.addon.VexorAddon;
import net.vexor.client.module.ModuleRegistry;

public class ChineseHatAddon extends VexorAddon {
   @Override
   public void onInitialize() {
      ModuleRegistry.add(new ChineseHatModule());
   }

   @Override
   public String getPackage() {
      return "com.vexor.chinesehat";
   }
}
