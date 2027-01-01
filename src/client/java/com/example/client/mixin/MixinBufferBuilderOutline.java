package com.example.client.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.vexor.compat.OutlineCopies;
import java.nio.ByteOrder;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.ARGB;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Schreibt viele Eckpunkte am Stueck: Umrisse als Kopie der fertigen Figur ({@link OutlineCopies}) und eigene Formen wie die
 * Strohhuete.
 *
 * addVertex selbst bleibt unangetastet. Jede Figur im Spiel laeuft dort durch, und schon ein kleiner Zusatz macht die Methode
 * so gross, dass Java sie nicht mehr in ihre Aufrufer einsetzt; dann wird alles langsamer.
 */
@Environment(EnvType.CLIENT)
@Mixin(BufferBuilder.class)
public abstract class MixinBufferBuilderOutline implements OutlineCopies.Buffer {
   /** Bei BLOCK, ENTITY und ENTITY_GLINT_SPECIAL liegt die Textur an derselben Stelle, die Position immer am Anfang. */
   @Unique
   private static final int SOURCE_UV = 16;
   @Shadow
   @Final
   private ByteBufferBuilder buffer;
   @Shadow
   private long vertexPointer;
   @Shadow
   private int vertices;
   @Shadow
   @Final
   private VertexFormat format;
   @Shadow
   @Final
   private int vertexSize;
   @Shadow
   private int elementsToFill;
   @Shadow
   private boolean building;
   /** Lage von Textur und Farbe im Umriss-Format; 0 = noch nicht nachgesehen. */
   @Unique
   private static int vexor$uv;
   @Unique
   private static int vexor$color;
   @Unique
   private boolean vexor$outline;

   @Shadow
   private void endLastVertex() {
      throw new AssertionError();
   }

   @Inject(method = "<init>", at = @At("RETURN"))
   private void vexor$detectOutline(ByteBufferBuilder buffer, PrimitiveTopology topology, VertexFormat format, CallbackInfo ci) {
      if (format == DefaultVertexFormat.POSITION_TEX_COLOR && topology == PrimitiveTopology.QUADS) {
         if (vexor$uv == 0) {
            vexor$uv = format.getElement("UV0").offset();
            vexor$color = format.getElement("Color").offset();
         }

         this.vexor$outline = true;
      }
   }

   @Override
   public int vexor$count() {
      return this.vertices;
   }

   @Override
   public OutlineCopies.Range vexor$last(int count, Object shape, Object state) {
      if (!this.building || count <= 0 || count > this.vertices || this.elementsToFill != 0) {
         return null;
      }

      if (this.format != DefaultVertexFormat.ENTITY && this.format != DefaultVertexFormat.BLOCK && this.format != DefaultVertexFormat.ENTITY_GLINT_SPECIAL) {
         return null;
      }

      AccessorByteBufferBuilder bytes = (AccessorByteBufferBuilder)this.buffer;
      long start = this.vertexPointer - bytes.vexor$pointer() - (long)(count - 1) * this.vertexSize;
      return start < 0L ? null : new OutlineCopies.Range(this.buffer, bytes.vexor$generation(), start, count, this.vertexSize, shape, state);
   }

   @Override
   public boolean vexor$copy(OutlineCopies.Range from, int argb) {
      AccessorByteBufferBuilder bytes = (AccessorByteBufferBuilder)this.buffer;
      int count = from.count();
      if (!this.vexor$outline || !this.building || from.bytes() != this.buffer || from.generation() != bytes.vexor$generation() || this.vertices + count > 16777215) {
         return false;
      }

      this.endLastVertex();
      long to = this.buffer.reserve(count * this.vertexSize);
      long at = bytes.vexor$pointer() + from.start();
      int stride = from.stride();
      int size = this.vertexSize;
      int uv = vexor$uv;
      int color = vexor$color;
      int abgr = ARGB.toABGR(argb);

      for (int i = 0; i < count; i++) {
         MemoryUtil.memPutLong(to, MemoryUtil.memGetLong(at));
         MemoryUtil.memPutInt(to + 8L, MemoryUtil.memGetInt(at + 8L));
         MemoryUtil.memPutLong(to + uv, MemoryUtil.memGetLong(at + SOURCE_UV));
         MemoryUtil.memPutInt(to + color, abgr);
         at += stride;
         to += size;
      }

      this.vertices += count;
      this.vertexPointer = to - size;
      return true;
   }

   @Override
   public long vexor$entity(int count) {
      if (!this.building
         || this.format != DefaultVertexFormat.ENTITY
         || this.vertexSize != ENTITY_BYTES
         || this.vertices + count > 16777215
         || ByteOrder.nativeOrder() != ByteOrder.LITTLE_ENDIAN) {
         return 0L;
      }

      this.endLastVertex();
      long to = this.buffer.reserve(count * ENTITY_BYTES);
      this.vertices += count;
      this.vertexPointer = to + (long)(count - 1) * ENTITY_BYTES;
      return to;
   }

   @Override
   public boolean vexor$same(OutlineCopies.Range from, int count) {
      if (!this.vexor$outline || count != from.count() || from.bytes() != this.buffer) {
         return false;
      }

      long at = ((AccessorByteBufferBuilder)this.buffer).vexor$pointer() + from.start();
      long to = this.vertexPointer - (long)(count - 1) * this.vertexSize;

      for (int i = 0; i < count; i++) {
         if (MemoryUtil.memGetLong(at) != MemoryUtil.memGetLong(to)
            || MemoryUtil.memGetInt(at + 8L) != MemoryUtil.memGetInt(to + 8L)
            || MemoryUtil.memGetLong(at + SOURCE_UV) != MemoryUtil.memGetLong(to + vexor$uv)) {
            return false;
         }

         at += from.stride();
         to += this.vertexSize;
      }

      return true;
   }
}