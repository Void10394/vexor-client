package net.vexor.client.gui;

import imgui.ImDrawList;
import imgui.ImFont;
import imgui.ImGui;
import imgui.ImGuiIO;
import java.lang.reflect.Method;
import java.util.Locale;
import net.vexor.client.imgui.ImGuiManager;

public final class VipIntro {
   private static final int GOLD = -11430;
   private static final int GOLD_DARK = -4684277;
   private static final int GOLD_LIGHT = -3408;
   private static final int BG_TOP = -16448509;
   private static final int BG_BOTTOM = -14806009;
   private static final String ICON = "/assets/vexor/icons/icon_256.png";
   private static long startNanos = -1L;
   private static long lastNanos = -1L;
   private static boolean introPlayed = false;
   private static boolean introActive = false;
   private static boolean broken = false;
   private static float shownFill = 0.0F;

   private VipIntro() {
   }

   public static void draw(float var0, float var1, String var2, long var3) {
      if (!broken) {
         try {
            render(var0, var1, var2, var3);
            return;
         } catch (Throwable var7) {
            broken = true;
         }
      }

      try {
         Method var5 = LoadingScreens.class.getDeclaredMethod("draw", float.class, float.class, String.class, long.class);
         var5.setAccessible(true);
         var5.invoke(null, var0, var1, var2, var3);
      } catch (Throwable var6) {
      }
   }

   private static void render(float var0, float var1, String var2, long var3) {
      ImGuiIO var5 = ImGui.getIO();
      float var6 = var5.getDisplaySizeX();
      float var7 = var5.getDisplaySizeY();
      float var8 = Math.max(0.6F, ImGuiManager.getInstance().uiScale());
      float var9 = Math.max(0.001F, var5.getDeltaTime());
      if (startNanos < 0L || lastNanos > 0L && var3 - lastNanos > 2000000000L) {
         startNanos = var3;
      }

      lastNanos = var3;
      float var10 = (float)(var3 - startNanos) / 1.0E9F;
      if (!introPlayed && "Loading".equals(var2)) {
         introActive = true;
      }

      if (introActive && var10 > 3.6F) {
         introActive = false;
         introPlayed = true;
      }

      float var11 = introActive ? var10 : 99.0F;
      ImDrawList var12 = ImGui.getForegroundDrawList();
      float var13 = clamp01(var0);
      float var14 = var6 * 0.5F;
      float var15 = var7 * 0.5F - 28.0F * var8;
      var12.addRectFilledMultiColor(
         0.0F,
         0.0F,
         var6,
         var7,
         EgyptDraw.col(-16448509, var13),
         EgyptDraw.col(-16448509, var13),
         EgyptDraw.col(-14806009, var13),
         EgyptDraw.col(-14806009, var13)
      );
      float var16 = easeOut(clamp01(var11 / 1.0F));
      float var17 = 0.85F + 0.15F * (float)Math.sin(var10 * 2.2F);
      EgyptDraw.glow(var12, var14, var15, 190.0F * var8 * var16 * var17, -11430, 0.32F * var13);
      EgyptDraw.glow(var12, var14, var15, 95.0F * var8 * var16, -3408, 0.16F * var13);
      drawSparkles(var12, var6, var7, var8, var10, var13);
      float var18 = easeOutBack(clamp01((var11 - 0.25F) / 0.9F));
      float var19 = clamp01((var11 - 0.25F) / 0.5F) * var13;
      float var20 = 128.0F * var8 * (0.78F + 0.22F * var18);
      float var21 = (float)Math.sin(var10 * 1.6F) * 3.0F * var8;
      float var22 = var14 - var20 * 0.5F;
      float var23 = var15 - var20 * 0.5F + var21;
      float var24 = var20 * 0.78F;
      float var25 = var19;
      float var26 = var10 * 1.1F;
      arc(var12, var14, var15 + var21, var24, var26, var26 + 2.4F, EgyptDraw.col(-11430, 0.95F * var25), 2.6F * var8);
      arc(var12, var14, var15 + var21, var24, var26 + 3.14F, var26 + 4.9F, EgyptDraw.col(-3408, 0.7F * var25), 2.0F * var8);
      arc(var12, var14, var15 + var21, var24 + 9.0F * var8, -var26 * 0.7F, -var26 * 0.7F + 1.5F, EgyptDraw.col(-11597128, 0.8F * var25), 1.6F * var8);

      try {
         long var27 = EgyptDraw.texture("/assets/vexor/icons/icon_256.png").id();
         var12.addImage(var27, var22, var23, var22 + var20, var23 + var20, 0.0F, 0.0F, 1.0F, 1.0F, EgyptDraw.col(-1, var19));
      } catch (Throwable var50) {
      }

      var12.addRect(var22, var23, var22 + var20, var23 + var20, EgyptDraw.col(-11430, 0.9F * var19), var20 * 0.22F, 0, 2.2F * var8);
      float var51 = (var11 - 1.3F) / 0.8F;
      if (var51 > 0.0F && var51 < 1.0F) {
         float var28 = var22 - var20 * 0.3F + var20 * 1.6F * var51;
         float var29 = (float)Math.sin(var51 * Math.PI) * 0.55F * var13;
         var12.addLine(var28, var23 + var20, var28 + var20 * 0.28F, var23, EgyptDraw.col(-3408, var29), 7.0F * var8);
         var12.addLine(var28 + 12.0F * var8, var23 + var20, var28 + var20 * 0.28F + 12.0F * var8, var23, EgyptDraw.col(-3408, var29 * 0.5F), 3.0F * var8);
      }

      ImFont var52 = ImGuiManager.getInstance().menuFont();
      ImFont var53 = ImGuiManager.getInstance().menuTagFont();
      float var30 = var15 + var20 * 0.5F + 34.0F * var8;
      String var31 = "VIP";
      float var32 = 52.0F * var8;
      float var33 = 18.0F * var8;
      float var34 = spacedWidth(var52, var31, var32, var33);
      float var35 = var14 - var34 * 0.5F;

      for (int var36 = 0; var36 < var31.length(); var36++) {
         String var37 = var31.substring(var36, var36 + 1);
         float var38 = clamp01((var11 - (1.0F + var36 * 0.14F)) / 0.45F);
         float var39 = (1.0F - easeOut(var38)) * 14.0F * var8;
         int var40 = EgyptDraw.col(var36 % 2 == 0 ? -11430 : -3408, var38 * var13);
         int var41 = EgyptDraw.col(-16777216, 0.6F * var38 * var13);
         drawText(var12, var52, var32, var35 + 2.0F * var8, var30 + var39 + 2.0F * var8, var41, var37);
         drawText(var12, var52, var32, var35, var30 + var39, var40, var37);
         var35 += charWidth(var52, var37, var32) + var33;
      }

      float var54 = easeOut(clamp01((var11 - 1.7F) / 0.6F));
      float var55 = var30 + var32 + 12.0F * var8;
      float var56 = 130.0F * var8 * var54;
      var12.addLine(var14 - var56, var55, var14 + var56, var55, EgyptDraw.col(-11430, 0.85F * var13), 1.6F * var8);
      var12.addCircleFilled(var14, var55, 3.2F * var8 * var54, EgyptDraw.col(-3408, var13));
      float var57 = clamp01((var11 - 2.0F) / 0.6F);
      EgyptDraw.drawSpaced(var12, var53 != null ? var53 : var52, var14, var55 + 14.0F * var8, "VEXOR CLIENT", 7.0F * var8, -11430, var57 * var13, true);
      float var58 = var1 < 0.0F ? 0.0F : clamp01(var1);
      if (var1 < 0.0F) {
         shownFill = (shownFill + var9 * 0.18F) % 1.0F;
      } else {
         shownFill = shownFill + (var58 - shownFill) * Math.min(1.0F, var9 * 6.0F);
      }

      float var59 = Math.min(var6 * 0.42F, 360.0F * var8);
      float var42 = 4.0F * var8;
      float var43 = var14 - var59 * 0.5F;
      float var44 = var7 - 74.0F * var8;
      float var45 = introActive ? clamp01((var11 - 2.2F) / 0.5F) * var13 : var13;
      var12.addRectFilled(var43, var44, var43 + var59, var44 + var42, EgyptDraw.col(-1, 0.08F * var45), var42);
      if (var1 < 0.0F) {
         float var46 = var59 * 0.3F;
         float var47 = var43 + (var59 + var46) * shownFill - var46;
         float var48 = Math.max(var43, var47);
         float var49 = Math.min(var43 + var59, var47 + var46);
         if (var49 > var48) {
            var12.addRectFilled(var48, var44, var49, var44 + var42, EgyptDraw.col(-11430, var45), var42);
         }
      } else {
         float var60 = var59 * clamp01(shownFill);
         var12.addRectFilled(var43, var44, var43 + var60, var44 + var42, EgyptDraw.col(-11430, var45), var42);
         var12.addCircleFilled(var43 + var60, var44 + var42 * 0.5F, var42 * 1.6F, EgyptDraw.col(-3408, 0.9F * var45));
      }

      String var61 = var2 == null ? "Loading" : var2;
      if (var1 >= 0.0F) {
         var61 = var61 + "  " + Math.round(clamp01(var1) * 100.0F) + "%";
      }

      EgyptDraw.drawSpaced(
         var12, var53 != null ? var53 : var52, var14, var44 + 14.0F * var8, var61.toUpperCase(Locale.ROOT), 3.0F * var8, -6916919, 0.8F * var45, false
      );
   }

   private static void drawSparkles(ImDrawList var0, float var1, float var2, float var3, float var4, float var5) {
      for (int var6 = 0; var6 < 70; var6++) {
         float var7 = frac((float)Math.sin(var6 * 12.9898) * 43758.547F);
         float var8 = frac((float)Math.sin(var6 * 78.233) * 12345.679F);
         float var9 = frac((float)Math.sin(var6 * 39.425) * 24634.635F);
         float var10 = (18.0F + var8 * 46.0F) * var3;
         float var11 = var2 + 20.0F - (var4 * var10 + var9 * (var2 + 40.0F)) % (var2 + 40.0F);
         float var12 = var7 * var1 + (float)Math.sin(var4 * 0.8F + var6) * 12.0F * var3;
         float var13 = 0.35F + 0.65F * (0.5F + 0.5F * (float)Math.sin(var4 * (1.5F + var8 * 3.0F) + var6));
         float var14 = (0.9F + var9 * 2.1F) * var3;
         int var15 = EgyptDraw.col(var9 > 0.7F ? -3408 : -11430, var13 * 0.9F * var5);
         var0.addCircleFilled(var12, var11, var14, var15);
         if (var9 > 0.86F) {
            float var16 = var14 * 3.4F;
            int var17 = EgyptDraw.col(-3408, var13 * 0.6F * var5);
            var0.addLine(var12 - var16, var11, var12 + var16, var11, var17, 1.0F);
            var0.addLine(var12, var11 - var16, var12, var11 + var16, var17, 1.0F);
         }
      }
   }

   private static void arc(ImDrawList var0, float var1, float var2, float var3, float var4, float var5, int var6, float var7) {
      var0.pathClear();
      var0.pathArcTo(var1, var2, var3, var4, var5, 48);
      var0.pathStroke(var6, 0, var7);
   }

   private static void drawText(ImDrawList var0, ImFont var1, float var2, float var3, float var4, int var5, String var6) {
      var3 = Math.round(var3);
      var4 = Math.round(var4);
      if (var1 == null) {
         var0.addText(var3, var4, var5, var6);
      } else {
         var0.addText(var1, Math.round(var2), var3, var4, var5, var6);
      }
   }

   private static float charWidth(ImFont var0, String var1, float var2) {
      if (var0 == null) {
         return var2 * 0.6F;
      }

      float var3 = Math.max(1.0F, var0.getFontSize());
      return EgyptDraw.textWidth(var0, var1) * (var2 / var3);
   }

   private static float spacedWidth(ImFont var0, String var1, float var2, float var3) {
      float var4 = 0.0F;

      for (int var5 = 0; var5 < var1.length(); var5++) {
         var4 += charWidth(var0, var1.substring(var5, var5 + 1), var2);
         if (var5 < var1.length() - 1) {
            var4 += var3;
         }
      }

      return var4;
   }

   private static float frac(float var0) {
      return var0 - (float)Math.floor(var0);
   }

   private static float clamp01(float var0) {
      return var0 < 0.0F ? 0.0F : Math.min(var0, 1.0F);
   }

   private static float easeOut(float var0) {
      float var1 = 1.0F - var0;
      return 1.0F - var1 * var1 * var1;
   }

   private static float easeOutBack(float var0) {
      float var1 = 1.70158F;
      float var2 = var1 + 1.0F;
      float var3 = var0 - 1.0F;
      return 1.0F + var2 * var3 * var3 * var3 + var1 * var3 * var3;
   }
}
