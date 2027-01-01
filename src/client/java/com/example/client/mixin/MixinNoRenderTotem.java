package com.example.client.mixin;

import net.vexor.client.module.impl.render.NoRenderModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.3: displayItemActivation wanderte vom GameRenderer zum Spieler. */
@Environment(EnvType.CLIENT)
@Mixin(LocalPlayer.class)
public abstract class MixinNoRenderTotem {
   @Inject(method = "displayItemActivation", at = @At("HEAD"), cancellable = true)
   private void vexor$hideTotemAnimation(ItemStack stack, CallbackInfo ci) {
      if (NoRenderModule.hideTotemAnimation()) {
         ci.cancel();
      }
   }
}
