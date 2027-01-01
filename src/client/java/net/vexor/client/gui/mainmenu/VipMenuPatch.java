package net.vexor.client.gui.mainmenu;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class VipMenuPatch {
   private static final boolean GOLD_LEFT = true;
   private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("EEE dd.MM.yyyy  |  HH:mm:ss", Locale.ENGLISH);
   private static long lastSecond = Long.MIN_VALUE;
   private static String clockCache = "";
   private static String greetCache = "";

   private VipMenuPatch() {
   }

   private static void refresh() {
      long var0 = System.currentTimeMillis() / 1000L;
      if (var0 != lastSecond) {
         lastSecond = var0;
         clockCache = "VIP MEMBER  |  " + FMT.format(LocalDateTime.now());
         greetCache = VipMenu.greeting() + ",";
      }
   }

   public static String clock() {
      refresh();
      return clockCache;
   }

   public static String greet() {
      refresh();
      return greetCache;
   }

   private static float snap(float var0) {
      return Math.round(var0);
   }

   public static void card(Gfx var0, float var1, float var2, String var3) {
      String var4 = greet();
      String var5 = clock();
      if (var3 == null || var3.isEmpty()) {
         var3 = "Player";
      }

      float var6 = 23.0F * var1;
      float var7 = 40.0F * var1;
      float var8 = 17.0F * var1;
      float var9 = var0.textWidth(false, var6, var4);
      float var10 = var0.textWidth(true, var7, var3);
      float var11 = var0.textWidth(false, var8, var5);
      float var12 = snap(110.0F * var1);
      float var13 = snap(80.0F * var1);
      float var14 = 122.0F * var1;
      float var15 = var12 + 92.0F * var1;
      float var16 = 92.0F * var1 + Math.max(Math.max(var9, var10), var11) + 28.0F * var1;
      float var17 = 14.0F * var1;
      var0.rectFill(var12 + 3.0F * var1, var13 + 4.0F * var1, var12 + var16 + 3.0F * var1, var13 + var14 + 4.0F * var1, -16777216, 0.35F, var17);
      var0.rectFill(var12, var13, var12 + var16, var13 + var14, -15594234, 0.8F, var17);
      float var18 = 36.0F * var1;
      var0.rectGrad(var12 + 2.0F * var1, var13 + 2.0F * var1, var12 + var16 - 2.0F * var1, var13 + var18, -13561493, -13561493, 7031314, 7031314, 0.55F);
      float var19 = var2 * 0.18F % 1.6F - 0.3F;
      float var20 = var12 + (var16 - 40.0F * var1) * var19;
      if (var19 > 0.0F && var19 < 1.0F) {
         float var21 = (float)Math.sin(var19 * Math.PI) * 0.5F;
         var0.rectGrad(var20, var13 + 2.0F * var1, var20 + 40.0F * var1, var13 + var18, 16771488, -5728, -5728, 16771488, var21 * 0.5F);
      }

      float var24 = 0.65F + 0.3F * (float)Math.sin(var2 * 2.0);
      var0.rect(var12, var13, var12 + var16, var13 + var14, -7319562, var24, var17, 1.8F * var1);
      float var22 = var12 + 44.0F * var1;
      float var23 = var13 + var14 / 2.0F;
      var0.circleFill(var22, var23, 38.0F * var1, -7319562, 0.1F);
      VipMenu.crown(var0, var22, var23 - 2.0F * var1, 58.0F * var1, 1.0F, var2);
      var0.text(false, var6, snap(var15), snap(var13 + 7.0F * var1), -5728, 0.98F, var4);
      var0.text(true, var7, snap(var15 + 1.2F * var1), snap(var13 + 46.0F * var1 + 1.2F * var1), -16777216, 0.6F, var3);
      var0.text(true, var7, snap(var15), snap(var13 + 46.0F * var1), -1, 1.0F, var3);
      var0.text(false, var8, snap(var15), snap(var13 + var14 - 26.0F * var1), -7319562, 0.98F, var5);
   }

   public static void vEmblem(Gfx var0, float var1, float var2, float var3, float var4, float var5) {
      float var6 = var3 * 0.95F;
      float[][] var7 = new float[][]{{-0.5F, -0.5F}, {-0.17F, -0.5F}, {0.03F, 0.22F}, {0.0F, 0.52F}};
      float var8 = var2 - 0.5F * var3;
      float var9 = var2 + 0.5F * var3;
      var0.circleFill(var1, var2, var3 * 0.85F, -7319562, 0.06F * var4);
      var0.circleFill(var1, var2, var3 * 0.6F, -5728, 0.07F * var4);

      for (int var10 = 0; var10 < 2; var10++) {
         boolean var11 = var10 == 0;
         float var12 = var10 == 0 ? 1.0F : -1.0F;
         float[] var13 = new float[4];
         float[] var14 = new float[4];

         for (int var15 = 0; var15 < 4; var15++) {
            var13[var15] = var1 + var12 * var7[var15][0] * var6;
            var14[var15] = var2 + var7[var15][1] * var3;
         }

         int var24 = var11 ? -5728 : -12959408;
         int var16 = var11 ? -7319562 : -14473164;
         int var17 = var11 ? -13563014 : -15789544;
         int var18 = var11 ? -5728 : -7319562;
         var0.tri(var13[0], var14[0], var13[1], var14[1], var13[2], var14[2], var24, var4);
         var0.tri(var13[0], var14[0], var13[2], var14[2], var13[3], var14[3], var16, var4);
         var0.line(var13[0], var14[0], var13[3], var14[3], var17, var4, Math.max(1.0F, var3 * 0.012F));
         var0.line(var13[0], var14[0], var13[1], var14[1], var18, var4, Math.max(1.0F, var3 * 0.012F));
         var0.line(var13[1], var14[1], var13[2], var14[2], var17, var4 * 0.8F, Math.max(1.0F, var3 * 0.01F));
         if (var11) {
            float var19 = var5 * 0.35F % 2.2F;
            if (var19 < 1.0F) {
               float var20 = var13[0] + (var13[3] - var13[0]) * var19;
               float var21 = var14[0] + (var14[3] - var14[0]) * var19;
               float var22 = (float)Math.sin(var19 * Math.PI);
               var0.circleFill(var20, var21, var3 * 0.06F, -1, 0.55F * var22 * var4);
               var0.circleFill(var20, var21, var3 * 0.025F, -1, 0.9F * var22 * var4);
            }
         }
      }

      var0.tri(var1 - 0.17F * var6, var9, var1 + 0.17F * var6, var9, var1, var2 + 0.22F * var3, -15068666, 0.55F * var4);
      float var23 = 0.6F + 0.4F * (float)Math.sin(var5 * 4.0);
      VipMenu.star4(var0, var1 - 0.5F * var6, var8, var3 * 0.12F * var23, -1, var4);
      VipMenu.star4(var0, var1 + 0.5F * var6, var8, var3 * 0.12F * (1.2F - var23), -1, var4);
      VipMenu.star4(var0, var1, var9, var3 * 0.1F * var23, -5728, var4);
   }

   public static void extras(Gfx var0, float var1, float var2, float var3, float var4) {
      float var5 = 9.0F;
      float var6 = var4 % var5 / 1.1F;
      if (var6 >= 0.0F && var6 < 1.0F) {
         int var7 = (int)(var4 / var5);
         float var8 = var1 * (0.15F + 0.6F * VipMenu.hash(var7, 11));
         float var9 = var2 * (0.05F + 0.18F * VipMenu.hash(var7, 12));
         float var10 = 260.0F * var3;
         float var11 = 110.0F * var3;
         float var12 = var8 + var10 * var6;
         float var13 = var9 + var11 * var6;
         float var14 = (float)Math.sin(var6 * Math.PI);

         for (int var15 = 0; var15 < 8; var15++) {
            float var16 = var15 / 8.0F;
            var0.line(
               var12 - var10 * 0.18F * var16,
               var13 - var11 * 0.18F * var16,
               var12 - var10 * 0.18F * (var16 + 0.125F),
               var13 - var11 * 0.18F * (var16 + 0.125F),
               -5728,
               var14 * (1.0F - var16) * 0.8F,
               Math.max(1.0F, 2.2F * var3 * (1.0F - var16))
            );
         }

         var0.circleFill(var12, var13, 2.4F * var3, -1, var14);
      }

      for (int var17 = 0; var17 < 24; var17++) {
         float var18 = VipMenu.hash(var17, 21);
         float var19 = VipMenu.hash(var17, 22);
         float var20 = 0.01F + 0.02F * VipMenu.hash(var17, 23);
         float var21 = var18 * var1 + (float)Math.sin(var4 * 0.6 + var17) * 12.0F * var3;
         float var22 = var2 - (var19 + var4 * var20) % 1.0F * var2;
         float var23 = 0.15F + 0.25F * (float)Math.sin(var4 * 1.5 + var17 * 1.7) * (float)Math.sin(var4 * 1.5 + var17 * 1.7);
         var0.circleFill(var21, var22, (1.0F + 1.4F * VipMenu.hash(var17, 24)) * var3, -7319562, var23);
      }
   }
}
