package com.vexor.phone.ui;

import com.vexor.phone.gfx.Canvas;

/** Farben des Handys. Dunkel ist der Normalfall; die Akzentfarbe waehlt der Spieler. */
public final class Look {
   public static final int WHITE = 0xFFFFFFFF;
   public static final int GREEN = 0xFF30C45C;
   public static final int RED = 0xFFF0433A;
   public static final int YELLOW = 0xFFFBBF24;
   public static final int BLUE = 0xFF2383F5;
   public static final int[][] ACCENTS = {
      {0xFF2383F5, 0xFF2383F5}, {0xFF8E6CF0, 0xFF8E6CF0}, {0xFF17A896, 0xFF17A896}, {0xFF36B6E8, 0xFF36B6E8}, {0xFFF58A1F, 0xFFF58A1F}, {0xFFE8475C, 0xFFE8475C}
   };
   public static boolean dark = true;
   public static int accent = ACCENTS[0][0];
   public static int accent2 = ACCENTS[0][1];

   private Look() {
   }

   public static int bg() {
      return dark ? 0xFF000000 : 0xFFF2F2F5;
   }

   public static int card() {
      return dark ? 0xFF1A1A1C : 0xFFFFFFFF;
   }

   public static int raised() {
      return dark ? 0xFF29292C : 0xFFE4E4E8;
   }

   public static int line() {
      return dark ? 0x1FFFFFFF : 0x1A000000;
   }

   public static int text() {
      return dark ? 0xFFF5F5F7 : 0xFF111113;
   }

   public static int sub() {
      return dark ? 0xFF9C9CA3 : 0xFF6B6B72;
   }

   public static int faint() {
      return dark ? 0xFF6B6B72 : 0xFF9D9DA5;
   }

   /** Schrift auf Akzentflaechen. */
   public static int onAccent() {
      return luminance(accent) > 0.62F ? 0xFF0B0D16 : WHITE;
   }

   public static float luminance(int c) {
      return ((c >> 16 & 255) * 0.299F + (c >> 8 & 255) * 0.587F + (c & 255) * 0.114F) / 255.0F;
   }

   public static int alpha(int color, float a) {
      return Canvas.fade(color, a);
   }
}
