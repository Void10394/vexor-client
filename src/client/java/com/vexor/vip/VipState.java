package com.vexor.vip;

import java.util.UUID;
import net.minecraft.client.Minecraft;

/** Name und Kennung des angemeldeten Minecraft-Kontos. Ob jemand VIP+ ist, entscheidet nur noch com.vexor.access.Access. */
public final class VipState {
   private VipState() {
   }

   public static String sessionName() {
      try {
         return Minecraft.getInstance().getUser().getName();
      } catch (Throwable notReady) {
         return "";
      }
   }

   public static String sessionUuid() {
      try {
         UUID id = Minecraft.getInstance().getUser().getProfileId();
         return id == null ? "" : id.toString().replace("-", "").toLowerCase();
      } catch (Throwable notReady) {
         return "";
      }
   }
}