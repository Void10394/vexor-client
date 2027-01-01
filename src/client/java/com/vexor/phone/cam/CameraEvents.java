package com.vexor.phone.cam;

/** Was das Objektiv den Apps meldet, ohne sie zu kennen. */
public final class CameraEvents {
   private static boolean leftSelfie;

   private CameraEvents() {
   }

   static void leftSelfie() {
      leftSelfie = true;
   }

   /** Hat der Spieler die Selfie-Ansicht mit der Taste des Spiels verlassen? Wird einmal gemeldet. */
   public static boolean takeLeftSelfie() {
      boolean was = leftSelfie;
      leftSelfie = false;
      return was;
   }
}
