package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.vexor.phone.Phone;
import com.vexor.phone.cam.Lens;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vexor Phone in der Hand: liegt ueber Welt und Haenden, aber unter Hotbar, Chat und Menues. */
@Environment(EnvType.CLIENT)
@Mixin(GameRenderer.class)
public abstract class MixinPhoneGameRenderer implements Lens.Extra {
   @Shadow
   @Final
   private RenderTarget hud3DTarget;

   @Override
   public RenderTarget vexor$target() {
      return this.hud3DTarget;
   }

   @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render()V"))
   private void vexor$phoneInHand(CallbackInfo ci) {
      Phone.beforeGui();
   }

   // Das Bild der Handykamera hat keine Anzeigen; sie wuerden sonst doppelt gerechnet.
   @WrapOperation(
      method = "extract",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;extractRenderState(Lnet/minecraft/client/DeltaTracker;ZZ)V")
   )
   private void vexor$phoneNoGui(Gui gui, DeltaTracker delta, boolean level, boolean loaded, Operation<Void> original) {
      if (!Lens.guard(Lens.GUARD_GUI)) {
         original.call(gui, delta, level, loaded);
      }
   }

   @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render()V"))
   private void vexor$phoneNoGuiDraw(GuiRenderer gui, Operation<Void> original) {
      if (!Lens.guard(Lens.GUARD_GUI_DRAW)) {
         original.call(gui);
      }
   }

   @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;endFrame()V"))
   private void vexor$phoneNoGuiEnd(GuiRenderer gui, Operation<Void> original) {
      if (!Lens.big()) {
         original.call(gui);
      }
   }
}