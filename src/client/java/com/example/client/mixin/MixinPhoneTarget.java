package com.example.client.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.vexor.phone.cam.Lens;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Tauscht die Texturen zweier Ziele. So zeichnet das Spiel ein Bild fuer die Handykamera, ohne dass jemand umlernen muss. */
@Environment(EnvType.CLIENT)
@Mixin(RenderTarget.class)
public abstract class MixinPhoneTarget implements Lens.Swap {
   @Shadow
   public int width;
   @Shadow
   public int height;
   @Shadow
   protected GpuTexture colorTexture;
   @Shadow
   protected GpuTextureView colorTextureView;
   @Shadow
   protected GpuTexture depthTexture;
   @Shadow
   protected GpuTextureView depthTextureView;

   @Override
   public void vexor$swap(RenderTarget target) {
      MixinPhoneTarget other = (MixinPhoneTarget)(Object)target;
      int w = this.width;
      int h = this.height;
      GpuTexture color = this.colorTexture;
      GpuTextureView colorView = this.colorTextureView;
      GpuTexture depth = this.depthTexture;
      GpuTextureView depthView = this.depthTextureView;
      this.width = other.width;
      this.height = other.height;
      this.colorTexture = other.colorTexture;
      this.colorTextureView = other.colorTextureView;
      this.depthTexture = other.depthTexture;
      this.depthTextureView = other.depthTextureView;
      other.width = w;
      other.height = h;
      other.colorTexture = color;
      other.colorTextureView = colorView;
      other.depthTexture = depth;
      other.depthTextureView = depthView;
   }
}