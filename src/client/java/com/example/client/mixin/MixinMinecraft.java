package com.example.client.mixin;

import com.vexor.compat.Guard;
import net.vexor.client.event.EventBus;
import net.vexor.client.event.impl.TickEvent;
import net.vexor.client.gui.VexorTitleScreen;
import net.vexor.client.util.PlainTitle;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin(Minecraft.class)
public abstract class MixinMinecraft {
   @Shadow
   public ClientLevel level;

   @Shadow
   public abstract void setScreenAndShow(Screen var1);

   @Inject(method = "setScreenAndShow", at = @At("HEAD"), cancellable = true)
   private void vexor$replaceTitleScreen(Screen var1, CallbackInfo var2) {
      try {
         this.vexor$replaceTitleScreen$vb(var1, var2);
      } catch (Throwable var4) {
         Guard.report(var4, "MixinMinecraft.vexor$replaceTitleScreen");
      }
   }

   @Inject(method = "createTitle", at = @At("HEAD"), cancellable = true)
   private void vexor$windowTitle(CallbackInfoReturnable<String> var1) {
      try {
         this.vexor$windowTitle$vb(var1);
      } catch (Throwable var3) {
         Guard.report(var3, "MixinMinecraft.vexor$windowTitle");
      }
   }

   @Inject(method = "tick", at = @At("HEAD"))
   private void vexor$onTickStart(CallbackInfo var1) {
      try {
         this.vexor$onTickStart$vb(var1);
      } catch (Throwable var3) {
         Guard.report(var3, "MixinMinecraft.vexor$onTickStart");
      }
   }

   @Inject(method = "tick", at = @At("RETURN"))
   private void vexor$onTickEnd(CallbackInfo var1) {
      try {
         this.vexor$onTickEnd$vb(var1);
      } catch (Throwable var3) {
         Guard.report(var3, "MixinMinecraft.vexor$onTickEnd");
      }
   }

   private void vexor$replaceTitleScreen$vb(Screen var1, CallbackInfo var2) {
      if (!(var1 instanceof VexorTitleScreen)) {
         boolean var3 = var1 instanceof TitleScreen || var1 == null && this.level == null;
         if (var3 && VexorTitleScreen.enabled()) {
            var2.cancel();
            this.setScreenAndShow(new VexorTitleScreen());
         }
      }
   }

   private void vexor$windowTitle$vb(CallbackInfoReturnable var1) {
      if (PlainTitle.clean() || VexorTitleScreen.enabled()) {
         var1.setReturnValue(PlainTitle.title(SharedConstants.getCurrentVersion().name()));
      }
   }

   private void vexor$onTickStart$vb(CallbackInfo var1) {
      EventBus.INSTANCE.drainAsync();
      TickEvent.dispatch();
   }

   private void vexor$onTickEnd$vb(CallbackInfo var1) {
      TickEvent.dispatchPost();
      PlainTitle.refresh();
      net.vexor.client.util.ItemAtlasHeal.tick();
   }
}
