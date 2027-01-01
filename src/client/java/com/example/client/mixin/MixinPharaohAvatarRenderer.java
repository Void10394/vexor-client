package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.PharaohHeaddressLayer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(AvatarRenderer.class)
public abstract class MixinPharaohAvatarRenderer<T extends Avatar & ClientAvatarEntity> extends LivingEntityRenderer<T, AvatarRenderState, PlayerModel> {
   protected MixinPharaohAvatarRenderer(Context context, PlayerModel model, float shadowRadius) {
      super(context, model, shadowRadius);
   }

   @Inject(method = "<init>", at = @At("TAIL"))
   private void vexor$addHeadCosmetics(Context context, boolean slim, CallbackInfo ci) {
      try {
         this.vexor$addHeadCosmetics$vb(context, slim, ci);
      } catch (Throwable var5) {
         Diag.report(var5, "MixinPharaohAvatarRenderer.vexor$addHeadCosmetics");
      }
   }

   private void vexor$addHeadCosmetics$vb(Context context, boolean slim, CallbackInfo ci) {
      Diag.hit("MixinPharaohAvatarRenderer.vexor$addHeadCosmetics");
      this.addLayer(new PharaohHeaddressLayer(this));
   }
}
