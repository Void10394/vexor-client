package com.vexor.phone.gfx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.AutoStorageIndexBuffer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.vexor.vk.FrameUniform;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;

/**
 * Ein Durchgang mit Tiefe auf ein eigenes Ziel. Die Kamera steht im Ursprung und blickt nach -z.
 * 26.3 rechnet mit umgekehrter Tiefe: nah ist 1, leer ist 0.
 */
public final class Scene {
   private static final int UNIFORM_BYTES = 208;

   private record Item(Mesh mesh, Matrix4f model, Tex texture, boolean soft) {
   }

   private final String label;
   private final List<Item> items = new ArrayList<>();
   private final ByteBuffer data = BufferUtils.createByteBuffer(UNIFORM_BYTES);
   public final Matrix4f projection = new Matrix4f();
   public final Vector4f light = new Vector4f(1.0F, 1.0F, 1.0F, 0.0F);
   public final Vector4f ambient = new Vector4f(0.45F, 0.45F, 0.5F, 0.0F);
   /** Richtung zum Licht, w = Staerke. */
   public final Vector4f sun = new Vector4f(-0.35F, 0.8F, 0.48F, 0.75F);
   /** w = 0: kein Nebel. */
   public final Vector4f fog = new Vector4f(0.0F, 0.0F, 0.0F, 0.0F);
   /** Nebel von/bis, dann Eckenradius und Seitenverhaeltnis des Handybildschirms. */
   public final Vector4f extra = new Vector4f(10.0F, 60.0F, 0.0F, 1.0F);

   public Scene(String label) {
      this.label = label;
   }

   public static Matrix4f perspective(Matrix4f to, float fovDegrees, float aspect, float near, float far) {
      boolean zeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
      return to.setPerspective((float)Math.toRadians(fovDegrees), aspect, far, near, zeroToOne);
   }

   /** {@code texture} ersetzt alle Texturen des Netzes, null laesst sie. */
   public void add(Mesh mesh, Matrix4f model, Tex texture) {
      if (mesh.quads() > 0) {
         this.items.add(new Item(mesh, new Matrix4f(model), texture, false));
      }
   }

   /** Licht und Schatten, die nichts verdecken. */
   public void soft(Mesh mesh, Matrix4f model) {
      if (mesh.quads() > 0) {
         this.items.add(new Item(mesh, new Matrix4f(model), null, true));
      }
   }

   private GpuBufferSlice uniform(CommandEncoder encoder, Matrix4f model) {
      ByteBuffer b = this.data;
      this.projection.get(0, b);
      model.get(64, b);
      this.light.get(128, b);
      this.ambient.get(144, b);
      this.sun.get(160, b);
      this.fog.get(176, b);
      this.extra.get(192, b);
      return FrameUniform.of(encoder, b.duplicate().order(b.order()));
   }

   public void render(Tex target, Vector4f clear) {
      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
      int count = this.items.size();
      GpuBufferSlice[] vertices = new GpuBufferSlice[count];
      GpuBufferSlice[] uniforms = new GpuBufferSlice[count];
      int most = 0;

      for (int i = 0; i < count; i++) {
         Item item = this.items.get(i);
         vertices[i] = item.mesh.vertices(encoder);
         uniforms[i] = this.uniform(encoder, item.model);
         most = Math.max(most, item.mesh.quads());
      }

      AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
      GpuBuffer indexBuffer = indices.getBuffer(Math.max(6, most * 6));

      try (RenderPass pass = encoder.createRenderPass(
            () -> "Vexor Phone " + this.label, target.view(), Optional.of(clear), target.depthView(), OptionalDouble.of(0.0)
         )) {
         if (count > 0) {
            pass.setPipeline(Gpu.compiled(this.items.get(0).soft ? Gpu.SOFT : Gpu.MESH));
         }

         for (int i = 0; i < count; i++) {
            Item item = this.items.get(i);
            if (i > 0 && item.soft != this.items.get(i - 1).soft) {
               pass.setPipeline(Gpu.compiled(item.soft ? Gpu.SOFT : Gpu.MESH));
            }

            pass.setUniform("Scene", uniforms[i]);
            pass.setVertexBuffer(0, vertices[i]);
            pass.setIndexBuffer(indexBuffer, indices.type());

            for (Mesh.Part part : item.mesh.parts) {
               Tex t = item.texture != null ? item.texture : part.texture;
               if (t == null || t.closed()) {
                  t = Type.atlas();
               }

               pass.setUniform("Sampler0", t.view(), t.sampler());
               pass.drawIndexed(part.quads * 6, 1, part.first * 6, 0, 0);
            }
         }
      }

      this.items.clear();
   }
}
