package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.vexor.client.module.impl.render.HandModelModule;
import net.vexor.client.module.impl.render.WeaponInspectModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3: ItemInHandRenderer#renderHandsWithItems -> FirstPersonHandsAndItemsRenderer#submitHandsWithItems,
 * the held item is drawn through ItemStackRenderState#submit inside submitArmWithItem.
 */
@Environment(EnvType.CLIENT)
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class MixinWeaponInspectItemInHandRenderer {
   @Inject(method = "submitHandsWithItems", at = @At("HEAD"))
   private void vexor$inspectHands(
      float partialTicks, PoseStack poseStack, SubmitNodeCollector collector, PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, CallbackInfo ci
   ) {
      if (WeaponInspectModule.active != null) {
         WeaponInspectModule.handsBegin(poseStack);
      }
   }

   @WrapOperation(
      method = "submitArmWithItem",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"
      )
   )
   private void vexor$inspectItem(
      ItemStackRenderState itemState,
      PoseStack poseStack,
      SubmitNodeCollector collector,
      int light,
      int overlay,
      int outline,
      Operation<Void> original,
      @Local(argsOnly = true) PlayerRenderState playerState,
      @Local(argsOnly = true) InteractionHand hand,
      @Local(argsOnly = true) ItemStack stack
   ) {
      LocalPlayer holder = Minecraft.getInstance().player;
      AvatarRenderState avatar = playerState.avatarRenderState;
      if (holder == null || avatar == null) {
         original.call(itemState, poseStack, collector, light, overlay, outline);
         return;
      }

      boolean mainHand = hand == InteractionHand.MAIN_HAND;
      HumanoidArm arm = mainHand ? avatar.mainArm : avatar.mainArm.getOpposite();
      ItemDisplayContext context = arm == HumanoidArm.RIGHT ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
      if (WeaponInspectModule.active != null) {
         if (!WeaponInspectModule.renderItem(poseStack, holder, stack, context, collector, light, mainHand)) {
            original.call(itemState, poseStack, collector, light, overlay, outline);
         }
      } else {
         if (HandModelModule.active != null) {
            HandModelModule.renderArm(poseStack, holder, stack, context, collector, light, mainHand);
         }

         original.call(itemState, poseStack, collector, light, overlay, outline);
      }
   }
}
