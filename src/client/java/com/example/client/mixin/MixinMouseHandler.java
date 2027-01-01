package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.vexor.compat.Compat;
import com.vexor.compat.Dbg;
import com.vexor.compat.Diag;
import net.vexor.client.event.impl.MouseInputEvent;
import net.vexor.client.module.impl.render.ZoomModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(MouseHandler.class)
public abstract class MixinMouseHandler {
   @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
   private void vexor$onMouseButton(long window, MouseButtonInfo buttonInfo, int action, CallbackInfo ci) {
      try {
         this.vexor$onMouseButton$vb(window, buttonInfo, action, ci);
      } catch (Throwable var7) {
         Diag.report(var7, "MixinMouseHandler.vexor$onMouseButton");
      }
   }

   @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
   private void vexor$wheel(long window, double horizontal, double vertical, CallbackInfo ci) {
      try {
         this.vexor$wheel$vb(window, horizontal, vertical, ci);
      } catch (Throwable var9) {
         Diag.report(var9, "MixinMouseHandler.vexor$wheel");
      }
   }

   @WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
   private void vexor$cameraTurn(LocalPlayer player, double yRot, double xRot, Operation<Void> original) {
      double scale = ZoomModule.turnScale();
      yRot *= scale;
      xRot *= scale;
      original.call(new Object[]{player, yRot, xRot});
   }

   private void vexor$onMouseButton$vb(long window, MouseButtonInfo buttonInfo, int action, CallbackInfo ci) {
      Diag.hit("MixinMouseHandler.vexor$onMouseButton");
      if (com.vexor.vk.VkImGui.inputReady()) {
         Dbg.mouse(buttonInfo.button(), action, ci);
      }
      if (MouseInputEvent.dispatch(window, Dbg.glfwIdx(buttonInfo.button()), action, buttonInfo.modifiers())) {
         ci.cancel();
      }
   }

   private void vexor$wheel$vb(long window, double horizontal, double vertical, CallbackInfo ci) {
      Diag.hit("MixinMouseHandler.vexor$wheel");
      if (com.vexor.vk.VkImGui.inputReady()) {
         Dbg.scroll(horizontal, vertical, ci);
      }
      Minecraft mc = Minecraft.getInstance();
      if (vertical != 0.0 && window == mc.getWindow().handle() && Compat.screen(mc) == null && Compat.getOverlay(mc) == null) {
         if (ZoomModule.scroll(vertical)) {
            ci.cancel();
         }
      }
   }
}
