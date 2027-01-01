package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.gui.VexorTitleScreen;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3 port: screens are opened through Gui.setScreen (Minecraft.setScreen is gone, setScreenAndShow is only used on
 * disconnect), so the Vexor main menu replacement from MixinMinecraft never fired. Same logic, new entry point.
 */
@Environment(EnvType.CLIENT)
@Mixin(Gui.class)
public abstract class MixinTitleScreenGui {
   @Shadow
   public abstract void setScreen(Screen screen);

   @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
   private void vexor$replaceTitleScreen(Screen screen, CallbackInfo ci) {
      try {
         Diag.hit("MixinTitleScreenGui.vexor$replaceTitleScreen");
         if (screen instanceof VexorTitleScreen || !VexorTitleScreen.enabled()) {
            return;
         }

         boolean title = screen instanceof TitleScreen || screen == null && Minecraft.getInstance().level == null;
         if (title) {
            ci.cancel();
            this.setScreen(new VexorTitleScreen());
         }
      } catch (Throwable t) {
         Diag.report(t, "MixinTitleScreenGui.vexor$replaceTitleScreen");
      }
   }
}
