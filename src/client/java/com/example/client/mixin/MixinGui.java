package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.event.impl.Render2DEvent;
import net.vexor.client.module.impl.render.NoRenderModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(Hud.class)
public abstract class MixinGui {
   @Inject(method = "extractRenderState", at = @At("TAIL"))
   private void vexor$onRender2D(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
      try {
         this.vexor$onRender2D$vb(graphics, deltaTracker, ci);
      } catch (Throwable var5) {
         Diag.report(var5, "MixinGui.vexor$onRender2D");
      }
   }

   @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
   private void vexor$cancelVanillaEffects(GuiGraphicsExtractor guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
      try {
         this.vexor$cancelVanillaEffects$vb(guiGraphics, deltaTracker, ci);
      } catch (Throwable var5) {
         Diag.report(var5, "MixinGui.vexor$cancelVanillaEffects");
      }
   }

   @Inject(method = "extractTextureOverlay", at = @At("HEAD"), cancellable = true)
   private void vexor$cancelTextureOverlay(GuiGraphicsExtractor graphics, Identifier sprite, float alpha, CallbackInfo ci) {
      try {
         this.vexor$cancelTextureOverlay$vb(graphics, sprite, alpha, ci);
      } catch (Throwable var6) {
         Diag.report(var6, "MixinGui.vexor$cancelTextureOverlay");
      }
   }

   @Inject(method = "extractPortalOverlay", at = @At("HEAD"), cancellable = true)
   private void vexor$cancelPortalOverlay(GuiGraphicsExtractor graphics, float alpha, CallbackInfo ci) {
      try {
         this.vexor$cancelPortalOverlay$vb(graphics, alpha, ci);
      } catch (Throwable var5) {
         Diag.report(var5, "MixinGui.vexor$cancelPortalOverlay");
      }
   }

   @Inject(method = "extractConfusionOverlay", at = @At("HEAD"), cancellable = true)
   private void vexor$cancelConfusionOverlay(GuiGraphicsExtractor graphics, float alpha, CallbackInfo ci) {
      try {
         this.vexor$cancelConfusionOverlay$vb(graphics, alpha, ci);
      } catch (Throwable var5) {
         Diag.report(var5, "MixinGui.vexor$cancelConfusionOverlay");
      }
   }

   private void vexor$onRender2D$vb(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
      Diag.hit("MixinGui.vexor$onRender2D");
      Render2DEvent.dispatch(graphics, deltaTracker.getGameTimeDeltaPartialTick(false));
   }

   private void vexor$cancelVanillaEffects$vb(GuiGraphicsExtractor guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
      Diag.hit("MixinGui.vexor$cancelVanillaEffects");
      ci.cancel();
   }

   private void vexor$cancelTextureOverlay$vb(GuiGraphicsExtractor graphics, Identifier sprite, float alpha, CallbackInfo ci) {
      Diag.hit("MixinGui.vexor$cancelTextureOverlay");
      if (NoRenderModule.hidePumpkinPowderSnow()) {
         ci.cancel();
      }
   }

   private void vexor$cancelPortalOverlay$vb(GuiGraphicsExtractor graphics, float alpha, CallbackInfo ci) {
      Diag.hit("MixinGui.vexor$cancelPortalOverlay");
      if (NoRenderModule.hideNauseaPortal()) {
         ci.cancel();
      }
   }

   private void vexor$cancelConfusionOverlay$vb(GuiGraphicsExtractor graphics, float alpha, CallbackInfo ci) {
      Diag.hit("MixinGui.vexor$cancelConfusionOverlay");
      if (NoRenderModule.hideNauseaPortal()) {
         ci.cancel();
      }
   }
}
