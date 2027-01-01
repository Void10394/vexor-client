package com.vexor.compat;

import java.nio.file.Files;
import java.nio.file.Path;

public final class Q {
   /** Fest pro Spielstart: ohne config\fpsextra-debug.txt fallen alle Diagnose-Zweige komplett weg. */
   public static final boolean DEBUG = check();

   private Q() {
   }

   private static boolean check() {
      try {
         return Files.exists(Path.of("config", "fpsextra-debug.txt"));
      } catch (Throwable e) {
         return false;
      }
   }

   public static void p(String text) {
      if (DEBUG) {
         System.err.println(text);
      }
   }
}
