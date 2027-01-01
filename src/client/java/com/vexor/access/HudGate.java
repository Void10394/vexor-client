package com.vexor.access;

import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleRegistry;

/** Welche HUD-Teile gehoeren zu einer Funktion, die gerade nicht freigeschaltet ist? Die zeigt der HUD-Editor nicht. */
public final class HudGate {
   private HudGate() {
   }

   public static boolean allowed(String element) {
      String id = element == null ? "" : switch (element) {
         case "spotify" -> "spotify-hud";
         default -> "";
      };
      if (id.isEmpty()) {
         return true;
      }

      for (ClientModule module : ModuleRegistry.all()) {
         if (module.id().equals(id)) {
            return Access.allows(module);
         }
      }

      return false;
   }
}
