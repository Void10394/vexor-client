package net.vexor.client.module.impl.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.vexor.compat.Compat;
import com.vexor.vk.FrameUniform;
import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import net.vexor.client.util.ShaderOverlay;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.lwjgl.BufferUtils;

/**
 * 26.3 port. RenderSystem.outputColor/DepthTextureOverride no longer exist, so the capture target is handed to
 * the "Item in hand" render pass directly by MixinHandAuraGameRenderer (see {@link #captureColor()}).
 */
@Environment(EnvType.CLIENT)
public final class HandAuraPass {
   private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
      .withLocation(Identifier.fromNamespaceAndPath("vexor", "pipeline/hand_aura"))
      .withVertexShader("core/screenquad")
      .withFragmentShader(Identifier.fromNamespaceAndPath("vexor", "core/hand_aura"))
      .withBindGroupLayout(
         BindGroupLayout.builder()
            .withUniform("CaptureSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("HaloSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("HandAuraConfig", UniformType.UNIFORM_BUFFER)
            .build()
      )
      .withColorTargetState(new ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_COLOR))
      .build();
   private static final Supplier<String> PASS_LABEL = () -> "Vexor hand aura";
   private static final int CONFIG_SIZE = 48;
   /** So lange gilt ein Schein weiter. Der Bildschirm zeigt hoechstens 240 Bilder pro Sekunde, der weiche Schein braucht nicht mehr. */
   private static final long HALO_NANOS = 3500000L;
   /** Damit leert der Durchgang der Hand seine Textur beim Oeffnen selbst. 26.3 rechnet mit umgekehrter Tiefe: leer ist 0. */
   public static final Optional<Vector4fc> CLEAR_COLOR = Optional.of(new Vector4f(0.0F, 0.0F, 0.0F, 0.0F));
   public static final OptionalDouble CLEAR_DEPTH = OptionalDouble.of(0.0);
   private static TextureTarget hand;
   private static AuraBlur blur;
   private static ByteBuffer configData;
   private static boolean capturing;
   private static boolean waiting;
   private static float haloReach;
   private static GpuTextureView halo;
   private static long haloAt;

   private HandAuraPass() {
   }

   static boolean begin() {
      if (capturing) {
         return false;
      }

      Minecraft mc = Minecraft.getInstance();
      RenderTarget main = Compat.getMainRenderTarget(mc);
      if (mc.level == null || main == null || main.getColorTexture() == null || main.width <= 0 || main.height <= 0 || ShaderOverlay.shaderPackInUse()) {
         return false;
      }

      GpuDevice device = RenderSystem.getDevice();
      if (RenderSystem.getCompiledPipelineNullable(PIPELINE) == null || !AuraBlur.compiled(device)) {
         return false;
      }

      if (hand == null) {
         allocate(main.width, main.height);
      } else if (hand.width != main.width || hand.height != main.height) {
         hand.resize(main.width, main.height);
         halo = null;
      }


      capturing = true;
      return true;
   }

   public static boolean capturing() {
      return capturing;
   }

   public static GpuTextureView captureColor() {
      return hand.getColorTextureView();
   }

   public static GpuTextureView captureDepth() {
      return hand.getDepthTextureView();
   }

   static boolean end() {
      if (!capturing) {
         return false;
      }

      capturing = false;
      return true;
   }

   /**
    * Die Hand ist fertig gezeichnet, jetzt gehoert sie mit ihrem Schein ins Bild. Folgt gleich Motion Blur, wartet sie darauf:
    * beides sind Durchgaenge ueber das ganze Bild und laufen dann in einem. Wer vorher noch etwas ueber die Hand zeichnen
    * will, ruft {@link #flush} auf.
    */
   static void compose(int tintArgb, float aura, float reachPx, float rim, float rimPx, int sheenArgb, float sheen, float phase) {
      if (hand == null) {
         return;
      }

      haloReach = aura > 0.0F ? reachPx : 0.0F;
      putColor(0, tintArgb, aura);
      putColor(16, sheenArgb, sheen);
      configData.putFloat(32, rim);
      configData.putFloat(36, rimPx);
      configData.putFloat(40, phase);
      configData.putFloat(44, 0.0F);
      waiting = true;
      if (!MotionBlurPass.follows()) {
         flush();
      }
   }

   static boolean waiting() {
      return waiting;
   }

   /** Zeichnet die Hand jetzt, falls sie noch wartet. */
   public static void flush() {
      if (!waiting) {
         return;
      }

      RenderTarget main = Compat.getMainRenderTarget(Minecraft.getInstance());
      CompiledRenderPipeline compiled = RenderSystem.getCompiledPipelineNullable(PIPELINE);
      if (main == null || hand == null || compiled == null) {
         waiting = false;
         return;
      }

      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
      prepare(encoder);
      try (RenderPass pass = encoder.createRenderPass(PASS_LABEL, main.getColorTextureView(), Optional.empty(), null, OptionalDouble.empty())) {
         pass.setPipeline(compiled);
         RenderSystem.bindDefaultUniforms(pass);
         bind(encoder, pass);
         pass.draw(3, 1, 0, 0);
      }
   }

   /** Vor dem Durchgang, der die Hand zeichnet: rechnet den Schein, wenn der letzte zu alt ist. */
   static void prepare(CommandEncoder encoder) {
      long now = System.nanoTime();
      if (haloReach <= 0.0F) {
         halo = null;
      } else if (halo == null || now - haloAt >= HALO_NANOS) {
         halo = blur.spread(encoder, hand.getColorTextureView(), hand.width, hand.height, haloReach);
         haloAt = now;
      }
   }

   /** Im Durchgang, der die Hand zeichnet: ihre Texturen und Einstellungen. */
   static void bind(CommandEncoder encoder, RenderPass pass) {
      GpuTextureView view = hand.getColorTextureView();
      pass.setUniform("HandAuraConfig", FrameUniform.of(encoder, configData));
      pass.setUniform("CaptureSampler", view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
      pass.setUniform("HaloSampler", halo == null ? view : halo, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
      waiting = false;
   }
   private static void putColor(int offset, int argb, float weight) {
      configData.putFloat(offset, (argb >> 16 & 0xFF) / 255.0F);
      configData.putFloat(offset + 4, (argb >> 8 & 0xFF) / 255.0F);
      configData.putFloat(offset + 8, (argb & 0xFF) / 255.0F);
      configData.putFloat(offset + 12, weight);
   }

   private static void allocate(int width, int height) {
      hand = new TextureTarget("Vexor hand aura", width, height, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
      blur = new AuraBlur("Vexor hand aura");

      configData = BufferUtils.createByteBuffer(CONFIG_SIZE);
   }

   static void release() {
      capturing = false;
      if (hand != null) {
         hand.destroyBuffers();
         hand = null;
      }

      if (blur != null) {
         blur.release();
         blur = null;
      }

      halo = null;
      waiting = false;
      configData = null;
   }
}
