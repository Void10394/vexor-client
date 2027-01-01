package net.vexor.client.gui.mainmenu;

import imgui.ImDrawList;
import imgui.ImFont;
import imgui.ImGui;
import imgui.ImGuiIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.vexor.client.config.ThemeStore;
import net.vexor.client.gui.VexorWidgets;
import net.vexor.client.gui.GuiPalette;

public final class VexClickGui {
   private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");
   private static long lastCall;
   private static long openedAt;
   private static boolean themeChecked;
   private static volatile boolean broken;

   private VexClickGui() {
   }

   static int accent() {
      try {
         int var0 = GuiPalette.accent();
         int var1 = var0 >>> 24;
         int var2 = var0 >> 16 & 0xFF;
         int var3 = var0 >> 8 & 0xFF;
         int var4 = var0 & 0xFF;
         if (var1 == 0) {
            var1 = 255;
         }

         return var1 << 24 | var4 << 16 | var3 << 8 | var2;
      } catch (Throwable var5) {
         return -7907628;
      }
   }

   static int shade(int var0, float var1) {
      int var2 = Math.min(255, Math.round((var0 >> 16 & 0xFF) * var1));
      int var3 = Math.min(255, Math.round((var0 >> 8 & 0xFF) * var1));
      int var4 = Math.min(255, Math.round((var0 & 0xFF) * var1));
      return 0xFF000000 | var2 << 16 | var3 << 8 | var4;
   }

   static int lighten(int var0, float var1) {
      int var2 = var0 >> 16 & 0xFF;
      int var3 = var0 >> 8 & 0xFF;
      int var4 = var0 & 0xFF;
      var2 += Math.round((255 - var2) * var1);
      var3 += Math.round((255 - var3) * var1);
      var4 += Math.round((255 - var4) * var1);
      return 0xFF000000 | var2 << 16 | var3 << 8 | var4;
   }

   private static void ensureTheme() {
      if (!themeChecked) {
         themeChecked = true;

         try {
            Path var0 = Path.of("config", "vexor-noir-theme.done");
            if (Files.exists(var0)) {
               return;
            }

            ThemeStore var1 = ThemeStore.get();

            for (ThemeStore.Preset var3 : ThemeStore.PRESETS) {
               if (var3.name().equals("Noir Gold")) {
                  var1.applyPreset(var3);
                  var1.save();
                  GuiPalette.refresh();
                  break;
               }
            }

            Files.createDirectories(var0.getParent());
            Files.writeString(var0, "1");
         } catch (Throwable var4) {
         }
      }
   }

   public static void backdrop() {
      if (!broken) {
         try {
            ensureTheme();
            long var0 = System.nanoTime();
            if (var0 - lastCall > 400000000L) {
               openedAt = var0;
            }

            lastCall = var0;
            float var2 = (float)(var0 - openedAt) / 1.0E9F;
            ImGuiIO var3 = ImGui.getIO();
            float var4 = var3.getDisplaySizeX();
            float var5 = var3.getDisplaySizeY();
            float var6 = VexorWidgets.s(1.0F);
            VexClickGui.ImDraw var7 = new VexClickGui.ImDraw(ImGui.getBackgroundDrawList());
            backdrop(var7, var4, var5, var6, var2, accent(), LocalTime.now().format(HM));
         } catch (Throwable var8) {
            broken = true;
         }
      }
   }

   public static void backdrop(Gfx var0, float var1, float var2, float var3, float var4, int var5, String var6) {
      float var7 = VexMenu.easeOut(VexMenu.seg(var4, 0.0F, 0.45F));
      int var8 = lighten(var5, 0.45F);
      int var9 = shade(var5, 0.55F);
      int var10 = -16777216;
      byte var11 = 0;
      var0.rectFill(0.0F, 0.0F, var1, var2, -16448508, 0.3F * var7, 0.0F);
      float var12 = Math.min(var1, var2) * 0.22F;
      var0.rectGrad(0.0F, 0.0F, var1, var12, var10, var10, var11, var11, 0.55F * var7);
      var0.rectGrad(0.0F, var2 - var12, var1, var2, var11, var11, var10, var10, 0.7F * var7);
      var0.rectGrad(0.0F, 0.0F, var12, var2, var10, var11, var11, var10, 0.5F * var7);
      var0.rectGrad(var1 - var12, 0.0F, var1, var2, var11, var10, var10, var11, 0.5F * var7);
      VexMenu.glow(var0, var1 * 0.5F, var2 * 1.05F, Math.min(var1, var2) * 0.7F, var5, 0.1F * var7, 14);

      for (int var13 = 0; var13 < 5; var13++) {
         float var14 = -0.5F + var13 * 0.25F + (float)Math.sin(var4 * 0.2F + var13) * 0.03F;
         float var15 = var2 * 1.2F;
         float var16 = 0.03F + 0.015F * VexMenu.hash(var13, 9);
         float var17 = var1 * 0.5F;
         float var18 = -var2 * 0.15F;
         var0.tri(
            var17,
            var18,
            var17 + (float)Math.sin(var14 - var16) * var15,
            var18 + (float)Math.cos(var14 - var16) * var15,
            var17 + (float)Math.sin(var14 + var16) * var15,
            var18 + (float)Math.cos(var14 + var16) * var15,
            var5,
            0.018F * var7
         );
      }

      for (int var23 = 0; var23 < 40; var23++) {
         float var25 = 0.3F + VexMenu.hash(var23, 21) * 0.7F;
         float var27 = VexMenu.hash(var23, 22) * var1 + (float)Math.sin(var4 * 0.35F + var23) * 10.0F * var3;
         float var29 = var2 - (VexMenu.hash(var23, 23) * (var2 + 60.0F * var3) + var4 * (8.0F + 16.0F * var25) * var3) % (var2 + 60.0F * var3) + 30.0F * var3;
         float var31 = 0.55F + 0.45F * (float)Math.sin(var4 * (0.9F + VexMenu.hash(var23, 24) * 2.0F) + var23 * 2.0F);
         float var33 = (1.0F + VexMenu.hash(var23, 25) * (var23 % 6 == 0 ? 5.0F : 2.2F)) * var3;
         float var19 = (var23 % 6 == 0 ? 0.08F : 0.26F) * var25 * var31 * var7;
         if (var23 % 6 == 0) {
            VexMenu.glow(var0, var27, var29, var33 * 2.2F, var5, var19 * 1.4F, 4);
         }

         var0.circleFill(var27, var29, var33, var23 % 3 == 0 ? var8 : var5, var19);
      }

      float var24 = 14.0F * var3;
      float var26 = 50.0F * var3;
      corner(var0, var24, var24, var26, 1, 1, var3, var5, var8, var9, var7);
      corner(var0, var1 - var24, var24, var26, -1, 1, var3, var5, var8, var9, var7);
      corner(var0, var24, var2 - var24, var26, 1, -1, var3, var5, var8, var9, var7);
      corner(var0, var1 - var24, var2 - var24, var26, -1, -1, var3, var5, var8, var9, var7);
      float var28 = 34.0F * var3;
      float var30 = var2 - 40.0F * var3;
      VexMenu.diamond(var0, var28, var30 + 6.0F * var3, 3.2F * var3, var8, 0.9F * var7);
      float var32 = var28 + 11.0F * var3;

      for (char var21 : "VEXOR CLIENT".toCharArray()) {
         String var22 = String.valueOf(var21);
         var0.text(true, 11.0F * var3, var32, var30, var5, 0.85F * var7, var22);
         var32 += var0.textWidth(true, 11.0F * var3, var22) + 3.2F * var3;
      }

      var0.text(false, 11.0F * var3, var32 + 8.0F * var3, var30, -6647416, 0.75F * var7, var6);
   }

   static void corner(Gfx var0, float var1, float var2, float var3, int var4, int var5, float var6, int var7, int var8, int var9, float var10) {
      var0.line(var1, var2, var1 + var4 * var3, var2, var7, 0.55F * var10, 1.2F * var6);
      var0.line(var1, var2, var1, var2 + var5 * var3, var7, 0.55F * var10, 1.2F * var6);
      var0.line(var1 + var4 * 6 * var6, var2 + var5 * 6 * var6, var1 + var4 * var3 * 0.55F, var2 + var5 * 6 * var6, var9, 0.5F * var10, 1.0F * var6);
      var0.line(var1 + var4 * 6 * var6, var2 + var5 * 6 * var6, var1 + var4 * 6 * var6, var2 + var5 * var3 * 0.55F, var9, 0.5F * var10, 1.0F * var6);
      VexMenu.diamond(var0, var1, var2, 3.2F * var6, var8, 0.9F * var10);
      VexMenu.diamond(var0, var1 + var4 * var3, var2, 2.0F * var6, var7, 0.7F * var10);
      VexMenu.diamond(var0, var1, var2 + var5 * var3, 2.0F * var6, var7, 0.7F * var10);
   }

   public static void panelChrome() {
      chrome(42.0F);
   }

   public static void frameChrome() {
      chrome(0.0F);
   }

   private static void chrome(float var0) {
      if (!broken) {
         try {
            float var1 = ImGui.getWindowPosX();
            float var2 = ImGui.getWindowPosY();
            float var3 = ImGui.getWindowWidth();
            float var4 = ImGui.getWindowHeight();
            float var5 = VexorWidgets.s(1.0F);
            float var6 = ImGui.getStyle().getWindowRounding();
            panelChrome(new VexClickGui.ImDraw(ImGui.getWindowDrawList()), var1, var2, var3, var4, var5, var6, var0 * var5, accent());
         } catch (Throwable var7) {
            broken = true;
         }
      }
   }

   public static void panelChrome(Gfx var0, float var1, float var2, float var3, float var4, float var5, float var6, float var7, int var8) {
      int var9 = lighten(var8, 0.45F);
      int var10 = shade(var8, 0.55F);
      float var11 = var1 + var3 * 0.5F;
      float var12 = var7 > 0.0F ? var7 : Math.min(var4 * 0.5F, 26.0F * var5);
      var0.rectGrad(var1 + 1.0F, var2 + 1.0F, var1 + var3 - 1.0F, var2 + var12, var8 & 16777215 | 570425344, var8 & 16777215 | 234881024, 0, 0, 1.0F);
      var0.rect(var1, var2, var1 + var3, var2 + var4, var8, 0.38F, var6, 1.0F * var5);
      var0.rect(
         var1 + 3.0F * var5,
         var2 + 3.0F * var5,
         var1 + var3 - 3.0F * var5,
         var2 + var4 - 3.0F * var5,
         var10,
         0.16F,
         Math.max(0.0F, var6 - 3.0F * var5),
         1.0F * var5
      );
      if (var7 > 0.0F) {
         float var13 = var2 + var7 - 0.5F * var5;
         var0.line(var1 + 12.0F * var5, var13, var11 - 7.0F * var5, var13, var8, 0.45F, 1.0F * var5);
         var0.line(var11 + 7.0F * var5, var13, var1 + var3 - 12.0F * var5, var13, var8, 0.45F, 1.0F * var5);
         VexMenu.diamond(var0, var11, var13, 3.0F * var5, var9, 0.9F);
      } else {
         VexMenu.diamond(var0, var11, var2, 3.0F * var5, var9, 0.9F);
      }

      VexMenu.diamond(var0, var1 + 7.0F * var5, var2 + 7.0F * var5, 2.0F * var5, var9, 0.75F);
      VexMenu.diamond(var0, var1 + var3 - 7.0F * var5, var2 + 7.0F * var5, 2.0F * var5, var9, 0.75F);
      var0.line(var1 + var3 * 0.3F, var2 + var4 - 1.0F * var5, var1 + var3 * 0.7F, var2 + var4 - 1.0F * var5, var9, 0.35F, 1.0F * var5);
   }

   static final class ImDraw implements Gfx {
      private final ImDrawList d;

      ImDraw(ImDrawList var1) {
         this.d = var1;
      }

      private static int c(int var0, float var1) {
         return MenuFrame.col(var0, var1);
      }

      @Override
      public void line(float var1, float var2, float var3, float var4, int var5, float var6, float var7) {
         this.d.addLine(var1, var2, var3, var4, c(var5, var6), var7);
      }

      @Override
      public void rect(float var1, float var2, float var3, float var4, int var5, float var6, float var7, float var8) {
         this.d.addRect(var1, var2, var3, var4, c(var5, var6), var7, 0, var8);
      }

      @Override
      public void rectFill(float var1, float var2, float var3, float var4, int var5, float var6, float var7) {
         this.d.addRectFilled(var1, var2, var3, var4, c(var5, var6), var7);
      }

      @Override
      public void rectGrad(float var1, float var2, float var3, float var4, int var5, int var6, int var7, int var8, float var9) {
         this.d.addRectFilledMultiColor(var1, var2, var3, var4, c(var5, var9), c(var6, var9), c(var7, var9), c(var8, var9));
      }

      @Override
      public void circleFill(float var1, float var2, float var3, int var4, float var5) {
         this.d.addCircleFilled(var1, var2, var3, c(var4, var5), 0);
      }

      @Override
      public void circle(float var1, float var2, float var3, int var4, float var5, float var6) {
         this.d.addCircle(var1, var2, var3, c(var4, var5), 24, var6);
      }

      @Override
      public void tri(float var1, float var2, float var3, float var4, float var5, float var6, int var7, float var8) {
         this.d.addTriangleFilled(var1, var2, var3, var4, var5, var6, c(var7, var8));
      }

      @Override
      public void quad(float var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, int var9, float var10) {
         this.d.addQuadFilled(var1, var2, var3, var4, var5, var6, var7, var8, c(var9, var10));
      }

      @Override
      public void text(boolean var1, float var2, float var3, float var4, int var5, float var6, String var7) {
         if (!(var6 <= 0.003F)) {
            this.d.addText(ImGui.getFont(), Math.max(1, Math.round(var2)), Math.round(var3), Math.round(var4), c(var5, var6), var7);
         }
      }

      @Override
      public float textWidth(boolean var1, float var2, String var3) {
         ImFont var4 = ImGui.getFont();
         return var4.calcTextSizeAX(var2, Float.MAX_VALUE, 0.0F, var3);
      }
   }
}
