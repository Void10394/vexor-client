package com.vexor.phone.gfx;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.lwjgl.system.MemoryUtil;

/** Die Zeichen aus {@link Art} auf der Grafikkarte. Jede Groesse wird einmal im Hintergrund gemalt und bleibt dann liegen. */
public final class Stamp {
   private record Done(String app, int px, ByteBuffer pixels) {
   }

   private static final Map<String, Int2ObjectOpenHashMap<Tex>> READY = new HashMap<>();
   private static final Set<String> ASKED = new HashSet<>();
   private static final ConcurrentLinkedQueue<Done> DONE = new ConcurrentLinkedQueue<>();

   private Stamp() {
   }

   /** Malt eine Groesse schon einmal vor. */
   public static void ask(String app, int px) {
      if (ASKED.add(app + px)) {
         Pictures.background(() -> DONE.add(new Done(app, px, pixels(app, px))));
      }
   }

   private static ByteBuffer pixels(String app, int px) {
      BufferedImage image = Art.glyph(app, px);
      int[] argb = ((DataBufferInt)image.getRaster().getDataBuffer()).getData();
      ByteBuffer out = MemoryUtil.memAlloc(argb.length * 4);
      long at = MemoryUtil.memAddress(out);
      for (int p : argb) {
         MemoryUtil.memPutInt(at, p & 0xFF00FF00 | p >> 16 & 255 | (p & 255) << 16);
         at += 4L;
      }

      return out;
   }

   /** @return das Zeichen in dieser Groesse, ersatzweise eine andere, oder null, solange noch keine fertig ist */
   static Tex get(String app, int px) {
      Done d;
      while ((d = DONE.poll()) != null) {
         Tex t = Tex.pixels("icon " + d.app, d.px, d.px, d.pixels, true);
         MemoryUtil.memFree(d.pixels);
         READY.computeIfAbsent(d.app, a -> new Int2ObjectOpenHashMap<>()).put(d.px, t);
      }

      Int2ObjectOpenHashMap<Tex> all = READY.get(app);
      Tex t = all == null ? null : all.get(px);
      if (t != null) {
         return t;
      }

      ask(app, px);
      if (all != null) {
         int best = Integer.MAX_VALUE;
         for (Int2ObjectMap.Entry<Tex> e : all.int2ObjectEntrySet()) {
            int far = Math.abs(e.getIntKey() - px);
            if (far < best) {
               best = far;
               t = e.getValue();
            }
         }
      }

      return t;
   }
}
