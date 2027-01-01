package com.example.client.mixin;

import net.vexor.client.util.ItemAtlasHeal;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rebuilds the cached GUI item atlas on request (see ItemAtlasHeal), so items drawn empty once do not stay invisible. */
@Environment(EnvType.CLIENT)
@Mixin(GuiRenderer.class)
public abstract class MixinGuiRendererHeal {
   @Shadow
   private void invalidateItemAtlas() {
   }

   @Inject(method = "prepareItemElements", at = @At("HEAD"))
   private void vexor$healItemAtlas(CallbackInfo ci) {
      try {
         if (ItemAtlasHeal.consume()) {
            this.invalidateItemAtlas();
         }
      } catch (Throwable t) {
      }
   }
}
