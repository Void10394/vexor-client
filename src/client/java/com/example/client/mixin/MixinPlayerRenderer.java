package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.module.ModuleRegistry;
import net.vexor.client.module.impl.misc.SkinChangeModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(AvatarRenderer.class)
public abstract class MixinPlayerRenderer {
   @Inject(method = "extractRenderState", at = @At("TAIL"))
   private void vexor$injectSkin(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
      try {
         this.vexor$injectSkin$vb(entity, state, partialTick, ci);
      } catch (Throwable var6) {
         Diag.report(var6, "MixinPlayerRenderer.vexor$injectSkin");
      }
   }

   private void vexor$injectSkin$vb(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
      Diag.hit("MixinPlayerRenderer.vexor$injectSkin");
      SkinChangeModule mod = ModuleRegistry.get(SkinChangeModule.class);
      if (mod != null && mod.isEnabled()) {
         state.skin = mod.skinFor(state.id, state.skin);
      }
   }

}
