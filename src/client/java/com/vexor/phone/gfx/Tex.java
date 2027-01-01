package com.vexor.phone.gfx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;

/** Ein Bild auf der Grafikkarte: selbst geladen, selbst bezeichnet (Ziel) oder geliehen (Skins, Spielbild). */
public final class Tex implements AutoCloseable {
   private static final int USAGE = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_TEXTURE_BINDING;
   private final boolean owned;
   private final boolean linear;
   private GpuTexture texture;
   private GpuTextureView view;
   private GpuTexture depth;
   private GpuTextureView depthView;
   public final int width;
   public final int height;
   /** Bezeichnete Ziele stehen auf dem Kopf: ihre erste Zeile ist unten. */
   public final boolean flipped;

   private Tex(GpuTexture texture, GpuTextureView view, int width, int height, boolean linear, boolean flipped, boolean owned) {
      this.texture = texture;
      this.view = view;
      this.width = width;
      this.height = height;
      this.linear = linear;
      this.flipped = flipped;
      this.owned = owned;
   }

   public static Tex image(String label, int width, int height, boolean linear) {
      return image(label, width, height, linear, GpuFormat.RGBA8_UNORM);
   }

   /** Ein Byte je Bildpunkt, fuer Filmbilder. */
   public static Tex bytes(String label, int width, int height) {
      return image(label, width, height, false, GpuFormat.R8_UNORM);
   }

   static Tex image(String label, int width, int height, boolean linear, GpuFormat format) {
      GpuTexture t = RenderSystem.getDevice().createTexture("Vexor Phone " + label, USAGE, format, width, height, 1, 1);
      return new Tex(t, RenderSystem.getDevice().createTextureView(t), width, height, linear, false, true);
   }

   /** RGBA-Bild aus dem Speicher, erste Zeile oben. */
   public static Tex pixels(String label, int width, int height, ByteBuffer rgba, boolean linear) {
      Tex tex = image(label, width, height, linear);
      tex.write(rgba, 0, 0, width, height);
      return tex;
   }

   public static Tex target(String label, int width, int height, boolean withDepth) {
      GpuTexture t = RenderSystem.getDevice()
         .createTexture("Vexor Phone " + label, USAGE | GpuTexture.USAGE_RENDER_ATTACHMENT, GpuFormat.RGBA8_UNORM, width, height, 1, 1);
      Tex tex = new Tex(t, RenderSystem.getDevice().createTextureView(t), width, height, true, true, true);
      if (withDepth) {
         tex.depth = RenderSystem.getDevice()
            .createTexture("Vexor Phone " + label + " depth", USAGE | GpuTexture.USAGE_RENDER_ATTACHMENT, GpuFormat.D32_FLOAT, width, height, 1, 1);
         tex.depthView = RenderSystem.getDevice().createTextureView(tex.depth);
      }

      return tex;
   }

   /** Leihgabe, gilt nur fuer das laufende Bild. */
   public static Tex borrowed(GpuTextureView view, int width, int height, boolean linear, boolean flipped) {
      return new Tex(null, view, width, height, linear, flipped, false);
   }

   /** Textur des Spiels (Skin, Block). Null, solange sie noch nicht da ist. */
   public static Tex game(Identifier id) {
      AbstractTexture t = Minecraft.getInstance().getTextureManager().getTexture(id);
      GpuTextureView v = t == null ? null : t.getTextureView();
      return v == null ? null : new Tex(null, v, v.getWidth(0), v.getHeight(0), false, false, false);
   }

   public void write(ByteBuffer data, int x, int y, int w, int h) {
      if (this.texture != null) {
         RenderSystem.getDevice().createCommandEncoder().writeToTexture(this.texture, data, 0, 0, x, y, w, h);
      }
   }

   public GpuTexture texture() {
      return this.texture;
   }

   public GpuTextureView view() {
      return this.view;
   }

   GpuTextureView depthView() {
      return this.depthView;
   }

   GpuSampler sampler() {
      return RenderSystem.getSamplerCache().getClampToEdge(this.linear ? FilterMode.LINEAR : FilterMode.NEAREST);
   }

   public boolean closed() {
      return this.view == null;
   }

   @Override
   public void close() {
      if (this.owned) {
         if (this.view != null) {
            this.view.close();
         }

         if (this.texture != null) {
            this.texture.close();
         }

         if (this.depthView != null) {
            this.depthView.close();
            this.depth.close();
         }
      }

      this.view = null;
      this.texture = null;
      this.depthView = null;
      this.depth = null;
   }
}
