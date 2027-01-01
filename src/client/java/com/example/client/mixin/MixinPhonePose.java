package com.example.client.mixin;

import com.vexor.phone.PhoneFigure;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wer ein Vexor Phone haelt, hebt den Arm und schaut darauf. */
@Environment(EnvType.CLIENT)
@Mixin(PlayerModel.class)
public abstract class MixinPhonePose {
   @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
   private void vexor$phonePose(AvatarRenderState state, CallbackInfo ci) {
      PlayerModel self = (PlayerModel)(Object)this;
      PhoneFigure.pose(state, self.leftArm, self.rightArm);
   }
}