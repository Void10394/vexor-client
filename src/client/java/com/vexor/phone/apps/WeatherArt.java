package com.vexor.phone.apps;

import com.vexor.phone.apps.Weather.Kind;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.ui.Ui;

/** Malt Himmel, Mond und kleine Wetterzeichen. */
final class WeatherArt {
   /** Himmel im Lauf des Tages: Tick, Farbe oben, Farbe unten, Helligkeit in Hundertsteln. */
   private static final int[][] SKY = {
      {0, 0xFF3F74C9, 0xFFF9BE8B, 75}, {1200, 0xFF2F7EE0, 0xFF93CBFF, 100}, {10800, 0xFF2F7EE0, 0xFF86C3FB, 100}, {12000, 0xFF3C66BE, 0xFFF0AC76, 78},
      {12900, 0xFF2B3578, 0xFFDD745B, 42}, {13800, 0xFF131B48, 0xFF50407A, 14}, {15000, 0xFF0A1030, 0xFF28325F, 0}, {21600, 0xFF0A1030, 0xFF28325F, 0},
      {22700, 0xFF1C2760, 0xFF7C5485, 20}, {23400, 0xFF35509F, 0xFFEC966A, 50}, {24000, 0xFF3F74C9, 0xFFF9BE8B, 75}
   };
   private static final int MOON = 0xFFF4F0DD;
   private static final int MOON_DARK = 0xFF343C5E;

   private WeatherArt() {
   }

   // ------------------------------------------------------------ Himmel

   /** Der Himmel ueber dem Spieler, bewegt. Klein, als Karte, bleiben Sonne und Mond weg: dort steht schon ein Zeichen. */
   static void sky(Ui ui, Weather w, float x, float y, float width, float height, float r, boolean full) {
      Canvas c = ui.c;
      int i = 1;
      while (w.tick > SKY[i][0]) {
         i++;
      }

      int[] a = SKY[i - 1];
      int[] b = SKY[i];
      float t = (w.tick - a[0]) / (float)(b[0] - a[0]);
      int top = Canvas.mix(a[1], b[1], t);
      int low = Canvas.mix(a[2], b[2], t);
      float light = (a[3] + (b[3] - a[3]) * t) / 100.0F;
      if (w.kind == Kind.NETHER) {
         top = 0xFF260505;
         low = 0xFF9A3414;
         light = 0.0F;
      } else if (w.kind == Kind.VOID) {
         top = 0xFF0A0612;
         low = 0xFF33214A;
         light = 0.0F;
      } else {
         boolean snow = w.kind == Kind.SNOW;
         top = Canvas.mix(top, Canvas.mix(0xFF0D1119, snow ? 0xFF6F8099 : 0xFF52627A, light), w.wet * 0.9F);
         low = Canvas.mix(low, Canvas.mix(0xFF283041, snow ? 0xFFA9B8CC : 0xFF8494A9, light), w.wet * 0.9F);
         top = Canvas.mix(top, 0xFF10141F, w.storm * 0.5F);
         low = Canvas.mix(low, 0xFF222A3A, w.storm * 0.4F);
      }

      c.vertical(x, y, width, height, r, top, low);
      c.push();
      c.clip(x, y, width, height);
      if (w.kind == Kind.NETHER) {
         embers(ui, x, y, width, height);
      } else {
         float stars = (1.0F - light * 1.7F) * (1.0F - w.wet);
         if (stars > 0.02F) {
            stars(ui, x, y, width, height, Math.min(1.0F, stars) * (w.kind == Kind.VOID ? 0.6F : 1.0F));
         }

         if (w.sky) {
            if (full) {
               lamp(ui, w, light);
            }

            clouds(ui, w, x, y, width, height, light, full);
            if (w.kind == Kind.RAIN || w.kind == Kind.STORM) {
               rain(ui, x, y, width, height, w.wet);
            } else if (w.kind == Kind.SNOW) {
               snow(ui, x, y, width, height, w.wet);
            }

            if (w.kind == Kind.STORM) {
               flash(ui, x, y, width, height, r);
            }
         }
      }

      c.unclip();
      c.pop();
   }

   /** Immer dieselbe Zufallszahl zu einer Nummer. */
   private static float chance(int i) {
      double v = Math.sin(i * 12.9898 + 4.1) * 43758.5453;
      return (float)(v - Math.floor(v));
   }

   private static float around(float v, float over) {
      return v - (float)Math.floor(v / over) * over;
   }

   private static void stars(Ui ui, float x, float y, float w, float h, float strength) {
      int n = (int)(w * h / 5200.0F) + 12;
      for (int i = 0; i < n; i++) {
         float sy = chance(i * 3 + 1);
         float twinkle = 0.6F + 0.4F * (float)Math.sin(ui.time * (0.7F + chance(i * 3 + 7) * 1.6F) + i);
         float a = strength * twinkle * (1.0F - sy * 0.75F) * (0.35F + 0.65F * chance(i * 5 + 2));
         ui.c.circle(x + chance(i * 3) * w, y + sy * h, 0.55F + chance(i * 7 + 3) * 0.75F, Canvas.fade(0xFFFFFFFF, a));
      }
   }

   /** Sonne oder Mond oben rechts, wo keine Schrift steht. */
   private static void lamp(Ui ui, Weather w, float light) {
      Canvas c = ui.c;
      float hide = 1.0F - w.wet;
      if (hide <= 0.01F) {
         return;
      }

      c.push();
      c.alpha(hide);
      float cx = 330.0F;
      float breath = 1.0F + 0.03F * (float)Math.sin(ui.time * 0.9F);
      if (w.night()) {
         moon(c, w.moon(), cx, 108.0F, 19.0F);
      } else {
         // Mittags hoch, morgens und abends tief.
         int t = Math.floorMod(w.tick + 784, Weather.DAY);
         float cy = 176.0F - 74.0F * (float)Math.sin(Math.PI * Math.min(1.0, t / 13570.0));
         int glow = Canvas.mix(0xFFFFB15C, 0xFFFFF0B0, light);
         c.shadow(cx - 40.0F, cy - 40.0F, 80.0F, 80.0F, 40.0F, 90.0F * breath, Canvas.fade(glow, 0.55F));
         c.shadow(cx - 26.0F, cy - 26.0F, 52.0F, 52.0F, 26.0F, 22.0F * breath, Canvas.fade(glow, 0.75F));
         c.circle(cx, cy, 22.0F, Canvas.mix(0xFFFFC46B, 0xFFFFF6D2, light));
      }

      c.pop();
   }

   private static void clouds(Ui ui, Weather w, float x, float y, float width, float height, float light, boolean full) {
      Canvas c = ui.c;
      // Regenwolken sind grauer; darauf bleibt die weisse Schrift klar lesbar.
      int day = Canvas.mix(Canvas.mix(0xFFFFFFFF, 0xFFA9B6C8, w.wet), 0xFF8A97AB, w.storm);
      int color = Canvas.mix(0xFF39435C, day, 0.12F + 0.88F * light);
      float strong = 0.16F + 0.34F * w.wet;
      int n = full ? 4 + Math.round(4.0F * w.wet) : 2 + Math.round(2.0F * w.wet);
      float size = full ? 1.0F : 0.5F;
      float room = full ? 330.0F : height * 0.75F;
      for (int i = 0; i < n; i++) {
         float s = size * (0.75F + chance(i * 11 + 5) * 0.6F);
         float wide = 200.0F * s;
         float cx = x + around(chance(i * 11) * (width + wide * 2.0F) + ui.time * (3.0F + 5.0F * chance(i * 11 + 1)), width + wide * 2.0F) - wide;
         float cy = y + (0.1F + 0.9F * chance(i * 11 + 2)) * room;
         int one = Canvas.fade(color, strong * (0.6F + 0.4F * chance(i * 11 + 3)));
         c.shadow(cx - 78.0F * s, cy - 12.0F * s, 156.0F * s, 30.0F * s, 15.0F * s, 26.0F * s, one);
         c.shadow(cx - 44.0F * s, cy - 40.0F * s, 62.0F * s, 52.0F * s, 26.0F * s, 24.0F * s, one);
         c.shadow(cx - 2.0F * s, cy - 28.0F * s, 48.0F * s, 40.0F * s, 20.0F * s, 22.0F * s, one);
      }
   }

   private static void rain(Ui ui, float x, float y, float w, float h, float strength) {
      Canvas c = ui.c;
      int n = Math.round(Math.max(14.0F, w * h / 4300.0F) * strength);
      c.push();
      c.rotate(9.0F, x + w * 0.5F, y + h * 0.5F);
      for (int i = 0; i < n; i++) {
         float near = chance(i * 5 + 3);
         float len = 12.0F + 14.0F * near;
         float top = around(chance(i * 5 + 1) * (h + 160.0F) + ui.time * (520.0F + 360.0F * near), h + 160.0F) - 80.0F;
         float left = x - 70.0F + chance(i * 5) * (w + 140.0F);
         c.vertical(left, y + top, 0.8F + 0.7F * near, len, 0.6F, 0x00CFE4FF, Canvas.fade(0xFFCFE4FF, 0.25F + 0.4F * near));
      }

      c.pop();
   }

   private static void snow(Ui ui, float x, float y, float w, float h, float strength) {
      int n = Math.round(Math.max(16.0F, w * h / 4600.0F) * strength);
      for (int i = 0; i < n; i++) {
         float near = chance(i * 5 + 3);
         float top = around(chance(i * 5 + 1) * (h + 20.0F) + ui.time * (26.0F + 44.0F * near), h + 20.0F) - 10.0F;
         float sway = (float)Math.sin(ui.time * (0.6F + near) + i) * (4.0F + 9.0F * near);
         ui.c.circle(x + chance(i * 5) * w + sway, y + top, 0.9F + 1.9F * near, Canvas.fade(0xFFFFFFFF, 0.35F + 0.5F * near));
      }
   }

   /** Ein ferner Blitz erhellt ab und zu den Himmel, sanft und selten. */
   private static void flash(Ui ui, float x, float y, float w, float h, float r) {
      int slot = (int)(ui.time / 1.4F);
      if (chance(slot * 17 + 9) < 0.8F) {
         return;
      }

      float t = ui.time / 1.4F - slot;
      float a = (float)Math.exp(-t * 7.0F) * Math.min(1.0F, t * 30.0F);
      ui.c.vertical(x, y, w, h, r, Canvas.fade(0xFFE6ECFF, 0.3F * a), Canvas.fade(0xFFE6ECFF, 0.06F * a));
   }

   private static void embers(Ui ui, float x, float y, float w, float h) {
      int n = Math.round(Math.max(12.0F, w * h / 7000.0F));
      for (int i = 0; i < n; i++) {
         float near = chance(i * 5 + 3);
         float top = h + 10.0F - around(chance(i * 5 + 1) * (h + 20.0F) + ui.time * (18.0F + 30.0F * near), h + 20.0F);
         float sway = (float)Math.sin(ui.time * (0.8F + near) + i) * 8.0F;
         ui.c.circle(x + chance(i * 5) * w + sway, y + top, 0.8F + 1.5F * near, Canvas.fade(Canvas.mix(0xFFFF7A2D, 0xFFFFD27A, near), 0.3F + 0.5F * near));
      }
   }

   // ------------------------------------------------------------ Zeichen

   /** Der Mond mit seiner Phase; 0 = voll, danach nimmt er ab. */
   static void moon(Canvas c, int phase, float cx, float cy, float r) {
      if (phase != 4) {
         c.shadow(cx - r, cy - r, r * 2.0F, r * 2.0F, r, r, Canvas.fade(MOON, phase == 0 ? 0.35F : 0.18F));
      }

      c.circle(cx, cy, r, phase == 0 ? MOON : MOON_DARK);
      if (phase != 0 && phase != 4) {
         // Eine Haelfte liegt im Licht; darueber waechst oder schwindet sie als schmale Scheibe.
         c.clip(phase < 4 ? cx - r - 2.0F : cx, cy - r - 2.0F, r + 2.0F, r * 2.0F + 4.0F);
         c.circle(cx, cy, r, MOON);
         c.unclip();
         if (phase != 2 && phase != 6) {
            c.push();
            c.scale(0.58F, 1.0F, cx, cy);
            c.circle(cx, cy, r, phase == 1 || phase == 7 ? MOON : MOON_DARK);
            c.pop();
         }
      }

      c.circle(cx - r * 0.34F, cy - r * 0.3F, r * 0.2F, 0x14000000);
      c.circle(cx + r * 0.32F, cy + r * 0.06F, r * 0.15F, 0x14000000);
      c.circle(cx - r * 0.1F, cy + r * 0.42F, r * 0.24F, 0x14000000);
   }

   static void symbol(Canvas c, Kind kind, boolean night, float cx, float cy, float s) {
      switch (kind) {
         case CLEAR -> {
            if (night) {
               c.icon(Icon.MOON, cx, cy, s * 0.92F, 0xFFF4F0DD);
            } else {
               c.icon(Icon.SUN, cx, cy, s * 1.04F, 0xFFFFD43B);
            }
         }
         case CLOUDS -> c.icon(Icon.CLOUD_FULL, cx, cy, s, 0xFFEFF3FA);
         case RAIN -> {
            c.icon(Icon.CLOUD_FULL, cx, cy - s * 0.14F, s * 0.94F, 0xFFEFF3FA);
            for (int i = -1; i <= 1; i++) {
               c.line(cx + i * s * 0.24F + s * 0.03F, cy + s * 0.3F, cx + i * s * 0.24F - s * 0.04F, cy + s * 0.46F, s * 0.085F, 0xFF6FC1FF);
            }
         }
         case SNOW -> {
            c.icon(Icon.CLOUD_FULL, cx, cy - s * 0.14F, s * 0.94F, 0xFFEFF3FA);
            for (int i = -1; i <= 1; i++) {
               c.circle(cx + i * s * 0.24F, cy + s * (i == 0 ? 0.46F : 0.35F), s * 0.065F, 0xFFFFFFFF);
            }
         }
         case STORM -> {
            c.icon(Icon.CLOUD_FULL, cx, cy - s * 0.14F, s * 0.94F, 0xFFD3DAE6);
            c.icon(Icon.BOLT, cx, cy + s * 0.26F, s * 0.56F, 0xFFFFD43B);
         }
         case NETHER -> c.icon(Icon.FLAME, cx, cy, s, 0xFFFF9A4A);
         case VOID -> c.icon(Icon.STAR, cx, cy, s * 0.86F, 0xFFD6BCFF);
      }
   }

   /** Farbe zu einer Temperatur, von Eisblau bis Glutrot. */
   static int warmth(float degrees) {
      int[] colors = {0xFF8FB4FF, 0xFF8FDCFF, 0xFF86E6BE, 0xFFFFE27A, 0xFFFFB052, 0xFFFF7A4D};
      float t = Math.max(0.0F, Math.min(colors.length - 1.001F, (degrees + 10.0F) / 10.0F));
      return Canvas.mix(colors[(int)t], colors[(int)t + 1], t - (int)t);
   }
}
