package com.example.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vexor.phone.Phone;
import com.vexor.phone.cam.Lens;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Die Hand, die das Vexor Phone haelt, zeigt das Spiel nicht noch einmal. */
@Environment(EnvType.CLIENT)
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class MixinPhoneHands {
   @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
   private void vexor$phoneHand(
      PlayerRenderState player,
      FirstPersonHandsAndItemsRenderState state,
      float partial,
      float xRot,
      InteractionHand hand,
      float attack,
      ItemStack stack,
      float inverseHeight,
      PoseStack pose,
      SubmitNodeCollector collector,
      int light,
      CallbackInfo ci
   ) {
      if (Lens.big() || Phone.hides(hand == InteractionHand.MAIN_HAND)) {
         ci.cancel();
      }
   }
}
