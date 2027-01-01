package com.vexor.phone;

import com.vexor.brain.UpdateNotice;
import com.vexor.phone.ui.Note;
import com.vexor.phone.ui.Tx;

/** Mitteilungen zu neuen Versionen: das Handy sagt Bescheid und oeffnet auf Wunsch die Website. Geladen wird nichts. */
public final class Updates {
   /** Zu dieser Version gehoert der Text in {@link #news}. */
   private static final int NEWS = 92;
   private static int told;
   private static boolean greeted;

   private Updates() {
   }

   static void tick() {
      if (!Phone.works() || !Prefs.setUp) {
         return;
      }

      if (!greeted) {
         greeted = true;
         greet();
      }

      int ready = UpdateNotice.newerBuild();
      if (ready > told) {
         told = ready;
         Phone.os.notify(
            new Note(
               "settings",
               "update",
               Tx.t("New version available", "Neue Version verfügbar"),
               Tx.t("Version ", "Version ") + ready + Tx.t(": tap to open the website", ": antippen öffnet die Website"),
               null,
               () -> com.vexor.access.Access.open(UpdateNotice.SITE)
            )
         );
      }
   }

   private static void greet() {
      int now = UpdateNotice.localBuild();
      long before = Data.number(Data.section(Data.here, "settings"), "build", 0L);
      if (now <= 0 || now == before) {
         return;
      }

      Data.putHere("settings", "build", now);
      if (now > before) {
         Phone.os.notify(new Note("store", "news", Tx.t("Your phone is up to date", "Dein Handy ist aktualisiert"), news(now), null, null));
      }
   }

   private static String news(int build) {
      return build == NEWS
         ? Tx.t("Clean client: looks, FPS and the phone", "Sauberer Client: Aussehen, FPS und das Handy")
         : Tx.t("Version ", "Version ") + build + Tx.t(" is running.", " läuft jetzt.");
   }

   /** Fuer die Einstellungen: wie es um Updates steht. */
   public static String state() {
      int ready = UpdateNotice.newerBuild();
      return ready > 0 ? Tx.t("New: b", "Neu: b") + ready : UpdateNotice.checked() ? Tx.t("Up to date", "Aktuell") : "–";
   }
}
