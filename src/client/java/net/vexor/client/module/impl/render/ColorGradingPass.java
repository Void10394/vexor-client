package net.vexor.client.module.impl.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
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
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.vexor.compat.Compat;
import com.vexor.phone.cam.Lens;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.lwjgl.BufferUtils;

/** 26.3 port: renderpearl pipeline (bind group + colour target state) instead of the old blaze3d builder. */
@Environment(EnvType.CLIENT)
final class ColorGradingPass {
   private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
      .withLocation(Identifier.fromNamespaceAndPath("vexor", "pipeline/color_grading"))
      .withVertexShader("core/screenquad")
      .withFragmentShader(Identifier.fromNamespaceAndPath("vexor", "core/color_grading"))
      .withBindGroupLayout(
         BindGroupLayout.builder()
            .withUniform("InSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("ColorGradingConfig", UniformType.UNIFORM_BUFFER)
            .build()
      )
      .withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_COLOR))
      .build();
   private static final Supplier<String> PASS_LABEL = () -> "Vexor color grading";
   private static final Supplier<String> CONFIG_LABEL = () -> "Vexor color grading config";
   private static final int CONFIG_SIZE = 32;
   private static TextureTarget copy;
   /** Dasselbe fuer das Bild der Handykamera, das eine andere Groesse hat. */
   private static TextureTarget phoneCopy;
   private static GpuBuffer config;
   private static GpuBufferSlice configSlice;
   private static ByteBuffer configData;
   private static final float[] SHOWN = new float[5];

   private ColorGradingPass() {
   }

   static boolean ready() {
      return RenderSystem.getCompiledPipelineNullable(PIPELINE) != null;
   }

   /** source: das Bild von Motion Blur; null, wenn das Hauptbild erst kopiert werden muss. */
   static void apply(boolean worldRendered, GpuTextureView source, float vibrance, float contrast, float exposure, float warmth, float vignette) {
      Minecraft mc = Minecraft.getInstance();
      RenderTarget main = Compat.getMainRenderTarget(mc);
      GpuTexture mainColor = main == null ? null : main.getColorTexture();
      if (worldRendered && mc.level != null && mc.isGameLoadFinished() && mainColor != null && main.width > 0 && main.height > 0) {
         CompiledRenderPipeline compiled = RenderSystem.getCompiledPipelineNullable(PIPELINE);
         if (compiled != null) {
            GpuDevice device = RenderSystem.getDevice();
            CommandEncoder encoder = device.createCommandEncoder();
            if (source == null) {
               TextureTarget into = Lens.big() ? phoneCopy : copy;
               if (into == null) {
                  into = new TextureTarget("Vexor color grading copy", main.width, main.height, GpuFormat.RGBA8_UNORM, null);
               } else if (into.width != main.width || into.height != main.height) {
                  into.resize(main.width, main.height);
               }

               if (Lens.big()) {
                  phoneCopy = into;
               } else {
                  copy = into;
               }

               encoder.copyTextureToTexture(mainColor, into.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height);
               source = into.getColorTextureView();
            } else if (copy != null) {
               copy.destroyBuffers();
               copy = null;
            }

            if (phoneCopy != null && !Lens.on()) {
               phoneCopy.destroyBuffers();
               phoneCopy = null;
            }

            configure(encoder, vibrance, contrast, exposure, warmth, vignette);
            try (RenderPass pass = encoder.createRenderPass(PASS_LABEL, main.getColorTextureView(), Optional.empty(), null, OptionalDouble.empty())) {
               pass.setPipeline(compiled);
               RenderSystem.bindDefaultUniforms(pass);
               pass.setUniform("ColorGradingConfig", configSlice);
               pass.setUniform("InSampler", source, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
               pass.draw(3, 1, 0, 0);
            }
         }
      }
   }

   private static void configure(CommandEncoder encoder, float... values) {
      if (config == null) {
         config = RenderSystem.getDevice().createBuffer(CONFIG_LABEL, GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, CONFIG_SIZE);
         configSlice = config.slice();
         configData = BufferUtils.createByteBuffer(CONFIG_SIZE);
      } else if (Arrays.equals(values, SHOWN)) {
         return;
      }

      for (int i = 0; i < SHOWN.length; i++) {
         SHOWN[i] = values[i];
         configData.putFloat(i * 4, values[i]);
      }

      encoder.writeToBuffer(configSlice, configData);
   }

   static void release() {
      if (copy != null) {
         copy.destroyBuffers();
         copy = null;
      }

      if (phoneCopy != null) {
         phoneCopy.destroyBuffers();
         phoneCopy = null;
      }

      if (config != null) {
         config.close();
         config = null;
      }

      configSlice = null;
      configData = null;
   }
}
