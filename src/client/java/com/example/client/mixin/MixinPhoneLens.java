package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.vexor.phone.cam.Lens;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Solange die Handykamera laeuft: kein Rahmen um den angeschauten Block, und auf Wunsch wackelt das Bild beim Gehen nicht. */
@Environment(EnvType.CLIENT)
@Mixin(GameRenderer.class)
public abstract class MixinPhoneLens {
   @Shadow
   @Final
   private GameRenderState gameRenderState;

   @ModifyReturnValue(method = "shouldRenderBlockOutline", at = @At("RETURN"))
   private boolean vexor$phoneOutline(boolean outline) {
      return outline && !Lens.clean();
   }

   @Inject(method = "extractOptions", at = @At("TAIL"))
   private void vexor$phoneCalm(CallbackInfo ci) {
      if (Lens.calm()) {
         this.gameRenderState.optionsRenderState.bobView = false;
         this.gameRenderState.optionsRenderState.damageTiltStrength = 0.0F;
      }
   }
}
