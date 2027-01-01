package com.vexor.phone.gfx;

import com.vexor.phone.Data;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;

/** Die Farbe, die ein Titelbild praegt. Sie faerbt den Hintergrund des Players; das Bild selbst bleibt unberuehrt. */
public final class Tone {
   /** Neutral, solange es kein Bild gibt. */
   public static final int NONE = 0xFF26272C;
   private static final int MOST = 80;
   private static final Map<String, Integer> KNOWN = new LinkedHashMap<>();

   private Tone() {
   }

   /**
    * @param key woran man das Bild erkennt
    * @param file liest seine Datei im Hintergrund; null = noch nicht da, dann wird spaeter noch einmal gefragt
    * @return null, solange die Farbe nicht feststeht
    */
   public static Integer of(String key, Supplier<byte[]> file) {
      if (key.isEmpty()) {
         return NONE;
      }

      if (KNOWN.containsKey(key)) {
         return KNOWN.get(key);
      }

      KNOWN.put(key, null);
      if (KNOWN.size() > MOST) {
         KNOWN.remove(KNOWN.keySet().iterator().next());
      }

      Pictures.background(() -> {
         Integer c = null;

         try {
            byte[] b = file.get();
            c = b == null ? null : measure(Pictures.decode(b, 24));
         } catch (Exception e) {
            Data.LOG.debug("[Vexor] Handy: Farbe eines Titelbilds fehlt: {}", e.toString());
            c = NONE;
         }

         Integer found = c;
         Minecraft.getInstance().execute(() -> {
            if (found == null) {
               KNOWN.remove(key);
            } else {
               KNOWN.put(key, found);
            }
         });
      });
      return null;
   }

   /** Mittelwert, in dem kraeftige Farben mehr zaehlen als Grau; dunkel genug fuer weisse Schrift. */
   static int measure(BufferedImage image) {
      double r = 0.0;
      double g = 0.0;
      double b = 0.0;
      double all = 0.0;
      for (int y = 0; y < image.getHeight(); y++) {
         for (int x = 0; x < image.getWidth(); x++) {
            int c = image.getRGB(x, y);
            int cr = c >> 16 & 255;
            int cg = c >> 8 & 255;
            int cb = c & 255;
            int max = Math.max(cr, Math.max(cg, cb));
            int min = Math.min(cr, Math.min(cg, cb));
            double w = 0.06 + (max == 0 ? 0.0 : (max - min) / (double)max) * (max / 255.0);
            r += cr * w;
            g += cg * w;
            b += cb * w;
            all += w;
         }
      }

      r /= all;
      g /= all;
      b /= all;
      double light = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0;
      double k = light > 0.36 ? 0.36 / light : light < 0.12 ? Math.min(3.0, 0.12 / Math.max(0.01, light)) : 1.0;
      return 0xFF000000 | part(r * k) << 16 | part(g * k) << 8 | part(b * k);
   }

   private static int part(double v) {
      return (int)Math.max(0L, Math.min(255L, Math.round(v)));
   }
}
