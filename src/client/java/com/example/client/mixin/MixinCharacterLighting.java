package com.example.client.mixin;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.Lighting.Entry;
import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.character.CharacterLighting;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(Lighting.class)
public abstract class MixinCharacterLighting {
   @Inject(method = "setupFor", at = @At("HEAD"))
   private void vexor$trackCharacterLighting(Entry entry, CallbackInfo ci) {
      try {
         this.vexor$trackCharacterLighting$vb(entry, ci);
      } catch (Throwable var4) {
         Diag.report(var4, "MixinCharacterLighting.vexor$trackCharacterLighting");
      }
   }

   private void vexor$trackCharacterLighting$vb(Entry entry, CallbackInfo ci) {
      Diag.hit("MixinCharacterLighting.vexor$trackCharacterLighting");
      CharacterLighting.setup(entry);
   }
}
