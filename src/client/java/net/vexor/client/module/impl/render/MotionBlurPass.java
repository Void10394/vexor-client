package net.vexor.client.module.impl.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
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
import com.vexor.vk.FrameUniform;
import java.nio.ByteBuffer;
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
final class MotionBlurPass {
   private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
      .withLocation(Identifier.fromNamespaceAndPath("vexor", "pipeline/motion_blur"))
      .withVertexShader("core/screenquad")
      .withFragmentShader(Identifier.fromNamespaceAndPath("vexor", "core/motion_blur"))
      .withBindGroupLayout(
         BindGroupLayout.builder()
            .withUniform("InSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("HistorySampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("MotionBlurConfig", UniformType.UNIFORM_BUFFER)
            .build()
      )
      .withColorTargetState(ColorTargetState.DEFAULT)
      .build();
   /** Dasselbe, setzt aber vorher die Hand mit ihrem Schein ins Bild, siehe HandAuraPass. */
   private static final RenderPipeline PIPELINE_HAND = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
      .withLocation(Identifier.fromNamespaceAndPath("vexor", "pipeline/motion_blur_hand"))
      .withVertexShader("core/screenquad")
      .withFragmentShader(Identifier.fromNamespaceAndPath("vexor", "core/motion_blur_hand"))
      .withBindGroupLayout(
         BindGroupLayout.builder()
            .withUniform("InSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("HistorySampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("MotionBlurConfig", UniformType.UNIFORM_BUFFER)
            .withUniform("CaptureSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("HaloSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("HandAuraConfig", UniformType.UNIFORM_BUFFER)
            .build()
      )
      .withColorTargetState(ColorTargetState.DEFAULT)
      .build();
   private static final Supplier<String> PASS_LABEL = () -> "Vexor motion blur";
   private static final Supplier<String> PASS_HAND_LABEL = () -> "Vexor motion blur and hand";
   private static final int CONFIG_SIZE = 16;
   private static final long STALE_NANOS = 1000000000L;
   private static final float MIN_RETENTION = 0.003921569F;
   private static TextureTarget history;
   private static TextureTarget next;
   private static ByteBuffer configData;
   private static boolean primed;
   private static long lastFrameNanos;
   private static int levelKey;
   private static int seed;

   private MotionBlurPass() {
   }

   /** Wird dieses Bild voraussichtlich noch gemischt? Dann kann die Hand darauf warten. */
   static boolean follows() {
      return primed && MotionBlurModule.active != null && RenderSystem.getCompiledPipelineNullable(PIPELINE_HAND) != null;
   }

   /**
    * Mischt das neue Bild mit dem letzten. Mit forward bleibt das Ergebnis in der zurueckgegebenen Textur und das Hauptbild
    * unveraendert: Color Grading liest es von dort und spart sich so beide Kopien des ganzen Bildes.
    */
   static GpuTextureView apply(boolean worldRendered, float retention60, boolean forward) {
      Minecraft mc = Minecraft.getInstance();
      RenderTarget main = Compat.getMainRenderTarget(mc);
      GpuTexture mainColor = main == null ? null : main.getColorTexture();
      if (worldRendered && mc.level != null && mc.isGameLoadFinished() && mainColor != null && main.width > 0 && main.height > 0) {
         long now = System.nanoTime();
         long gap = now - lastFrameNanos;
         lastFrameNanos = now;
         int level = System.identityHashCode(mc.level);
         if (level != levelKey) {
            levelKey = level;
            primed = false;
         }

         if (history == null) {
            allocate(main.width, main.height);
            primed = false;
         } else if (history.width != main.width || history.height != main.height) {
            history.resize(main.width, main.height);
            next.resize(main.width, main.height);
            primed = false;
         }

         GpuDevice device = RenderSystem.getDevice();
         CommandEncoder encoder = device.createCommandEncoder();
         if (primed && gap > 0L && gap < STALE_NANOS) {
            float retention = (float)Math.pow(retention60, gap * 6.0E-8);
            CompiledRenderPipeline compiled = RenderSystem.getCompiledPipelineNullable(PIPELINE);
            if (retention >= MIN_RETENTION && compiled != null) {
               CompiledRenderPipeline withHand = HandAuraPass.waiting() ? RenderSystem.getCompiledPipelineNullable(PIPELINE_HAND) : null;
               if (withHand != null) {
                  HandAuraPass.prepare(encoder);
               } else {
                  HandAuraPass.flush();
               }

               blend(encoder, main, withHand != null ? withHand : compiled, withHand != null, retention);
               TextureTarget last = history;
               history = next;
               next = last;
               if (!forward) {
                  encoder.copyTextureToTexture(history.getColorTexture(), mainColor, 0, 0, 0, 0, 0, main.width, main.height);
               }

               return history.getColorTextureView();
            }
         }

         HandAuraPass.flush();
         encoder.copyTextureToTexture(mainColor, history.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height);
         primed = true;
         return history.getColorTextureView();
      } else {
         HandAuraPass.flush();
         primed = false;
         return null;
      }
   }

   private static void blend(CommandEncoder encoder, RenderTarget main, CompiledRenderPipeline compiled, boolean hand, float retention) {
      seed = seed + 1 & 63;
      configData.putFloat(0, retention);
      configData.putFloat(4, seed * 7.0F);
      try (RenderPass pass = encoder.createRenderPass(
            hand ? PASS_HAND_LABEL : PASS_LABEL, next.getColorTextureView(), Optional.empty(), null, OptionalDouble.empty()
         )) {
         pass.setPipeline(compiled);
         RenderSystem.bindDefaultUniforms(pass);
         pass.setUniform("MotionBlurConfig", FrameUniform.of(encoder, configData));
         if (hand) {
            HandAuraPass.bind(encoder, pass);
         }

         pass.setUniform("InSampler", main.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
         pass.setUniform("HistorySampler", history.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
         pass.draw(3, 1, 0, 0);
      }
   }

   private static void allocate(int width, int height) {
      history = new TextureTarget("Vexor motion blur history", width, height, GpuFormat.RGBA8_UNORM, null);
      next = new TextureTarget("Vexor motion blur next", width, height, GpuFormat.RGBA8_UNORM, null);

      configData = BufferUtils.createByteBuffer(CONFIG_SIZE);
   }

   static void release() {
      if (history != null) {
         history.destroyBuffers();
         history = null;
         next.destroyBuffers();
         next = null;
      }

      configData = null;
      primed = false;
      lastFrameNanos = 0L;
      levelKey = 0;
   }
}
