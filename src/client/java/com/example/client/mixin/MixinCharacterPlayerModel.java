package com.example.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.character.CharacterLayer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(PlayerModel.class)
public abstract class MixinCharacterPlayerModel {
   @Inject(method = "translateToHand", at = @At("HEAD"), cancellable = true)
   private void vexor$characterHand(AvatarRenderState state, HumanoidArm arm, PoseStack poseStack, CallbackInfo ci) {
      try {
         this.vexor$characterHand$vb(state, arm, poseStack, ci);
      } catch (Throwable var6) {
         Diag.report(var6, "MixinCharacterPlayerModel.vexor$characterHand");
      }
   }

   private void vexor$characterHand$vb(AvatarRenderState state, HumanoidArm arm, PoseStack poseStack, CallbackInfo ci) {
      Diag.hit("MixinCharacterPlayerModel.vexor$characterHand");
      if (CharacterLayer.translateToHand((PlayerModel)(Object)this, state, arm, poseStack)) {
         ci.cancel();
      }
   }
}
