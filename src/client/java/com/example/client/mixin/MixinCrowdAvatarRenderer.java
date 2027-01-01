package com.example.client.mixin;

import net.vexor.client.module.impl.client.PerformanceModule;
import net.vexor.client.module.impl.render.character.CharacterModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Crowd Mode (Performance): bei vielen Spielern in der Naehe werden fuer weit entfernte Spieler die Render-Layer
 * (Ruestung + Glint, Cape, Elytra, Items in der Hand, Koepfe, Kosmetik) uebersprungen. Der Koerper bleibt sichtbar.
 * Spieler mit Character-Modell bleiben unberuehrt (deren Modell IST ein Layer, sonst waeren sie unsichtbar).
 */
@Environment(EnvType.CLIENT)
@Mixin(AvatarRenderer.class)
public abstract class MixinCrowdAvatarRenderer {
   @Inject(method = "shouldRenderLayers(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Z", at = @At("HEAD"), cancellable = true)
   private void vexor$crowdSkipLayers(AvatarRenderState state, CallbackInfoReturnable<Boolean> cir) {
      try {
         if (PerformanceModule.skipPlayerLayers(state.distanceToCameraSq) && !CharacterModule.hidesModel(state)) {
            cir.setReturnValue(false);
         }
      } catch (Throwable ignored) {
         // im Zweifel normal rendern
      }
   }
}
