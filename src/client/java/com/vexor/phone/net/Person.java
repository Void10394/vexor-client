package com.vexor.phone.net;

import com.vexor.phone.Me;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.ui.Tx;
import java.util.UUID;

/** Ein anderer Spieler, so wie ihn der Server beschreibt. Zu jeder Kennung gibt es nur eine Person, damit alle dasselbe sehen. */
public final class Person {
   public final long id;
   public String name = "";
   /** Kennung des Minecraft-Kontos fuer den Skin oder null. */
   public UUID minecraft;
   /** Das Minecraft-Konto ist bewiesen, nicht nur behauptet. */
   public boolean proven;
   public boolean staff;
   /** Von mir blockiert; null, solange es nur der Server weiss. */
   public Boolean blocked;
   public boolean on;
   public long seen;

   Person(long id) {
      this.id = id;
   }

   public Tex face() {
      return Me.texture(Me.skin(this.minecraft, this.name));
   }

   /** "online" oder "zuletzt vor 5 Min." */
   public String status() {
      if (this.on) {
         return Tx.t("online", "online");
      }

      if (this.seen <= 0L) {
         return Tx.t("offline", "offline");
      }

      return System.currentTimeMillis() - this.seen < 60_000L
         ? Tx.t("last seen just now", "gerade eben noch online")
         : Tx.t("last seen " + Tx.ago(this.seen) + " ago", "zuletzt online: " + Tx.ago(this.seen));
   }
}
