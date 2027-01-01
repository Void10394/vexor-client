package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.NoRenderModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin(LevelExtractor.class)
public abstract class MixinNoRenderEntityFire {
   @Inject(method = "extractEntity", at = @At("RETURN"))
   private void vexor$hideEntityFire(Entity entity, float partialTick, CallbackInfoReturnable<EntityRenderState> cir) {
      try {
         this.vexor$hideEntityFire$vb(entity, partialTick, cir);
      } catch (Throwable var5) {
         Diag.report(var5, "MixinNoRenderEntityFire.vexor$hideEntityFire");
      }
   }

   private void vexor$hideEntityFire$vb(Entity entity, float partialTick, CallbackInfoReturnable cir) {
      Diag.hit("MixinNoRenderEntityFire.vexor$hideEntityFire");
      EntityRenderState state = (EntityRenderState)cir.getReturnValue();
      if (state != null && NoRenderModule.hideEntityFire()) {
         state.displayFireAnimation = false;
      }
   }
}
