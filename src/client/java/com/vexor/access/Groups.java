package com.vexor.access;

import java.util.HashMap;
import java.util.Map;
import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleCategory;

/** Welche Funktion gehoert zu welchem Bereich? Was hier oder im Menue nicht vorgesehen ist, bleibt aus. */
public enum Groups {
   CORE, STANDARD, FPS, VISUALS, UNKNOWN;

   private static final Map<String, Groups> BY_ID = new HashMap<>();

   static {
      put(CORE, "ai-reports", "discord-presence", "vexor-setup");
      put(FPS, "performance", "fps-overview", "boost-mode");
      put(STANDARD, "hud", "hotkeys", "waypoints", "low-health-warning", "weather-notifier", "coord-snapper",
         "auto-reconnect", "name-protect", "chat-macro", "clean-fullscreen");
      put(VISUALS, "fullbright", "no-render", "time-changer", "skin-change", "slow-swing", "spotify-hud", "chinese-hat", "pharaoh-headdress");
   }

   private static void put(Groups group, String... ids) {
      for (String id : ids) {
         BY_ID.put(id, group);
      }
   }

   public static Groups of(ClientModule module) {
      Groups known = BY_ID.get(module.id());
      if (known != null) {
         return known;
      }

      return module.category() == ModuleCategory.VISUALS ? VISUALS : UNKNOWN;
   }
}
