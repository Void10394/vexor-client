package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.NoRenderModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.blockentity.TrialSpawnerRenderer;
import net.minecraft.client.renderer.blockentity.state.SpawnerRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(TrialSpawnerRenderer.class)
public abstract class MixinTrialSpawnerRenderer {
   @Inject(method = "extractSpawnerData", at = @At("HEAD"), cancellable = true)
   private static void vexor$cancelSpawnerMobExtract(
      SpawnerRenderState state, float partialTick, Entity displayEntity, EntityRenderDispatcher dispatcher, double x, double y, CallbackInfo ci
   ) {
      try {
         vexor$cancelSpawnerMobExtract$vb(state, partialTick, displayEntity, dispatcher, x, y, ci);
      } catch (Throwable var10) {
         Diag.report(var10, "MixinTrialSpawnerRenderer.vexor$cancelSpawnerMobExtract");
      }
   }

   private static void vexor$cancelSpawnerMobExtract$vb(
      SpawnerRenderState state, float partialTick, Entity displayEntity, EntityRenderDispatcher dispatcher, double x, double y, CallbackInfo ci
   ) {
      Diag.hit("MixinTrialSpawnerRenderer.vexor$cancelSpawnerMobExtract");
      if (NoRenderModule.hideSpawnerMob()) {
         ci.cancel();
      }
   }
}
