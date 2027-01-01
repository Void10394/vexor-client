package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.NoRenderModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.FallingBlockRenderer;
import net.minecraft.world.entity.item.FallingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin(FallingBlockRenderer.class)
public abstract class MixinFallingBlockRenderer {
   @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
   private void vexor$cancelFallingBlock(
      FallingBlockEntity var1, Frustum var2, double var3, double var5, double var7, float var9, CallbackInfoReturnable var10
   ) {
      try {
         this.vexor$cancelFallingBlock$vb(var1, var2, var3, var5, var7, var10);
      } catch (Throwable var12) {
         Diag.report(var12, "MixinFallingBlockRenderer.vexor$cancelFallingBlock");
      }
   }

   private void vexor$cancelFallingBlock$vb(FallingBlockEntity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable cir) {
      Diag.hit("MixinFallingBlockRenderer.vexor$cancelFallingBlock");
      if (NoRenderModule.hideFallingBlocks()) {
         cir.setReturnValue(false);
      }
   }
}
