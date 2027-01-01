package com.vexor.access;

import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleCategory;

/** Eintrag im Mod-Menue, der das Setup wieder oeffnet. */
public final class SetupModule extends ClientModule {
   public SetupModule() {
      super("vexor-setup", "Vexor Setup", "Choose which parts of Vexor you want, pick a theme and manage your Discord connection.", ModuleCategory.CLIENT);
   }

   @Override
   public boolean isAction() {
      return true;
   }

   @Override
   public void onClick() {
      Gate.openSetup();
   }

   @Override
   public boolean persistEnabled() {
      return false;
   }

   @Override
   public boolean inConfigs() {
      return false;
   }
}
