package net.vexor.client.gui.mainmenu;

import imgui.ImDrawList;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.vexor.client.gui.ThemeImages;

public final class VexMenu {
   static final int GOLD = -2838694;
   static final int GOLD_L = -795494;
   static final int GOLD_D = -7706068;
   static final int CREAM = -726051;
   static final int INK = -16316918;
   static final int INK2 = -15856887;
   static final int BLACK = -16777216;
   static final int GREY = -6647416;
   private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
   private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN);
   private static String timeCache = "";
   private static String dateCache = "";
   private static long cacheAt;
   static volatile boolean disabled;

   private VexMenu() {
   }

   static float clamp(float var0) {
      return var0 < 0.0F ? 0.0F : (var0 > 1.0F ? 1.0F : var0);
   }

   static float smooth(float var0) {
      var0 = clamp(var0);
      return var0 * var0 * (3.0F - 2.0F * var0);
   }

   static float easeOut(float var0) {
      var0 = clamp(var0);
      float var1 = 1.0F - var0;
      return 1.0F - var1 * var1 * var1;
   }

   static float seg(float var0, float var1, float var2) {
      return clamp((var0 - var1) / (var2 - var1));
   }

   static float hash(int var0, int var1) {
      int var2 = var0 * 374761393 + var1 * 664743403;
      var2 = (var2 ^ var2 >>> 13) * 1266834673;
      return ((var2 ^ var2 >>> 16) & 16777215) / 1.6777215E7F;
   }

   static void diamond(Gfx var0, float var1, float var2, float var3, int var4, float var5) {
      var0.quad(var1, var2 - var3, var1 + var3, var2, var1, var2 + var3, var1 - var3, var2, var4, var5);
   }

   static void diamondLine(Gfx var0, float var1, float var2, float var3, int var4, float var5, float var6) {
      var0.line(var1, var2 - var3, var1 + var3, var2, var4, var5, var6);
      var0.line(var1 + var3, var2, var1, var2 + var3, var4, var5, var6);
      var0.line(var1, var2 + var3, var1 - var3, var2, var4, var5, var6);
      var0.line(var1 - var3, var2, var1, var2 - var3, var4, var5, var6);
   }

   static void diamondTrace(Gfx var0, float var1, float var2, float var3, float var4, int var5, float var6, float var7) {
      float[] var8 = new float[]{var1, var1 + var3, var1, var1 - var3, var1};
      float[] var9 = new float[]{var2 - var3, var2, var2 + var3, var2, var2 - var3};
      float var10 = clamp(var4) * 4.0F;

      for (int var11 = 0; var11 < 4 && var10 > 0.0F; var11++) {
         float var12 = Math.min(1.0F, var10);
         var0.line(
            var8[var11],
            var9[var11],
            var8[var11] + (var8[var11 + 1] - var8[var11]) * var12,
            var9[var11] + (var9[var11 + 1] - var9[var11]) * var12,
            var5,
            var6,
            var7
         );
         var10--;
      }
   }

   static void glow(Gfx var0, float var1, float var2, float var3, int var4, float var5, int var6) {
      for (int var7 = var6; var7 >= 1; var7--) {
         float var8 = (float)var7 / var6;
         var0.circleFill(var1, var2, var3 * var8, var4, var5 / var6 * 1.6F * (1.15F - var8));
      }
   }

   static float spacedWidth(Gfx var0, boolean var1, float var2, String var3, float var4) {
      float var5 = 0.0F;

      for (int var6 = 0; var6 < var3.length(); var6++) {
         var5 += var0.textWidth(var1, var2, var3.substring(var6, var6 + 1)) + (var6 < var3.length() - 1 ? var4 : 0.0F);
      }

      return var5;
   }

   static void spaced(Gfx var0, boolean var1, float var2, float var3, float var4, float var5, int var6, float var7, String var8, float var9) {
      float var10 = var3 - spacedWidth(var0, var1, var2, var8, var5) * 0.5F;
      int var11 = var8.length();

      for (int var12 = 0; var12 < var11; var12++) {
         String var13 = var8.substring(var12, var12 + 1);
         float var14 = var7 * clamp(var9 * (var11 + 2) - var12);
         if (var14 > 0.003F) {
            var0.text(var1, var2, var10, var4 + (1.0F - var14 / Math.max(var7, 0.001F)) * var2 * 0.35F, var6, var14, var13);
         }

         var10 += var0.textWidth(var1, var2, var13) + var5;
      }
   }

   static void textC(Gfx var0, boolean var1, float var2, float var3, float var4, int var5, float var6, String var7) {
      var0.text(var1, var2, var3 - var0.textWidth(var1, var2, var7) * 0.5F, var4, var5, var6, var7);
   }

   static String greeting() {
      try {
         return VipMenuPatch2.greeting();
      } catch (Throwable var1) {
         return "Good evening";
      }
   }

   static String motivation() {
      try {
         return VipMenuPatch2.motivation();
      } catch (Throwable var1) {
         return "";
      }
   }

   private static void refreshClock() {
      long var0 = System.currentTimeMillis();
      if (var0 - cacheAt >= 1000L || timeCache.isEmpty()) {
         cacheAt = var0;
         LocalDateTime var2 = LocalDateTime.now();
         timeCache = var2.format(TIME);
         dateCache = var2.format(DATE);
      }
   }

   public static void backdrop(
      ImDrawList var0, float var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9, float var10
   ) {
      try {
         backdrop(new VipMenu.ImGfx(null, var0), var1, var2, var3, var4, var6, var7, var8, var9, var10);
      } catch (Throwable var12) {
         var0.addRectFilled(0.0F, 0.0F, var1, var2, -16119801);
      }
   }

   public static void backdrop(Gfx var0, float var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9) {
      var0.rectGrad(0.0F, 0.0F, var1, var2 * 0.6F, -15922680, -15922680, -16251126, -16251126, 1.0F);
      var0.rectGrad(0.0F, var2 * 0.6F - 1.0F, var1, var2, -16251126, -16251126, -16579837, -16579837, 1.0F);
      float var10 = Math.max(-1.0F, Math.min(1.0F, var8)) * 14.0F * var3;
      float var11 = Math.max(-1.0F, Math.min(1.0F, var9)) * 8.0F * var3;
      if (Float.isNaN(var10)) {
         var10 = 0.0F;
      }

      if (Float.isNaN(var11)) {
         var11 = 0.0F;
      }

      float var12 = (float)Math.sin(var4 * 0.25F) * 0.05F;

      for (int var13 = 0; var13 < 7; var13++) {
         float var14 = -0.55F + var13 * 0.18333334F + var12 * (var13 % 2 == 0 ? 1 : -1);
         float var15 = var2 * 1.15F;
         float var16 = 0.035F + 0.02F * hash(var13, 3);
         float var17 = var5 - var10 * 0.3F;
         float var18 = -var2 * 0.12F;
         float var19 = 0.016F + 0.01F * (float)Math.sin(var4 * 0.6F + var13 * 1.7F);
         var0.tri(
            var17,
            var18,
            var17 + (float)Math.sin(var14 - var16) * var15,
            var18 + (float)Math.cos(var14 - var16) * var15,
            var17 + (float)Math.sin(var14 + var16) * var15,
            var18 + (float)Math.cos(var14 + var16) * var15,
            -7907628,
            Math.max(0.006F, var19)
         );
      }

      glow(var0, var5 - var10 * 0.5F, var6 - var11 * 0.5F, var7 * 2.4F, -10143816, 0.2F, 18);
      glow(var0, var5 - var10 * 0.5F, var6 - var11 * 0.5F, var7 * 1.1F, -4549901, 0.1F, 10);

      for (int var25 = 0; var25 < 4; var25++) {
         float var27 = var2 * (0.7F + var25 * 0.07F);
         float var29 = (14.0F + var25 * 6.0F) * var3;
         float var31 = 0.18F + var25 * 0.07F;
         float var33 = 0.0F;
         float var35 = 0.0F;
         byte var37 = 72;

         for (int var20 = 0; var20 <= var37; var20++) {
            float var21 = (float)var20 / var37;
            float var22 = var21 * var1;
            float var23 = var27
               + var11 * (0.4F + var25 * 0.2F)
               + (float)Math.sin(var21 * 6.28F * (1.1F + var25 * 0.35F) + var4 * var31 + var25) * var29
               + (float)Math.sin(var21 * 3.1F - var4 * var31 * 0.7F + var25 * 2.1F) * var29 * 0.6F;
            if (var20 > 0) {
               float var24 = (float)Math.sin(var21 * Math.PI);
               var0.line(var33, var35, var22, var23, -7907628, (0.05F + 0.035F * (3 - var25)) * var24, (1.1F + 0.25F * (3 - var25)) * var3);
            }

            var33 = var22;
            var35 = var23;
         }
      }

      for (int var26 = 0; var26 < 46; var26++) {
         float var28 = 0.3F + hash(var26, 7) * 0.7F;
         float var30 = (6.0F + 14.0F * var28) * var3;
         float var32 = hash(var26, 1) * var1 + (float)Math.sin(var4 * 0.3F + var26) * 12.0F * var3 - var10 * var28;
         float var34 = var2 - (hash(var26, 2) * (var2 + 80.0F * var3) + var4 * var30) % (var2 + 80.0F * var3) + 40.0F * var3 - var11 * var28;
         float var36 = (1.2F + hash(var26, 4) * (var26 % 5 == 0 ? 7.0F : 2.6F)) * var3;
         float var38 = 0.55F + 0.45F * (float)Math.sin(var4 * (0.8F + hash(var26, 5) * 2.0F) + var26 * 3.0F);
         float var39 = (var26 % 5 == 0 ? 0.07F : 0.22F) * var28 * var38;
         if (var26 % 5 == 0) {
            glow(var0, var32, var34, var36 * 2.2F, -7907628, var39 * 1.5F, 5);
         }

         var0.circleFill(var32, var34, var36, var26 % 3 == 0 ? -4549901 : -7907628, var39);
      }
   }

   public static void emblem(MenuContext var0, float var1, float var2, float var3, float var4) {
      try {
         VipMenu.ImGfx var5 = new VipMenu.ImGfx(var0, var0.bg());
         float var6 = var0.intro(0.05F);
         float var7 = emblem(var5, var0.scale(), var0.time(), var1, var2, var3, var4, var6);
         ThemeImages.Texture var8 = var0.head();
         if (var8 != null && var6 > 0.01F) {
            float var9 = var7 * 0.5F;
            var0.image(var0.bg(), var8, var1 - var9, var2 - var9, var1 + var9, var2 + var9, -1, var6);
            var5.rect(var1 - var9, var2 - var9, var1 + var9, var2 + var9, -7907628, 0.75F * var6, 2.0F * var0.scale(), 1.5F * var0.scale());
         }
      } catch (Throwable var10) {
         disabled = true;
      }
   }

   public static float emblem(Gfx var0, float var1, float var2, float var3, float var4, float var5, float var6, float var7) {
      float var8 = Math.min(var5 * 0.36F, Math.max(36.0F * var1, (var6 - var4) * 0.6F));
      float var9 = easeOut(var7);
      float var10 = 1.0F + 0.015F * (float)Math.sin(var2 * 1.3F);
      glow(var0, var3, var4, var8 * 1.6F, -7907628, 0.16F * var9, 12);
      var0.circle(var3, var4, var8 * 1.34F * var10, -7907628, 0.2F * var9, 1.0F * var1);
      var0.circle(var3, var4, var8 * 1.42F, -11654518, 0.18F * var9, 1.0F * var1);
      byte var11 = 36;
      float var12 = var2 * 0.12F;

      for (int var13 = 0; var13 < var11; var13++) {
         float var14 = var12 + var13 * (6.2832F / var11);
         float var15 = var14 + 0.07F;
         float var16 = var8 * 1.54F;
         float var17 = (var13 % 3 == 0 ? 0.55F : 0.22F) * var9;
         var0.line(
            var3 + (float)Math.cos(var14) * var16,
            var4 + (float)Math.sin(var14) * var16,
            var3 + (float)Math.cos(var15) * var16,
            var4 + (float)Math.sin(var15) * var16,
            -7907628,
            var17,
            1.4F * var1
         );
      }

      float var23 = -var2 * 0.35F;

      for (int var24 = 0; var24 < 2; var24++) {
         float var26 = var23 + var24 * 3.1416F;
         byte var28 = 18;

         for (int var30 = 0; var30 < var28; var30++) {
            float var18 = var26 + var30 * 0.05F;
            float var19 = var18 + 0.05F;
            float var20 = (float)Math.sin((float)var30 / (var28 - 1) * Math.PI);
            var0.line(
               var3 + (float)Math.cos(var18) * var8 * 1.25F,
               var4 + (float)Math.sin(var18) * var8 * 1.25F,
               var3 + (float)Math.cos(var19) * var8 * 1.25F,
               var4 + (float)Math.sin(var19) * var8 * 1.25F,
               -4549901,
               0.75F * var20 * var9,
               2.0F * var1
            );
         }
      }

      float var25 = var8 * 1.15F;
      var0.quad(var3, var4 - var25, var3 + var25, var4, var3, var4 + var25, var3 - var25, var4, -16777216, 0.55F * var9);
      diamondLine(var0, var3, var4, var25, -7907628, 0.85F * var9, 1.6F * var1);
      diamondLine(var0, var3, var4, var25 * 0.92F, -11654518, 0.6F * var9, 1.0F * var1);
      diamond(var0, var3, var4 - var25, 4.0F * var1, -4549901, var9);
      diamond(var0, var3, var4 + var25, 4.0F * var1, -4549901, var9);
      diamond(var0, var3 - var25, var4, 3.0F * var1, -7907628, var9);
      diamond(var0, var3 + var25, var4, 3.0F * var1, -7907628, var9);
      float var27 = var8 * 0.5F;
      var0.rectFill(
         var3 - var27 - 4.0F * var1, var4 - var27 - 4.0F * var1, var3 + var27 + 4.0F * var1, var4 + var27 + 4.0F * var1, -16777216, 0.8F * var9, 3.0F * var1
      );
      float var29 = 17.0F * var1;
      float var31 = 7.0F * var1;
      float var32 = var6 - var29 * 0.55F;
      float var33 = spacedWidth(var0, true, var29, "VEXOR CLIENT", var31);
      float var34 = 46.0F * var1 * var9;
      var0.line(
         var3 - var33 * 0.5F - 14.0F * var1 - var34,
         var32 + var29 * 0.62F,
         var3 - var33 * 0.5F - 14.0F * var1,
         var32 + var29 * 0.62F,
         -7907628,
         0.55F * var9,
         1.0F * var1
      );
      var0.line(
         var3 + var33 * 0.5F + 14.0F * var1,
         var32 + var29 * 0.62F,
         var3 + var33 * 0.5F + 14.0F * var1 + var34,
         var32 + var29 * 0.62F,
         -7907628,
         0.55F * var9,
         1.0F * var1
      );
      diamond(var0, var3 - var33 * 0.5F - 14.0F * var1 - var34, var32 + var29 * 0.62F, 2.5F * var1, -7907628, var9);
      diamond(var0, var3 + var33 * 0.5F + 14.0F * var1 + var34, var32 + var29 * 0.62F, 2.5F * var1, -7907628, var9);
      spaced(var0, true, var29, var3, var32 + 2.0F * var1, var31, -16777216, 0.6F * var9, "VEXOR CLIENT", 1.0F);
      spaced(var0, true, var29, var3, var32, var31, -4549901, var9, "VEXOR CLIENT", 1.0F);
      float var21 = var2 * 0.18F % 1.0F * 1.6F - 0.3F;
      float var22 = var3 - var33 * 0.5F + var33 * var21;
      if (var21 > 0.0F && var21 < 1.0F) {
         glow(var0, var22, var32 + var29 * 0.55F, var29 * 1.2F, -2864, 0.22F * var9, 6);
      }

      return var8;
   }

   public static void pill(MenuFrame var0, float var1, float var2, float var3, float var4, float var5, float var6, float var7) {
      try {
         pill(new VipMenu.ImGfx(var0, var0.bg()), var0.scale(), var0.time(), var1, var2, var3, var4, var5, var6, var7);
      } catch (Throwable var9) {
         disabled = true;
      }
   }

   public static void pill(Gfx var0, float var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9) {
      if (!(var9 <= 0.003F)) {
         float var10 = clamp(var7);
         float var11 = clamp(var9);
         float var12 = 7.0F * var1;
         float var13 = -1.5F * var1 * var10;
         var4 += var13;
         var0.rectFill(var3 + 2.0F * var1, var4 + 4.0F * var1, var3 + var5 + 2.0F * var1, var4 + var6 + 5.0F * var1, -16777216, 0.45F * var11, var12);
         var0.rectFill(var3, var4, var3 + var5, var4 + var6, -15988216, 0.82F * var11, var12);
         var0.rectFill(var3 + 1.0F * var1, var4 + 1.0F * var1, var3 + var5 - 1.0F * var1, var4 + var6 * 0.48F, -14015976, (0.28F + 0.2F * var10) * var11, var12);
         var0.rectFill(var3, var4, var3 + var5, var4 + var6, -7907628, 0.07F * var10 * var11, var12);
         var0.rect(var3, var4, var3 + var5, var4 + var6, -7907628, (0.25F + 0.55F * var10) * var11, var12, 1.0F * var1);
         var0.rect(
            var3 + 3.0F * var1,
            var4 + 3.0F * var1,
            var3 + var5 - 3.0F * var1,
            var4 + var6 - 3.0F * var1,
            -11654518,
            (0.12F + 0.18F * var10) * var11,
            var12 * 0.7F,
            1.0F * var1
         );
         float var14 = (3.0F + 1.8F * var10) * var1;
         float var15 = 16.0F * var1 + 4.0F * var1 * (1.0F - var10);
         diamond(var0, var3 + var15, var4 + var6 * 0.5F, var14, -7907628, (0.35F + 0.6F * var10) * var11);
         diamond(var0, var3 + var5 - var15, var4 + var6 * 0.5F, var14, -7907628, (0.35F + 0.6F * var10) * var11);
         float var16 = var5 * (0.12F + 0.55F * easeOut(var10));
         var0.line(
            var3 + var5 * 0.5F - var16 * 0.5F,
            var4 + var6 - 1.5F * var1,
            var3 + var5 * 0.5F + var16 * 0.5F,
            var4 + var6 - 1.5F * var1,
            -4549901,
            (0.25F + 0.65F * var10) * var11,
            1.2F * var1
         );
         if (var8 > 0.0F && var8 < 1.0F) {
            float var17 = var3 + var5 * var8;
            float var18 = 0.1F * (float)Math.sin(var8 * Math.PI) * var11;
            var0.quad(
               var17 - 10.0F * var1,
               var4 + 2.0F * var1,
               var17 + 14.0F * var1,
               var4 + 2.0F * var1,
               var17 + 4.0F * var1,
               var4 + var6 - 2.0F * var1,
               var17 - 20.0F * var1,
               var4 + var6 - 2.0F * var1,
               -3640,
               var18 * 0.5F
            );
            var0.quad(
               var17 - 2.0F * var1,
               var4 + 2.0F * var1,
               var17 + 4.0F * var1,
               var4 + 2.0F * var1,
               var17 - 4.0F * var1,
               var4 + var6 - 2.0F * var1,
               var17 - 10.0F * var1,
               var4 + var6 - 2.0F * var1,
               -3640,
               var18
            );
         }
      }
   }

   public static void scene(Gfx var0, float var1, float var2, float var3, float var4, String var5) {
      if (!disabled) {
         float var6 = Math.min(var1, var2) * 0.16F;
         var0.rectGrad(0.0F, 0.0F, var1, var6, -16777216, -16777216, 0, 0, 0.55F);
         var0.rectGrad(0.0F, var2 - var6, var1, var2, 0, 0, -16777216, -16777216, 0.65F);
         var0.rectGrad(0.0F, 0.0F, var6, var2, -16777216, 0, 0, -16777216, 0.5F);
         var0.rectGrad(var1 - var6, 0.0F, var1, var2, 0, -16777216, -16777216, 0, 0.5F);
         float var7 = 16.0F * var3;
         float var8 = 54.0F * var3;
         corner(var0, var7, var7, var8, 1, 1, var3);
         corner(var0, var1 - var7, var7, var8, -1, 1, var3);
         corner(var0, var7, var2 - var7, var8, 1, -1, var3);
         corner(var0, var1 - var7, var2 - var7, var8, -1, -1, var3);
         DuskMenu.Layout var9 = DuskMenu.layout(var1, var2, var3);
         greetingTop(var0, var1, var2, var3, var4, var5, var9);
         infoBottom(var0, var1, var2, var3, var4, var9);
      }
   }

   static void greetingTop(Gfx var0, float var1, float var2, float var3, float var4, String var5, DuskMenu.Layout var6) {
      refreshClock();
      String var7 = var5 != null && !var5.isBlank() ? var5 : "Player";
      String var8 = greeting().toUpperCase(Locale.ROOT);
      float var9 = Math.min(var6.sunR() * 1.7F * 0.36F, Math.max(36.0F * var3, (var6.nameY() - var6.sunY()) * 0.6F));
      float var10 = var6.sunY() - var9 * 1.54F;
      float var11 = var10 - 10.0F * var3;
      float var12 = Math.max(0.62F, Math.min(1.35F, var11 / (62.0F * var3)));
      float var13 = 11.0F * var3 * var12;
      float var14 = 27.0F * var3 * var12;
      float var15 = 6.0F * var3 * var12;
      float var16 = var13 + var15 + var14;
      float var17 = Math.max(8.0F * var3, (var11 - var16) * 0.5F + 4.0F * var3);
      float var18 = easeOut(seg(var4, 0.1F, 1.0F));
      float var19 = var1 * 0.5F;
      float var20 = var17 - 8.0F * var3 * (1.0F - var18);
      float var21 = spacedWidth(var0, false, var13, var8, 3.6F * var3 * var12);
      spaced(var0, false, var13, var19, var20, 3.6F * var3 * var12, -7907628, 0.95F * var18, var8, var18);
      float var22 = var20 + var13 * 0.62F;
      float var23 = 64.0F * var3 * var12;
      float var24 = 0.6F + 0.4F * (float)Math.sin(var4 * 2.0F);
      var0.line(var19 - var21 * 0.5F - var23 - 12.0F * var3, var22, var19 - var21 * 0.5F - 12.0F * var3, var22, -7907628, 0.45F * var18, 1.0F * var3);
      var0.line(var19 + var21 * 0.5F + 12.0F * var3, var22, var19 + var21 * 0.5F + var23 + 12.0F * var3, var22, -7907628, 0.45F * var18, 1.0F * var3);
      diamond(var0, var19 - var21 * 0.5F - var23 - 16.0F * var3, var22, 2.6F * var3, -4549901, var18 * var24);
      diamond(var0, var19 + var21 * 0.5F + var23 + 16.0F * var3, var22, 2.6F * var3, -4549901, var18 * var24);
      float var25 = var20 + var13 + var15;
      float var26 = var0.textWidth(true, var14, var7);
      glow(var0, var19, var25 + var14 * 0.55F, var26 * 0.55F + 16.0F * var3, -7907628, 0.1F * var18, 6);
      var0.text(true, var14, var19 - var26 * 0.5F, var25 + 2.0F * var3, -16777216, 0.65F * var18, var7);
      var0.text(true, var14, var19 - var26 * 0.5F, var25, -726051, var18, var7);
      float var27 = var4 * 0.22F % 1.6F;
      if (var27 < 1.0F) {
         float var28 = var19 - var26 * 0.5F + var26 * var27;
         var0.rectGrad(var28 - 18.0F * var3, var25, var28, var25 + var14 * 1.1F, 15981722, 1085969139, 1085969139, 15981722, var18 * 0.6F);
         var0.rectGrad(var28, var25, var28 + 18.0F * var3, var25 + var14 * 1.1F, 1085969139, 15981722, 15981722, 1085969139, var18 * 0.6F);
      }
   }

   static void infoBottom(Gfx var0, float var1, float var2, float var3, float var4, DuskMenu.Layout var5) {
      float var6 = var5.itemsY() + 224.0F * var3 + 12.0F * var3 + 46.0F * var3;
      float var7 = var2 - var6 - 14.0F * var3;
      String var8 = motivation();
      float var9 = easeOut(seg(var4, 0.35F, 1.3F));
      float var10 = var1 * 0.5F;
      if (var7 >= 48.0F * var3) {
         float var11 = Math.max(0.8F, Math.min(1.3F, var7 / (110.0F * var3)));
         float var12 = 26.0F * var3 * var11;
         float var13 = 10.5F * var3 * var11;
         float var14 = 12.5F * var3 * var11;
         float var15 = var12 + 6.0F * var3 + var13 + (var8.isEmpty() ? 0.0F : 14.0F * var3 + var14);
         float var16 = var6 + Math.max(10.0F * var3, Math.min(46.0F * var3, (var7 - var15) * 0.35F)) + 8.0F * var3 * (1.0F - var9);
         float var17 = var0.textWidth(true, var12, timeCache);
         glow(var0, var10, var16 + var12 * 0.55F, var17 * 0.6F + 10.0F * var3, -7907628, 0.08F * var9, 5);
         var0.text(true, var12, var10 - var17 * 0.5F, var16 + 2.0F * var3, -16777216, 0.6F * var9, timeCache);
         var0.text(true, var12, var10 - var17 * 0.5F, var16, -4549901, var9, timeCache);
         float var18 = 0.35F + 0.65F * (0.5F + 0.5F * (float)Math.cos(var4 * Math.PI));
         diamond(var0, var10 - var17 * 0.5F - 14.0F * var3, var16 + var12 * 0.58F, 3.0F * var3, -7907628, var9 * var18);
         diamond(var0, var10 + var17 * 0.5F + 14.0F * var3, var16 + var12 * 0.58F, 3.0F * var3, -7907628, var9 * var18);
         var16 += var12 + 6.0F * var3;
         String var19 = dateCache.toUpperCase(Locale.GERMAN);
         spaced(var0, false, var13, var10, var16, 2.6F * var3 * var11, -6647416, 0.95F * var9, var19, var9);
         var16 += var13 + 7.0F * var3;
         if (!var8.isEmpty()) {
            float var20 = var0.textWidth(false, var14, var8);
            var0.line(var10 - 26.0F * var3, var16, var10 + 26.0F * var3, var16, -7907628, 0.4F * var9, 1.0F * var3);
            var16 += 7.0F * var3;
            var0.text(false, var14, var10 - var20 * 0.5F, var16 + 1.5F * var3, -16777216, 0.5F * var9, var8);
            var0.text(false, var14, var10 - var20 * 0.5F, var16, -726051, 0.82F * var9, var8);
         }
      } else {
         float var21 = 18.0F * var3;
         float var22 = 10.0F * var3;
         float var23 = 34.0F * var3;
         float var24 = var2 - 34.0F * var3 - var21 - (var8.isEmpty() ? 0.0F : var22 + 6.0F * var3);
         var0.text(true, var21, var23, var24, -4549901, var9, timeCache);
         var0.text(false, var22, var23 + var0.textWidth(true, var21, timeCache) + 10.0F * var3, var24 + var21 - var22 - 3.0F * var3, -6647416, var9, dateCache);
         if (!var8.isEmpty()) {
            var0.text(false, var22, var23, var24 + var21 + 6.0F * var3, -6647416, 0.75F * var9, var8);
         }
      }
   }

   static void corner(Gfx var0, float var1, float var2, float var3, int var4, int var5, float var6) {
      var0.line(var1, var2, var1 + var4 * var3, var2, -7907628, 0.55F, 1.2F * var6);
      var0.line(var1, var2, var1, var2 + var5 * var3, -7907628, 0.55F, 1.2F * var6);
      var0.line(var1 + var4 * 6 * var6, var2 + var5 * 6 * var6, var1 + var4 * var3 * 0.55F, var2 + var5 * 6 * var6, -11654518, 0.5F, 1.0F * var6);
      var0.line(var1 + var4 * 6 * var6, var2 + var5 * 6 * var6, var1 + var4 * 6 * var6, var2 + var5 * var3 * 0.55F, -11654518, 0.5F, 1.0F * var6);
      diamond(var0, var1, var2, 3.2F * var6, -4549901, 0.9F);
      diamond(var0, var1 + var4 * var3, var2, 2.0F * var6, -7907628, 0.7F);
      diamond(var0, var1, var2 + var5 * var3, 2.0F * var6, -7907628, 0.7F);
   }

   static void greetingCard(Gfx var0, float var1, float var2, float var3, float var4, String var5) {
      refreshClock();
      String var6 = greeting();
      String var7 = var5 != null && !var5.isBlank() ? var5 : "Player";
      String var8 = motivation();
      float var9 = 34.0F * var3;
      float var10 = 52.0F * var3;
      float var11 = 10.5F * var3;
      float var12 = 24.0F * var3;
      float var13 = 12.0F * var3;
      float var14 = 10.5F * var3;
      float var15 = Math.max(
            Math.max(spacedWidth(var0, false, var11, var6.toUpperCase(Locale.ROOT), 3.2F * var3), var0.textWidth(true, var12, var7)),
            Math.max(var0.textWidth(false, var13, timeCache + "   " + dateCache), var0.textWidth(false, var14, var8))
         )
         + 44.0F * var3;
      float var16 = 112.0F * var3;
      float var17 = easeOut(seg(var4, 0.15F, 1.1F));
      float var18 = var9 - 18.0F * var3 * (1.0F - var17);
      var0.rectFill(var18 + 3.0F * var3, var10 + 5.0F * var3, var18 + var15 + 3.0F * var3, var10 + var16 + 5.0F * var3, -16777216, 0.45F * var17, 10.0F * var3);
      var0.rectFill(var18, var10, var18 + var15, var10 + var16, -16054009, 0.8F * var17, 10.0F * var3);
      var0.rectGrad(var18 + 1.0F, var10 + 1.0F, var18 + var15 - 1.0F, var10 + var16 * 0.45F, 817533683, 284417178, 0, 0, var17);
      var0.rect(var18, var10, var18 + var15, var10 + var16, -7907628, 0.35F * var17, 10.0F * var3, 1.0F * var3);
      var0.rectFill(var18, var10 + 14.0F * var3, var18 + 2.5F * var3, var10 + var16 - 14.0F * var3, -7907628, 0.9F * var17, 1.2F * var3);
      float var19 = var18 + 22.0F * var3;
      float var20 = var10 + 14.0F * var3;
      float var21 = 0.65F + 0.35F * (float)Math.sin(var4 * 2.0F);
      diamond(var0, var19 + 3.0F * var3, var20 + var11 * 0.55F, 3.2F * var3, -4549901, var17 * var21);
      String var22 = var6.toUpperCase(Locale.ROOT);
      float var23 = var19 + 13.0F * var3;

      for (int var24 = 0; var24 < var22.length(); var24++) {
         String var25 = var22.substring(var24, var24 + 1);
         var0.text(false, var11, var23, var20, -7907628, var17 * 0.95F, var25);
         var23 += var0.textWidth(false, var11, var25) + 3.2F * var3;
      }

      var20 += var11 + 8.0F * var3;
      var0.text(true, var12, var19, var20 + 1.5F * var3, -16777216, 0.6F * var17, var7);
      var0.text(true, var12, var19, var20, -726051, var17, var7);
      var20 += var12 + 9.0F * var3;
      var0.line(var19, var20, var19 + var15 - 44.0F * var3, var20, -7907628, 0.25F * var17, 1.0F * var3);
      var20 += 7.0F * var3;
      var0.text(true, var13, var19, var20, -4549901, var17, timeCache);
      var0.text(false, var13, var19 + var0.textWidth(true, var13, timeCache) + 10.0F * var3, var20, -6647416, var17, dateCache);
      var20 += var13 + 5.0F * var3;
      if (!var8.isEmpty()) {
         var0.text(false, var14, var19, var20, -6647416, 0.75F * var17, var8);
      }
   }

   public static void intro(Gfx var0, float var1, float var2, float var3, float var4, String var5) {
      float var6 = var1 * 0.5F;
      float var7 = var2 * 0.42F;
      var0.rectFill(0.0F, 0.0F, var1, var2, -16448508, 1.0F, 0.0F);
      float var8 = 1.0F - smooth(seg(var4, 3.75F, 4.4F));
      float var9 = smooth(seg(var4, 0.2F, 1.6F)) * var8;
      glow(var0, var6, var7, Math.min(var1, var2) * 0.75F, -10143816, 0.22F * var9, 20);

      for (int var10 = 0; var10 < 60; var10++) {
         float var11 = 0.3F + hash(var10, 11) * 0.7F;
         float var12 = hash(var10, 12) * var1 + (float)Math.sin(var4 * 0.7F + var10) * 10.0F * var3;
         float var13 = var2 - (hash(var10, 13) * var2 + var4 * (25.0F + 60.0F * var11) * var3) % (var2 + 20.0F * var3);
         float var14 = (0.15F + 0.35F * var11) * smooth(seg(var4, 0.1F + hash(var10, 14) * 1.2F, 1.2F + hash(var10, 14) * 1.2F)) * var8;
         var0.circleFill(var12, var13, (0.8F + 1.8F * hash(var10, 15)) * var3, var10 % 3 == 0 ? -4549901 : -7907628, var14);
      }

      float var30 = Math.min(var1, var2) * 0.16F;
      float var31 = easeOut(seg(var4, 0.25F, 1.25F));
      float var32 = var1 * 0.36F * var31;
      float var33 = var7 + var30 * 1.55F;
      var0.line(var6 - var32, var33, var6 + var32, var33, -7907628, 0.65F * var8, 1.2F * var3);
      glow(var0, var6 - var32, var33, 10.0F * var3, -4549901, 0.6F * var31 * var8 * (1.0F - var31 + 0.2F), 5);
      glow(var0, var6 + var32, var33, 10.0F * var3, -4549901, 0.6F * var31 * var8 * (1.0F - var31 + 0.2F), 5);
      float var34 = easeOut(seg(var4, 0.6F, 1.7F));
      float var15 = 1.0F + 0.04F * smooth(seg(var4, 3.4F, 4.4F));
      float var16 = var30 * var15;
      glow(var0, var6, var7, var16 * 1.6F, -7907628, 0.25F * smooth(seg(var4, 1.3F, 2.2F)) * var8, 14);
      diamondTrace(var0, var6, var7, var16, var34, -4549901, 0.95F * var8, 2.2F * var3);
      diamondTrace(var0, var6, var7, var16 * 0.86F, easeOut(seg(var4, 0.85F, 1.9F)), -11654518, 0.8F * var8, 1.2F * var3);
      float var17 = smooth(seg(var4, 1.2F, 2.0F)) * var8;
      var0.circle(var6, var7, var16 * 1.28F, -7907628, 0.3F * var17, 1.0F * var3);
      byte var18 = 40;

      for (int var19 = 0; var19 < var18; var19++) {
         float var20 = var4 * 0.25F + var19 * (6.2832F / var18);
         float var21 = var20 + 0.06F;
         float var22 = var16 * 1.42F;
         var0.line(
            var6 + (float)Math.cos(var20) * var22,
            var7 + (float)Math.sin(var20) * var22,
            var6 + (float)Math.cos(var21) * var22,
            var7 + (float)Math.sin(var21) * var22,
            -7907628,
            (var19 % 4 == 0 ? 0.6F : 0.25F) * var17,
            1.3F * var3
         );
      }

      float var35 = smooth(seg(var4, 1.5F, 2.2F)) * var8;
      if (var35 > 0.003F) {
         float var36 = var16 * 0.55F;
         float var38 = var16 * 0.42F;
         float var40 = var16 * 0.5F;
         float var23 = var16 * 0.16F;
         float var24 = (1.0F - var35) * 10.0F * var3;
         var0.quad(
            var6 - var36,
            var7 - var38 + var24,
            var6 - var36 + var23,
            var7 - var38 + var24,
            var6 + var23 * 0.5F,
            var7 + var40 + var24,
            var6 - var23 * 0.5F,
            var7 + var40 + var24,
            -7907628,
            var35
         );
         var0.quad(
            var6 + var36 - var23,
            var7 - var38 + var24,
            var6 + var36,
            var7 - var38 + var24,
            var6 + var23 * 0.5F,
            var7 + var40 + var24,
            var6 - var23 * 0.5F + var23 * 0.35F,
            var7 + var40 + var24 - var23 * 0.2F,
            -4549901,
            var35
         );
         var0.line(var6 - var36 * 1.25F, var7 - var38 + var24, var6 - var36 * 0.55F, var7 - var38 + var24, -4549901, var35 * 0.8F, 1.2F * var3);
         var0.line(var6 + var36 * 0.55F, var7 - var38 + var24, var6 + var36 * 1.25F, var7 - var38 + var24, -4549901, var35 * 0.8F, 1.2F * var3);
      }

      float var37 = seg(var4, 1.5F, 2.3F);
      if (var37 > 0.0F && var37 < 1.0F) {
         glow(var0, var6, var7, var16 * 2.2F, -2858, 0.5F * (float)Math.sin(var37 * Math.PI) * var8, 12);
      }

      float var39 = Math.max(20.0F, var30 * 0.42F);
      float var41 = var39 * (0.55F + 0.5F * (1.0F - easeOut(seg(var4, 2.0F, 3.0F))));
      float var42 = var33 + 16.0F * var3;
      spaced(var0, true, var39, var6, var42 + 2.0F * var3, var41, -16777216, 0.6F * var8, "VEXOR", seg(var4, 2.0F, 2.8F));
      spaced(var0, true, var39, var6, var42, var41, -4549901, var8, "VEXOR", seg(var4, 2.0F, 2.8F));
      float var43 = var39 * 0.34F;
      spaced(var0, false, var43, var6, var42 + var39 * 1.35F, var43 * 0.9F, -7907628, 0.85F * var8, "CLIENT  ·  VIP EDITION", seg(var4, 2.4F, 3.1F));
      float var25 = smooth(seg(var4, 2.8F, 3.4F)) * var8;
      String var26 = var5 != null && !var5.isBlank() ? ", " + var5 : "";
      float var27 = Math.max(13.0F, var39 * 0.52F);
      float var28 = var42 + var39 * 1.35F + var43 + 22.0F * var3 + (1.0F - var25) * 8.0F * var3;
      textC(var0, false, var27, var6, var28, -726051, var25, greeting() + var26);
      String var29 = motivation();
      if (!var29.isEmpty()) {
         textC(var0, false, var27 * 0.62F, var6, var28 + var27 + 8.0F * var3, -6647416, var25 * 0.8F, var29);
      }

      textC(var0, false, 11.0F * var3, var6, var2 - 30.0F * var3, -6647416, 0.45F * smooth(seg(var4, 1.0F, 1.8F)) * var8, "click to skip");
   }

   public static void flash(Gfx var0, float var1, float var2, float var3) {
      float var4 = 1.0F - smooth((var3 - 4.4F) / 0.6F);
      if (!(var4 <= 0.003F)) {
         var0.rectFill(0.0F, 0.0F, var1, var2, -16448508, var4, 0.0F);
         glow(var0, var1 * 0.5F, var2 * 0.42F, Math.min(var1, var2) * 0.5F, -7907628, 0.25F * var4, 10);
      }
   }
}
