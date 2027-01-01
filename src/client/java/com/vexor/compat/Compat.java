package com.vexor.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import java.lang.reflect.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import org.lwjgl.glfw.GLFW;

public final class Compat {
   private static Field fullscreenField;
   private static Field guiRenderStateField;
   private static Field hudHiddenField;

   private Compat() {
   }

   public static void swing(LivingEntity var0, InteractionHand var1) {
      SwingAnimation var2 = (SwingAnimation)var0.getItemInHand(var1).getOrDefault(DataComponents.INTERACT_ANIMATION, SwingAnimation.DEFAULT);
      var0.swing(var1, var2, true);
   }

   public static void displayClientMessage(LocalPlayer var0, Component var1, boolean var2) {
      if (var2) {
         var0.sendOverlayMessage(var1);
      } else {
         var0.sendSystemMessage(var1);
      }
   }

   public static boolean isKeyDown(Window var0, int var1) {
      int var2 = GLFW.vexorGlfwToSdlKey(var1);
      return var2 >= 0 && InputConstants.isKeyDown(var2);
   }

   public static Screen screen(Minecraft var0) {
      return var0.gui.screen();
   }

   public static void setScreen(Minecraft var0, Screen var1) {
      var0.gui.setScreen(var1);
   }

   public static Overlay getOverlay(Minecraft var0) {
      return var0.gui.overlay();
   }

   public static ToastManager getToastManager(Minecraft var0) {
      return var0.gui.toastManager();
   }

   public static boolean isSingleplayer(Minecraft var0) {
      return var0.getSingleplayerServer() != null;
   }

   public static RenderTarget getMainRenderTarget(Minecraft var0) {
      return var0.gameRenderer.mainRenderTarget();
   }

   public static boolean isFullscreen(Window var0) {
      try {
         if (fullscreenField == null) {
            fullscreenField = Window.class.getDeclaredField("fullscreen");
            fullscreenField.setAccessible(true);
         }

         return fullscreenField.getBoolean(var0);
      } catch (Throwable var2) {
         return var0.isExclusiveFullscreen();
      }
   }

   public static boolean hideGui(Options var0) {
      try {
         Gui var1 = Minecraft.getInstance().gui;
         if (guiRenderStateField == null) {
            guiRenderStateField = var1.getClass().getDeclaredField("guiRenderState");
            guiRenderStateField.setAccessible(true);
         }

         Object var2 = guiRenderStateField.get(var1);
         if (hudHiddenField == null) {
            hudHiddenField = var2.getClass().getDeclaredField("isHudHidden");
            hudHiddenField.setAccessible(true);
         }

         return hudHiddenField.getBoolean(var2);
      } catch (Throwable var3) {
         return false;
      }
   }
}
