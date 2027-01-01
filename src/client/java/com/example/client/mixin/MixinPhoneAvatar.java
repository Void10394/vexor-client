package com.example.client.mixin;

import com.vexor.phone.PhoneFigure;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Die eigene Figur haelt das Vexor Phone, solange es draussen ist. */
@Environment(EnvType.CLIENT)
@Mixin(AvatarRenderer.class)
public abstract class MixinPhoneAvatar {
   @Inject(
      method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
      at = @At("TAIL")
   )
   private void vexor$phone(Avatar entity, AvatarRenderState state, float partial, CallbackInfo ci) {
      PhoneFigure.extract(entity, state);
   }
}