package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.module.ModuleRegistry;
import net.vexor.client.module.impl.render.BlockOverlayModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(LevelRenderer.class)
public abstract class MixinBlockOverlayLevelRenderer {
   @Inject(method = "submitBlockOutline", at = @At("HEAD"), cancellable = true)
   private void vexor$hideVanillaOutline(CallbackInfo ci) {
      try {
         this.vexor$hideVanillaOutline$vb(ci);
      } catch (Throwable var3) {
         Diag.report(var3, "MixinBlockOverlayLevelRenderer.vexor$hideVanillaOutline");
      }
   }

   private void vexor$hideVanillaOutline$vb(CallbackInfo ci) {
      Diag.hit("MixinBlockOverlayLevelRenderer.vexor$hideVanillaOutline");
      BlockOverlayModule module = ModuleRegistry.get(BlockOverlayModule.class);
      if (module != null && module.isEnabled()) {
         ci.cancel();
      }
   }
}
