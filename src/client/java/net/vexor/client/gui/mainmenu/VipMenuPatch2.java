package net.vexor.client.gui.mainmenu;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Properties;

public final class VipMenuPatch2 {
   private static final int GOLD_L = -5728;
   private static final int GOLD = -865972;
   private static final int GOLD_D = -4683234;
   private static final int CREAM = -2858;
   private static final int GLASS = -16053488;
   private static final int BLACK = -16777216;
   private static final int WHITE = -1;
   private static final int FLAME = -26066;
   private static final String[] MOTIVATION = new String[]{
      "Kings are not born. They are forged in battle.",
      "The server remembers your name. Give it a reason.",
      "When you log in, the leaderboard trembles.",
      "Legends don't wait for the fight. They bring it.",
      "Your blade is sharp. Your will is sharper.",
      "Every crystal you place writes your legacy.",
      "Fear is a choice. Tonight they choose it.",
      "One hit to start it. One hit to end it.",
      "The throne is empty. Go and take it.",
      "They train for the fight. You are the fight.",
      "Victory tastes better when they said you couldn't.",
      "Walk in quietly. Leave as a legend.",
      "No mercy. No retreat. Only Vexor.",
      "The strongest stories begin with a single click.",
      "Out of the dark, into history.",
      "Others play the game. You rule it.",
      "Born in fire, crowned in gold.",
      "Tonight the whole server learns your name."
   };
   private static final Path FILE = Paths.get(System.getProperty("user.home", "."), ".vexor", "vip_stats.properties");
   private static long launches;
   private static int streak = 1;
   private static LocalDate today = LocalDate.now();
   private static long baseSeconds;
   private static long sessionStart = System.nanoTime();
   private static long lastSave = System.nanoTime();
   private static float t0;
   private static float lastT;
   private static float cardX;
   private static float cardY;
   private static float cardW;
   private static float cardH;
   private static float curW;
   private static float curH;

   private static LocalDate parse(String var0) {
      try {
         return var0 == null ? null : LocalDate.parse(var0);
      } catch (Throwable var2) {
         return null;
      }
   }

   private static long parseLong(String var0) {
      try {
         return var0 == null ? 0L : Long.parseLong(var0.trim());
      } catch (Throwable var2) {
         return 0L;
      }
   }

   private static synchronized long playedSeconds() {
      LocalDate var0 = LocalDate.now();
      if (!var0.equals(today)) {
         today = var0;
         baseSeconds = 0L;
         sessionStart = System.nanoTime();
      }

      return baseSeconds + (System.nanoTime() - sessionStart) / 1000000000L;
   }

   private static synchronized void save() {
      try {
         Properties var0 = new Properties();
         var0.setProperty("lastStart", today.toString());
         var0.setProperty("launches", Long.toString(launches));
         var0.setProperty("streak", Integer.toString(streak));
         var0.setProperty("playDay", today.toString());
         var0.setProperty("playSeconds", Long.toString(playedSeconds()));
         Files.createDirectories(FILE.getParent());

         try (OutputStream var1 = Files.newOutputStream(FILE)) {
            var0.store(var1, "Vexor VIP stats");
         }
      } catch (Throwable var6) {
      }
   }

   private static void maybeSave() {
      long var0 = System.nanoTime();
      if (var0 - lastSave > 30000000000L) {
         lastSave = var0;
         save();
      }
   }

   private static void txt(Gfx var0, boolean var1, float var2, float var3, float var4, int var5, float var6, String var7) {
      if (var7 != null && !var7.isEmpty()) {
         var0.text(var1, var4, var2, var3, var5, var6, var7);
      }
   }

   private static float clamp(float var0) {
      return var0 < 0.0F ? 0.0F : Math.min(var0, 1.0F);
   }

   private static float easeOut(float var0) {
      var0 = clamp(var0);
      return 1.0F - (1.0F - var0) * (1.0F - var0) * (1.0F - var0);
   }

   private static float easeIn(float var0) {
      var0 = clamp(var0);
      return var0 * var0;
   }

   private static float hash(int var0, int var1) {
      return VipMenu.hash(var0, var1);
   }

   static String greeting() {
      int var0 = LocalTime.now().getHour();
      if (var0 >= 5 && var0 < 12) {
         return "Good morning";
      } else if (var0 >= 12 && var0 < 18) {
         return "Good afternoon";
      } else {
         return var0 >= 18 && var0 < 23 ? "Good evening" : "Good night";
      }
   }

   static String motivation() {
      int var0 = (LocalDate.now().getDayOfYear() + LocalDate.now().getYear()) % MOTIVATION.length;
      return MOTIVATION[var0];
   }

   private static String duration(long var0) {
      long var2 = var0 / 3600L;
      long var4 = var0 % 3600L / 60L;
      if (var2 > 0L) {
         return var2 + "h " + var4 + "m";
      } else {
         return var4 > 0L ? var4 + " min" : var0 + " sec";
      }
   }

   private static String typed(String var0, float var1, float var2, float var3) {
      int var4 = (int)Math.max(0.0F, Math.min(var0.length(), (var1 - var2) * var3));
      return var0.substring(0, var4);
   }

   private static float sinceOpen(float var0) {
      if (t0 < 0.0F || var0 < lastT - 0.5F) {
         t0 = var0;
      }

      lastT = var0;
      return var0 - t0;
   }

   public static void card(Gfx var0, float var1, float var2, String var3) {
      maybeSave();
      if (var3 == null || var3.isEmpty()) {
         var3 = "Player";
      }

      float var4 = curW > 0.0F ? curW : 1280.0F * var1;
      float var5 = sinceOpen(var2);
      float var6 = easeOut(var5 / 0.7F);
      float var7 = clamp(var5 / 0.5F);
      String var8 = greeting() + ",";
      String var9 = motivation();
      String[] var10 = new String[]{"PLAYTIME TODAY", "LAUNCHES", "STREAK"};
      String[] var11 = new String[]{duration(playedSeconds()), Long.toString(launches), streak + (streak == 1 ? " day" : " days")};
      float var12 = 15.0F * var1;
      float var13 = 28.0F * var1;
      float var14 = 13.5F * var1;
      float var15 = 10.5F * var1;
      float var16 = 14.0F * var1;
      float var17 = var0.textWidth(false, var12, var8);
      float var18 = var0.textWidth(true, var13, var3);
      float var19 = var0.textWidth(false, var14, var9);
      float var20 = Math.max(var17 + 8.0F * var1 + var18, var19);
      float var21 = 0.0F;
      float var22 = 0.0F;

      for (int var23 = 0; var23 < 3; var23++) {
         var21 = Math.max(var21, var0.textWidth(false, var15, var10[var23]));
         var22 = Math.max(var22, var0.textWidth(false, var16, var11[var23]));
      }

      float var52 = var21 + 14.0F * var1 + var22 + 18.0F * var1;
      float var24 = 82.0F * var1;
      float var25 = var24 + var20 + 34.0F * var1 + var52 + 20.0F * var1;
      float var26 = 76.0F * var1;
      float var27 = Math.round((var4 - var25) / 2.0F);
      float var28 = Math.round(10.0F * var1 - (1.0F - var6) * 40.0F * var1);
      cardX = var27;
      cardY = var28;
      cardW = var25;
      cardH = var26;
      float var29 = var7;
      float var30 = 14.0F * var1;
      var0.rectFill(var27 + 3.0F * var1, var28 + 4.0F * var1, var27 + var25 + 3.0F * var1, var28 + var26 + 4.0F * var1, -16777216, 0.4F * var29, var30);
      var0.rectFill(var27, var28, var27 + var25, var28 + var26, -16053488, 0.86F * var29, var30);
      var0.rectGrad(var27 + 2.0F * var1, var28 + 2.0F * var1, var27 + var25 - 2.0F * var1, var28 + 30.0F * var1, -12837269, -12837269, 0, 0, 0.36F * var29);
      float var31 = var2 * 0.22F % 1.8F - 0.4F;
      if (var31 > 0.0F && var31 < 1.0F) {
         float var32 = var27 + (var25 - 60.0F * var1) * var31;
         float var33 = 0.1F * var29 * (float)Math.sin(var31 * Math.PI);
         var0.rectGrad(var32, var28 + 2.0F * var1, var32 + 30.0F * var1, var28 + var26 - 2.0F * var1, 16771488, -5728, -5728, 16771488, var33);
         var0.rectGrad(var32 + 30.0F * var1, var28 + 2.0F * var1, var32 + 60.0F * var1, var28 + var26 - 2.0F * var1, -5728, 16771488, 16771488, -5728, var33);
      }

      float var53 = 0.72F + 0.25F * (float)Math.sin(var2 * 2.0);
      var0.rect(var27, var28, var27 + var25, var28 + var26, -7386894, var53 * var29, var30, 1.6F * var1);
      var0.rect(
         var27 + 3.5F * var1,
         var28 + 3.5F * var1,
         var27 + var25 - 3.5F * var1,
         var28 + var26 - 3.5F * var1,
         -10871368,
         0.3F * var29,
         var30 - 3.0F * var1,
         1.0F * var1
      );
      float var54 = var27 + 38.0F * var1;
      float var34 = var28 + var26 / 2.0F;
      float var35 = 0.85F + 0.15F * (float)Math.sin(var2 * 2.4);
      var0.circleFill(var54, var34, 30.0F * var1 * var35, -7386894, 0.1F * var29);
      var0.circleFill(var54, var34, 22.0F * var1 * var35, -5728, 0.1F * var29);
      VipMenu.crown(var0, var54, var34 - 1.5F * var1, 44.0F * var1 * (0.97F + 0.03F * (float)Math.sin(var2 * 2.4)), var29, var2);
      float var36 = var27 + var24;
      float var37 = 0.35F;
      float var38 = var37 + var8.length() / 32.0F;
      float var39 = var38 + var3.length() / 22.0F + 0.15F;
      String var40 = typed(var8, var5, var37, 32.0F);
      String var41 = typed(var3, var5, var38, 22.0F);
      String var42 = typed(var9, var5, var39, 40.0F);
      float var43 = var28 + 11.0F * var1;
      txt(var0, false, var36, var43 + 11.0F * var1, var12, -5728, 0.98F * var29, var40);
      float var44 = var36 + var17 + 8.0F * var1;
      txt(var0, true, var44 + 1.2F * var1, var43 + 1.2F * var1, var13, -16777216, 0.6F * var29, var41);
      txt(var0, true, var44, var43, var13, -1, var29, var41);
      txt(var0, false, var36, var28 + 49.0F * var1, var14, -2858, 0.92F * var29, var42);
      float var45 = var39 + var9.length() / 40.0F;
      if (var5 < var45 + 2.5F && (int)(var5 * 2.2F) % 2 == 0) {
         float var46 = var0.textWidth(false, var14, var42);
         var0.rectFill(
            var36 + var46 + 2.0F * var1, var28 + 49.0F * var1, var36 + var46 + 4.5F * var1, var28 + 49.0F * var1 + var14, -7386894, 0.9F * var29, 0.0F
         );
      }

      float var55 = var27 + var25 - var52 - 20.0F * var1;
      float var47 = clamp((var5 - var45) / 0.5F);
      var0.rectGrad(
         var55 - 16.0F * var1, var28 + 12.0F * var1, var55 - 14.6F * var1, var28 + var26 - 12.0F * var1, 15911244, 15911244, -7386894, -7386894, 0.0F
      );
      var0.rectFill(var55 - 16.0F * var1, var28 + 14.0F * var1, var55 - 14.8F * var1, var28 + var26 - 14.0F * var1, -7386894, 0.45F * var47 * var29, 0.0F);

      for (int var48 = 0; var48 < 3; var48++) {
         float var49 = clamp((var5 - (var45 + 0.05F + var48 * 0.18F)) / 0.4F) * var29;
         float var50 = var28 + 11.0F * var1 + var48 * 18.0F * var1;
         txt(var0, false, var55, var50 + 2.0F * var1, var15, -7386894, 0.85F * var49, var10[var48]);
         float var51 = var55 + var21 + 14.0F * var1;
         if (var48 == 2) {
            flame(var0, var51 + 4.0F * var1, var50 + 8.5F * var1, 5.2F * var1, var2, var49);
            var51 += 14.0F * var1;
         }

         txt(var0, false, var51, var50, var16, -1, 0.98F * var49, var11[var48]);
      }
   }

   private static void flame(Gfx var0, float var1, float var2, float var3, float var4, float var5) {
      float var6 = 1.0F + 0.12F * (float)Math.sin(var4 * 9.0) + 0.06F * (float)Math.sin(var4 * 15.0);
      var0.circleFill(var1, var2, var3 * 1.5F * var6, -26066, 0.14F * var5);
      var0.tri(
         var1 - var3 * 0.62F,
         var2 + var3 * 0.55F,
         var1 + var3 * 0.62F,
         var2 + var3 * 0.55F,
         var1 + 0.12F * var3 * (float)Math.sin(var4 * 7.0),
         var2 - var3 * 1.35F * var6,
         -26066,
         0.95F * var5
      );
      var0.circleFill(var1, var2 + var3 * 0.35F, var3 * 0.62F, -26066, 0.95F * var5);
      var0.tri(var1 - var3 * 0.34F, var2 + var3 * 0.55F, var1 + var3 * 0.34F, var2 + var3 * 0.55F, var1, var2 - var3 * 0.45F * var6, -7558, 0.95F * var5);
   }

   public static void extras(Gfx var0, float var1, float var2, float var3, float var4) {
      curW = var1;
      curH = var2;

      try {
         VipMenuPatch.extras(var0, var1, var2, var3, var4);
      } catch (Throwable var12) {
      }

      for (int var5 = 0; var5 < 46; var5++) {
         float var6 = 0.018F + 0.03F * hash(var5, 3);
         float var7 = hash(var5, 1) * var1 + 14.0F * var3 * (float)Math.sin(var4 * 0.7 + var5);
         float var8 = (hash(var5, 2) + var4 * var6) % 1.0F * (var2 + 20.0F * var3) - 10.0F * var3;
         float var9 = 0.45F + 0.55F * (float)Math.sin(var4 * (1.5 + 2.0F * hash(var5, 4)) + var5 * 1.7);
         float var10 = (0.9F + 1.6F * hash(var5, 5)) * var3;
         var0.circleFill(var7, var8, var10 * 2.4F, -7386894, 0.05F * Math.max(0.0F, var9));
         var0.circleFill(var7, var8, var10, -5728, 0.55F * Math.max(0.15F, var9));
      }

      if (!(cardW <= 0.0F)) {
         try {
            thread(var0, var1, var2, var3, var4);
         } catch (Throwable var11) {
         }
      }
   }

   private static void thread(Gfx var0, float var1, float var2, float var3, float var4) {
      float var5 = sinceOpen(var4);
      float var6 = var1 / 2.0F;
      float var7 = var2 * 0.275F;

      try {
         DuskMenu.Layout var8 = DuskMenu.layout(var1, var2, var3);
         var6 = var8.cx();
         var7 = var8.sunY();
      } catch (Throwable var21) {
      }

      float var22 = cardX + cardW * 0.5F;
      float var9 = cardY + cardH + 3.0F * var3;
      float var10 = var6;
      float var11 = var7 - 40.0F * var3;
      if (var11 < var9 + 10.0F * var3) {
         var11 = var9 + 10.0F * var3;
      }

      float var12 = easeOut((var5 - 1.8F) / 1.2F);
      if (!(var12 <= 0.0F)) {
         byte var13 = 24;
         float var14 = var22;
         float var15 = var9;

         for (int var16 = 1; var16 <= var13; var16++) {
            float var17 = (float)var16 / var13;
            if (var17 > var12) {
               break;
            }

            float var18 = var22 + (var10 - var22) * var17 + 10.0F * var3 * (float)Math.sin(var17 * Math.PI * 2.0);
            float var19 = var9 + (var11 - var9) * var17;
            float var20 = 0.25F + 0.75F * (var17 / Math.max(var12, 0.01F));
            var0.line(var14, var15, var18, var19, -7386894, 0.16F * var20, 5.0F * var3);
            var0.line(var14, var15, var18, var19, -5728, 0.75F * var20, 1.6F * var3);
            var14 = var18;
            var15 = var19;
         }

         if (var12 < 1.0F) {
            var0.circleFill(var14, var15, 9.0F * var3, -5728, 0.22F);
            var0.circleFill(var14, var15, 3.4F * var3, -1, 0.95F);
         } else {
            float var23 = var4 * 0.35F % 1.0F;
            float var24 = var22 + (var10 - var22) * var23 + 10.0F * var3 * (float)Math.sin(var23 * Math.PI * 2.0);
            float var25 = var9 + (var11 - var9) * var23;
            var0.circleFill(var24, var25, 7.0F * var3, -5728, 0.18F);
            var0.circleFill(var24, var25, 2.6F * var3, -1, 0.85F);
            float var26 = var5 - 3.0F;
            if (var26 > 0.0F && var26 < 1.2F) {
               float var27 = var26 / 1.2F;
               var0.circle(var6, var7, (60.0F + 120.0F * var27) * var3, -5728, 0.55F * (1.0F - var27), 2.2F * var3);
               var0.circle(var6, var7, (40.0F + 90.0F * var27) * var3, -7386894, 0.35F * (1.0F - var27), 1.4F * var3);
            }
         }
      }
   }

   public static void introExtras(Gfx var0, float var1, float var2, float var3, float var4, String var5) {
      float var6 = var1 / 2.0F;
      float var7 = var2 / 2.0F - 10.0F * var3;
      float var8 = var6;
      float var9 = var7 - 40.0F * var3;
      if (var4 < 2.0F) {
         for (int var10 = 0; var10 < 64; var10++) {
            float var11 = hash(var10, 7) * 0.7F;
            float var12 = easeIn((var4 - var11) / 1.2F);
            if (!(var12 <= 0.0F) && !(var12 >= 1.0F)) {
               float var13 = hash(var10, 8) * 6.2832F;
               float var14 = Math.max(var1, var2) * (0.55F + 0.25F * hash(var10, 9));
               float var15 = var8 + (float)Math.cos(var13) * var14;
               float var16 = var9 + (float)Math.sin(var13) * var14 * 0.6F;
               float var17 = var15 + (var8 - var15) * var12;
               float var18 = var16 + (var9 - var16) * var12;
               float var19 = Math.max(0.0F, var12 - 0.08F);
               float var20 = var15 + (var8 - var15) * var19;
               float var21 = var16 + (var9 - var16) * var19;
               float var22 = 0.9F * (float)Math.sin(var12 * Math.PI * 0.5 + 0.2F);
               var0.line(var20, var21, var17, var18, -7386894, 0.35F * var22, 2.6F * var3);
               var0.circleFill(var17, var18, 2.4F * var3, -5728, var22);
               var0.circleFill(var17, var18, 6.0F * var3, -7386894, 0.1F * var22);
            }
         }
      }

      float var23 = (var4 - 1.85F) / 0.75F;
      if (var23 > 0.0F && var23 < 1.0F) {
         float var24 = 1.0F - var23;
         var0.circleFill(var8, var9, (40.0F + 170.0F * var23) * var3, -5728, 0.2F * var24);
         var0.circle(var8, var9, (30.0F + 260.0F * var23) * var3, -1, 0.55F * var24, 2.4F * var3);
         var0.circle(var8, var9, (20.0F + 180.0F * var23) * var3, -7386894, 0.5F * var24, 1.6F * var3);
         var0.line(var8 - 280.0F * var3 * var23, var9, var8 + 280.0F * var3 * var23, var9, -1, 0.55F * var24, 2.0F * var3);
      }

      float var25 = (var4 - 2.6F) / 0.9F;
      if (var25 > 0.0F && var25 < 1.0F) {
         float var26 = var6 - 150.0F * var3 + 300.0F * var3 * var25;
         float var28 = 0.22F * (float)Math.sin(var25 * Math.PI);
         var0.quad(
            var26,
            var9 - 110.0F * var3,
            var26 + 30.0F * var3,
            var9 - 110.0F * var3,
            var26 - 40.0F * var3,
            var9 + 110.0F * var3,
            var26 - 70.0F * var3,
            var9 + 110.0F * var3,
            -5728,
            var28
         );
      }

      float var27 = easeOut((var4 - 2.9F) / 0.6F);
      if (var27 > 0.0F) {
         String var29 = var5 != null && !var5.isEmpty() ? var5 : "Player";
         String var30 = greeting() + ", " + var29;
         String var31 = motivation();
         float var32 = Math.min(var7 + 232.0F * var3, var2 - 110.0F * var3);
         float var33 = 22.0F * var3;
         float var34 = 15.0F * var3;
         float var35 = var0.textWidth(true, var33, var30);
         float var36 = var0.textWidth(false, var34, var31);
         float var37 = (1.0F - var27) * 10.0F * var3;
         txt(var0, true, var6 - var35 / 2.0F + 1.2F * var3, var32 + var37 + 1.2F * var3, var33, -16777216, 0.6F * var27, var30);
         txt(var0, true, var6 - var35 / 2.0F, var32 + var37, var33, -5728, var27, var30);
         txt(var0, false, var6 - var36 / 2.0F, var32 + var37 + 32.0F * var3, var34, -2858, 0.9F * var27, var31);
         float var38 = (Math.max(var35, var36) + 30.0F * var3) * var27;
         var0.rectGrad(
            var6 - var38 / 2.0F, var32 + var37 - 8.0F * var3, var6, var32 + var37 - 6.5F * var3, 15911244, -7386894, -7386894, 15911244, 0.8F * var27
         );
         var0.rectGrad(
            var6, var32 + var37 - 8.0F * var3, var6 + var38 / 2.0F, var32 + var37 - 6.5F * var3, -7386894, 15911244, 15911244, -7386894, 0.8F * var27
         );
      }
   }

   static {
      try {
         Properties var0 = new Properties();
         if (Files.exists(FILE)) {
            try (InputStream var1 = Files.newInputStream(FILE)) {
               var0.load(var1);
            }
         }

         LocalDate var7 = parse(var0.getProperty("lastStart"));
         launches = parseLong(var0.getProperty("launches")) + 1L;
         int var2 = (int)Math.max(0L, parseLong(var0.getProperty("streak")));
         if (var7 == null) {
            streak = 1;
         } else if (var7.equals(today)) {
            streak = Math.max(1, var2);
         } else if (var7.equals(today.minusDays(1L))) {
            streak = Math.max(1, var2) + 1;
         } else {
            streak = 1;
         }

         LocalDate var3 = parse(var0.getProperty("playDay"));
         baseSeconds = today.equals(var3) ? parseLong(var0.getProperty("playSeconds")) : 0L;
         save();
         Runtime.getRuntime().addShutdownHook(new Thread(VipMenuPatch2::save, "vexor-stats-save"));
      } catch (Throwable var6) {
      }

      t0 = -1.0F;
      lastT = -1.0F;
      curW = 0.0F;
      curH = 0.0F;
   }
}
