package com.example.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.character.CharacterLayer;
import net.vexor.client.module.impl.render.character.CharacterModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(AvatarRenderer.class)
public abstract class MixinCharacterAvatarRenderer<T extends Avatar & ClientAvatarEntity> extends LivingEntityRenderer<T, AvatarRenderState, PlayerModel> {
   protected MixinCharacterAvatarRenderer(Context context, PlayerModel model, float shadowRadius) {
      super(context, model, shadowRadius);
   }

   @Inject(method = "<init>", at = @At("TAIL"))
   private void vexor$addCharacterLayer(Context context, boolean slim, CallbackInfo ci) {
      try {
         this.vexor$addCharacterLayer$vb(context, slim, ci);
      } catch (Throwable var5) {
         Diag.report(var5, "MixinCharacterAvatarRenderer.vexor$addCharacterLayer");
      }
   }

   @Inject(method = "extractRenderState", at = @At("TAIL"))
   private void vexor$extractCharacter(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
      try {
         this.vexor$extractCharacter$vb(entity, state, partialTick, ci);
      } catch (Throwable var6) {
         Diag.report(var6, "MixinCharacterAvatarRenderer.vexor$extractCharacter");
      }
   }

   @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
   private void vexor$characterFirstPersonHand(
      PoseStack poseStack, SubmitNodeCollector collector, int light, Identifier skin, ModelPart arm, boolean sleeve, CallbackInfo ci
   ) {
      try {
         this.vexor$characterFirstPersonHand$vb(poseStack, collector, light, skin, arm, sleeve, ci);
      } catch (Throwable var9) {
         Diag.report(var9, "MixinCharacterAvatarRenderer.vexor$characterFirstPersonHand");
      }
   }

   private void vexor$addCharacterLayer$vb(Context context, boolean slim, CallbackInfo ci) {
      Diag.hit("MixinCharacterAvatarRenderer.vexor$addCharacterLayer");
      this.addLayer(new CharacterLayer(this));
   }

   private void vexor$extractCharacter$vb(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
      Diag.hit("MixinCharacterAvatarRenderer.vexor$extractCharacter");
      CharacterModule.extract(entity, state);
   }

   private void vexor$characterFirstPersonHand$vb(
      PoseStack poseStack, SubmitNodeCollector collector, int light, Identifier skin, ModelPart arm, boolean sleeve, CallbackInfo ci
   ) {
      Diag.hit("MixinCharacterAvatarRenderer.vexor$characterFirstPersonHand");
      if (CharacterLayer.firstPersonHand((PlayerModel)this.getModel(), poseStack, collector, light, arm)) {
         ci.cancel();
      }
   }
}
