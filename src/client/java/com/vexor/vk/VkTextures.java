package com.vexor.vk;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.IdentityHashMap;
import java.util.Map;
import org.lwjgl.system.MemoryUtil;

/**
 * Texturen der Vexor-Oberflaeche unter Vulkan.
 *
 * Die Oberflaeche spricht Texturen ueber Zahlen an (frueher OpenGL-Namen). Unter Vulkan vergibt diese Klasse die
 * Zahlen selbst und haelt dahinter die echte GPU-Textur. Fremde Texturen (Skins, Item-Bilder) bekommen ebenfalls
 * eine Zahl, bleiben aber Eigentum des Spiels und werden hier nie geschlossen.
 */
final class VkTextures {
   private static final int USAGE = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
   private static final Int2ObjectOpenHashMap<Entry> ENTRIES = new Int2ObjectOpenHashMap<>();
   private static final Map<GpuTexture, Entry> FOREIGN = new IdentityHashMap<>();
   private static int nextId = 1;
   private static int bound;

   private VkTextures() {
   }

   private static final class Entry {
      final int id;
      final boolean owned;
      GpuTexture texture;
      GpuTextureView view;
      boolean smooth = true;
      boolean mipmaps;
      boolean premultiplied;

      Entry(int id, boolean owned) {
         this.id = id;
         this.owned = owned;
      }

      void release() {
         if (this.view != null) {
            this.view.close();
            this.view = null;
         }

         if (this.owned && this.texture != null) {
            this.texture.close();
         }

         this.texture = null;
      }
   }

   static int create() {
      int id = nextId++;
      ENTRIES.put(id, new Entry(id, true));
      return id;
   }

   static void bind(int id) {
      bound = id;
   }

   static int bound() {
      return bound;
   }

   static boolean exists(int id) {
      Entry entry = ENTRIES.get(id);
      return entry != null && entry.texture != null && !entry.texture.isClosed();
   }

   static int width() {
      Entry entry = ENTRIES.get(bound);
      return entry != null && entry.texture != null ? entry.texture.getWidth(0) : 0;
   }

   static int height() {
      Entry entry = ENTRIES.get(bound);
      return entry != null && entry.texture != null ? entry.texture.getHeight(0) : 0;
   }

   static void delete(int id) {
      Entry entry = ENTRIES.get(id);
      if (entry != null && entry.owned) {
         ENTRIES.remove(id);
         entry.release();
         if (bound == id) {
            bound = 0;
         }
      }
   }

   /** Zahl fuer eine Textur des Spiels. */
   static int idOf(GpuTexture texture) {
      Entry entry = FOREIGN.get(texture);
      if (entry == null) {
         entry = new Entry(nextId++, false);
         entry.texture = texture;
         entry.smooth = false;
         FOREIGN.put(texture, entry);
         ENTRIES.put(entry.id, entry);
      }

      return entry.id;
   }

   /** Wie {@link #idOf}, fuer Bilder, deren Farben schon mit ihrer Deckkraft verrechnet sind (selbst gezeichnete Symbole). */
   static int premultipliedIdOf(GpuTexture texture) {
      int id = idOf(texture);
      ENTRIES.get(id).premultiplied = true;
      return id;
   }

   static boolean premultiplied(int id) {
      Entry entry = ENTRIES.get(id);
      return entry != null && entry.premultiplied;
   }

   static void minFilter(int filter) {
      Entry entry = ENTRIES.get(bound);
      if (entry != null) {
         entry.smooth = filter != 9728 && filter != 9984 && filter != 9986;
         entry.mipmaps = entry.owned && filter >= 9984 && filter <= 9987;
      }
   }

   static void magFilter(int filter) {
      Entry entry = ENTRIES.get(bound);
      if (entry != null && filter == 9728) {
         entry.smooth = false;
      }
   }

   /** Entspricht glTexImage2D fuer RGBA8; die Mipmaps entstehen gleich mit, wenn der Filter sie verlangt. */
   static void upload(int width, int height, ByteBuffer pixels) {
      Entry entry = ENTRIES.get(bound);
      if (entry == null || !entry.owned || width <= 0 || height <= 0) {
         return;
      }

      entry.release();
      int levels = entry.mipmaps && pixels != null ? 32 - Integer.numberOfLeadingZeros(Math.max(width, height)) : 1;
      GpuDevice device = RenderSystem.getDevice();
      entry.texture = device.createTexture("Vexor UI " + entry.id, USAGE, GpuFormat.RGBA8_UNORM, width, height, 1, levels);
      entry.view = device.createTextureView(entry.texture);
      if (pixels == null) {
         return;
      }

      ByteBuffer level = pixels.duplicate().order(ByteOrder.nativeOrder());
      level.limit(level.position() + width * height * 4);
      device.createCommandEncoder().writeToTexture(entry.texture, level, 0, 0, 0, 0, width, height);
      ByteBuffer previous = null;

      try {
         int w = width;
         int h = height;

         for (int i = 1; i < levels; i++) {
            int nw = Math.max(1, w >> 1);
            int nh = Math.max(1, h >> 1);
            ByteBuffer half = halve(level, w, h, nw, nh);
            if (previous != null) {
               MemoryUtil.memFree(previous);
            }

            previous = half;
            level = half;
            w = nw;
            h = nh;
            device.createCommandEncoder().writeToTexture(entry.texture, level.duplicate(), i, 0, 0, 0, w, h);
         }
      } finally {
         if (previous != null) {
            MemoryUtil.memFree(previous);
         }
      }
   }

   private static ByteBuffer halve(ByteBuffer source, int w, int h, int nw, int nh) {
      ByteBuffer target = MemoryUtil.memAlloc(nw * nh * 4);
      int base = source.position();

      for (int y = 0; y < nh; y++) {
         int y0 = Math.min(h - 1, y * 2);
         int y1 = Math.min(h - 1, y * 2 + 1);

         for (int x = 0; x < nw; x++) {
            int x0 = Math.min(w - 1, x * 2);
            int x1 = Math.min(w - 1, x * 2 + 1);
            int a = base + (y0 * w + x0) * 4;
            int b = base + (y0 * w + x1) * 4;
            int c = base + (y1 * w + x0) * 4;
            int d = base + (y1 * w + x1) * 4;
            int out = (y * nw + x) * 4;

            for (int ch = 0; ch < 4; ch++) {
               int sum = (source.get(a + ch) & 255) + (source.get(b + ch) & 255) + (source.get(c + ch) & 255) + (source.get(d + ch) & 255);
               target.put(out + ch, (byte)(sum + 2 >> 2));
            }
         }
      }

      return target;
   }

   static GpuTextureView view(long id) {
      Entry entry = ENTRIES.get((int)id);
      if (entry == null || entry.texture == null || entry.texture.isClosed()) {
         return null;
      }

      if (entry.view == null) {
         entry.view = RenderSystem.getDevice().createTextureView(entry.texture);
      }

      return entry.view;
   }

   static GpuSampler sampler(long id) {
      Entry entry = ENTRIES.get((int)id);
      boolean smooth = entry == null || entry.smooth;
      return RenderSystem.getSamplerCache().getClampToEdge(smooth ? FilterMode.LINEAR : FilterMode.NEAREST, entry != null && entry.mipmaps);
   }

   /** Vergisst Texturen, die das Spiel inzwischen selbst geschlossen hat (z. B. nach einem Ressourcenpaket-Wechsel). */
   static void sweep() {
      ObjectIterator<Entry> it = ENTRIES.values().iterator();

      while (it.hasNext()) {
         Entry entry = it.next();
         if (!entry.owned && entry.texture.isClosed()) {
            FOREIGN.remove(entry.texture);
            entry.release();
            it.remove();
         }
      }
   }
}
