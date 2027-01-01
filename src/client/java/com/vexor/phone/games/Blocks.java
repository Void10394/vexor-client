package com.vexor.phone.games;

import com.vexor.phone.Data;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

/**
 * Die Bloecke des Spiels fuer die Welten auf dem Handy: alle gebrauchten Texturen liegen zusammen in einem Bild, so braucht eine
 * ganze Welt nur einen Zeichenbefehl. Sie kommen aus dem Texturenpaket, das der Spieler gerade benutzt.
 *
 * Jede Textur gibt es in {@link #SHAPES} Fassungen. Weit entfernte Flaechen nehmen eine groebere, sonst flimmert es dort.
 */
public final class Blocks {
   /** Unveraendert; danach vier fuer den Boden (nur in Laufrichtung groeber) und zwei fuer Waende. */
   public static final int SHAPES = 7;
   private static final int TILE = 32;
   private static final int PAD = 4;
   private static final int CELL = TILE + 2 * PAD;
   private static final int ROW = 28;
   private static final int SIDE = ROW * CELL;
   private static final float SPAN = TILE / (float)SIDE;
   private static final List<String> NAMES = new ArrayList<>();
   /** Fertig gerechnet und noch nicht auf der Grafikkarte; wer es herausnimmt, gibt den Speicher frei. */
   private static final AtomicReference<ByteBuffer> READY = new AtomicReference<>();
   private static volatile boolean loading;
   /** Mittlere Farbe jeder Textur, fuer Flaechen in der Ferne. */
   private static volatile int[] tones = {};
   private static Tex tex;

   private Blocks() {
   }

   /** Nummer einer Textur; angemeldet werden muss sie, bevor {@link #refresh} zum ersten Mal laeuft. */
   static synchronized int of(String name) {
      int at = NAMES.indexOf(name);
      if (at < 0) {
         at = NAMES.size();
         NAMES.add(name);
         if ((at + 1) * SHAPES > ROW * ROW) {
            throw new IllegalStateException("zu viele Texturen");
         }
      }

      return at;
   }

   static float u(int block, int shape) {
      return ((block * SHAPES + shape) % ROW * CELL + PAD) / (float)SIDE;
   }

   static float v(int block, int shape) {
      return ((block * SHAPES + shape) / ROW * CELL + PAD) / (float)SIDE;
   }

   static int tone(int block) {
      int[] t = tones;
      return block < t.length ? t[block] : 0xFF808080;
   }

   /** Breite einer Kachel im Bild; sie zeigt zwei mal zwei Bloecke. */
   static float span() {
      return SPAN;
   }

   /** Null, bis das Bild zum ersten Mal fertig ist. */
   static Tex texture() {
      ByteBuffer now = READY.getAndSet(null);
      if (now != null) {
         if (tex == null) {
            tex = Tex.image("blocks", SIDE, SIDE, false);
         }

         tex.write(now, 0, 0, SIDE, SIDE);
         MemoryUtil.memFree(now);
      }

      return tex;
   }

   /** Liest die Texturen im Hintergrund neu; das Texturenpaket kann inzwischen ein anderes sein. */
   static void refresh() {
      if (loading) {
         return;
      }

      loading = true;
      Pictures.background(() -> {
         try {
            BufferedImage all = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_ARGB);
            List<String> names;
            synchronized (Blocks.class) {
               names = List.copyOf(NAMES);
            }

            int[] middle = new int[names.size()];

            for (int i = 0; i < names.size(); i++) {
               int[] block = read(names.get(i));
               middle[i] = average(block);

               for (int s = 0; s < SHAPES; s++) {
                  put(all, i * SHAPES + s, coarse(block, s));
               }
            }

            tones = middle;
            ByteBuffer pixels = Pictures.rgba(all);
            ByteBuffer old = READY.getAndSet(pixels);
            if (old != null) {
               MemoryUtil.memFree(old);
            }
         } catch (Throwable e) {
            Data.LOG.warn("[Vexor] Handy: Blocktexturen fehlen: {}", e.toString());
         } finally {
            loading = false;
         }
      });
   }

   /** Ein Block mit 16 x 16 Punkten, ohne Loecher. */
   private static int[] read(String name) {
      BufferedImage small = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);

      try {
         var resource = Minecraft.getInstance().getResourceManager().getResource(Identifier.withDefaultNamespace("textures/block/" + name + ".png"));
         if (resource.isPresent()) {
            try (InputStream in = resource.get().open()) {
               BufferedImage full = ImageIO.read(in);
               // Bewegte Texturen stehen untereinander: das oberste Quadrat ist ihr erstes Bild.
               int side = Math.min(full.getWidth(), full.getHeight());
               BufferedImage square = Pictures.scale(full.getSubimage(0, 0, side, side), 16);
               Graphics2D g = small.createGraphics();
               g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
               g.drawImage(square, 0, 0, 16, 16, null);
               g.dispose();
            }
         }
      } catch (Exception ignored) {
         // Eine kaputte Textur im Paket wird einfach grau.
      }

      int[] p = small.getRGB(0, 0, 16, 16, null, 0, 16);
      long r = 0L;
      long g = 0L;
      long b = 0L;
      int n = 0;

      for (int c : p) {
         if (c >>> 24 > 127) {
            r += c >> 16 & 255;
            g += c >> 8 & 255;
            b += c & 255;
            n++;
         }
      }

      // Zwischen Blaettern liegt Schatten statt Luft.
      int dark = n == 0 ? 0xFF808080 : 0xFF000000 | (int)(r / n * 0.45F) << 16 | (int)(g / n * 0.45F) << 8 | (int)(b / n * 0.45F);

      for (int i = 0; i < p.length; i++) {
         if (p[i] >>> 24 <= 127) {
            p[i] = dark;
         } else {
            p[i] |= 0xFF000000;
         }
      }

      return p;
   }

   private static int average(int[] p) {
      int r = 0;
      int g = 0;
      int b = 0;

      for (int c : p) {
         r += c >> 16 & 255;
         g += c >> 8 & 255;
         b += c & 255;
      }

      return 0xFF000000 | r / p.length << 16 | g / p.length << 8 | b / p.length;
   }

   private static int[] coarse(int[] p, int shape) {
      int across = shape == 4 ? 4 : shape == 5 ? 2 : shape == 6 ? 4 : 1;
      int along = shape == 0 ? 1 : shape < 5 ? 1 << shape : across;
      if (across == 1 && along == 1) {
         return p;
      }

      int[] out = new int[256];

      for (int y = 0; y < 16; y += along) {
         for (int x = 0; x < 16; x += across) {
            int r = 0;
            int g = 0;
            int b = 0;

            for (int j = 0; j < along; j++) {
               for (int i = 0; i < across; i++) {
                  int c = p[(y + j) * 16 + x + i];
                  r += c >> 16 & 255;
                  g += c >> 8 & 255;
                  b += c & 255;
               }
            }

            int n = across * along;
            int c = 0xFF000000 | r / n << 16 | g / n << 8 | b / n;

            for (int j = 0; j < along; j++) {
               for (int i = 0; i < across; i++) {
                  out[(y + j) * 16 + x + i] = c;
               }
            }
         }
      }

      return out;
   }

   /** Zwei mal zwei Bloecke in eine Kachel, mit etwas Rand rundherum. */
   private static void put(BufferedImage all, int cell, int[] block) {
      int left = cell % ROW * CELL;
      int top = cell / ROW * CELL;

      for (int y = 0; y < CELL; y++) {
         for (int x = 0; x < CELL; x++) {
            all.setRGB(left + x, top + y, block[(y - PAD & 15) * 16 + (x - PAD & 15)]);
         }
      }
   }
}
