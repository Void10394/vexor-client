package com.vexor.access;

import net.vexor.client.addon.VexorAddon;
import net.vexor.client.event.impl.TickEvent;
import net.vexor.client.module.ModuleRegistry;

public final class AccessAddon extends VexorAddon {
   @Override
   public void onInitialize() {
      ModuleRegistry.add(new SetupModule());
      ModuleRegistry.add(new BoostMode());
      TickEvent.TYPE.listen(this, event -> {
         Gate.tick();
         BoostMode.tick();
      });
      Access.start();
   }

   @Override
   public String getPackage() {
      return "com.vexor.access";
   }
}
