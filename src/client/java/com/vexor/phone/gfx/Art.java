package com.vexor.phone.gfx;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.awt.image.DataBufferInt;

/**
 * Die Zeichen der Apps: glatte Kachel in ein oder zwei Farben, darauf ein einfaches, klares Symbol. Alle hier gezeichnet, damit
 * Startseite, App Store und Mitteilungen aus einem Guss sind. Jedes Zeichen entsteht in einem Feld von 100 x 100 und wird fuer
 * jede gebrauchte Groesse neu gemalt, deshalb ist es ueberall scharf.
 */
public final class Art {
   /** Rundung der Kachel im Feld von 100 x 100; dieselbe Form zeichnet Canvas.tile. */
   private static final double ROUND = 27.0;
   private static final double POWER = 2.6;
   private static final int WHITE = 0xFFFFFFFF;
   private static final int[] GREEN = {0xFF6CEB76, 0xFF14B83C};

   private Art() {
   }

   /** Farben der Kachel, oben und unten. */
   public static int[] tile(String app) {
      return switch (app) {
         case "phone", "calls", "messages" -> GREEN;
         case "camera" -> new int[]{0xFFF6F7F9, 0xFFC4C8D0};
         case "photos" -> new int[]{0xFFFFFFFF, 0xFFEDEFF4};
         case "notes" -> new int[]{0xFFFFFFFF, 0xFFF1F2F5};
         case "calc" -> new int[]{0xFF3A3C43, 0xFF17181B};
         case "settings" -> new int[]{0xFF8E929B, 0xFF4B4F58};
         case "store" -> new int[]{0xFF2A9CF4, 0xFF0F4FC4};
         case "weather" -> new int[]{0xFF1C66C8, 0xFF79B9EC};
         case "maps" -> new int[]{0xFFDDE6D5, 0xFFB9CDB0};
         case "voidway" -> new int[]{0xFF9A66FF, 0xFF3A16B4};
         case "skyhop" -> new int[]{0xFF0A0F2A, 0xFF5A3E8E};
         case "orefuse" -> new int[]{0xFF2A2E36, 0xFF0B0D11};
         case "upshaft" -> new int[]{0xFF39424F, 0xFF0D0F14};
         case "brewblade" -> new int[]{0xFF2B3036, 0xFF0C0E10};
         case "nightpost" -> new int[]{0xFF16203C, 0xFFC9764C};
         case "golemtoss" -> new int[]{0xFF1B2030, 0xFF6E3423};
         case "chess" -> new int[]{0xFF5B4030, 0xFF20140D};
         case "riftkeep" -> new int[]{0xFF2A1F45, 0xFF0C0A16};
         case "insta" -> new int[]{0xFF7A2F66, 0xFFDB6B45};
         case "clips" -> new int[]{0xFF24252A, 0xFF08090B};
         case "snap" -> new int[]{0xFFFFF04F, 0xFFFFDE00};
         case "music" -> new int[]{0xFFF9743A, 0xFFCF351D};
         case "youtube" -> new int[]{0xFFEF3B33, 0xFFB81019};
         case "web" -> new int[]{0xFFFFFFFF, 0xFFE9EDF4};
         default -> new int[]{0xFF5B6472, 0xFF2B303A};
      };
   }

   private static void paint(String app, Brush b) {
      switch (app) {
         case "phone" -> phone(b);
         case "calls" -> video(b);
         case "messages" -> bubble(b);
         case "camera" -> camera(b);
         case "photos" -> photos(b);
         case "notes" -> notes(b);
         case "calc" -> calc(b);
         case "settings" -> gear(b);
         case "store" -> bag(b);
         case "weather" -> weather(b);
         case "maps" -> maps(b);
         case "voidway" -> runner(b);
         case "skyhop" -> wings(b);
         case "orefuse" -> gem(b);
         case "upshaft" -> shaft(b);
         case "brewblade" -> blade(b);
         case "nightpost" -> letter(b);
         case "golemtoss" -> golem(b);
         case "chess" -> knight(b);
         case "riftkeep" -> tree(b);
         case "insta" -> polaroid(b);
         case "clips" -> clips(b);
         case "snap" -> snap(b);
         case "music" -> music(b);
         case "youtube" -> television(b);
         case "web" -> globe(b);
         default -> b.fill(b.move(b.path("M2.6 4H8.4L12 14.3L15.6 4H21.4L14.5 20.4H9.5Z"), 13.4, 12.8, 3.05), WHITE);
      }
   }

   // ------------------------------------------------------------ Verstaendigung

   private static void phone(Brush b) {
      Shape s = b.path("M34.2 18.6C36.6 18.3 38.6 19.5 39.6 21.8L45 34.2C46 36.5 45.3 39 43.3 40.6L37.6 45.2C36.9 45.8 36.7 46.8 37.1 47.6C40.4 54.2 45.8 59.6 52.4 62.9C53.2 63.3 54.2 63.1 54.8 62.4L59.4 56.7C61 54.7 63.5 54 65.8 55L78.2 60.4C80.5 61.4 81.7 63.4 81.4 65.8L80.6 72.4C80 77.4 75.8 81.2 70.8 81.2C41.8 81.2 18.8 58.2 18.8 29.2C18.8 24.2 22.6 20 27.6 19.4Z");
      b.shadow(s, 1.6, 4.0, 0x2E003D10);
      b.fill(s, WHITE, 0xFFF1FFF3);
   }

   private static void video(Brush b) {
      Area s = new Area(b.round(15.5, 30.0, 47.0, 40.0, 11.5));
      s.add(new Area(b.path("M67.4 46.6C67.4 45 68.2 43.5 69.6 42.6L79.6 35.8C82.4 33.9 86 35.8 86 39.2V60.8C86 64.2 82.4 66.1 79.6 64.2L69.6 57.4C68.2 56.5 67.4 55 67.4 53.4Z")));
      b.shadow(s, 1.6, 4.0, 0x2E003D10);
      b.fill(s, WHITE, 0xFFF1FFF3);
   }

   private static void bubble(Brush b) {
      Area s = new Area(b.oval(50.0, 47.0, 33.5, 27.5));
      s.add(new Area(b.path("M30 64C30.6 70.4 27.8 75.6 23.4 78.6C22.4 79.3 22.8 80.6 24 80.6C33.6 80.8 42 77 47 70.6Z")));
      b.shadow(s, 1.6, 4.0, 0x2E003D10);
      b.fill(s, WHITE, 0xFFF1FFF3);
   }

   /** Blick im Schacht nach oben: Licht oben, Glut unten, Stege an den Waenden. */
   private static void shaft(Brush b) {
      Shape tile = b.inside(new Rectangle2D.Double(0.0, 0.0, 100.0, 100.0));
      b.glow(tile, 50.0, 6.0, 66.0, 0xE6DCEBFF, 0x00405070);
      b.fill(b.inside(b.path("M0 0H30L22 100H0Z")), 0xFF2A313C, 0xFF12151B);
      b.fill(b.inside(b.path("M100 0H70L78 100H100Z")), 0xFF222833, 0xFF0E1116);
      for (int i = 0; i < 5; i++) {
         double y = 12.0 + i * 19.0;
         b.fill(b.inside(new Rectangle2D.Double(0.0, y, 29.0 - y * 0.08, 1.2)), 0x59000000);
         b.fill(b.inside(new Rectangle2D.Double(71.0 + y * 0.08, y + 8.0, 30.0, 1.2)), 0x59000000);
      }

      b.glow(tile, 50.0, 108.0, 52.0, 0xFFFF7A22, 0x00FF4A10);
      double[][] ledges = {{24.0, 78.0, 34.0}, {45.0, 60.0, 33.0}, {27.0, 42.0, 29.0}};
      for (double[] l : ledges) {
         Shape side = new Rectangle2D.Double(l[0], l[1], l[2], 7.0);
         b.shadow(side, 2.6, 4.0, 0x99000000);
         b.fill(side, 0xFF5C6675, 0xFF2A303A);
         b.fill(new Rectangle2D.Double(l[0], l[1], l[2], 2.2), 0xFFE8F1FF);
      }

      Area up = new Area(b.line("M60 36V16", 5.0));
      up.add(new Area(b.line("M51.5 24L60 15.5L68.5 24", 5.0)));
      b.shadow(up, 1.4, 3.0, 0x80000000);
      b.fill(up, WHITE);
   }

   /** Ein Wuerfel, sauber durchgeschnitten, dazwischen das Licht der Klinge. */
   private static void blade(Brush b) {
      b.glow(b.inside(new Rectangle2D.Double(0.0, 0.0, 100.0, 100.0)), 50.0, 50.0, 52.0, 0x80D8402E, 0x00200808);
      Shape top = poly(new double[]{50.0, 19.0}, new double[]{78.0, 34.0}, new double[]{50.0, 49.0}, new double[]{22.0, 34.0});
      Shape left = poly(new double[]{22.0, 34.0}, new double[]{50.0, 49.0}, new double[]{50.0, 82.0}, new double[]{22.0, 66.0});
      Shape right = poly(new double[]{78.0, 34.0}, new double[]{50.0, 49.0}, new double[]{50.0, 82.0}, new double[]{78.0, 66.0});
      for (int half = 0; half < 2; half++) {
         Area keep = new Area(half == 0 ? poly(new double[]{-40.0, 91.7}, new double[]{140.0, 10.3}, new double[]{140.0, -90.0}, new double[]{-40.0, -90.0}) : poly(new double[]{-40.0, 91.7}, new double[]{140.0, 10.3}, new double[]{140.0, 190.0}, new double[]{-40.0, 190.0}));
         AffineTransform away = AffineTransform.getTranslateInstance(half == 0 ? -2.6 : 2.6, half == 0 ? -6.0 : 6.0);
         Area all = cut(top, keep, away);
         all.add(cut(left, keep, away));
         all.add(cut(right, keep, away));
         b.shadow(all, 2.0, 5.0, 0xA6000000);
         b.fill(cut(top, keep, away), 0xFF8CC152, 0xFF5E9433);
         b.fill(cut(left, keep, away), 0xFF4F8A2E, 0xFF2C571A);
         b.fill(cut(right, keep, away), 0xFF37691F, 0xFF1D3F11);
         for (int i = 0; i < 3; i++) {
            double x = 26.0 + i * 9.0;
            b.fill(cut(poly(new double[]{x, 36.2 + i * 4.8}, new double[]{x + 3.6, 38.1 + i * 4.8}, new double[]{x + 3.6, 70.4 + i * 5.1}, new double[]{x, 68.3 + i * 5.1}), keep, away), 0x59A9D86A);
            double z = 54.0 + i * 9.0;
            b.fill(cut(poly(new double[]{z, 46.9 - i * 4.8}, new double[]{z + 3.6, 45.0 - i * 4.8}, new double[]{z + 3.6, 77.7 - i * 5.1}, new double[]{z, 79.7 - i * 5.1}), keep, away), 0x3DA9D86A);
         }

         if (half == 1) {
            // Das Innere, von schraeg oben zu sehen
            b.fill(away.createTransformedShape(poly(new double[]{22.0, 63.7}, new double[]{78.0, 38.4}, new double[]{70.0, 33.0}, new double[]{29.0, 51.5})), 0xFFFF7A62, 0xFFD62F2A);
            b.fill(away.createTransformedShape(b.line("M23 63.2L77 38.8", 1.6)), 0xFFF3E6C4);
            for (double[] s : new double[][]{{38.0, 53.0}, {47.0, 47.0}, {53.0, 49.0}, {61.0, 42.0}, {66.0, 39.5}}) {
               b.fill(away.createTransformedShape(b.oval(s[0], s[1], 1.3, 0.9)), 0xFF2A0D0A);
            }
         }
      }

      b.glow(b.inside(b.line("M6 73.5L95 28.4", 9.0)), 50.0, 50.0, 46.0, 0x66FFFFFF, 0x00FFFFFF);
      b.fill(b.inside(poly(new double[]{6.0, 74.6}, new double[]{50.0, 48.6}, new double[]{95.0, 27.0}, new double[]{50.0, 51.2})), WHITE);
   }

   private static Area cut(Shape s, Area keep, AffineTransform away) {
      Area a = new Area(s);
      a.intersect(keep);
      a.transform(away);
      return a;
   }

   /** Landstrasse in der Daemmerung, Scheinwerfer, davor das Huhn. */
   private static void letter(Brush b) {
      b.glow(b.inside(new Rectangle2D.Double(0.0, 0.0, 100.0, 60.0)), 50.0, 46.0, 50.0, 0xB3FFC27A, 0x00FF9A5A);
      b.fill(b.inside(b.path("M0 46L14 38L26 43L40 35L56 42L72 34L86 41L100 37V60H0Z")), 0xFF2B2A3E, 0xFF1A1B28);
      b.fill(b.inside(new Rectangle2D.Double(0.0, 48.0, 100.0, 52.0)), 0xFF22252E, 0xFF14161B);
      b.fill(b.inside(poly(new double[]{44.0, 48.0}, new double[]{56.0, 48.0}, new double[]{112.0, 100.0}, new double[]{-12.0, 100.0})), 0xFF3A3E49, 0xFF24272F);
      for (double[] d : new double[][]{{50.0, 1.6}, {58.0, 3.0}, {70.0, 5.0}}) {
         double w = (d[0] - 46.0) * 0.07 + 0.3;
         b.fill(b.inside(poly(new double[]{50.0 - w, d[0]}, new double[]{50.0 + w, d[0]}, new double[]{50.0 + w * 1.3, d[0] + d[1] * 1.6}, new double[]{50.0 - w * 1.3, d[0] + d[1] * 1.6})), 0xFFE9D9A4);
      }

      for (double x : new double[]{20.0, 30.0}) {
         b.glow(b.inside(b.circle(x, 52.0, 15.0)), x, 52.0, 15.0, 0xF2FFF6D0, 0x00FFD98A);
         b.fill(b.circle(x, 52.0, 1.9), WHITE);
      }

      b.fill(b.oval(59.0, 86.0, 22.0, 4.4), 0x80000000);
      double[] o = {60.0, 83.0, 3.3};
      iso(b, o, -2.0, 0.0, -1.0, 1.0, 3.0, 1.0, 0xFFE0A33A);
      iso(b, o, 1.0, 0.0, -1.0, 1.0, 3.0, 1.0, 0xFFE0A33A);
      iso(b, o, -3.0, 3.0, -3.0, 6.0, 6.0, 7.0, 0xFFF4F1EA);
      iso(b, o, 3.0, 4.0, -2.0, 1.0, 4.0, 5.0, 0xFFDAD5CB);
      iso(b, o, -2.0, 7.0, 4.0, 4.0, 6.0, 3.0, 0xFFFCFAF5);
      iso(b, o, -1.0, 13.0, 4.4, 2.0, 1.4, 2.2, 0xFFC8342C);
      iso(b, o, -1.0, 7.0, 7.0, 2.0, 2.0, 1.0, 0xFFC8342C);
      iso(b, o, -2.0, 9.0, 7.0, 4.0, 2.0, 2.0, 0xFFE8A93C);
      b.fill(poly(iso(o, 2.0, 11.0, 5.4), iso(o, 2.0, 12.2, 5.4), iso(o, 2.0, 12.2, 6.6), iso(o, 2.0, 11.0, 6.6)), 0xFF14151A);
   }

   /** Punkt im Raum, schraeg von vorn rechts gesehen: x nach rechts, y nach oben, z nach vorn links. */
   private static double[] iso(double[] o, double x, double y, double z) {
      return new double[]{o[0] + (x - z) * 0.866 * o[2], o[1] + ((x + z) * 0.42 - y) * o[2]};
   }

   private static void iso(Brush b, double[] o, double x, double y, double z, double w, double h, double d, int color) {
      double x1 = x + w;
      double y1 = y + h;
      double z1 = z + d;
      b.fill(poly(iso(o, x, y1, z), iso(o, x1, y1, z), iso(o, x1, y1, z1), iso(o, x, y1, z1)), color);
      b.fill(poly(iso(o, x, y1, z1), iso(o, x1, y1, z1), iso(o, x1, y, z1), iso(o, x, y, z1)), shade(color, 0.86), shade(color, 0.66));
      b.fill(poly(iso(o, x1, y1, z), iso(o, x1, y1, z1), iso(o, x1, y, z1), iso(o, x1, y, z)), shade(color, 0.66), shade(color, 0.46));
   }

   private static int shade(int c, double f) {
      return c & 0xFF000000 | (int)((c >> 16 & 255) * f) << 16 | (int)((c >> 8 & 255) * f) << 8 | (int)((c & 255) * f);
   }

   /** Brennender Felsbrocken im Flug auf eine Mauer. */
   private static void golem(Brush b) {
      b.glow(b.inside(new Rectangle2D.Double(0.0, 0.0, 100.0, 100.0)), 52.0, 46.0, 56.0, 0x8CFF7A2A, 0x00401408);
      b.fill(b.inside(b.path("M0 82H12V74H22V82H34V74H44V82H56V74H66V82H78V74H88V82H100V100H0Z")), 0xFF15131A, 0xFF08070B);
      b.fill(b.inside(b.path("M100 0C86 5 70 14 57 23L74 58C86 42 96 26 110 12Z")), 0x00FF6A1E, 0xE6FF6A1E);
      b.fill(b.inside(b.path("M100 2C84 12 72 20 60 30L70 52C80 38 88 24 100 2Z")), 0x26FFD36B, 0xF2FFC04A);
      Area rock = new Area(b.path("M24 40L36 26L54 25L68 35L71 51L62 66L44 71L29 63L22 52Z"));
      b.shadow(rock, 2.4, 6.0, 0xB3000000);
      b.fill(rock, 0xFF8A8D96, 0xFF35343B);
      b.fill(poly(new double[]{36.0, 26.0}, new double[]{54.0, 25.0}, new double[]{49.0, 38.0}, new double[]{35.0, 41.0}), 0xFFB9BCC4, 0xFF8D9099);
      b.fill(poly(new double[]{24.0, 40.0}, new double[]{36.0, 26.0}, new double[]{35.0, 41.0}, new double[]{29.0, 52.0}), 0xFF9A9DA6, 0xFF6F717A);
      b.fill(poly(new double[]{35.0, 41.0}, new double[]{49.0, 38.0}, new double[]{58.0, 50.0}, new double[]{46.0, 60.0}, new double[]{32.0, 55.0}), 0xFF7E8089, 0xFF56575F);
      b.fill(poly(new double[]{54.0, 25.0}, new double[]{68.0, 35.0}, new double[]{71.0, 51.0}, new double[]{58.0, 50.0}, new double[]{49.0, 38.0}), 0xFFCF7A4A, 0xFF6E4032);
      b.fill(poly(new double[]{58.0, 50.0}, new double[]{71.0, 51.0}, new double[]{62.0, 66.0}, new double[]{46.0, 60.0}), 0xFF5A4440, 0xFF2D2629);
      b.fill(b.line("M49 38L44 46L48 53L43 60", 1.6), 0xFFFFA23A);
      b.fill(b.line("M44 46L37 49", 1.3), 0xFFFF8A2A);
   }

   private static void knight(Brush b) {
      b.glow(b.inside(new Rectangle2D.Double(0.0, 0.0, 100.0, 100.0)), 40.0, 26.0, 60.0, 0x59FFD9A8, 0x00000000);
      Area s = new Area(b.path("M31 76C31 65 36.5 59 42 52.5C45 49 46.2 46 45.4 43C41 47 35.4 47.6 31.4 50.6C28.4 53 24.8 52.6 22.8 49.6L20.8 46.2C19.6 44.2 20 42 21.6 40.4C26 36 27.6 31 30.8 26.4C33 23.2 36 20.8 39.6 19.4L41 12.4C41.4 10.8 43 10.5 44 11.7L49 17.4C66 19.4 77 32.6 77 52.6C77 62 74.6 69 73.4 76Z"));
      Shape neck = b.round(27.5, 74.5, 50.0, 6.2, 3.1);
      Shape foot = b.round(22.0, 80.0, 61.0, 8.4, 3.2);
      Area all = new Area(s);
      all.add(new Area(neck));
      all.add(new Area(foot));
      b.shadow(all, 2.4, 5.5, 0xB3000000);
      b.fill(s, 0xFFFFF8EA, 0xFFD3BE9C);
      Area back = new Area(s);
      back.subtract(new Area(AffineTransform.getTranslateInstance(-9.0, 1.0).createTransformedShape(s)));
      b.fill(back, 0x668A6A45, 0xA66E5033);
      b.fill(b.line("M50 24C60 27 67 37 68 50", 2.0), 0x80715132);
      b.fill(b.line("M47 31C55 34 60 42 60.5 53", 2.0), 0x80715132);
      b.fill(b.oval(38.4, 30.0, 2.3, 1.9), 0xFF2D1D12);
      b.fill(b.line("M25.6 44.6L29.4 46.4", 1.6), 0xFF5A3F2A);
      b.fill(neck, 0xFFFFF4E0, 0xFFC2A984);
      b.fill(foot, 0xFFFFF8EA, 0xFFB0946E);
   }

   /** Wehrturm vor dem Riss. */
   private static void tree(Brush b) {
      b.glow(b.inside(new Rectangle2D.Double(0.0, 0.0, 100.0, 100.0)), 50.0, 42.0, 52.0, 0xD9844CF0, 0x00200A50);
      b.fill(b.inside(b.path("M56 0L47 17L55 24L41 46L52 52L44 74L66 44L56 38L68 20L60 15L68 0Z")), 0xFFF2E4FF, 0xFF9A5CFF);
      b.fill(b.inside(b.path("M0 84C20 76 34 80 50 78C68 76 82 80 100 76V100H0Z")), 0xFF14111F, 0xFF07060C);
      Area tower = new Area(b.path("M27 34H35V41H42V34H58V41H65V34H73V50L69 54V88H31V54L27 50Z"));
      b.shadow(tower, 2.4, 6.0, 0xCC000000);
      b.fill(tower, 0xFF7B8090, 0xFF2A2C38);
      Area dark = new Area(tower);
      dark.intersect(new Area(new Rectangle2D.Double(56.0, 0.0, 50.0, 100.0)));
      b.fill(dark, 0x66060510);
      b.fill(new Rectangle2D.Double(27.0, 49.0, 46.0, 1.6), 0x66000000);
      for (int r = 0; r < 4; r++) {
         for (int i = 0; i < 3; i++) {
            b.fill(new Rectangle2D.Double(33.5 + i * 12.0 + r % 2 * 5.0, 57.0 + r * 7.6, 7.0, 1.1), 0x40000000);
         }
      }

      b.fill(b.path("M43 88V71C43 66 46 63 50 63C54 63 57 66 57 71V88Z"), 0xFFFFD28A, 0xFFE0702A);
      b.fill(new Rectangle2D.Double(49.4, 63.0, 1.2, 25.0), 0xB3200E08);
      b.fill(new Rectangle2D.Double(43.0, 74.0, 14.0, 1.2), 0xB3200E08);
      b.fill(b.round(47.6, 52.5, 4.8, 6.6, 2.2), 0xFFFFC97A);
   }

   /** Bilderrahmen mit Bergen. */
   private static void polaroid(Brush b) {
      Area frame = new Area(b.round(19.0, 19.0, 62.0, 62.0, 17.0));
      frame.subtract(new Area(b.round(25.4, 25.4, 49.2, 49.2, 11.0)));
      Area hills = new Area(b.path("M20 70L37 51C39.2 48.6 42.8 48.6 45 51L53.5 60.4L59 55C61.2 52.9 64.6 52.9 66.8 55L80 67.5V80H20Z"));
      hills.intersect(new Area(b.round(29.6, 29.6, 40.8, 40.8, 7.0)));
      frame.add(hills);
      frame.add(new Area(b.circle(59.5, 40.5, 5.0)));
      b.shadow(frame, 1.6, 4.0, 0x40300818);
      b.fill(frame, WHITE, 0xFFFFF3EE);
   }

   /** Hochkantes Video mit Abspielpfeil. */
   private static void clips(Brush b) {
      Area s = new Area(b.round(28.0, 15.5, 44.0, 69.0, 11.0));
      s.subtract(new Area(b.round(33.4, 20.9, 33.2, 58.2, 6.4)));
      s.add(new Area(b.line("M17.5 30V70", 4.4)));
      s.add(new Area(b.line("M82.5 30V70", 4.4)));
      s.add(new Area(b.path("M43.4 40.4C43.4 38 46 36.5 48.1 37.8L62 46.9C63.9 48.1 63.9 50.9 62 52.1L48.1 61.2C46 62.5 43.4 61 43.4 58.6Z")));
      b.fill(s, WHITE, 0xFFE4E6EB);
   }

   /** Ablaufende Zeit um einen Blitz: schnelle Bilder. */
   private static void snap(Brush b) {
      Shape ring = new BasicStroke(6.4F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(new Arc2D.Double(19.0, 19.0, 62.0, 62.0, 52.0, -298.0, Arc2D.OPEN));
      b.fill(ring, 0xFF17181B);
      b.fill(b.move(Icon.BOLT.shape(), 28.4, 28.4, 1.8), 0xFF17181B);
   }

   /** Bildschirm mit Abspielpfeil. */
   private static void television(Brush b) {
      Area s = new Area(b.round(16.0, 24.0, 68.0, 45.0, 9.0));
      s.subtract(new Area(b.path("M42.4 37.6C42.4 35.2 45 33.7 47.1 35L61.6 44.1C63.5 45.3 63.5 48.1 61.6 49.3L47.1 58.4C45 59.7 42.4 58.2 42.4 55.8Z")));
      s.add(new Area(b.round(36.0, 74.6, 28.0, 4.6, 2.3)));
      b.shadow(s, 1.4, 3.5, 0x40400006);
      b.fill(s, WHITE, 0xFFFFF1F0);
   }

   /** Weltkugel mit Laengen- und Breitengraden. */
   private static void globe(Brush b) {
      Shape s = b.circle(50.0, 50.0, 34.0);
      b.shadow(s, 2.0, 5.0, 0x590B2E6B);
      b.fill(s, 0xFF2D8CF0, 0xFF0B3FA8);
      Area lines = new Area(b.line("M16 50H84", 2.2));
      lines.add(new Area(b.line("M50 16V84", 2.2)));
      lines.add(new Area(b.line("M50 16C37 25 31.5 37 31.5 50C31.5 63 37 75 50 84", 2.2)));
      lines.add(new Area(b.line("M50 16C63 25 68.5 37 68.5 50C68.5 63 63 75 50 84", 2.2)));
      lines.add(new Area(b.line("M21.5 32.5C38 40 62 40 78.5 32.5", 2.2)));
      lines.add(new Area(b.line("M21.5 67.5C38 60 62 60 78.5 67.5", 2.2)));
      lines.intersect(new Area(s));
      b.fill(lines, 0xCCFFFFFF);
      b.glow(s, 38.0, 32.0, 40.0, 0x66FFFFFF, 0x00FFFFFF);
   }

   private static void music(Brush b) {
      Area s = new Area(b.path("M39 28.4C39 25.9 40.8 23.7 43.3 23.2L70.3 17.7C73.6 17 76.6 19.5 76.6 22.9V64H68.4V35.8L47.2 40.1V71H39Z"));
      s.add(new Area(b.oval(34.8, 71.0, 12.4, 10.0)));
      s.add(new Area(b.oval(64.2, 64.0, 12.4, 10.0)));
      b.shadow(s, 1.8, 4.5, 0x40501400);
      b.fill(s, WHITE, 0xFFFFF3EA);
   }

   // ------------------------------------------------------------ Bilder

   private static void camera(Brush b) {
      Area body = new Area(b.round(15.5, 32.5, 69.0, 45.0, 10.5));
      body.add(new Area(b.path("M33.5 34L37.4 26.6C38.6 24.4 40.8 23 43.4 23H56.6C59.2 23 61.4 24.4 62.6 26.6L66.5 34Z")));
      b.shadow(body, 1.8, 4.5, 0x40101420);
      b.fill(body, 0xFF454952, 0xFF16171B);
      b.fill(b.circle(50.0, 54.5, 17.2), 0xFFF3F4F6, 0xFFC9CDD5);
      b.fill(b.circle(50.0, 54.5, 13.8), 0xFF0C0E16, 0xFF1D2137);
      b.glow(b.circle(50.0, 54.5, 11.0), 53.5, 59.5, 12.0, 0xFF7A6BFF, 0x001B2140);
      b.fill(b.circle(50.0, 54.5, 4.6), 0xFF05060C);
      b.fill(b.oval(45.2, 48.8, 3.6, 2.7), 0xD9FFFFFF);
      b.fill(b.circle(74.6, 42.4, 2.9), 0xFFFFC93C);
   }

   /** Blende aus sechs Farben. */
   private static void photos(Brush b) {
      int[][] colors = {
         {0xFFFF6B6B, 0xFFF23D55}, {0xFFFFB340, 0xFFFB8C1E}, {0xFFFFDE4D, 0xFFF8C21A}, {0xFF5BDD83, 0xFF22B866}, {0xFF55B6FF, 0xFF2186F0}, {0xFFB07BFF, 0xFF7E48EE}
      };
      double out = 35.0;
      double in = 13.6;
      Area lines = new Area();

      for (int i = 0; i < 6; i++) {
         double[] v = polar(in, i * 60.0);
         double[] e0 = beyond(in, i - 1, out);
         double[] e1 = beyond(in, i, out);
         double from = Math.toDegrees(Math.atan2(-(e0[1] - 50.0), e0[0] - 50.0));
         double to = Math.toDegrees(Math.atan2(-(e1[1] - 50.0), e1[0] - 50.0));
         double sweep = to - from;
         while (sweep > 0.0) {
            sweep -= 360.0;
         }

         Path2D p = new Path2D.Double();
         p.moveTo(v[0], v[1]);
         p.lineTo(e0[0], e0[1]);
         p.append(new Arc2D.Double(50.0 - out, 50.0 - out, out * 2.0, out * 2.0, from, sweep, Arc2D.OPEN), true);
         p.closePath();
         b.fill(p, colors[i][0], colors[i][1]);
         Path2D l = new Path2D.Double();
         l.moveTo(v[0], v[1]);
         l.lineTo(50.0 + (e1[0] - 50.0) * 1.03, 50.0 + (e1[1] - 50.0) * 1.03);
         lines.add(new Area(new BasicStroke(2.3F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(l)));
      }

      b.fill(lines, 0xFFF8F9FB);
   }

   private static double[] polar(double r, double degrees) {
      double a = Math.toRadians(degrees);
      return new double[]{50.0 + Math.cos(a) * r, 50.0 + Math.sin(a) * r};
   }

   /** Wo die verlaengerte Seite i des Sechsecks den aeusseren Kreis trifft. */
   private static double[] beyond(double in, int i, double out) {
      double[] a = polar(in, i * 60.0);
      double[] n = polar(in, i * 60.0 + 60.0);
      double dx = (n[0] - a[0]) / in;
      double dy = (n[1] - a[1]) / in;
      double px = a[0] - 50.0;
      double py = a[1] - 50.0;
      double half = px * dx + py * dy;
      double t = -half + Math.sqrt(half * half - (px * px + py * py - out * out));
      return new double[]{a[0] + dx * t, a[1] + dy * t};
   }

   // ------------------------------------------------------------ Werkzeuge

   private static void notes(Brush b) {
      b.fill(b.inside(new Rectangle2D.Double(-1.0, -1.0, 102.0, 28.5)), 0xFFFFDC63, 0xFFF8B918);
      b.fill(new Rectangle2D.Double(0.0, 27.5, 100.0, 1.0), 0x26000000);
      for (int i = 0; i < 3; i++) {
         b.fill(b.round(17.0, 41.0 + i * 14.0, i == 2 ? 27.0 : 66.0, 3.6, 1.8), 0xFFC5C9D2);
      }

      // Stift, schraeg ueber der letzten Zeile
      AffineTransform turn = AffineTransform.getRotateInstance(Math.toRadians(-45.0), 68.0, 70.0);
      Area pen = new Area(b.round(56.0, 64.5, 34.0, 11.0, 2.6));
      Path2D tip = new Path2D.Double();
      tip.moveTo(57.5, 64.5);
      tip.lineTo(47.4, 69.0);
      tip.curveTo(46.4, 69.5, 46.4, 70.5, 47.4, 71.0);
      tip.lineTo(57.5, 75.5);
      tip.closePath();
      Area all = new Area(pen);
      all.add(new Area(tip));
      b.shadow(turn.createTransformedShape(all), 1.6, 3.4, 0x40101420);
      b.fill(turn.createTransformedShape(pen), 0xFFFFA940, 0xFFF97C16);
      Area end = new Area(pen);
      end.intersect(new Area(new Rectangle2D.Double(82.0, 60.0, 20.0, 20.0)));
      b.fill(turn.createTransformedShape(end), 0xFFFF7E9A);
      Area ring = new Area(pen);
      ring.intersect(new Area(new Rectangle2D.Double(79.4, 60.0, 3.4, 20.0)));
      b.fill(turn.createTransformedShape(ring), 0xFFE6E9EF);
      b.fill(turn.createTransformedShape(tip), 0xFFFFE6C4);
      Area lead = new Area(tip);
      lead.intersect(new Area(new Rectangle2D.Double(40.0, 60.0, 11.4, 20.0)));
      b.fill(turn.createTransformedShape(lead), 0xFF33363F);
   }

   private static void calc(Brush b) {
      b.fill(b.round(18.0, 17.0, 64.0, 17.0, 6.0), 0xFFF6F7F9, 0xFFDADDE3);
      b.fill(b.round(62.0, 23.4, 13.0, 4.2, 2.1), 0xFF6A6F7B);
      for (int r = 0; r < 3; r++) {
         for (int i = 0; i < 4; i++) {
            Shape k = b.circle(25.4 + i * 16.4, 47.4 + r * 15.4, 6.5);
            if (i == 3) {
               b.fill(k, 0xFFFFB13D, 0xFFFF8A00);
            } else {
               b.fill(k, 0xFFC9CDD6, 0xFFA5AAB6);
            }
         }
      }
   }

   private static void gear(Brush b) {
      Area a = new Area(b.circle(50.0, 50.0, 26.5));
      for (int i = 0; i < 10; i++) {
         Path2D t = new Path2D.Double();
         t.moveTo(43.6, 27.0);
         t.lineTo(45.4, 18.6);
         t.curveTo(45.8, 17.0, 46.6, 16.4, 48.0, 16.4);
         t.lineTo(52.0, 16.4);
         t.curveTo(53.4, 16.4, 54.2, 17.0, 54.6, 18.6);
         t.lineTo(56.4, 27.0);
         t.closePath();
         a.add(new Area(AffineTransform.getRotateInstance(Math.PI * i / 5.0, 50.0, 50.0).createTransformedShape(t)));
      }

      a.subtract(new Area(b.circle(50.0, 50.0, 19.6)));
      a.add(new Area(b.circle(50.0, 50.0, 9.6)));
      Area spokes = new Area();
      for (int i = 0; i < 3; i++) {
         spokes.add(new Area(AffineTransform.getRotateInstance(Math.PI * 2.0 * i / 3.0, 50.0, 50.0).createTransformedShape(new Rectangle2D.Double(47.4, 28.0, 5.2, 22.0))));
      }

      a.add(spokes);
      a.subtract(new Area(b.circle(50.0, 50.0, 4.4)));
      b.shadow(a, 2.0, 4.5, 0x4D101420);
      b.fill(a, WHITE, 0xFFE4E7EC);
   }

   private static void bag(Brush b) {
      Shape s = b.path("M26.4 38H73.6C76.4 38 78.6 40.1 78.8 42.9L81 73.6C81.4 79.2 77 84 71.4 84H28.6C23 84 18.6 79.2 19 73.6L21.2 42.9C21.4 40.1 23.6 38 26.4 38Z");
      Shape handle = b.line("M36.8 48V32.4C36.8 24.9 42.6 19 50 19C57.4 19 63.2 24.9 63.2 32.4V48", 5.4);
      Area top = new Area(handle);
      top.subtract(new Area(new Rectangle2D.Double(0.0, 38.0, 100.0, 62.0)));
      Area all = new Area(s);
      all.add(top);
      b.shadow(all, 1.8, 4.5, 0x38041C5C);
      b.fill(all, WHITE, 0xFFEAF2FF);
      Area low = new Area(handle);
      low.intersect(new Area(new Rectangle2D.Double(0.0, 38.0, 100.0, 62.0)));
      b.fill(low, 0xFF8FC1FF);
      b.fill(b.move(b.path("M2.6 4H8.4L12 14.3L15.6 4H21.4L14.5 20.4H9.5Z"), 31.4, 47.6, 1.55), 0xFF2AA9FF, 0xFF1C5EF0);
   }

   private static void weather(Brush b) {
      b.glow(b.circle(38.0, 38.0, 34.0), 38.0, 38.0, 34.0, 0x8CFFF1A0, 0x00FFF1A0);
      b.fill(b.circle(38.0, 38.0, 17.5), 0xFFFFE866, 0xFFFFB21A);
      Area c = new Area(b.round(26.0, 58.0, 59.0, 20.0, 10.0));
      c.add(new Area(b.circle(41.5, 60.5, 13.0)));
      c.add(new Area(b.circle(59.5, 55.0, 17.5)));
      c.add(new Area(b.circle(74.0, 65.5, 11.5)));
      b.shadow(c, 2.0, 5.0, 0x40083A7A);
      b.fill(c, WHITE, 0xFFDCEBFB);
   }

   /** Landkarte mit Fluss, Strasse und Nadel. */
   private static void maps(Brush b) {
      b.fill(b.inside(b.path("M0 60C18 52 30 66 48 78C60 86 66 94 66 100H0Z")), 0xFF7CCBFF, 0xFF3E9BF5);
      b.fill(b.inside(b.line("M0 32.5L42 22L64 0", 9.0)), 0xE6FFFFFF);
      b.fill(b.inside(b.line("M42 22L62 60L104 73", 13.0)), WHITE);
      b.fill(b.inside(b.line("M62 60L46 104", 9.0)), 0xE6FFFFFF);
      b.fill(b.inside(b.line("M42 22L62 60L104 73", 7.0)), 0xFF2F7BFF);
      Shape s = b.path("M62 72C60.6 72 59.8 71.2 59.2 69.8C55.6 61 43.5 53.6 43.5 38.8C43.5 28.4 51.8 20.5 62 20.5C72.2 20.5 80.5 28.4 80.5 38.8C80.5 53.6 68.4 61 64.8 69.8C64.2 71.2 63.4 72 62 72Z");
      b.shadow(s, 2.4, 5.0, 0x590B3A1A);
      b.fill(s, 0xFFFF6A6A, 0xFFE6274A);
      b.fill(b.circle(62.0, 38.6, 7.4), WHITE);
   }

   // ------------------------------------------------------------ Spiele
   private static void runner(Brush b) {
      for (double x : new double[]{-26.0, 24.0, 76.0, 126.0}) {
         Path2D l = new Path2D.Double();
         l.moveTo(50.0, 44.0);
         l.lineTo(x - 2.4, 101.0);
         l.lineTo(x + 2.4, 101.0);
         l.closePath();
         b.fill(b.inside(l), 0x00FFFFFF, 0x52FFFFFF);
      }

      Area back = new Area(b.line("M53.5 41.5L39 42.5L31.5 53.5", 7.4));
      back.add(new Area(b.line("M47.5 58.5L40.5 72.5L23.5 74", 9.0)));
      Area front = new Area(b.line("M56.4 39.6L48 57.6", 14.0));
      front.add(new Area(b.line("M57 41L68.5 51L78.5 43.5", 7.4)));
      front.add(new Area(b.line("M48.6 58.4L63.6 65L60.6 82.5", 9.0)));
      front.add(new Area(AffineTransform.getRotateInstance(Math.toRadians(10.0), 63.0, 23.0).createTransformedShape(b.round(54.6, 14.6, 17.0, 17.0, 5.2))));
      Area all = new Area(back);
      all.add(front);
      b.shadow(all, 2.0, 4.5, 0x59160050);
      b.fill(back, 0xFFD5C6FF);
      b.fill(front, WHITE, 0xFFF1EBFF);
   }

   /** Fluegel vor einem Planeten. */
   private static void wings(Brush b) {
      int[][] stars = {{14, 22, 7}, {27, 13, 5}, {88, 46, 6}, {11, 52, 5}, {58, 11, 6}, {90, 18, 5}, {20, 70, 4}};
      for (int[] s : stars) {
         b.fill(b.circle(s[0], s[1], s[2] * 0.13), 0xD9FFFFFF);
      }

      b.glow(b.inside(new Rectangle2D.Double(0.0, 40.0, 100.0, 60.0)), 50.0, 104.0, 56.0, 0xB3FFB08A, 0x00FFB08A);
      Shape planet = b.circle(70.0, 31.0, 13.0);
      b.glow(b.circle(70.0, 31.0, 24.0), 70.0, 31.0, 24.0, 0x59B89CFF, 0x00B89CFF);
      b.glow(planet, 65.0, 25.0, 21.0, 0xFFE8D8FF, 0xFF4B3690);
      AffineTransform tilt = AffineTransform.getRotateInstance(Math.toRadians(-18.0), 70.0, 31.0);
      Area ring = new Area(b.oval(70.0, 31.0, 23.0, 5.4));
      ring.subtract(new Area(b.oval(70.0, 31.0, 18.4, 3.4)));
      Area front = new Area(ring);
      front.intersect(new Area(new Rectangle2D.Double(0.0, 31.0, 100.0, 40.0)));
      Area behind = new Area(ring);
      behind.subtract(new Area(b.circle(70.0, 31.0, 13.0)));
      behind.add(front);
      b.fill(tilt.createTransformedShape(behind), 0xCCD9CCFF);
      for (int side = 0; side < 2; side++) {
         AffineTransform flip = side == 0 ? new AffineTransform() : new AffineTransform(-1.0, 0.0, 0.0, 1.0, 100.0, 0.0);
         Shape wing = flip.createTransformedShape(b.path("M48.4 46L22 33C15 29.6 8 32 6.4 39C5 47 9 55 17 61C19 58 22 57.4 24.6 59C25.4 64 28 68.6 33 71.6C34.4 68.2 37.2 66.8 40 67.6C41.2 72 43.8 75.6 48.4 79Z"));
         b.shadow(wing, 2.0, 5.0, 0x80060418);
         b.fill(wing, 0xFFF6F7FB, side == 0 ? 0xFF7E82A0 : 0xFF666A88);
         b.fill(flip.createTransformedShape(b.line("M46 47.4L10.4 37.4", 1.3)), 0x66464A66);
         b.fill(flip.createTransformedShape(b.line("M46.4 49L24 57", 1.3)), 0x66464A66);
         b.fill(flip.createTransformedShape(b.line("M47 52L39.4 66", 1.3)), 0x66464A66);
      }
   }

   /** Geschliffener Diamant auf dunklem Stein. */
   private static void gem(Brush b) {
      b.glow(b.inside(new Rectangle2D.Double(0.0, 0.0, 100.0, 100.0)), 50.0, 50.0, 50.0, 0x8C1FB9C9, 0x00081418);
      double[] l = {15.0, 42.0};
      double[] r = {85.0, 42.0};
      double[] tl = {30.0, 23.0};
      double[] tr = {70.0, 23.0};
      double[] top = {50.0, 23.0};
      double[] ml = {35.0, 42.0};
      double[] mr = {65.0, 42.0};
      double[] low = {50.0, 82.0};
      b.shadow(poly(tl, tr, r, low, l), 2.6, 6.0, 0xB3000000);
      b.fill(poly(tl, ml, l), 0xFF6FE3EA, 0xFF2FA9BC);
      b.fill(poly(tl, top, ml), 0xFFD9FBFF, 0xFF7CE0E8);
      b.fill(poly(top, mr, ml), 0xFFA9F0F5, 0xFF52CAD8);
      b.fill(poly(top, tr, mr), 0xFFEFFEFF, 0xFF8FE6EE);
      b.fill(poly(tr, r, mr), 0xFF49C2D2, 0xFF1E8398);
      b.fill(poly(l, ml, low), 0xFF38B4C6, 0xFF127088);
      b.fill(poly(ml, mr, low), 0xFF7FE6EE, 0xFF1E93AA);
      b.fill(poly(mr, r, low), 0xFF1C8AA0, 0xFF0A4459);
      Area lines = new Area(b.line("M15 42H85", 0.9));
      lines.add(new Area(b.line("M30 23L35 42L50 82L65 42L70 23", 0.9)));
      lines.add(new Area(b.line("M35 42L50 23L65 42", 0.9)));
      lines.add(new Area(b.line("M30 23H70L85 42L50 82L15 42Z", 0.9)));
      b.fill(lines, 0x99EFFFFF);
      b.glow(b.circle(33.0, 27.0, 9.0), 33.0, 27.0, 9.0, 0xF2FFFFFF, 0x00FFFFFF);
   }

   private static Shape poly(double[]... points) {
      Path2D p = new Path2D.Double();
      p.moveTo(points[0][0], points[0][1]);
      for (int i = 1; i < points.length; i++) {
         p.lineTo(points[i][0], points[i][1]);
      }

      p.closePath();
      return p;
   }

   // ------------------------------------------------------------ Malen

   /** Das Symbol allein, durchsichtig, mit vorverrechneter Deckkraft. */
   public static BufferedImage glyph(String app, int px) {
      BufferedImage image = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB_PRE);
      Brush b = new Brush(image);
      paint(app, b);
      b.g.dispose();
      return image;
   }

   /** Pinsel im Feld von 100 x 100. */
   private static final class Brush {
      private final BufferedImage image;
      private final int px;
      final Graphics2D g;

      Brush(BufferedImage image) {
         this.image = image;
         this.px = image.getWidth();
         this.g = image.createGraphics();
         smooth(this.g);
         this.g.scale(this.px / 100.0, this.px / 100.0);
      }

      private static void smooth(Graphics2D g) {
         g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
         g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
         g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      }

      Shape path(String d) {
         return Icon.path(d);
      }

      Shape round(double x, double y, double w, double h, double r) {
         return new RoundRectangle2D.Double(x, y, w, h, r * 2.0, r * 2.0);
      }

      Shape circle(double cx, double cy, double r) {
         return new Ellipse2D.Double(cx - r, cy - r, r * 2.0, r * 2.0);
      }

      Shape oval(double cx, double cy, double rx, double ry) {
         return new Ellipse2D.Double(cx - rx, cy - ry, rx * 2.0, ry * 2.0);
      }

      Shape line(String d, double width) {
         return new BasicStroke((float)width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(Icon.path(d));
      }

      Shape move(Shape s, double x, double y, double scale) {
         return new AffineTransform(scale, 0.0, 0.0, scale, x, y).createTransformedShape(s);
      }

      /** Nur der Teil, der auf der Kachel liegt. */
      Shape inside(Shape s) {
         Area a = new Area(s);
         a.intersect(new Area(edge()));
         return a;
      }

      void fill(Shape s, int color) {
         this.g.setColor(new Color(color, true));
         this.g.fill(s);
      }

      void fill(Shape s, int top, int bottom) {
         Rectangle2D r = s.getBounds2D();
         this.g.setPaint(new GradientPaint(0.0F, (float)r.getMinY(), new Color(top, true), 0.0F, (float)r.getMaxY(), new Color(bottom, true)));
         this.g.fill(s);
      }

      void glow(Shape s, double cx, double cy, double r, int inner, int outer) {
         this.g.setPaint(new RadialGradientPaint((float)cx, (float)cy, (float)r, new float[]{0.0F, 1.0F}, new Color[]{new Color(inner, true), new Color(outer, true)}));
         this.g.fill(s);
      }

      /** Weicher Schatten der Form, um dy nach unten versetzt. */
      void shadow(Shape s, double dy, double blur, int color) {
         int n = this.px;
         BufferedImage mask = new BufferedImage(n, n, BufferedImage.TYPE_BYTE_GRAY);
         Graphics2D m = mask.createGraphics();
         smooth(m);
         m.scale(n / 100.0, n / 100.0);
         m.translate(0.0, dy);
         m.setColor(Color.WHITE);
         m.fill(s);
         m.dispose();
         byte[] from = ((DataBufferByte)mask.getRaster().getDataBuffer()).getData();
         float[] a = new float[n * n];
         for (int i = 0; i < a.length; i++) {
            a[i] = (from[i] & 255) / 255.0F;
         }

         int r = Math.max(1, (int)Math.round(blur * n / 100.0 * 0.6));
         float[] t = new float[n * n];
         for (int pass = 0; pass < 3; pass++) {
            box(a, t, n, r, 1, n);
            box(t, a, n, r, n, 1);
         }

         BufferedImage out = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
         int[] to = ((DataBufferInt)out.getRaster().getDataBuffer()).getData();
         float strength = (color >>> 24) / 255.0F;
         for (int i = 0; i < to.length; i++) {
            to[i] = Math.round(a[i] * strength * 255.0F) << 24 | color & 0xFFFFFF;
         }

         AffineTransform old = this.g.getTransform();
         this.g.setTransform(new AffineTransform());
         this.g.drawImage(out, 0, 0, null);
         this.g.setTransform(old);
      }

      /** Laufender Mittelwert ueber 2r + 1 Bildpunkte, je Zeile oder je Spalte. */
      private static void box(float[] from, float[] to, int n, int r, int step, int next) {
         float f = 1.0F / (2 * r + 1);
         for (int line = 0; line < n; line++) {
            int at = line * next;
            float sum = 0.0F;
            for (int i = 0; i <= r && i < n; i++) {
               sum += from[at + i * step];
            }

            for (int i = 0; i < n; i++) {
               to[at + i * step] = sum * f;
               if (i + r + 1 < n) {
                  sum += from[at + (i + r + 1) * step];
               }

               if (i - r >= 0) {
                  sum -= from[at + (i - r) * step];
               }
            }
         }
      }
   }

   /** Die Form der Kachel im Feld von 100 x 100. */
   public static Shape edge() {
      Path2D p = new Path2D.Double();
      int steps = 24;
      for (int corner = 0; corner < 4; corner++) {
         double cx = corner == 0 || corner == 3 ? 100.0 - ROUND : ROUND;
         double cy = corner < 2 ? 100.0 - ROUND : ROUND;
         for (int i = 0; i <= steps; i++) {
            double t = (corner + i / (double)steps) * Math.PI * 0.5;
            double c = Math.cos(t);
            double s = Math.sin(t);
            double x = cx + ROUND * Math.signum(c) * Math.pow(Math.abs(c), 2.0 / POWER);
            double y = cy + ROUND * Math.signum(s) * Math.pow(Math.abs(s), 2.0 / POWER);
            if (corner == 0 && i == 0) {
               p.moveTo(x, y);
            } else {
               p.lineTo(x, y);
            }
         }
      }

      p.closePath();
      return p;
   }
}
