package com.vexor.phone.gfx;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;

/**
 * Eigene Zeichenwege des Handys. Die Shader kommen direkt aus dem Jar, damit Ressourcenpakete sie nicht veraendern koennen.
 */
public final class Gpu {
   static final VertexFormat UI_FORMAT = VertexFormat.builder(0)
      .addAttribute("Position", GpuFormat.RG32_FLOAT)
      .addAttribute("UV0", GpuFormat.RG32_FLOAT)
      .addAttribute("Color", GpuFormat.RGBA8_UNORM)
      .addAttribute("Local", GpuFormat.RG32_FLOAT)
      .addAttribute("Shape", GpuFormat.RGBA32_FLOAT)
      .addAttribute("Kind", GpuFormat.RG32_FLOAT)
      .build();
   static final VertexFormat MESH_FORMAT = VertexFormat.builder(0)
      .addAttribute("Position", GpuFormat.RGB32_FLOAT)
      .addAttribute("Normal", GpuFormat.RGBA8_SNORM)
      .addAttribute("UV0", GpuFormat.RG32_FLOAT)
      .addAttribute("Color", GpuFormat.RGBA8_UNORM)
      .addAttribute("Kind", GpuFormat.RG32_FLOAT)
      .build();
   static final RenderPipeline UI = flat("ui", "vexor_phone_ui", Optional.of(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA));
   static final RenderPipeline WALL = flat("wall", "vexor_phone_wall", Optional.empty());
   /** Fotolabor: Zuschnitt, Skalieren, Filter. */
   static final RenderPipeline PHOTO = flat("photo", "vexor_phone_photo", Optional.of(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA));
   /** Dasselbe ohne Mischen: hier stehen Zahlen eines Films statt Farben. */
   static final RenderPipeline FILM = flat("film", "vexor_phone_photo", Optional.empty());
   static final RenderPipeline MESH = RenderPipeline.builder()
      .withLocation(id("pipeline/vexor_phone_3d"))
      .withVertexShader(id("core/vexor_phone_3d"))
      .withFragmentShader(id("core/vexor_phone_3d"))
      .withBindGroupLayout(BindGroupLayout.builder().withUniform("Scene", UniformType.UNIFORM_BUFFER).build())
      .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
      .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
      .withDepthStencilState(DepthStencilState.DEFAULT)
      .withVertexBinding(0, MESH_FORMAT)
      .withPrimitiveTopology(PrimitiveTopology.QUADS)
      .withCull(false)
      .build();
   /** Lichthoefe und Schatten: werden von Festem verdeckt, verdecken aber selbst nichts. */
   static final RenderPipeline SOFT = RenderPipeline.builder()
      .withLocation(id("pipeline/vexor_phone_3d_soft"))
      .withVertexShader(id("core/vexor_phone_3d"))
      .withFragmentShader(id("core/vexor_phone_3d"))
      .withBindGroupLayout(BindGroupLayout.builder().withUniform("Scene", UniformType.UNIFORM_BUFFER).build())
      .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
      .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
      .withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), false))
      .withVertexBinding(0, MESH_FORMAT)
      .withPrimitiveTopology(PrimitiveTopology.QUADS)
      .withCull(false)
      .build();
   private static PipelineCache cache;

   private Gpu() {
   }

   private static Identifier id(String path) {
      return Identifier.fromNamespaceAndPath("vexor", path);
   }

   private static RenderPipeline flat(String name, String fragment, Optional<BlendFunction> blend) {
      return RenderPipeline.builder()
         .withLocation(id("pipeline/vexor_phone_" + name))
         .withVertexShader(id("core/vexor_phone_ui"))
         .withFragmentShader(id("core/" + fragment))
         .withBindGroupLayout(BindGroupLayouts.PROJECTION)
         .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
         .withColorTargetState(new ColorTargetState(blend, GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_ALL))
         .withVertexBinding(0, UI_FORMAT)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .withCull(false)
         .build();
   }

   static CompiledRenderPipeline compiled(RenderPipeline pipeline) {
      if (cache == null) {
         cache = new PipelineCache(RenderSystem.getDevice(), new JarShaders());
      }

      CompiledRenderPipeline compiled = cache.get(pipeline);
      if (compiled == null) {
         throw new IllegalStateException("[Vexor] Handy: Shader laesst sich nicht uebersetzen: " + pipeline.getLocation());
      }

      return compiled;
   }

   /** Uebersetzt alles auf einmal, damit das erste Oeffnen nicht ruckelt. */
   public static void warm() {
      compiled(UI);
      compiled(WALL);
      compiled(MESH);
      compiled(SOFT);
      compiled(PHOTO);
      compiled(FILM);
   }

   private static final class JarShaders implements ShaderSource {
      @Override
      public String getShader(Identifier id, ShaderType type) {
         Identifier file = type.idConverter().idToFile(id);

         try (InputStream in = Gpu.class.getResourceAsStream("/assets/" + file.getNamespace() + "/" + file.getPath())) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
         } catch (IOException e) {
            return null;
         }
      }

      @Override
      public ShaderSource.CachedIncludeSource getInclude(Identifier id) {
         return null;
      }

      @Override
      public void close() {
      }
   }
}
