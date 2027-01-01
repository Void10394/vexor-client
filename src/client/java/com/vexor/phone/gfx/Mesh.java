package com.vexor.phone.gfx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

/**
 * Sammelt Vierecke fuer {@link Scene}. Einmal mit {@link #freeze} abgelegt, bleibt ein Netz auf der Grafikkarte;
 * sonst wird es in jedem Bild neu uebertragen (laufende Figuren, Hindernisse).
 */
public final class Mesh implements AutoCloseable {
   public static final int TEXTURED = 0;
   public static final int COLOR = 1;
   public static final int METAL = 2;
   public static final int GLASS = 3;
   public static final int DISPLAY = 4;
   public static final int GLOW = 5;
   /** Wie TEXTURED, aber weichgezeichnet, sobald die Textur kleiner als das Bild wird. */
   public static final int BLOCK = 6;
   /** Lichthof (param 0) oder weicher Schatten (param 1); uv laeuft von der Mitte bis +-1. */
   public static final int HALO = 7;
   static final int BYTES = 36;

   static final class Part {
      Tex texture;
      int first;
      int quads;
   }

   private final List<Matrix4f> saved = new ArrayList<>();
   private int depth;
   /** Gilt fuer alle folgenden Ecken. */
   public final Matrix4f pose = new Matrix4f();
   final List<Part> parts = new ArrayList<>();
   private final Vector3f point = new Vector3f();
   private final Vector3f normal = new Vector3f();
   private long memory;
   private int capacity;
   private int corners;
   private int color;
   private float kind;
   private float param;
   private byte nx;
   private byte ny;
   private byte nz;
   private Tex texture;
   private GpuBuffer frozen;

   public Mesh clear() {
      this.corners = 0;
      this.parts.clear();
      this.pose.identity();
      this.depth = 0;
      this.texture = null;
      return this;
   }

   public void push() {
      if (this.depth == this.saved.size()) {
         this.saved.add(new Matrix4f());
      }

      this.saved.get(this.depth++).set(this.pose);
   }

   public void pop() {
      this.pose.set(this.saved.get(--this.depth));
   }

   /** Textur fuer alles danach; null = keine noetig. */
   public void texture(Tex t) {
      this.texture = t;
   }

   /** Eigenschaften der naechsten Flaeche. */
   public void face(float x, float y, float z, int argb, int kind, float param) {
      this.color = argb;
      this.kind = kind;
      this.param = param;
      this.normal(x, y, z);
   }

   /** Andere Farbe ab der naechsten Ecke, fuer Verlaeufe innerhalb einer Flaeche. */
   public void color(int argb) {
      this.color = argb;
   }

   public void normal(float x, float y, float z) {
      this.pose.transformDirection(x, y, z, this.normal).normalize();
      this.nx = (byte)Math.round(this.normal.x * 127.0F);
      this.ny = (byte)Math.round(this.normal.y * 127.0F);
      this.nz = (byte)Math.round(this.normal.z * 127.0F);
   }

   /** Eine Ecke; je vier ergeben ein Viereck. */
   public void corner(float x, float y, float z, float u, float v) {
      if ((this.corners & 3) == 0) {
         this.startQuad();
      }

      long at = this.memory + (long)this.corners++ * BYTES;
      this.pose.transformPosition(x, y, z, this.point);
      MemoryUtil.memPutFloat(at, this.point.x);
      MemoryUtil.memPutFloat(at + 4L, this.point.y);
      MemoryUtil.memPutFloat(at + 8L, this.point.z);
      MemoryUtil.memPutByte(at + 12L, this.nx);
      MemoryUtil.memPutByte(at + 13L, this.ny);
      MemoryUtil.memPutByte(at + 14L, this.nz);
      MemoryUtil.memPutByte(at + 15L, (byte)0);
      MemoryUtil.memPutFloat(at + 16L, u);
      MemoryUtil.memPutFloat(at + 20L, v);
      MemoryUtil.memPutByte(at + 24L, (byte)(this.color >> 16));
      MemoryUtil.memPutByte(at + 25L, (byte)(this.color >> 8));
      MemoryUtil.memPutByte(at + 26L, (byte)this.color);
      MemoryUtil.memPutByte(at + 27L, (byte)(this.color >>> 24));
      MemoryUtil.memPutFloat(at + 28L, this.kind);
      MemoryUtil.memPutFloat(at + 32L, this.param);
   }

   public void corner(float x, float y, float z) {
      this.corner(x, y, z, 0.0F, 0.0F);
   }

   private void startQuad() {
      int quad = this.corners / 4;
      if (quad == this.capacity) {
         this.capacity = Math.max(256, this.capacity * 2);
         this.memory = MemoryUtil.nmemRealloc(this.memory, (long)this.capacity * 4 * BYTES);
      }

      Part last = this.parts.isEmpty() ? null : this.parts.get(this.parts.size() - 1);
      // Eine Flaeche ohne Textur passt zu jeder, deshalb trennt sie den Durchgang nicht.
      if (last != null && (this.texture == null || last.texture == null || last.texture == this.texture)) {
         last.quads++;
         if (last.texture == null) {
            last.texture = this.texture;
         }
      } else {
         Part p = new Part();
         p.texture = this.texture;
         p.first = quad;
         p.quads = 1;
         this.parts.add(p);
      }
   }

   int quads() {
      return this.corners / 4;
   }

   /** Quader in einer Farbe, je Seite nach Belieben heller oder dunkler ueber das Licht der Szene. */
   public void box(float x0, float y0, float z0, float x1, float y1, float z1, int argb, int kind, float param) {
      this.face(0.0F, 0.0F, 1.0F, argb, kind, param);
      this.corner(x0, y1, z1);
      this.corner(x0, y0, z1);
      this.corner(x1, y0, z1);
      this.corner(x1, y1, z1);
      this.normal(0.0F, 0.0F, -1.0F);
      this.corner(x1, y1, z0);
      this.corner(x1, y0, z0);
      this.corner(x0, y0, z0);
      this.corner(x0, y1, z0);
      this.normal(-1.0F, 0.0F, 0.0F);
      this.corner(x0, y1, z0);
      this.corner(x0, y0, z0);
      this.corner(x0, y0, z1);
      this.corner(x0, y1, z1);
      this.normal(1.0F, 0.0F, 0.0F);
      this.corner(x1, y1, z1);
      this.corner(x1, y0, z1);
      this.corner(x1, y0, z0);
      this.corner(x1, y1, z0);
      this.normal(0.0F, 1.0F, 0.0F);
      this.corner(x0, y1, z0);
      this.corner(x0, y1, z1);
      this.corner(x1, y1, z1);
      this.corner(x1, y1, z0);
      this.normal(0.0F, -1.0F, 0.0F);
      this.corner(x0, y0, z1);
      this.corner(x0, y0, z0);
      this.corner(x1, y0, z0);
      this.corner(x1, y0, z1);
   }

   /**
    * Quader mit der Textur-Aufteilung eines Minecraft-Skins. Masse in Skin-Punkten, vorn = +z, oben = +y.
    *
    * @param tu linke obere Ecke des Ausschnitts im Skin
    * @param grow Aufblasen fuer die zweite Lage (Jacke, Huetchen)
    */
   public void skinBox(float x, float y, float z, int w, int h, int d, int tu, int tv, float grow, int argb, float glow) {
      float x0 = x - grow;
      float y0 = y - grow;
      float z0 = z - grow;
      float x1 = x + w + grow;
      float y1 = y + h + grow;
      float z1 = z + d + grow;
      float p = 1.0F / 64.0F;
      float v0 = tv * p;
      float v1 = (tv + d) * p;
      float v2 = (tv + d + h) * p;
      float u0 = tu * p;
      float u1 = (tu + d) * p;
      float u2 = (tu + d + w) * p;
      float u3 = (tu + d + w + d) * p;
      float u4 = (tu + d + w + d + w) * p;
      float ub = (tu + d + w + w) * p;
      this.face(0.0F, 0.0F, 1.0F, argb, TEXTURED, glow);
      this.corner(x0, y1, z1, u1, v1);
      this.corner(x0, y0, z1, u1, v2);
      this.corner(x1, y0, z1, u2, v2);
      this.corner(x1, y1, z1, u2, v1);
      this.normal(0.0F, 0.0F, -1.0F);
      this.corner(x1, y1, z0, u3, v1);
      this.corner(x1, y0, z0, u3, v2);
      this.corner(x0, y0, z0, u4, v2);
      this.corner(x0, y1, z0, u4, v1);
      this.normal(-1.0F, 0.0F, 0.0F);
      this.corner(x0, y1, z0, u0, v1);
      this.corner(x0, y0, z0, u0, v2);
      this.corner(x0, y0, z1, u1, v2);
      this.corner(x0, y1, z1, u1, v1);
      this.normal(1.0F, 0.0F, 0.0F);
      this.corner(x1, y1, z1, u2, v1);
      this.corner(x1, y0, z1, u2, v2);
      this.corner(x1, y0, z0, u3, v2);
      this.corner(x1, y1, z0, u3, v1);
      this.normal(0.0F, 1.0F, 0.0F);
      this.corner(x0, y1, z0, u1, v0);
      this.corner(x0, y1, z1, u1, v1);
      this.corner(x1, y1, z1, u2, v1);
      this.corner(x1, y1, z0, u2, v0);
      this.normal(0.0F, -1.0F, 0.0F);
      this.corner(x0, y0, z1, u2, v1);
      this.corner(x0, y0, z0, u2, v0);
      this.corner(x1, y0, z0, ub, v0);
      this.corner(x1, y0, z1, ub, v1);
   }

   /** Legt das Netz dauerhaft auf der Grafikkarte ab und gibt den Arbeitsspeicher frei. */
   public Mesh freeze(String label) {
      long bytes = (long)this.quads() * 4 * BYTES;
      this.frozen = RenderSystem.getDevice().createBuffer(() -> "Vexor Phone " + label, GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, bytes);
      RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.frozen.slice(0L, bytes), MemoryUtil.memByteBuffer(this.memory, (int)bytes));
      MemoryUtil.nmemFree(this.memory);
      this.memory = 0L;
      this.capacity = 0;
      return this;
   }

   GpuBufferSlice vertices(CommandEncoder encoder) {
      if (this.frozen != null) {
         return this.frozen.slice();
      }

      int bytes = this.quads() * 4 * BYTES;

      try (GpuBufferSlice.MappedView mapped = encoder.transientMemory().allocateGpuMapped(bytes, 4L, GpuBuffer.USAGE_VERTEX)) {
         MemoryUtil.memCopy(this.memory, MemoryUtil.memAddress(mapped.data()), bytes);
         return mapped.slice();
      }
   }

   @Override
   public void close() {
      if (this.frozen != null) {
         this.frozen.close();
         this.frozen = null;
      }

      MemoryUtil.nmemFree(this.memory);
      this.memory = 0L;
      this.capacity = 0;
      this.clear();
   }
}
