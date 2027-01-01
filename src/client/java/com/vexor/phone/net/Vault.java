package com.vexor.phone.net;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Crypt32Util;
import com.vexor.phone.Data;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Bewahrt Zugaenge auf diesem PC auf. Windows verschluesselt sie fuer das angemeldete Windows-Konto: kopiert jemand die Datei
 * auf einen anderen PC, kann er damit nichts anfangen. Passwoerter stehen hier nie.
 */
public final class Vault {
   private static final byte[] LABEL = "Vexor Phone".getBytes(StandardCharsets.UTF_8);
   private static final int NO_WINDOW = 1;

   private Vault() {
   }

   public static String lock(String secret) {
      byte[] plain = secret.getBytes(StandardCharsets.UTF_8);

      try {
         if (Platform.isWindows()) {
            return "win:" + Base64.getEncoder().encodeToString(Crypt32Util.cryptProtectData(plain, LABEL, NO_WINDOW, "Vexor Phone", null));
         }
      } catch (Throwable e) {
         Data.LOG.warn("[Vexor] Handy: Windows verschluesselt den Zugang nicht: {}", e.toString());
      }

      return "raw:" + Base64.getEncoder().encodeToString(plain);
   }

   /** @return null, wenn sich der Zugang auf diesem PC nicht oeffnen laesst */
   public static String unlock(String locked) {
      if (locked == null || locked.length() < 5) {
         return null;
      }

      try {
         byte[] data = Base64.getDecoder().decode(locked.substring(4));
         return new String(locked.startsWith("win:") ? Crypt32Util.cryptUnprotectData(data, LABEL, NO_WINDOW, null) : data, StandardCharsets.UTF_8);
      } catch (Throwable e) {
         Data.LOG.warn("[Vexor] Handy: gespeicherter Zugang passt nicht zu diesem PC: {}", e.toString());
         return null;
      }
   }
}
