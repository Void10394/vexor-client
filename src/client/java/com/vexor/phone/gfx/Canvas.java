package com.vexor.phone.gfx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.AutoStorageIndexBuffer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.lwjgl.system.MemoryUtil;

/**
 * Zeichenflaeche in Punkten (390 x 844). Sammelt Vierecke und zeichnet sie am Ende in einem Durchgang.
 * Verschieben, Vergroessern und Drehen gelten fuer alles danach, bis {@link #pop} den alten Stand zurueckholt.
 */
public final class Canvas {
   public static final float W = 390.0F;
   public static final float H = 844.0F;
   /** Bildpunkte je Punkt: die Oberflaeche ist etwa doppelt so fein wie auf einem Full-HD-Bildschirm zu sehen. */
   public static final int SCALE = 2;
   private static final int BYTES = 52;
   private static final int FILL = 0;
   private static final int STROKE = 1;
   private static final int SHADOW = 2;
   private static final int COVERAGE = 3;
   private static final int IMAGE = 4;
   private static final int RING = 5;
   private static final int OPAQUE = 6;
   private static final int LAYER = 7;

   private static final class Batch {
      RenderPipeline pipeline;
      Tex texture;
      int left;
      int top;
      int right;
      int bottom;
      int first;
      int quads;
   }

   private final Projection projection = new Projection();
   private final String label;
   private ProjectionMatrixBuffer matrices;
   private long memory;
   private int capacity;
   private int quads;
   private final List<Batch> batches = new ArrayList<>();
   private int used;
   private Tex target;
   private GpuTextureView output;
   private int width;
   private int height;
   private float base;
   private float[] state = {1.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 1.0F};
   private final ArrayList<float[]> saved = new ArrayList<>();
   private int depth;
   private final ArrayList<int[]> clips = new ArrayList<>();
   private int[] clip = new int[4];

   public Canvas(String label) {
      this.label = label;
   }

   // ------------------------------------------------------------ Anfang und Ende

   /** Beginnt auf einem eigenen Ziel; ein Punkt sind {@link #SCALE} Bildpunkte. */
   public void begin(Tex target) {
      this.target = target;
      this.begin(target.view(), target.width, target.height, SCALE);
   }

   public void begin(GpuTextureView output, int width, int height, float scale) {
      this.output = output;
      this.width = width;
      this.height = height;
      this.base = scale;
      this.quads = 0;
      this.used = 0;
      this.depth = 0;
      this.clips.clear();
      this.clip = new int[]{0, 0, width, height};
      Arrays.fill(this.state, 0.0F);
      this.state[0] = scale;
      this.state[3] = scale;
      this.state[6] = 1.0F;
      Type.beginFrame();
   }

   /** Zeichnet alles Gesammelte. {@code clear} = Hintergrundfarbe oder null, wenn der alte Inhalt bleiben soll. */
   public void end(Vector4f clear) {
      GpuTextureView view = this.output;
      this.output = null;
      if (view == null || this.quads == 0 && clear == null) {
         return;
      }

      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
      GpuBufferSlice vertices = null;
      if (this.quads > 0) {
         int bytes = this.quads * 4 * BYTES;

         try (GpuBufferSlice.MappedView mapped = encoder.transientMemory().allocateGpuMapped(bytes, 4L, GpuBuffer.USAGE_VERTEX)) {
            MemoryUtil.memCopy(this.memory, MemoryUtil.memAddress(mapped.data()), bytes);
            vertices = mapped.slice();
         }
      }

      if (this.matrices == null) {
         this.matrices = new ProjectionMatrixBuffer("vexor phone " + this.label);
      }

      this.projection.setupOrtho(-1.0F, 1.0F, this.width, this.height, true);
      GpuBufferSlice matrix = this.matrices.getBuffer(this.projection);
      // Vor dem Durchgang holen: wird der gemeinsame Puffer dafuer groesser, darf gerade keiner offen sein.
      AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
      GpuBuffer indexBuffer = indices.getBuffer(Math.max(6, this.quads * 6));
      Optional<Vector4fc> background = clear == null ? Optional.empty() : Optional.of(clear);

      try (RenderPass pass = encoder.createRenderPass(() -> "Vexor Phone " + this.label, view, background, null, OptionalDouble.empty())) {
         if (vertices == null) {
            return;
         }

         pass.setVertexBuffer(0, vertices);
         pass.setIndexBuffer(indexBuffer, indices.type());
         RenderPipeline pipeline = null;
         Tex texture = null;

         for (int i = 0; i < this.used; i++) {
            Batch b = this.batches.get(i);
            if (b.quads == 0 || b.right <= b.left || b.bottom <= b.top || b.texture.closed()) {
               continue;
            }

            if (b.pipeline != pipeline) {
               pipeline = b.pipeline;
               pass.setPipeline(Gpu.compiled(pipeline));
               pass.setUniform("Projection", matrix);
               texture = null;
            }

            if (b.texture != texture) {
               texture = b.texture;
               pass.setUniform("Sampler0", texture.view(), texture.sampler());
            }

            pass.enableScissor(b.left, this.height - b.bottom, b.right - b.left, b.bottom - b.top);
            pass.drawIndexed(b.quads * 6, 1, b.first * 6, 0, 0);
         }
      }
   }

   public void close() {
      MemoryUtil.nmemFree(this.memory);
      this.memory = 0L;
      this.capacity = 0;
      if (this.matrices != null) {
         this.matrices.close();
         this.matrices = null;
      }
   }

   // ------------------------------------------------------------ Zustand

   public void push() {
      if (this.depth == this.saved.size()) {
         this.saved.add(new float[7]);
      }

      System.arraycopy(this.state, 0, this.saved.get(this.depth++), 0, 7);
   }

   public void pop() {
      System.arraycopy(this.saved.get(--this.depth), 0, this.state, 0, 7);
   }

   public void translate(float x, float y) {
      float[] s = this.state;
      s[4] += s[0] * x + s[1] * y;
      s[5] += s[2] * x + s[3] * y;
   }

   public void scale(float by, float aroundX, float aroundY) {
      this.scale(by, by, aroundX, aroundY);
   }

   public void scale(float bx, float by, float aroundX, float aroundY) {
      this.translate(aroundX, aroundY);
      float[] s = this.state;
      s[0] *= bx;
      s[2] *= bx;
      s[1] *= by;
      s[3] *= by;
      this.translate(-aroundX, -aroundY);
   }

   public void rotate(float degrees, float aroundX, float aroundY) {
      this.translate(aroundX, aroundY);
      float c = (float)Math.cos(Math.toRadians(degrees));
      float n = (float)Math.sin(Math.toRadians(degrees));
      float[] s = this.state;
      float a = s[0];
      float b = s[1];
      s[0] = a * c + b * n;
      s[1] = b * c - a * n;
      a = s[2];
      b = s[3];
      s[2] = a * c + b * n;
      s[3] = b * c - a * n;
      this.translate(-aroundX, -aroundY);
   }

   public void alpha(float by) {
      this.state[6] *= Math.max(0.0F, Math.min(1.0F, by));
   }

   public float alpha() {
      return this.state[6];
   }

   /** Position eines Punktes auf dem ganzen Bildschirm, in Punkten. */
   public float outX(float x, float y) {
      return (this.state[0] * x + this.state[1] * y + this.state[4]) / this.base;
   }

   public float outY(float x, float y) {
      return (this.state[2] * x + this.state[3] * y + this.state[5]) / this.base;
   }

   public void clip(float x, float y, float w, float h) {
      this.clips.add(this.clip);
      float x0 = this.outX(x, y) * this.base;
      float y0 = this.outY(x, y) * this.base;
      float x1 = this.outX(x + w, y + h) * this.base;
      float y1 = this.outY(x + w, y + h) * this.base;
      this.clip = new int[]{
         Math.max(this.clip[0], (int)Math.floor(Math.min(x0, x1))),
         Math.max(this.clip[1], (int)Math.floor(Math.min(y0, y1))),
         Math.min(this.clip[2], (int)Math.ceil(Math.max(x0, x1))),
         Math.min(this.clip[3], (int)Math.ceil(Math.max(y0, y1)))
      };
   }

   public void unclip() {
      this.clip = this.clips.remove(this.clips.size() - 1);
   }

   /** Liegt der Punkt (ganzer Bildschirm, in Punkten) im sichtbaren Ausschnitt? */
   public boolean visible(float x, float y) {
      return x * this.base >= this.clip[0] && x * this.base < this.clip[2] && y * this.base >= this.clip[1] && y * this.base < this.clip[3];
   }

   /** Ragt das Feld in den sichtbaren Ausschnitt? Spart das Zeichnen langer Listen. */
   public boolean shows(float x, float y, float w, float h) {
      float y0 = this.outY(x, y) * this.base;
      float y1 = this.outY(x + w, y + h) * this.base;
      float x0 = this.outX(x, y) * this.base;
      float x1 = this.outX(x + w, y + h) * this.base;
      return Math.max(y0, y1) > this.clip[1] && Math.min(y0, y1) < this.clip[3] && Math.max(x0, x1) > this.clip[0] && Math.min(x0, x1) < this.clip[2];
   }

   // ------------------------------------------------------------ Formen

   public void rect(float x, float y, float w, float h, float r, int color) {
      this.box(FILL, 0.0F, x, y, w, h, r, 0.0F, color, color, color, color, 0.75F);
   }

   /** Kachel eines App-Symbols: weich auslaufende Ecken, oben heller als unten, dazu eine feine Lichtkante. */
   public void tile(float x, float y, float w, float h, float r, int top, int bottom) {
      this.box(FILL, 0.0F, x, y, w, h, r, 2.6F, top, top, bottom, bottom, 0.75F);
      this.box(STROKE, 0.75F, x, y, w, h, r, 2.6F, 0x59FFFFFF, 0x59FFFFFF, 0x0DFFFFFF, 0x0DFFFFFF, 0.75F);
   }

   /** Das Zeichen einer App; ruht es, liegt es genau auf den Bildpunkten und ist gestochen scharf. */
   public void stamp(String app, float x, float y, float size) {
      int px = Math.round(size * this.base);
      Tex t = Stamp.get(app, this.base == SCALE ? px : px + 7 & ~7);
      if (t == null) {
         return;
      }

      float[] s = this.state;
      if (s[1] == 0.0F && s[2] == 0.0F && Math.abs(s[0] * size - t.width) < 0.02F) {
         float ax = s[0] * x + s[4];
         float ay = s[3] * y + s[5];
         x += (Math.round(ax) - ax) / s[0];
         y += (Math.round(ay) - ay) / s[3];
      }

      this.layer(t, x, y, size, size, 0.0F, -1);
   }

   public void vertical(float x, float y, float w, float h, float r, int top, int bottom) {
      this.box(FILL, 0.0F, x, y, w, h, r, 0.0F, top, top, bottom, bottom, 0.75F);
   }

   public void horizontal(float x, float y, float w, float h, float r, int left, int right) {
      this.box(FILL, 0.0F, x, y, w, h, r, 0.0F, left, right, right, left, 0.75F);
   }

   public void diagonal(float x, float y, float w, float h, float r, int topLeft, int bottomRight) {
      int mid = mix(topLeft, bottomRight, 0.5F);
      this.box(FILL, 0.0F, x, y, w, h, r, 0.0F, topLeft, mid, bottomRight, mid, 0.75F);
   }

   public void stroke(float x, float y, float w, float h, float r, float width, int color) {
      this.box(STROKE, width, x, y, w, h, r, 0.0F, color, color, color, color, 0.75F);
   }

   public void shadow(float x, float y, float w, float h, float r, float blur, int color) {
      this.box(SHADOW, blur, x, y, w, h, r, 0.0F, color, color, color, color, blur + 1.0F);
   }

   public void circle(float cx, float cy, float r, int color) {
      this.rect(cx - r, cy - r, r * 2.0F, r * 2.0F, r, color);
   }

   /** Teil eines Rings, 0 = oben, im Uhrzeigersinn, 1 = einmal herum. */
   public void ring(float cx, float cy, float r, float width, float from, float to, int color) {
      if (to <= from) {
         return;
      }

      this.batch(Gpu.UI, null);
      float e = r + width * 0.5F + 1.0F;
      long at = this.quad();
      this.corner(at, cx - e, cy - e, 0.0F, 0.0F, color, -e, -e, r, width, from, to, RING, 0.0F);
      this.corner(at + BYTES, cx + e, cy - e, 0.0F, 0.0F, color, e, -e, r, width, from, to, RING, 0.0F);
      this.corner(at + 2 * BYTES, cx + e, cy + e, 0.0F, 0.0F, color, e, e, r, width, from, to, RING, 0.0F);
      this.corner(at + 3 * BYTES, cx - e, cy + e, 0.0F, 0.0F, color, -e, e, r, width, from, to, RING, 0.0F);
   }

   public void line(float x0, float y0, float x1, float y1, float width, int color) {
      float dx = x1 - x0;
      float dy = y1 - y0;
      float len = (float)Math.sqrt(dx * dx + dy * dy);
      this.push();
      this.rotate((float)Math.toDegrees(Math.atan2(dy, dx)), x0, y0);
      this.rect(x0 - width * 0.5F, y0 - width * 0.5F, len + width, width, width * 0.5F, color);
      this.pop();
   }

   private void box(int kind, float param, float x, float y, float w, float h, float r, float power, int c0, int c1, int c2, int c3, float margin) {
      if (w <= 0.0F || h <= 0.0F) {
         return;
      }

      this.batch(Gpu.UI, null);
      float hw = w * 0.5F;
      float hh = h * 0.5F;
      r = Math.min(r, Math.min(hw, hh));
      float cx = x + hw;
      float cy = y + hh;
      float ex = hw + margin;
      float ey = hh + margin;
      long at = this.quad();
      this.corner(at, cx - ex, cy - ey, 0.0F, 0.0F, c0, -ex, -ey, hw, hh, r, power, kind, param);
      this.corner(at + BYTES, cx + ex, cy - ey, 0.0F, 0.0F, c1, ex, -ey, hw, hh, r, power, kind, param);
      this.corner(at + 2 * BYTES, cx + ex, cy + ey, 0.0F, 0.0F, c2, ex, ey, hw, hh, r, power, kind, param);
      this.corner(at + 3 * BYTES, cx - ex, cy + ey, 0.0F, 0.0F, c3, -ex, ey, hw, hh, r, power, kind, param);
   }

   // ------------------------------------------------------------ Bilder

   public void image(Tex t, float x, float y, float w, float h, float r) {
      this.image(t, x, y, w, h, r, 0.0F, 0.0F, 1.0F, 1.0F, -1);
   }

   /** u/v zaehlen immer von oben links, auch bei selbst bezeichneten Zielen. */
   public void image(Tex t, float x, float y, float w, float h, float r, float u0, float v0, float u1, float v1, int color) {
      this.picture(IMAGE, 0.0F, t, x, y, w, h, r, u0, v0, u1, v1, color);
   }

   /** Wie {@link #image}, aber ohne die Deckkraft des Bildes zu beachten (Spielbild, Videos). */
   public void opaque(Tex t, float x, float y, float w, float h, float r, float u0, float v0, float u1, float v1, int color) {
      this.picture(OPAQUE, 0.0F, t, x, y, w, h, r, u0, v0, u1, v1, color);
   }

   /** Fertige Ebene mit vorverrechneter Deckkraft, zum Beispiel eine ganze App waehrend der Oeffnen-Bewegung. */
   public void layer(Tex t, float x, float y, float w, float h, float r, int color) {
      this.picture(LAYER, 0.0F, t, x, y, w, h, r, 0.0F, 0.0F, 1.0F, 1.0F, color);
   }

   public void layer(Tex t, float x, float y, float w, float h, float r, float u0, float v0, float u1, float v1, int color) {
      this.picture(LAYER, 0.0F, t, x, y, w, h, r, u0, v0, u1, v1, color);
   }

   /** Fuellt das Feld mit dem Bild und schneidet ab, was uebersteht. */
   public void cover(Tex t, float x, float y, float w, float h, float r, boolean opaque) {
      float have = t.width / (float)t.height;
      float want = w / h;
      float u = 0.0F;
      float v = 0.0F;
      if (have > want) {
         u = (1.0F - want / have) * 0.5F;
      } else {
         v = (1.0F - have / want) * 0.5F;
      }

      this.picture(opaque ? OPAQUE : IMAGE, 0.0F, t, x, y, w, h, r, u, v, 1.0F - u, 1.0F - v, -1);
   }

   private void picture(int kind, float param, Tex t, float x, float y, float w, float h, float r, float u0, float v0, float u1, float v1, int color) {
      if (t == null || t.closed() || w <= 0.0F || h <= 0.0F) {
         return;
      }

      if (t.flipped) {
         v0 = 1.0F - v0;
         v1 = 1.0F - v1;
      }

      this.batch(Gpu.UI, t);
      float m = r > 0.0F ? 0.75F : 0.0F;
      float hw = w * 0.5F;
      float hh = h * 0.5F;
      r = Math.min(r, Math.min(hw, hh));
      // Ohne Rundung liegt die Kante genau auf dem Bildrand, sonst wuerde sie halb durchsichtig.
      float grow = r > 0.0F ? 0.0F : 1.0F;
      float mu = m / w * (u1 - u0);
      float mv = m / h * (v1 - v0);
      long at = this.quad();
      float sw = hw + grow;
      float sh = hh + grow;
      this.corner(at, x - m, y - m, u0 - mu, v0 - mv, color, -hw - m, -hh - m, sw, sh, r, 0.0F, kind, param);
      this.corner(at + BYTES, x + w + m, y - m, u1 + mu, v0 - mv, color, hw + m, -hh - m, sw, sh, r, 0.0F, kind, param);
      this.corner(at + 2 * BYTES, x + w + m, y + h + m, u1 + mu, v1 + mv, color, hw + m, hh + m, sw, sh, r, 0.0F, kind, param);
      this.corner(at + 3 * BYTES, x - m, y + h + m, u0 - mu, v1 + mv, color, -hw - m, hh + m, sw, sh, r, 0.0F, kind, param);
   }

   /** Zeichnet ein Hintergrundbild ueber die ganze Flaeche; style 100 = Weichzeichner von {@code source}. */
   public void wallpaper(int style, int one, int two, float time, Tex source) {
      this.batch(Gpu.WALL, source == null ? Type.atlas() : source);
      long at = this.quad();
      float w = this.width / this.base;
      float h = this.height / this.base;
      float r = (two >> 16 & 255) / 255.0F;
      float g = (two >> 8 & 255) / 255.0F;
      float b = (two & 255) / 255.0F;
      // uv.y zaehlt hier von unten. Ein geladenes Bild als Quelle hat seine erste Zeile oben und wird deshalb gedreht.
      float bottom = source != null && !source.flipped ? 1.0F : 0.0F;
      float aspect = h / w;
      this.corner(at, 0.0F, 0.0F, 0.0F, 1.0F - bottom, one, 0.0F, 0.0F, r, g, b, time, style, aspect);
      this.corner(at + BYTES, w, 0.0F, 1.0F, 1.0F - bottom, one, 0.0F, 0.0F, r, g, b, time, style, aspect);
      this.corner(at + 2 * BYTES, w, h, 1.0F, bottom, one, 0.0F, 0.0F, r, g, b, time, style, aspect);
      this.corner(at + 3 * BYTES, 0.0F, h, 0.0F, bottom, one, 0.0F, 0.0F, r, g, b, time, style, aspect);
   }

   /**
    * Fotolabor: schneidet zu, skaliert sauber und legt einen Filter darueber. u/v zaehlen von oben links.
    *
    * @param filter 0 = unveraendert; die Nummern stehen im Shader
    * @param grain Zahl von 0 bis 1, die sich mit jedem Bild aendert (Filmkorn)
    */
   public void photo(Tex t, float x, float y, float w, float h, float r, float u0, float v0, float u1, float v1, int filter, float grain) {
      if (t == null || t.closed() || w <= 0.0F || h <= 0.0F) {
         return;
      }

      if (t.flipped) {
         v0 = 1.0F - v0;
         v1 = 1.0F - v1;
      }

      this.batch(Gpu.PHOTO, t);
      float hw = w * 0.5F;
      float hh = h * 0.5F;
      r = Math.min(r, Math.min(hw, hh));
      int look = 0xFF000000 | filter << 16;
      long at = this.quad();
      this.corner(at, x, y, u0, v0, look, -hw, -hh, hw, hh, r, 0.0F, 0.0F, grain);
      this.corner(at + BYTES, x + w, y, u1, v0, look, hw, -hh, hw, hh, r, 0.0F, 0.0F, grain);
      this.corner(at + 2 * BYTES, x + w, y + h, u1, v1, look, hw, hh, hw, hh, r, 0.0F, 0.0F, grain);
      this.corner(at + 3 * BYTES, x, y + h, u0, v1, look, -hw, hh, hw, hh, r, 0.0F, 0.0F, grain);
   }

   /** Verpackt ein bezeichnetes Bild als NV12 ueber die ganze Flaeche; die erste Zeile liegt danach auch im Speicher vorn. */
   public void pack(Tex picture) {
      this.film(picture, 1.0F, 0.0F, 1.0F, picture.width, picture.height, 0.0F, 0.0F);
   }

   /** Macht aus den Bytes eines NV12-Bildes wieder Farben, ueber die ganze Flaeche. */
   public void unpack(Tex bytes, int width, int height, int colorRow) {
      this.film(bytes, 0.0F, 1.0F, 2.0F, width, height, bytes.width, colorRow);
   }

   private void film(Tex t, float top, float bottom, float kind, float s0, float s1, float s2, float s3) {
      this.batch(Gpu.FILM, t);
      float w = this.width / this.base;
      float h = this.height / this.base;
      long at = this.quad();
      this.corner(at, 0.0F, 0.0F, 0.0F, top, -1, 0.0F, 0.0F, s0, s1, s2, s3, kind, 0.0F);
      this.corner(at + BYTES, w, 0.0F, 1.0F, top, -1, 0.0F, 0.0F, s0, s1, s2, s3, kind, 0.0F);
      this.corner(at + 2 * BYTES, w, h, 1.0F, bottom, -1, 0.0F, 0.0F, s0, s1, s2, s3, kind, 0.0F);
      this.corner(at + 3 * BYTES, 0.0F, h, 0.0F, bottom, -1, 0.0F, 0.0F, s0, s1, s2, s3, kind, 0.0F);
   }

   /** Gesicht eines Skins samt Huetchen, von vorn. */
   public void face(Tex skin, float x, float y, float size, float r) {
      if (skin != null) {
         float p = 1.0F / 64.0F;
         float ph = 1.0F / skin.height * (skin.width / 64.0F);
         this.opaque(skin, x, y, size, size, r, 8 * p, 8 * ph, 16 * p, 16 * ph, -1);
         this.image(skin, x, y, size, size, r, 40 * p, 8 * ph, 48 * p, 16 * ph, -1);
      }
   }

   // ------------------------------------------------------------ Schrift und Symbole

   /** Schreibt ab x auf der Grundlinie y und liefert die Breite. */
   public float text(Type.Face face, float size, String s, float x, float y, int color) {
      if (s == null || s.isEmpty()) {
         return 0.0F;
      }

      float zoom = (float)Math.sqrt(Math.abs(this.state[0] * this.state[3] - this.state[1] * this.state[2]));
      // Beim Vergroessern waehrend einer Bewegung reichen die Zeichen der Endgroesse; nur echte grosse Schrift wird neu gerastert.
      int px = Math.max(6, Math.round(size * (Math.abs(zoom - this.base) < this.base * 0.6F ? this.base : zoom)));
      float f = size / px;
      float pen = x;

      for (int i = 0; i < s.length(); ) {
         int cp = s.codePointAt(i);
         i += Character.charCount(cp);
         if (cp != ' ' && cp >= 32) {
            Type.Cell c = Type.glyph(face, cp, px);
            if (c.w > 0.0F) {
               this.batch(Gpu.UI, null);
               this.mask(c, pen + c.x * f, y + c.y * f, c.w * f, c.h * f, color);
            }
         }

         pen += Type.advance(face, cp, size);
      }

      return pen - x;
   }

   public float text(float size, String s, float x, float y, int color) {
      return this.text(Type.Face.TEXT, size, s, x, y, color);
   }

   public float bold(float size, String s, float x, float y, int color) {
      return this.text(Type.Face.BOLD, size, s, x, y, color);
   }

   /** Mittig um cx, in der Hoehe um cy ausgerichtet. */
   public void centered(Type.Face face, float size, String s, float cx, float cy, int color) {
      this.text(face, size, s, cx - Type.width(face, size, s) * 0.5F, cy + size * 0.355F, color);
   }

   public void right(Type.Face face, float size, String s, float rx, float y, int color) {
      this.text(face, size, s, rx - Type.width(face, size, s), y, color);
   }

   /** Mehrere Zeilen; liefert die Hoehe. y = Grundlinie der ersten Zeile. */
   public float paragraph(Type.Face face, float size, String s, float x, float y, float max, float line, int color, boolean center) {
      List<String> lines = Type.wrap(face, size, s, max);

      for (int i = 0; i < lines.size(); i++) {
         String l = lines.get(i);
         this.text(face, size, l, center ? x + (max - Type.width(face, size, l)) * 0.5F : x, y + i * line, color);
      }

      return lines.size() * line;
   }

   /** Symbol in ein Feld der Kantenlaenge size, mittig um cx/cy. */
   public void icon(Icon icon, float cx, float cy, float size, int color) {
      int px = Math.max(8, Math.round(size * this.base));
      Type.Cell c = Type.icon(icon, px);
      if (c.w > 0.0F) {
         float f = size / px;
         this.batch(Gpu.UI, null);
         this.mask(c, cx - size * 0.5F + c.x * f, cy - size * 0.5F + c.y * f, c.w * f, c.h * f, color);
      }
   }

   private void mask(Type.Cell c, float x, float y, float w, float h, int color) {
      long at = this.quad();
      this.corner(at, x, y, c.u0, c.v0, color, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, COVERAGE, 0.0F);
      this.corner(at + BYTES, x + w, y, c.u1, c.v0, color, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, COVERAGE, 0.0F);
      this.corner(at + 2 * BYTES, x + w, y + h, c.u1, c.v1, color, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, COVERAGE, 0.0F);
      this.corner(at + 3 * BYTES, x, y + h, c.u0, c.v1, color, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, COVERAGE, 0.0F);
   }

   // ------------------------------------------------------------ Eckpunkte

   private void batch(RenderPipeline pipeline, Tex texture) {
      if (texture == null) {
         texture = Type.atlas();
      }

      Batch last = this.used > 0 ? this.batches.get(this.used - 1) : null;
      if (last != null
         && last.pipeline == pipeline
         && last.texture == texture
         && last.left == this.clip[0]
         && last.top == this.clip[1]
         && last.right == this.clip[2]
         && last.bottom == this.clip[3]) {
         last.quads++;
         return;
      }

      if (this.used == this.batches.size()) {
         this.batches.add(new Batch());
      }

      Batch b = this.batches.get(this.used++);
      b.pipeline = pipeline;
      b.texture = texture;
      b.left = this.clip[0];
      b.top = this.clip[1];
      b.right = this.clip[2];
      b.bottom = this.clip[3];
      b.first = this.quads;
      b.quads = 1;
   }

   private long quad() {
      if (this.quads == this.capacity) {
         this.capacity = Math.max(1024, this.capacity * 2);
         this.memory = MemoryUtil.nmemRealloc(this.memory, (long)this.capacity * 4 * BYTES);
      }

      return this.memory + (long)this.quads++ * 4 * BYTES;
   }

   private void corner(
      long at, float x, float y, float u, float v, int color, float lx, float ly, float s0, float s1, float s2, float s3, float kind, float param
   ) {
      float[] s = this.state;
      MemoryUtil.memPutFloat(at, s[0] * x + s[1] * y + s[4]);
      MemoryUtil.memPutFloat(at + 4L, s[2] * x + s[3] * y + s[5]);
      MemoryUtil.memPutFloat(at + 8L, u);
      MemoryUtil.memPutFloat(at + 12L, v);
      MemoryUtil.memPutByte(at + 16L, (byte)(color >> 16));
      MemoryUtil.memPutByte(at + 17L, (byte)(color >> 8));
      MemoryUtil.memPutByte(at + 18L, (byte)color);
      MemoryUtil.memPutByte(at + 19L, (byte)Math.round((color >>> 24) * s[6]));
      MemoryUtil.memPutFloat(at + 20L, lx);
      MemoryUtil.memPutFloat(at + 24L, ly);
      MemoryUtil.memPutFloat(at + 28L, s0);
      MemoryUtil.memPutFloat(at + 32L, s1);
      MemoryUtil.memPutFloat(at + 36L, s2);
      MemoryUtil.memPutFloat(at + 40L, s3);
      MemoryUtil.memPutFloat(at + 44L, kind);
      MemoryUtil.memPutFloat(at + 48L, param);
   }

   // ------------------------------------------------------------ Farben

   public static int mix(int a, int b, float t) {
      int out = 0;

      for (int shift = 0; shift < 32; shift += 8) {
         int x = a >>> shift & 255;
         int y = b >>> shift & 255;
         out |= Math.round(x + (y - x) * t) << shift;
      }

      return out;
   }

   public static int fade(int color, float alpha) {
      return color & 0xFFFFFF | Math.round((color >>> 24) * Math.max(0.0F, Math.min(1.0F, alpha))) << 24;
   }
}
