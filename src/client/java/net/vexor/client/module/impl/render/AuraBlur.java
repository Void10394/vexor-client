package net.vexor.client.module.impl.render;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import net.vexor.client.module.impl.client.PerformanceModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.lwjgl.BufferUtils;

/** 26.3 port: two-pass separable blur on the renderpearl API. */
@Environment(EnvType.CLIENT)
final class AuraBlur {
   private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
      .withLocation(Identifier.fromNamespaceAndPath("vexor", "pipeline/aura_spread"))
      .withVertexShader("core/screenquad")
      .withFragmentShader(Identifier.fromNamespaceAndPath("vexor", "core/aura_spread"))
      .withBindGroupLayout(
         BindGroupLayout.builder()
            .withUniform("InSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("AuraSpread", UniformType.UNIFORM_BUFFER)
            .build()
      )
      .withColorTargetState(ColorTargetState.DEFAULT)
      .build();
   private static final int CONFIG_SIZE = 16;
   private static final float TAPS = 6.0F;
   private final String name;
   private final Supplier<String> passLabel;
   private TextureTarget across;
   private TextureTarget down;
   private GpuBuffer acrossConfig;
   private GpuBuffer downConfig;
   private GpuBufferSlice acrossSlice;
   private GpuBufferSlice downSlice;
   private ByteBuffer configData;
   private float acrossStep = Float.NaN;
   private float downStep = Float.NaN;

   AuraBlur(String name) {
      this.name = name;
      this.passLabel = () -> name + " spread";
   }

   static boolean compiled(GpuDevice device) {
      return RenderSystem.getCompiledPipelineNullable(PIPELINE) != null;
   }

   GpuTextureView spread(CommandEncoder encoder, GpuTextureView source, int width, int height, float reachPx) {
      int divisor = PerformanceModule.optimizationsEnabled() && reachPx >= 8.0F ? 4 : 2;
      int halfWidth = Math.max(1, (width + divisor - 1) / divisor);
      int halfHeight = Math.max(1, (height + divisor - 1) / divisor);
      if (this.across == null) {
         this.allocate(halfWidth, halfHeight);
      } else if (this.across.width != halfWidth || this.across.height != halfHeight) {
         this.across.resize(halfWidth, halfHeight);
         this.down.resize(halfWidth, halfHeight);
      }

      CompiledRenderPipeline compiled = RenderSystem.getCompiledPipeline(PIPELINE);
      float step = Math.max(0.75F, reachPx / TAPS);
      if (step / width != this.acrossStep) {
         this.acrossStep = step / width;
         this.write(encoder, this.acrossSlice, this.acrossStep, 0.0F);
      }

      if (step / height != this.downStep) {
         this.downStep = step / height;
         this.write(encoder, this.downSlice, 0.0F, this.downStep);
      }

      this.run(encoder, source, this.across, this.acrossSlice, compiled);
      this.run(encoder, this.across.getColorTextureView(), this.down, this.downSlice, compiled);
      return this.down.getColorTextureView();
   }

   private void write(CommandEncoder encoder, GpuBufferSlice slice, float du, float dv) {
      this.configData.putFloat(0, du);
      this.configData.putFloat(4, dv);
      encoder.writeToBuffer(slice, this.configData);
   }

   private void run(CommandEncoder encoder, GpuTextureView from, TextureTarget into, GpuBufferSlice slice, CompiledRenderPipeline compiled) {
      try (RenderPass pass = encoder.createRenderPass(this.passLabel, into.getColorTextureView(), Optional.empty(), null, OptionalDouble.empty())) {
         pass.setPipeline(compiled);
         RenderSystem.bindDefaultUniforms(pass);
         pass.setUniform("AuraSpread", slice);
         pass.setUniform("InSampler", from, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
         pass.draw(3, 1, 0, 0);
      }
   }

   private void allocate(int width, int height) {
      GpuDevice device = RenderSystem.getDevice();
      this.across = new TextureTarget(this.name + " across", width, height, GpuFormat.RGBA8_UNORM, null);
      this.down = new TextureTarget(this.name + " down", width, height, GpuFormat.RGBA8_UNORM, null);
      int usage = GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST;
      this.acrossConfig = device.createBuffer(() -> this.name + " across config", usage, CONFIG_SIZE);
      this.downConfig = device.createBuffer(() -> this.name + " down config", usage, CONFIG_SIZE);
      this.acrossSlice = this.acrossConfig.slice();
      this.downSlice = this.downConfig.slice();
      this.configData = BufferUtils.createByteBuffer(CONFIG_SIZE);
      this.acrossStep = Float.NaN;
      this.downStep = Float.NaN;
   }

   void release() {
      if (this.across != null) {
         this.across.destroyBuffers();
         this.across = null;
      }

      if (this.down != null) {
         this.down.destroyBuffers();
         this.down = null;
      }

      if (this.acrossConfig != null) {
         this.acrossConfig.close();
         this.acrossConfig = null;
      }

      if (this.downConfig != null) {
         this.downConfig.close();
         this.downConfig = null;
      }

      this.acrossSlice = null;
      this.downSlice = null;
      this.configData = null;
   }
}
