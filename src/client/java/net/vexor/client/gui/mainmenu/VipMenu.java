package net.vexor.client.gui.mainmenu;

import com.vexor.compat.Compat;
import imgui.ImDrawList;
import imgui.ImFont;
import imgui.ImGui;
import java.time.LocalTime;
import net.minecraft.client.Minecraft;

public final class VipMenu {
   static final int GOLD_L = -5728;
   static final int GOLD = -605101;
   static final int GOLD_D = -3635686;
   static final int GOLD_DD = -8761844;
   static final int RED = -1950907;
   static final int GREEN = -13912461;
   static final int BLUE = -11688961;
   static final int PINK = -33872;
   static final int WHITE = -1;
   static final int PINE_D = -15774418;
   static final int PINE = -15238587;
   static final int PINE_L = -14507940;
   static final int BROWN = -9748962;
   static final int[] BULBS = new int[]{-1950907, -7319562, -13912461, -11688961, -33872};
   static final float INTRO_FLASH_AT = 3.0F;
   static final float INTRO_END = 3.6F;
   private static long introStart = 0L;
   private static boolean introDone = false;
   private static boolean introFading = false;
   static final float[] SPOTS = new float[]{0.12F, 0.88F, 0.22F, 0.78F};

   private VipMenu() {
   }

   public static boolean intro(MenuFrame var0) {
      if (introDone) {
         return false;
      }

      try {
         Minecraft var1 = Minecraft.getInstance();
         boolean var2 = var1 != null && Compat.getOverlay(var1) != null;
         ImDrawList var3 = var0.fg();
         if (introStart == 0L) {
            if (var2) {
               var3.addRectFilled(0.0F, 0.0F, var0.width(), var0.height(), -16777216);
               return true;
            }

            introStart = System.nanoTime();
         }

         float var4 = (float)(System.nanoTime() - introStart) / 1.0E9F;
         if (var4 < 4.4F && ImGui.isMouseClicked(0)) {
            introStart = System.nanoTime() - 4400000000L;
            var4 = 4.4F;
         }

         if (var4 >= 5.0F) {
            introDone = true;
            return false;
         } else if (var4 >= 4.4F) {
            introFading = true;
            return false;
         } else {
            introScene(new VipMenu.ImGfx(var0, var3), var0.width(), var0.height(), var0.scale(), var4, var0.displayName());
            return true;
         }
      } catch (Throwable var5) {
         introDone = true;
         return false;
      }
   }

   public static void draw(MenuFrame var0) {
      try {
         VipMenu.ImGfx var1 = new VipMenu.ImGfx(var0, var0.fg());
         scene(var1, var0.width(), var0.height(), var0.scale(), var0.time(), var0.displayName());
         VipMenuPatch2.extras(var1, var0.width(), var0.height(), var0.scale(), var0.time());
         if (introFading && !introDone) {
            float var2 = (float)(System.nanoTime() - introStart) / 1.0E9F;
            introFlash(var1, var0.width(), var0.height(), var2);
         }
      } catch (Throwable var3) {
      }
   }

   static float clamp(float var0) {
      return var0 < 0.0F ? 0.0F : Math.min(var0, 1.0F);
   }

   static float fract(float var0) {
      return var0 - (float)Math.floor(var0);
   }

   static float hash(int var0, int var1) {
      return fract((float)Math.sin(var0 * 12.9898 + var1 * 78.233) * 43758.547F);
   }

   static float easeOut(float var0) {
      var0 = clamp(var0);
      return 1.0F - (1.0F - var0) * (1.0F - var0) * (1.0F - var0);
   }

   static float easeOutBack(float var0) {
      var0 = clamp(var0);
      float var1 = 1.70158F;
      float var2 = var1 + 1.0F;
      float var3 = var0 - 1.0F;
      return 1.0F + var2 * var3 * var3 * var3 + var1 * var3 * var3;
   }

   static float smooth(float var0) {
      var0 = clamp(var0);
      return var0 * var0 * (3.0F - 2.0F * var0);
   }

   static String greeting() {
      int var0 = LocalTime.now().getHour();
      if (var0 < 5) {
         return "Good night";
      } else if (var0 < 12) {
         return "Good morning";
      } else {
         return var0 < 18 ? "Good afternoon" : "Good evening";
      }
   }

   static void spaced(Gfx var0, boolean var1, float var2, float var3, float var4, int var5, float var6, String var7, float var8) {
      float var9 = 0.0F;

      for (int var10 = 0; var10 < var7.length(); var10++) {
         var9 += var0.textWidth(var1, var2, var7.substring(var10, var10 + 1)) + (var10 < var7.length() - 1 ? var8 : 0.0F);
      }

      float var13 = var3 - var9 / 2.0F;

      for (int var11 = 0; var11 < var7.length(); var11++) {
         String var12 = var7.substring(var11, var11 + 1);
         var0.text(var1, var2, var13, var4, var5, var6, var12);
         var13 += var0.textWidth(var1, var2, var12) + var8;
      }
   }

   static void crown(Gfx var0, float var1, float var2, float var3, float var4, float var5) {
      float[][] var6 = new float[][]{
         {-0.5F, 0.12F},
         {-0.5F, -0.22F},
         {-0.375F, -0.02F},
         {-0.25F, -0.3F},
         {-0.125F, -0.06F},
         {0.0F, -0.42F},
         {0.125F, -0.06F},
         {0.25F, -0.3F},
         {0.375F, -0.02F},
         {0.5F, -0.22F},
         {0.5F, 0.12F}
      };

      for (int var7 = 0; var7 < var6.length - 1; var7++) {
         int var8 = var7 % 2 == 0 ? -7319562 : -11134520;
         if (var7 >= 4 && var7 <= 5) {
            var8 = -5728;
         }

         var0.tri(
            var1,
            var2 + 0.12F * var3,
            var1 + var6[var7][0] * var3,
            var2 + var6[var7][1] * var3,
            var1 + var6[var7 + 1][0] * var3,
            var2 + var6[var7 + 1][1] * var3,
            var8,
            var4
         );
      }

      for (int var11 = 0; var11 < var6.length - 1; var11++) {
         var0.line(
            var1 + var6[var11][0] * var3,
            var2 + var6[var11][1] * var3,
            var1 + var6[var11 + 1][0] * var3,
            var2 + var6[var11 + 1][1] * var3,
            -13563014,
            var4 * 0.9F,
            Math.max(1.0F, var3 * 0.018F)
         );
      }

      var0.rectGrad(var1 - 0.5F * var3, var2 + 0.12F * var3, var1 + 0.5F * var3, var2 + 0.3F * var3, -5728, -5728, -11134520, -11134520, var4);
      var0.rect(var1 - 0.5F * var3, var2 + 0.12F * var3, var1 + 0.5F * var3, var2 + 0.3F * var3, -13563014, var4 * 0.9F, 0.0F, Math.max(1.0F, var3 * 0.018F));
      float[] var12 = new float[]{-0.5F, -0.25F, 0.0F, 0.25F, 0.5F};
      float[] var13 = new float[]{-0.22F, -0.3F, -0.42F, -0.3F, -0.22F};

      for (int var9 = 0; var9 < 5; var9++) {
         float var10 = 0.55F + 0.45F * (float)Math.sin(var5 * 3.0 + var9);
         var0.circleFill(var1 + var12[var9] * var3, var2 + var13[var9] * var3, var3 * 0.075F, -7319562, var4 * 0.25F * var10);
         var0.circleFill(var1 + var12[var9] * var3, var2 + var13[var9] * var3, var3 * 0.035F, -1, var4);
      }

      var0.circleFill(var1 - 0.3F * var3, var2 + 0.21F * var3, var3 * 0.04F, -1950907, var4);
      var0.circleFill(var1, var2 + 0.21F * var3, var3 * 0.05F, -11688961, var4);
      var0.circleFill(var1 + 0.3F * var3, var2 + 0.21F * var3, var3 * 0.04F, -13912461, var4);
   }

   static void scene(Gfx var0, float var1, float var2, float var3, float var4, String var5) {
      VexMenu.scene(var0, var1, var2, var3, var4, var5);
   }

   static void grinch(Gfx var0, float var1, float var2, float var3, float var4) {
      float var5 = 52.0F * var3;

      for (int var6 = 0; var6 < 0; var6++) {
         float var7 = SPOTS[var6] * var1;
         float var8 = var7 + (SPOTS[var6] < 0.5F ? 0.62F : -0.62F) * var5;
         pine(var0, var8, var2 + 10.0F * var3, 175.0F * var3, var3, var4, var6 % 2 == 0, var6 + 3);
      }
   }

   static void grinchHead(Gfx var0, float var1, float var2, float var3, float var4) {
      float var5 = 24.0F;
      int var6 = (int)(var4 / var5);
      float var7 = var4 - var6 * var5;
      float var8 = 5.0F + 9.0F * hash(var6, 7);
      float var9 = var7 - var8;
      if (!(var9 < 0.0F) && !(var9 > 6.4F)) {
         float var10 = var9 < 1.0F ? easeOut(var9) : (var9 > 5.2F ? 1.0F - smooth((var9 - 5.2F) / 1.2F) : 1.0F);
         float var11 = SPOTS[var6 % 4] * var1;
         float var12 = 52.0F * var3;
         float var13 = var2 + var12 * 0.95F - var10 * var12 * 1.6F;
         float var14 = (float)Math.sin(var4 * 3.1) * 0.07F * var12;
         int var15 = -8993726;
         int var16 = -11625940;
         boolean var17 = var9 > 1.2F && var9 < 5.0F;

         for (int var18 = 0; var18 < 11; var18++) {
            float var19 = (float) Math.PI * (1.0F + var18 / 10.0F);
            float var20 = var11 + (float)Math.cos(var19) * var12 * 0.97F;
            float var21 = var13 + (float)Math.sin(var19) * var12 * 0.97F;
            var0.tri(
               var20 - 5.0F * var3,
               var21 + 3.0F * var3,
               var20 + 5.0F * var3,
               var21 + 3.0F * var3,
               var20 + (float)Math.cos(var19) * 9.0F * var3,
               var21 + (float)Math.sin(var19) * 9.0F * var3,
               var16,
               1.0F
            );
         }

         var0.circleFill(var11, var13, var12, var15, 1.0F);
         var0.circleFill(var11, var13 + var12 * 0.25F, var12 * 0.85F, var16, 0.35F);
         var0.tri(
            var11 - var12 * 0.85F,
            var13 - var12 * 0.42F,
            var11 + var12 * 0.7F,
            var13 - var12 * 0.55F,
            var11 + var12 * 0.55F,
            var13 - var12 * 1.55F,
            -1950907,
            1.0F
         );
         var0.quad(
            var11 - var12 * 0.95F,
            var13 - var12 * 0.35F,
            var11 + var12 * 0.8F,
            var13 - var12 * 0.52F,
            var11 + var12 * 0.78F,
            var13 - var12 * 0.72F,
            var11 - var12 * 0.93F,
            var13 - var12 * 0.55F,
            -1,
            1.0F
         );
         var0.circleFill(var11 + var12 * 0.55F, var13 - var12 * 1.55F, var12 * 0.17F, -1, 1.0F);

         for (byte var27 = -1; var27 <= 1; var27 += 2) {
            float var29 = var11 + var27 * var12 * 0.34F;
            float var31 = var13 - var12 * 0.08F;
            var0.circleFill(var29, var31, var12 * 0.2F, -6666510, 1.0F);
            var0.circleFill(var29 + var14, var31 + var12 * 0.02F, var12 * 0.1F, -3724258, 1.0F);
            var0.rectFill(var29 + var14 - var12 * 0.018F, var31 - var12 * 0.07F, var29 + var14 + var12 * 0.018F, var31 + var12 * 0.11F, -16777216, 1.0F, 0.0F);
            var0.line(var11 + var27 * var12 * 0.62F, var31 - var12 * 0.36F, var11 + var27 * var12 * 0.1F, var31 - var12 * 0.16F, -13805032, 1.0F, var12 * 0.09F);
         }

         var0.circleFill(var11, var13 + var12 * 0.12F, var12 * 0.08F, var16, 1.0F);
         float var28 = var12 * (var17 ? 0.62F : 0.4F);
         float var30 = var13 + var12 * 0.34F;
         float var32 = var12 * (var17 ? 0.34F : 0.12F);
         float var33 = var11 - var28;
         float var22 = var30;

         for (int var23 = 1; var23 <= 16; var23++) {
            float var24 = -1.0F + 2 * var23 / 16.0F;
            float var25 = var11 + var24 * var28;
            float var26 = var30 + var32 * (1.0F - var24 * var24);
            var0.quad(var33, var30, var25, var30, var25, var26, var33, var22, -10874864, 1.0F);
            if (var17 && var23 % 2 == 0) {
               var0.rectFill(
                  var25 - 3.0F * var3, var30 + 1.0F * var3, var25 + 1.5F * var3, var30 + 8.0F * var3 * (1.0F - Math.abs(var24) * 0.5F), -1, 1.0F, 1.0F * var3
               );
            }

            var0.line(var33, var22, var25, var26, -14807288, 1.0F, var12 * 0.06F);
            var33 = var25;
            var22 = var26;
         }

         var0.line(var11 - var28, var30, var11 + var28, var30, -14807288, 1.0F, var12 * 0.05F);
         if (var10 > 0.35F) {
            for (byte var34 = -1; var34 <= 1; var34 += 2) {
               for (int var35 = 0; var35 < 3; var35++) {
                  float var36 = var11 + var34 * (var12 * 0.98F + var35 * var12 * 0.2F);
                  float var37 = var2 - var12 * 0.34F * var10;
                  var0.rectFill(var36 - var12 * 0.085F, var37, var36 + var12 * 0.085F, var2 + 2.0F * var3, var15, 1.0F, var12 * 0.08F);
               }
            }
         }
      }
   }

   static void star4(Gfx var0, float var1, float var2, float var3, int var4, float var5) {
      var0.tri(var1, var2 - var3, var1 + var3 * 0.22F, var2, var1 - var3 * 0.22F, var2, var4, var5);
      var0.tri(var1, var2 + var3, var1 + var3 * 0.22F, var2, var1 - var3 * 0.22F, var2, var4, var5);
      var0.tri(var1 - var3, var2, var1, var2 + var3 * 0.22F, var1, var2 - var3 * 0.22F, var4, var5);
      var0.tri(var1 + var3, var2, var1, var2 + var3 * 0.22F, var1, var2 - var3 * 0.22F, var4, var5);
   }

   static void sky(Gfx var0, float var1, float var2, float var3, float var4) {
      var0.rectGrad(0.0F, 0.0F, var1, var2 * 0.55F, -16048310, -16048310, 728906, 728906, 0.38F);
      aurora(var0, var1, var2, var3, var4);

      for (int var5 = 0; var5 < 70; var5++) {
         float var6 = hash(var5, 31) * var1;
         float var7 = 20.0F * var3 + hash(var5, 32) * var2 * 0.45F;
         float var8 = 0.4F + 0.6F * (float)Math.abs(Math.sin(var4 * (0.8 + hash(var5, 33)) + var5));
         var0.circleFill(var6, var7, (0.7F + hash(var5, 34) * 1.2F) * var3, -5728, 0.55F * var8);
      }
   }

   static void hills(Gfx var0, float var1, float var2, float var3) {
      float var4 = 16.0F * var3;

      for (float var5 = 0.0F; var5 < var1; var5 += var4) {
         float var6 = Math.abs(var5 - var1 / 2.0F) / (var1 / 2.0F);
         float var7 = var2 - (22.0F + 52.0F * var6 * var6) * var3 - (float)Math.sin(var5 * 0.011) * 6.0F * var3;
         var0.rectGrad(var5, var7, var5 + var4 + 1.0F, var2, -722689, -722689, -4600856, -4600856, 0.92F);
         var0.rectFill(var5, var7 - 1.5F * var3, var5 + var4 + 1.0F, var7 + 2.0F * var3, -1, 0.9F, 0.0F);
      }
   }

   static void aurora(Gfx var0, float var1, float var2, float var3, float var4) {
      int[] var5 = new int[]{-12714064, -13903361, -4822017, -8585365};

      for (int var6 = 0; var6 < 4; var6++) {
         int var7 = var5[var6];
         int var8 = var7 & 16777215;
         float var9 = (95 + 34 * var6) * var3;
         float var10 = 0.004F + 0.0015F * var6;

         for (float var11 = 0.0F; var11 < var1; var11 += 7.0F * var3) {
            float var12 = var9
               + (float)Math.sin(var11 * var10 * 1.6 + var4 * (0.35 + 0.1 * var6) + var6 * 1.7) * 38.0F * var3
               + (float)Math.sin(var11 * 0.013 - var4 * 0.55 + var6) * 12.0F * var3;
            float var13 = 0.55F + 0.45F * (float)Math.sin(var11 * 0.09 + var4 * 1.3 + var6 * 2);
            float var14 = 0.6F + 0.4F * (float)Math.sin(var11 * 0.0035 + var4 * 0.2 + var6);
            float var15 = 0.27F * var13 * var14;
            var0.rectGrad(var11, var12 - 120.0F * var3, var11 + 7.0F * var3, var12, var8, var8, var7, var7, var15);
            var0.rectGrad(var11, var12, var11 + 7.0F * var3, var12 + 46.0F * var3, var7, var7, var8, var8, var15 * 0.85F);
         }
      }
   }

   static float hillTop(float var0, float var1, float var2, float var3) {
      float var4 = Math.abs(var0 - var1 / 2.0F) / (var1 / 2.0F);
      return var2 - (22.0F + 52.0F * var4 * var4) * var3 - (float)Math.sin(var0 * 0.011) * 6.0F * var3;
   }

   static void pine(Gfx var0, float var1, float var2, float var3, float var4, float var5, boolean var6, int var7) {
      float var8 = var3 * 0.52F;
      var0.rectFill(var1 - var3 * 0.04F, var2 - var3 * 0.1F, var1 + var3 * 0.04F, var2 + 2.0F * var4, -13624213, 1.0F, 0.0F);

      for (int var9 = 0; var9 < 4; var9++) {
         float var10 = var2 - var3 * (0.08F + var9 * 0.22F);
         float var11 = var10 - var3 * 0.34F;
         float var12 = var8 * (0.5F - var9 * 0.1F);
         var0.tri(var1 - var12, var10, var1 + var12, var10, var1, var11, var9 % 2 == 0 ? -15975130 : -15508425, 1.0F);
         var0.tri(var1, var11, var1 + var12, var10, var1 + var12 * 0.15F, var10, -16241893, 0.4F);
         var0.tri(var1 - var12 * 0.55F, var10 - var3 * 0.34F * 0.45F, var1 + var12 * 0.55F, var10 - var3 * 0.34F * 0.45F, var1, var11, -1, 0.95F);
         var0.rectFill(var1 - var12 * 0.9F, var10 - 2.0F * var4, var1 + var12 * 0.9F, var10 + 1.0F * var4, -1, 0.9F, 1.0F * var4);
         if (var6) {
            float var13 = var1 + (var9 % 2 == 0 ? -0.3F : 0.3F) * var12;
            float var14 = var10 - var3 * 0.08F;
            float var15 = 0.5F + 0.5F * (float)Math.sin(var5 * 3.0F + var7 + var9 * 1.7);
            int var16 = BULBS[(var7 + var9) % 5];
            var0.circleFill(var13, var14, 6.0F * var4, var16, 0.15F * var15);
            var0.circleFill(var13, var14, 2.4F * var4, var16, 0.5F + 0.5F * var15);
         }
      }

      if (var6) {
         star4(var0, var1, var2 - var3 * 0.98F, 6.0F * var4 * (0.7F + 0.3F * (float)Math.sin(var5 * 2.5 + var7)), -5728, 0.95F);
      }
   }

   static void forest(Gfx var0, float var1, float var2, float var3, float var4) {
      byte var5 = 26;

      for (int var6 = 0; var6 < var5; var6++) {
         float var7 = (var6 + 0.5F + (hash(var6, 51) - 0.5F) * 0.6F) / var5;
         if (!(var7 > 0.35F) || !(var7 < 0.65F)) {
            float var8 = var7 * var1;
            float var9 = (58.0F + 62.0F * hash(var6, 52)) * var3;
            pine(var0, var8, hillTop(var8, var1, var2, var3) + 10.0F * var3, var9, var3, var4, hash(var6, 53) > 0.55F, var6);
         }
      }
   }

   static void gifts(Gfx var0, float var1, float var2, float var3, float var4) {
      int[] var5 = new int[]{-1950907, -13912461, -11688961, -5223466, -7319562};
      float[][] var6 = new float[][]{{0.0F, 34.0F}, {38.0F, 26.0F}, {68.0F, 40.0F}, {112.0F, 28.0F}, {-34.0F, 24.0F}};

      for (int var7 = 0; var7 < var6.length; var7++) {
         float var8 = var1 + var6[var7][0] * var3;
         float var9 = var6[var7][1] * var3;
         int var10 = var5[var7 % var5.length];
         int var11 = var7 % 2 == 0 ? -5728 : -1950907;
         if (var10 == -7319562) {
            var11 = -1950907;
         }

         var0.rectFill(var8 + 2.0F * var3, var2 - var9 + 3.0F * var3, var8 + var9 + 3.0F * var3, var2 + 3.0F * var3, -16777216, 0.25F, 2.0F * var3);
         var0.rectFill(var8, var2 - var9, var8 + var9, var2, var10, 1.0F, 2.0F * var3);
         var0.rectGrad(var8, var2 - var9, var8 + var9, var2 - var9 * 0.55F, -1, -1, 16777215, 16777215, 0.18F);
         var0.rectFill(var8 + var9 / 2.0F - 2.5F * var3, var2 - var9, var8 + var9 / 2.0F + 2.5F * var3, var2, var11, 1.0F, 0.0F);
         var0.rectFill(var8, var2 - var9 / 2.0F - 2.5F * var3, var8 + var9, var2 - var9 / 2.0F + 2.5F * var3, var11, 1.0F, 0.0F);
         var0.circleFill(var8 + var9 / 2.0F - 5.0F * var3, var2 - var9 - 3.0F * var3, 4.5F * var3, var11, 1.0F);
         var0.circleFill(var8 + var9 / 2.0F + 5.0F * var3, var2 - var9 - 3.0F * var3, 4.5F * var3, var11, 1.0F);
         var0.circleFill(var8 + var9 / 2.0F, var2 - var9 - 1.0F * var3, 2.5F * var3, -13563014, 1.0F);
         if (var7 % 2 == 1) {
            star4(var0, var8 + var9 * 0.8F, var2 - var9 * 0.8F, 5.0F * var3 * (0.6F + 0.4F * (float)Math.sin(var4 * 3.0F + var7)), -1, 0.9F);
         }
      }
   }

   static void baubles(Gfx var0, float var1, float var2, float var3) {
      float[] var4 = new float[]{0.12F, 0.27F, 0.41F, 0.59F, 0.73F, 0.88F};
      float[] var5 = new float[]{70.0F, 96.0F, 62.0F, 84.0F, 110.0F, 74.0F};

      for (int var6 = 0; var6 < var4.length; var6++) {
         float var7 = var4[var6] * var1 + (float)Math.sin(var3 * 1.1 + var6) * 4.0F * var2;
         float var8 = (var5[var6] + 12.0F) * var2;
         var0.line(var4[var6] * var1, 20.0F * var2, var7, var8 - 11.0F * var2, -11134520, 0.8F, 1.0F * var2);
         var0.circleFill(var7, var8, 15.0F * var2, -7319562, 0.12F);
         var0.circleFill(var7, var8, 10.0F * var2, var6 % 2 == 0 ? -7319562 : -1950907, 1.0F);
         var0.circleFill(var7 + 1.5F * var2, var8 + 2.0F * var2, 8.0F * var2, var6 % 2 == 0 ? -11134520 : -6677467, 0.55F);
         var0.circleFill(var7 - 3.0F * var2, var8 - 3.5F * var2, 2.8F * var2, -1, 0.85F);
         var0.rectFill(var7 - 3.0F * var2, var8 - 13.0F * var2, var7 + 3.0F * var2, var8 - 9.0F * var2, -5728, 1.0F, 1.0F * var2);
         if (var6 % 2 == 0) {
            var0.line(var7 - 9.0F * var2, var8, var7 + 9.0F * var2, var8, -5728, 0.5F, 1.2F * var2);
         }
      }
   }

   static void sparkles(Gfx var0, float var1, float var2, float var3, float var4) {
      for (int var5 = 0; var5 < 46; var5++) {
         float var6 = hash(var5, 41) * var1;
         float var7 = hash(var5, 42) * var2;
         float var8 = fract(var4 * (0.18F + 0.25F * hash(var5, 43)) + hash(var5, 44));
         float var9 = (float)Math.sin(var8 * Math.PI);
         float var10 = (4.0F + 8.0F * hash(var5, 45)) * var3 * var9;
         if (var9 > 0.05F) {
            var0.circleFill(var6, var7, var10 * 0.9F, -7319562, 0.1F * var9);
            star4(var0, var6, var7, var10, var5 % 3 == 0 ? -1 : -5728, 0.95F * var9);
         }
      }
   }

   static void santaFlight(Gfx var0, float var1, float var2, float var3, float var4) {
      float var5 = var4 % 16.0F / 16.0F;
      float var6 = var1 + 260.0F * var3 - var5 * (var1 + 560.0F * var3);
      float var7 = 120.0F * var3 + (float)Math.sin(var5 * 6.2832F * 2.0F) * 22.0F * var3;

      for (int var8 = 0; var8 < 40; var8++) {
         float var9 = var8 / 40.0F;
         float var10 = var6 + 150.0F * var3 + var9 * 260.0F * var3;
         float var11 = var7 + 8.0F * var3 + (float)Math.sin(var9 * 9.0F + var4 * 5.0F) * 6.0F * var3;
         star4(var0, var10, var11, (5.0F - 4.0F * var9) * var3, -5728, 0.8F * (1.0F - var9));
      }

      for (int var12 = 0; var12 < 2; var12++) {
         float var14 = var6 - 70.0F * var3 - var12 * 52 * var3;
         float var16 = var7 + (float)Math.sin(var4 * 8.0F + var12) * 3.0F * var3;
         int var17 = -12308854;
         var0.rectFill(var14, var16, var14 + 34.0F * var3, var16 + 14.0F * var3, var17, 1.0F, 6.0F * var3);
         var0.circleFill(var14 - 4.0F * var3, var16 - 2.0F * var3, 7.0F * var3, var17, 1.0F);
         var0.circleFill(var14 - 9.0F * var3, var16 - 1.0F * var3, 2.4F * var3, var12 == 0 ? -1950907 : -14540254, 1.0F);
         var0.line(var14 - 3.0F * var3, var16 - 8.0F * var3, var14 - 8.0F * var3, var16 - 20.0F * var3, -6388270, 1.0F, 2.0F * var3);
         var0.line(var14 - 3.0F * var3, var16 - 8.0F * var3, var14 + 3.0F * var3, var16 - 18.0F * var3, -6388270, 1.0F, 2.0F * var3);
         var0.line(
            var14 + 6.0F * var3,
            var16 + 13.0F * var3,
            var14 + 2.0F * var3 + (float)Math.sin(var4 * 8.0F + var12) * 5.0F * var3,
            var16 + 26.0F * var3,
            var17,
            1.0F,
            2.4F * var3
         );
         var0.line(
            var14 + 28.0F * var3,
            var16 + 13.0F * var3,
            var14 + 32.0F * var3 - (float)Math.sin(var4 * 8.0F + var12) * 5.0F * var3,
            var16 + 26.0F * var3,
            var17,
            1.0F,
            2.4F * var3
         );
         var0.line(var14 + 34.0F * var3, var16 + 4.0F * var3, var14 + 52.0F * var3, var16 + 4.0F * var3, -11134520, 0.9F, 1.2F * var3);
      }

      float var13 = var6;
      float var15 = var7 + 8.0F * var3;
      var0.quad(
         var13, var15, var13 + 70.0F * var3, var15, var13 + 62.0F * var3, var15 + 26.0F * var3, var13 + 8.0F * var3, var15 + 26.0F * var3, -1950907, 1.0F
      );
      var0.quad(
         var13,
         var15,
         var13 - 10.0F * var3,
         var15 - 10.0F * var3,
         var13 - 4.0F * var3,
         var15 + 2.0F * var3,
         var13 + 6.0F * var3,
         var15 + 6.0F * var3,
         -7319562,
         1.0F
      );
      var0.line(var13 + 2.0F * var3, var15 + 6.0F * var3, var13 + 66.0F * var3, var15 + 6.0F * var3, -7319562, 1.0F, 2.5F * var3);
      var0.line(var13 - 6.0F * var3, var15 + 34.0F * var3, var13 + 80.0F * var3, var15 + 34.0F * var3, -7319562, 1.0F, 3.0F * var3);
      var0.line(var13 + 8.0F * var3, var15 + 26.0F * var3, var13 + 4.0F * var3, var15 + 34.0F * var3, -11134520, 1.0F, 2.0F * var3);
      var0.line(var13 + 58.0F * var3, var15 + 26.0F * var3, var13 + 62.0F * var3, var15 + 34.0F * var3, -11134520, 1.0F, 2.0F * var3);
      var0.circleFill(var13 + 56.0F * var3, var15 - 6.0F * var3, 13.0F * var3, -11257957, 1.0F);
      var0.circleFill(var13 + 28.0F * var3, var15 - 4.0F * var3, 12.0F * var3, -1950907, 1.0F);
      var0.circleFill(var13 + 28.0F * var3, var15 - 20.0F * var3, 7.0F * var3, -5138190, 1.0F);
      var0.circleFill(var13 + 25.0F * var3, var15 - 15.0F * var3, 6.0F * var3, -1, 1.0F);
      var0.tri(
         var13 + 21.0F * var3, var15 - 24.0F * var3, var13 + 35.0F * var3, var15 - 24.0F * var3, var13 + 38.0F * var3, var15 - 38.0F * var3, -1950907, 1.0F
      );
      var0.rectFill(var13 + 20.0F * var3, var15 - 26.0F * var3, var13 + 36.0F * var3, var15 - 22.0F * var3, -1, 1.0F, 2.0F * var3);
      var0.circleFill(var13 + 38.0F * var3, var15 - 38.0F * var3, 3.0F * var3, -1, 1.0F);
   }

   static void house(Gfx var0, float var1, float var2, float var3, float var4) {
      float var5 = 150.0F * var3;
      float var6 = 82.0F * var3;
      float var7 = var1 - var5 / 2.0F;
      var0.circleFill(var1, var2 - var6 * 0.5F, 120.0F * var3, -7319562, 0.045F);
      float var8 = var1 + 38.0F * var3;
      var0.rectFill(var8, var2 - var6 - 70.0F * var3, var8 + 22.0F * var3, var2 - var6 - 12.0F * var3, -8700118, 1.0F, 1.0F * var3);
      var0.rectFill(var8 - 3.0F * var3, var2 - var6 - 76.0F * var3, var8 + 25.0F * var3, var2 - var6 - 66.0F * var3, -1, 1.0F, 3.0F * var3);

      for (int var9 = 0; var9 < 6; var9++) {
         float var10 = fract(var4 * 0.18F + var9 / 6.0F);
         var0.circleFill(
            var8 + 11.0F * var3 + (float)Math.sin(var10 * 6.0F + var9) * 10.0F * var3 * var10,
            var2 - var6 - 82.0F * var3 - var10 * 90.0F * var3,
            (5.0F + 11.0F * var10) * var3,
            -1511688,
            0.55F * (1.0F - var10)
         );
      }

      var0.rectFill(var7, var2 - var6, var7 + var5, var2, -12308854, 1.0F, 2.0F * var3);

      for (int var17 = 1; var17 < 6; var17++) {
         var0.line(var7, var2 - var6 + var17 * var6 / 6.0F, var7 + var5, var2 - var6 + var17 * var6 / 6.0F, -13624213, 0.7F, 1.2F * var3);
      }

      var0.rectFill(var7, var2 - 6.0F * var3, var7 + var5, var2, -10790045, 1.0F, 0.0F);
      var0.tri(var7 - 20.0F * var3, var2 - var6, var7 + var5 + 20.0F * var3, var2 - var6, var1, var2 - var6 - 66.0F * var3, -5232076, 1.0F);
      var0.tri(var1, var2 - var6 - 66.0F * var3, var7 + var5 + 20.0F * var3, var2 - var6, var1 + 20.0F * var3, var2 - var6, -7726042, 0.5F);
      var0.tri(var7 - 20.0F * var3, var2 - var6, var7 + var5 + 20.0F * var3, var2 - var6, var1, var2 - var6 - 66.0F * var3, -1, 0.0F);
      var0.tri(var1 - 28.0F * var3, var2 - var6 - 38.0F * var3, var1 + 28.0F * var3, var2 - var6 - 38.0F * var3, var1, var2 - var6 - 66.0F * var3, -1, 1.0F);
      var0.rectFill(var7 - 22.0F * var3, var2 - var6 - 4.0F * var3, var7 + var5 + 22.0F * var3, var2 - var6 + 3.0F * var3, -1, 1.0F, 3.0F * var3);

      for (int var18 = 0; var18 < 9; var18++) {
         float var20 = var7 - 14.0F * var3 + var18 * (var5 + 28.0F * var3) / 8.0F;
         float var11 = var2 - var6 + 8.0F * var3;
         float var12 = 0.6F + 0.4F * (float)Math.sin(var4 * 3.0F + var18 * 1.4);
         var0.circleFill(var20, var11, 7.0F * var3, BULBS[var18 % 5], 0.15F * var12);
         var0.circleFill(var20, var11, 2.8F * var3, BULBS[var18 % 5], 0.6F + 0.4F * var12);
      }

      float var19 = 0.85F + 0.15F * (float)Math.sin(var4 * 5.0F);

      for (int var21 = 0; var21 < 2; var21++) {
         float var23 = var7 + (var21 == 0 ? 14 : 104) * var3;
         float var24 = var2 - var6 + 24.0F * var3;
         float var13 = 32.0F * var3;
         float var14 = 32.0F * var3;
         var0.circleFill(var23 + var13 / 2.0F, var24 + var14 / 2.0F, 34.0F * var3, -7319562, 0.1F * var19);
         var0.rectFill(var23, var24, var23 + var13, var24 + var14, -5728, var19, 2.0F * var3);
         if (var21 == 0) {
            float var15 = var23 + var13 / 2.0F;
            float var16 = var24 + 17.0F * var3;
            var0.circleFill(var15, var16 + 6.0F * var3, 9.0F * var3, -1950907, 1.0F);
            var0.circleFill(var15, var16 - 2.0F * var3, 5.5F * var3, -5138190, 1.0F);
            var0.circleFill(var15, var16 + 1.5F * var3, 5.0F * var3, -1, 1.0F);
            var0.circleFill(var15, var16 - 3.0F * var3, 3.0F * var3, -5138190, 1.0F);
            var0.tri(
               var15 - 6.0F * var3, var16 - 5.0F * var3, var15 + 6.0F * var3, var16 - 5.0F * var3, var15 + 8.0F * var3, var16 - 15.0F * var3, -1950907, 1.0F
            );
            var0.circleFill(var15 + 8.0F * var3, var16 - 15.0F * var3, 2.4F * var3, -1, 1.0F);
         }

         var0.rect(var23, var24, var23 + var13, var24 + var14, -1, 1.0F, 2.0F * var3, 2.2F * var3);
         var0.line(var23 + var13 / 2.0F, var24, var23 + var13 / 2.0F, var24 + var14, -1, 1.0F, 1.6F * var3);
         var0.line(var23, var24 + var14 / 2.0F, var23 + var13, var24 + var14 / 2.0F, -1, 1.0F, 1.6F * var3);
         var0.rectFill(var23 - 3.0F * var3, var24 + var14, var23 + var13 + 3.0F * var3, var24 + var14 + 4.0F * var3, -1, 1.0F, 2.0F * var3);
      }

      float var22 = var1 - 11.0F * var3;
      var0.rectFill(var22, var2 - 46.0F * var3, var22 + 22.0F * var3, var2 - 6.0F * var3, -14741174, 1.0F, 2.0F * var3);
      var0.circleFill(var22 + 17.0F * var3, var2 - 26.0F * var3, 1.8F * var3, -7319562, 1.0F);
      var0.circle(var1, var2 - 36.0F * var3, 8.0F * var3, -14507940, 1.0F, 3.4F * var3);
      var0.circleFill(var1 - 5.0F * var3, var2 - 40.0F * var3, 1.8F * var3, -1950907, 1.0F);
      var0.circleFill(var1 + 4.0F * var3, var2 - 31.0F * var3, 1.8F * var3, -7319562, 1.0F);
      var0.circleFill(var1, var2 - 29.0F * var3, 2.2F * var3, -1950907, 1.0F);
   }

   static void snow(Gfx var0, float var1, float var2, float var3, float var4) {
      for (int var5 = 0; var5 < 90; var5++) {
         float var6 = hash(var5, 1);
         float var7 = hash(var5, 2) * 6.283F;
         float var8 = hash(var5, 3);
         float var9 = 22.0F + 46.0F * var6;
         float var10 = fract(hash(var5, 4) + (float)Math.sin(var4 * 0.5 + var7) * 0.02F) * var1;
         float var11 = (var8 * (var2 + 40.0F * var3) + var4 * var9 * var3) % (var2 + 40.0F * var3) - 20.0F * var3;
         float var12 = (0.8F + 2.3F * var6) * var3;
         float var13 = 0.35F + 0.55F * var6;
         if (var6 > 0.8F) {
            var0.circleFill(var10, var11, var12 * 2.2F, -1, 0.07F);
         }

         var0.circleFill(var10, var11, var12, -1, var13);
      }
   }

   static void garland(Gfx var0, float var1, float var2, float var3, float var4) {
      float var5 = 230.0F * var3;
      float var6 = 24.0F * var3;
      float var7 = 5.0F * var3;
      int var8 = (int)(var1 / (6.0F * var3)) + 2;
      float var9 = 0.0F;
      float var10 = var7;

      for (int var11 = 1; var11 <= var8; var11++) {
         float var12 = var11 * 6 * var3;
         float var13 = var12 % var5 / var5;
         float var14 = var7 + var6 * (float)Math.sin(Math.PI * var13);
         var0.line(var9, var10, var12, var14, -15774418, 1.0F, 4.2F * var3);
         var0.line(var9, var10 - 0.8F * var3, var12, var14 - 0.8F * var3, -14507940, 0.9F, 1.6F * var3);
         var9 = var12;
         var10 = var14;
      }

      int var18 = (int)(var1 / (46.0F * var3)) + 1;

      for (int var19 = 0; var19 < var18; var19++) {
         float var20 = 20.0F * var3 + var19 * 46 * var3;
         float var21 = var20 % var5 / var5;
         float var15 = var7 + var6 * (float)Math.sin(Math.PI * var21) + 2.0F * var3;
         int var16 = BULBS[var19 % BULBS.length];
         float var17 = 0.65F + 0.35F * (float)Math.sin(var4 * 3.2 + var19 * 1.9);
         var0.rectFill(var20 - 2.0F * var3, var15, var20 + 2.0F * var3, var15 + 5.0F * var3, -11134520, 1.0F, 1.0F * var3);
         var0.circleFill(var20, var15 + 11.0F * var3, 14.0F * var3, var16, 0.1F * var17);
         var0.circleFill(var20, var15 + 11.0F * var3, 9.0F * var3, var16, 0.16F * var17);
         var0.circleFill(var20, var15 + 11.0F * var3, 5.0F * var3, var16, 0.55F + 0.45F * var17);
         var0.circleFill(var20 - 1.5F * var3, var15 + 9.5F * var3, 1.6F * var3, -1, 0.7F * var17);
      }
   }

   static void goldFrame(Gfx var0, float var1, float var2, float var3, float var4) {
      float var5 = 10.0F * var3;
      float var6 = 38.0F * var3;
      float var7 = 2.4F * var3;
      float var8 = 0.55F + 0.15F * (float)Math.sin(var4 * 1.5);
      var0.line(var5, var2 * 0.45F, var5, var5, -11134520, var8 * 0.55F, 1.1F * var3);
      var0.line(var5, var5, var1 - var5, var5, -11134520, var8 * 0.55F, 1.1F * var3);
      var0.line(var1 - var5, var5, var1 - var5, var2 * 0.45F, -11134520, var8 * 0.55F, 1.1F * var3);
      var0.line(var5, var5 + var6, var5, var5, -7319562, 0.95F, var7);
      var0.line(var5, var5, var5 + var6, var5, -7319562, 0.95F, var7);
      var0.line(var1 - var5 - var6, var5, var1 - var5, var5, -7319562, 0.95F, var7);
      var0.line(var1 - var5, var5, var1 - var5, var5 + var6, -7319562, 0.95F, var7);
      float var9 = 240.0F * var3;
      float var10 = var4 * 230.0F * var3 % (var1 + 2.0F * var9) - var9;
      var0.rectGrad(var10, var5 - 1.5F * var3, var10 + var9 * 0.5F, var5 + 1.5F * var3, 16771488, -5728, -5728, 16771488, 0.9F);
      var0.rectGrad(var10 + var9 * 0.5F, var5 - 1.5F * var3, var10 + var9, var5 + 1.5F * var3, -5728, 16771488, 16771488, -5728, 0.9F);
   }

   static void card(Gfx var0, float var1, float var2, String var3) {
      VipMenuPatch2.card(var0, var1, var2, var3);
   }

   static void tree(Gfx var0, float var1, float var2, float var3, float var4) {
      float var5 = 150.0F * var3;
      var0.circleFill(var1, var2 - var5 * 0.5F, var5 * 0.55F, -13912461, 0.025F);
      var0.rectFill(var1 - 7.0F * var3, var2 - 14.0F * var3, var1 + 7.0F * var3, var2, -13624213, 1.0F, 1.0F * var3);
      float[] var6 = new float[]{96.0F * var3, 74.0F * var3, 50.0F * var3};
      float[] var7 = new float[]{var2 - 12.0F * var3, var2 - 50.0F * var3, var2 - 88.0F * var3};
      float[] var8 = new float[]{56.0F * var3, 52.0F * var3, 50.0F * var3};
      int[] var9 = new int[]{-15774418, -15238587, -14507940};

      for (int var10 = 0; var10 < 3; var10++) {
         float var11 = var7[var10];
         float var12 = var11 - var8[var10];
         float var13 = var6[var10] / 2.0F;
         var0.tri(var1 - var13, var11, var1 + var13, var11, var1, var12, var9[var10], 1.0F);
         var0.tri(var1, var12, var1 + var13, var11, var1 + var13 * 0.1F, var11, -15774418, 0.35F);
         var0.line(var1 - var13, var11, var1 + var13, var11, -16108770, 0.8F, 1.5F * var3);
      }

      for (int var20 = 0; var20 < 3; var20++) {
         float var22 = var7[var20];
         float var25 = var6[var20] / 2.0F * 0.8F;
         var0.line(var1 - var25, var22 - 6.0F * var3, var1 + var25, var22 - 20.0F * var3, -7319562, 0.8F, 1.6F * var3);
      }

      float[][] var21 = new float[][]{
         {-24.0F, -22.0F},
         {20.0F, -28.0F},
         {-8.0F, -62.0F},
         {26.0F, -70.0F},
         {-18.0F, -100.0F},
         {10.0F, -112.0F},
         {0.0F, -88.0F},
         {-30.0F, -42.0F},
         {32.0F, -50.0F}
      };

      for (int var23 = 0; var23 < var21.length; var23++) {
         float var26 = var1 + var21[var23][0] * var3;
         float var28 = var2 + var21[var23][1] * var3;
         int var14 = BULBS[var23 % BULBS.length];
         float var15 = 0.6F + 0.4F * (float)Math.sin(var4 * 3.0F + var23 * 1.3);
         var0.circleFill(var26, var28, 9.0F * var3, var14, 0.12F * var15);
         var0.circleFill(var26, var28, 4.2F * var3, var14, 0.85F + 0.15F * var15);
         var0.circleFill(var26 - 1.2F * var3, var28 - 1.4F * var3, 1.3F * var3, -1, 0.8F);
      }

      float var24 = var2 - 140.0F * var3;
      float var27 = 15.0F * var3;
      float var29 = 0.8F + 0.2F * (float)Math.sin(var4 * 2.4);
      var0.circleFill(var1, var24, var27 * 2.4F, -7319562, 0.1F * var29);
      var0.circleFill(var1, var24, var27 * 1.6F, -5728, 0.14F * var29);

      for (int var30 = 0; var30 < 2; var30++) {
         float var32 = (var30 == 0 ? -90.0F : -30.0F) * (float) Math.PI / 180.0F;
         float[] var16 = new float[3];
         float[] var17 = new float[3];

         for (int var18 = 0; var18 < 3; var18++) {
            float var19 = var32 + var18 * 2.0944F;
            var16[var18] = var1 + (float)Math.cos(var19) * var27;
            var17[var18] = var24 + (float)Math.sin(var19) * var27;
         }

         var0.tri(var16[0], var17[0], var16[1], var17[1], var16[2], var17[2], var30 == 0 ? -7319562 : -5728, 1.0F);
      }

      float[][] var31 = new float[][]{{-62.0F, 26.0F, -1950907.0F}, {48.0F, 22.0F, -1.1688961E7F}, {-34.0F, 18.0F, -605101.0F}};

      for (int var33 = 0; var33 < var31.length; var33++) {
         float var34 = var1 + var31[var33][0] * var3;
         float var35 = var31[var33][1] * var3;
         float var36 = var2;
         int var37 = (int)var31[var33][2];
         var0.rectFill(var34, var36 - var35, var34 + var35, var36, var37, 1.0F, 2.0F * var3);
         var0.rectFill(var34 + var35 / 2.0F - 2.0F * var3, var36 - var35, var34 + var35 / 2.0F + 2.0F * var3, var36, var33 == 2 ? -1950907 : -5728, 1.0F, 0.0F);
         var0.rectFill(var34, var36 - var35 / 2.0F - 2.0F * var3, var34 + var35, var36 - var35 / 2.0F + 2.0F * var3, var33 == 2 ? -1950907 : -5728, 1.0F, 0.0F);
         var0.circleFill(var34 + var35 / 2.0F - 4.0F * var3, var36 - var35 - 2.0F * var3, 3.5F * var3, var33 == 2 ? -1950907 : -5728, 1.0F);
         var0.circleFill(var34 + var35 / 2.0F + 4.0F * var3, var36 - var35 - 2.0F * var3, 3.5F * var3, var33 == 2 ? -1950907 : -5728, 1.0F);
      }
   }

   static void vEmblem(Gfx var0, float var1, float var2, float var3, float var4, float var5) {
      VipMenuPatch.vEmblem(var0, var1, var2, var3, var4, var5);
   }

   static void logo(Gfx var0, float var1, float var2, float var3, float var4, float var5, float var6, String var7, float var8) {
      var0.circleFill(var1, var2 - 20.0F * var3, 150.0F * var3, -7319562, 0.05F * var5);
      var0.circleFill(var1, var2 - 20.0F * var3, 100.0F * var3, -5728, 0.06F * var5);
      float var9 = 0.55F + 0.45F * easeOutBack((var4 - 0.2F) / 0.8F);
      float var10 = smooth((var4 - 0.2F) / 0.5F) * var5;
      vEmblem(var0, var1, var2 - 62.0F * var3, 140.0F * var3 * var9, var10, var4);
      String var11 = "VIP";
      float var12 = 116.0F * var3;
      float var13 = 16.0F * var3;
      float var14 = 0.0F;

      for (int var15 = 0; var15 < var11.length(); var15++) {
         var14 += var0.textWidth(true, var12, var11.substring(var15, var15 + 1)) + (var15 < 2 ? var13 : 0.0F);
      }

      float var20 = var1 - var14 / 2.0F;

      for (int var16 = 0; var16 < var11.length(); var16++) {
         String var17 = var11.substring(var16, var16 + 1);
         float var18 = smooth((var6 - 0.7F - var16 * 0.14F) / 0.35F) * var5;
         float var19 = (1.0F - easeOut((var6 - 0.7F - var16 * 0.14F) / 0.45F)) * 30.0F * var3;
         var0.text(true, var12, var20 + 2.0F * var3, var2 + 8.0F * var3 + var19 + 2.0F * var3, -13563014, var18 * 0.8F, var17);
         var0.text(true, var12, var20, var2 + 8.0F * var3 + var19, -7319562, var18, var17);
         var0.text(true, var12, var20, var2 + 8.0F * var3 + var19 - 1.0F * var3, -5728, var18 * 0.35F, var17);
         var20 += var0.textWidth(true, var12, var17) + var13;
      }

      float var21 = smooth((var4 - 1.55F) / 0.45F) * var5 * var8;
      spaced(var0, true, 22.0F * var3, var1, var2 + 142.0F * var3, -5728, var21, "VEXOR  CLIENT", 9.0F * var3);
      float var22 = smooth((var4 - 1.85F) / 0.45F) * var5 * var8;
      var0.line(var1 - 90.0F * var3, var2 + 176.0F * var3, var1 + 90.0F * var3, var2 + 176.0F * var3, -7319562, var22 * 0.8F, 1.5F * var3);
      spaced(var0, false, 17.0F * var3, var1, var2 + 186.0F * var3, -1, var22, "Welcome back, " + (var7 == null ? "Player" : var7), 1.5F * var3);
   }

   static void introScene(Gfx var0, float var1, float var2, float var3, float var4, String var5) {
      VexMenu.intro(var0, var1, var2, var3, var4, var5);
   }

   static void introFlash(Gfx var0, float var1, float var2, float var3) {
      VexMenu.flash(var0, var1, var2, var3);
   }

   static String vexClockLine() {
      return VipMenuPatch.clock();
   }

   static final class ImGfx implements Gfx {
      private final MenuFrame c;
      private final ImDrawList d;

      ImGfx(MenuFrame var1, ImDrawList var2) {
         this.c = var1;
         this.d = var2;
      }

      private int col(int var1, float var2) {
         return MenuFrame.col(var1, var2);
      }

      @Override
      public void line(float var1, float var2, float var3, float var4, int var5, float var6, float var7) {
         this.d.addLine(var1, var2, var3, var4, this.col(var5, var6), var7);
      }

      @Override
      public void rect(float var1, float var2, float var3, float var4, int var5, float var6, float var7, float var8) {
         this.d.addRect(var1, var2, var3, var4, this.col(var5, var6), var7, 0, var8);
      }

      @Override
      public void rectFill(float var1, float var2, float var3, float var4, int var5, float var6, float var7) {
         this.d.addRectFilled(var1, var2, var3, var4, this.col(var5, var6), var7);
      }

      @Override
      public void rectGrad(float var1, float var2, float var3, float var4, int var5, int var6, int var7, int var8, float var9) {
         this.d.addRectFilledMultiColor(var1, var2, var3, var4, this.col(var5, var9), this.col(var6, var9), this.col(var7, var9), this.col(var8, var9));
      }

      @Override
      public void circleFill(float var1, float var2, float var3, int var4, float var5) {
         this.d.addCircleFilled(var1, var2, var3, this.col(var4, var5), 24);
      }

      @Override
      public void circle(float var1, float var2, float var3, int var4, float var5, float var6) {
         this.d.addCircle(var1, var2, var3, this.col(var4, var5), 24, var6);
      }

      @Override
      public void tri(float var1, float var2, float var3, float var4, float var5, float var6, int var7, float var8) {
         this.d.addTriangleFilled(var1, var2, var3, var4, var5, var6, this.col(var7, var8));
      }

      @Override
      public void quad(float var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, int var9, float var10) {
         this.d.addQuadFilled(var1, var2, var3, var4, var5, var6, var7, var8, this.col(var9, var10));
      }

      @Override
      public void text(boolean var1, float var2, float var3, float var4, int var5, float var6, String var7) {
         var3 = Math.round(var3);
         var4 = Math.round(var4);
         if (!(var6 <= 0.003F)) {
            ImFont var8 = var1 ? this.c.nameFont() : this.c.itemFont();
            if (var8 == null) {
               this.d.addText(var3, var4, this.col(var5, var6), var7);
            } else {
               this.d.addText(var8, Math.max(1, Math.round(var2)), var3, var4, this.col(var5, var6), var7);
            }
         }
      }

      @Override
      public float textWidth(boolean var1, float var2, String var3) {
         ImFont var4 = var1 ? this.c.nameFont() : this.c.itemFont();
         if (var4 == null) {
            return var3.length() * var2 * 0.55F;
         }

         float var5 = var4.getFontSize();
         return this.c.textWidth(var4, var3) * (var5 > 0.0F ? var2 / var5 : 1.0F);
      }
   }
}
