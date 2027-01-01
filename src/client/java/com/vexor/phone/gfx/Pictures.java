package com.vexor.phone.gfx;

import com.vexor.phone.win.Wic;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import org.lwjgl.system.MemoryUtil;
import org.w3c.dom.Element;

/**
 * Bilder aus Dateien und dem Netz. Laden und Verkleinern laeuft im Hintergrund; gezeigt wird ein Bild, sobald es fertig ist.
 * Hoechstens {@link #LIMIT} Bilder und {@link #BUDGET} Bytes bleiben im Speicher, das am laengsten ungenutzte fliegt zuerst.
 */
public final class Pictures {
   private static final int LIMIT = 120;
   private static final long BUDGET = 160_000_000L;
   private static final long MOST = 120_000_000L;
   private static final int WALLPAPER = 1688;
   private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Vexor-Phone-Bilder");
      t.setDaemon(true);
      t.setPriority(Thread.MIN_PRIORITY);
      return t;
   });

   private static final class Entry {
      Tex tex;
      boolean failed;
      long used;
   }

   private record Ready(String key, int width, int height, ByteBuffer pixels) {
   }

   private static final Map<String, Entry> CACHE = new LinkedHashMap<>();
   private static final ConcurrentLinkedQueue<Ready> READY = new ConcurrentLinkedQueue<>();

   private Pictures() {
   }

   /** Vor jedem Zeichnen: legt fertige Bilder auf die Grafikkarte, hoechstens zwei je Bild. */
   public static void upload() {
      for (int i = 0; i < 2; i++) {
         Ready r = READY.poll();
         if (r == null) {
            break;
         }

         Entry e = CACHE.get(r.key);
         if (e == null || r.pixels == null) {
            if (e != null) {
               e.failed = true;
            }

            MemoryUtil.memFree(r.pixels);
            continue;
         }

         if (e.tex != null) {
            // Vergessen und gleich wieder verlangt: dann laeuft dasselbe Bild zweimal ein.
            e.tex.close();
         }

         e.tex = Tex.pixels("picture", r.width, r.height, r.pixels, true);
         MemoryUtil.memFree(r.pixels);
      }

      long bytes = 0L;
      long oldest = Long.MAX_VALUE;
      String drop = null;

      for (Map.Entry<String, Entry> e : CACHE.entrySet()) {
         Entry v = e.getValue();
         if (v.tex != null) {
            // Mit den verkleinerten Stufen kommt ein Drittel dazu.
            bytes += (long)v.tex.width * v.tex.height * 16L / 3L;
         }

         if (v.used < oldest && (v.tex != null || v.failed)) {
            oldest = v.used;
            drop = e.getKey();
         }
      }

      if (CACHE.size() > LIMIT || bytes > BUDGET) {

         // Erst nach drei Sekunden ohne Nutzung, sonst laedt eine lange Liste im Kreis.
         if (drop != null && System.nanoTime() - oldest > 3_000_000_000L) {
            forget(drop);
         }
      }
   }

   public static void forget(String key) {
      Entry e = CACHE.remove(key);
      if (e != null && e.tex != null) {
         e.tex.close();
      }
   }

   /** Vergisst alle Groessen eines Bildes. */
   public static void forgetAll(String part) {
      Iterator<Map.Entry<String, Entry>> it = CACHE.entrySet().iterator();

      while (it.hasNext()) {
         Map.Entry<String, Entry> e = it.next();
         if (e.getKey().contains(part)) {
            if (e.getValue().tex != null) {
               e.getValue().tex.close();
            }

            it.remove();
         }
      }
   }

   /**
    * Bild zu einem Schluessel; beim ersten Mal liest {@code source} es im Hintergrund.
    *
    * @param side laengste Seite nach dem Verkleinern
    * @return null, solange es laedt oder wenn es sich nicht lesen laesst
    */
   public static Tex get(String key, int side, Supplier<byte[]> source) {
      return load(key, side, source, false);
   }

   private static Tex load(String key, int side, Supplier<byte[]> source, boolean own) {
      String full = side + "|" + key;
      Entry e = CACHE.get(full);
      if (e == null) {
         e = new Entry();
         CACHE.put(full, e);
         WORKER.execute(() -> {
            BufferedImage image = null;
            try {
               byte[] data = source.get();
               image = data == null ? null : own ? own(data, side) : decode(data, side);
            } catch (Throwable ignored) {
               // Kaputte Bilder sind keine Stoerung, sie bleiben einfach leer.
            }

            READY.add(image == null ? new Ready(full, 0, 0, null) : new Ready(full, image.getWidth(), image.getHeight(), rgba(image)));
         });
      }

      e.used = System.nanoTime();
      return e.tex;
   }

   public static boolean failed(String key, int side) {
      Entry e = CACHE.get(side + "|" + key);
      return e != null && e.failed;
   }

   /** Ein Bild des Spielers von seinem eigenen PC. */
   public static Tex file(Path file, int side) {
      return load(file.toString(), side, () -> bytes(file.toString()), true);
   }

   /** Ein Bild, das von anderen kam und hier zwischengespeichert ist. */
   public static Tex received(Path file, int side) {
      return load(file.toString(), side, () -> bytes(file.toString()), false);
   }

   /** Eigenes Hintergrundbild; null, solange es laedt. */
   public static Tex wallpaper(String file) {
      return load(file, WALLPAPER, () -> bytes(file), true);
   }

   private static byte[] bytes(String file) {
      try {
         return Files.readAllBytes(Path.of(file));
      } catch (IOException e) {
         return null;
      }
   }

   public static boolean wallpaperFailed(String file) {
      return failed(file, WALLPAPER);
   }

   /** Ein Leser von Java, der diese Datei kennt; beim Schliessen raeumt er sich weg. */
   private static final class Source implements AutoCloseable {
      final ImageInputStream in;
      final ImageReader reader;
      final int width;
      final int height;

      Source(byte[] data) throws IOException {
         this.in = ImageIO.createImageInputStream(new ByteArrayInputStream(data));
         Iterator<ImageReader> readers = ImageIO.getImageReaders(this.in);
         if (!readers.hasNext()) {
            this.in.close();
            throw new IOException("unbekanntes Bildformat");
         }

         this.reader = readers.next();
         this.reader.setInput(this.in, true, true);
         this.width = this.reader.getWidth(0);
         this.height = this.reader.getHeight(0);
         if (this.width <= 0 || this.height <= 0 || (long)this.width * this.height > MOST) {
            this.close();
            throw new IOException("Bild zu gross");
         }
      }

      /** Liest nur diesen Ausschnitt und davon nur jeden so vielten Punkt; so brauchen auch riesige Fotos kaum Speicher. */
      BufferedImage read(Rectangle part, int step) throws IOException {
         ImageReadParam param = this.reader.getDefaultReadParam();
         param.setSourceRegion(part);
         param.setSourceSubsampling(step, step, 0, 0);
         return this.reader.read(0, param);
      }

      @Override
      public void close() throws IOException {
         this.reader.dispose();
         this.in.close();
      }
   }

   /**
    * Liest ein Bild, verkleinert es und stellt es so auf, wie die Kamera gehalten wurde.
    * Bilder von anderen gehen nur hier durch: Der Leser ist in Java geschrieben, eine boesartige Datei kann nichts anrichten.
    */
   public static BufferedImage decode(byte[] data, int side) throws IOException {
      try (Source s = new Source(data)) {
         int step = Math.max(1, Math.max(s.width, s.height) / (side * 2));
         return upright(scale(s.read(new Rectangle(s.width, s.height), step), side), turned(data));
      }
   }

   /**
    * Liest ein Bild des Spielers. Was Java nicht kennt (WebP, HEIC, AVIF, Druckfarben), liest Windows.
    *
    * @return null, wenn sich das Bild nicht lesen laesst
    */
   public static BufferedImage own(byte[] data, int side) {
      try {
         return decode(data, side);
      } catch (IOException | RuntimeException e) {
         return Wic.read(data, side);
      }
   }

   /**
    * Schneidet aus einem Bild des Spielers einen Ausschnitt in genau dieser Groesse heraus.
    *
    * @param cx Mitte des Ausschnitts, 0 bis 1 ueber das aufrecht stehende Bild
    * @param zoom 1 = das Bild fuellt den Ausschnitt gerade eben
    */
   public static BufferedImage crop(byte[] data, float cx, float cy, float zoom, int w, int h) {
      try (Source s = new Source(data)) {
         int turn = turned(data);
         boolean lying = turn > 4;
         Rectangle part = part(lying ? s.height : s.width, lying ? s.width : s.height, cx, cy, zoom, w, h);
         AffineTransform back = turning(turn, s.width, s.height).createInverse();
         Rectangle raw = back.createTransformedShape(part).getBounds().intersection(new Rectangle(s.width, s.height));
         int step = Math.max(1, Math.min(part.width / (w * 2), part.height / (h * 2)));
         return fit(upright(s.read(raw, step), turn), w, h);
      } catch (IOException | RuntimeException | NoninvertibleTransformException e) {
         BufferedImage all = Wic.read(data, 5000);
         if (all == null) {
            return null;
         }

         Rectangle part = part(all.getWidth(), all.getHeight(), cx, cy, zoom, w, h);
         return fit(all.getSubimage(part.x, part.y, part.width, part.height), w, h);
      }
   }

   private static Rectangle part(int width, int height, float cx, float cy, float zoom, int w, int h) {
      float s = Math.max(w / (float)width, h / (float)height) * Math.max(1.0F, zoom);
      int pw = Math.max(1, Math.min(width, Math.round(w / s)));
      int ph = Math.max(1, Math.min(height, Math.round(h / s)));
      int x = Math.max(0, Math.min(width - pw, Math.round(cx * width - pw * 0.5F)));
      int y = Math.max(0, Math.min(height - ph, Math.round(cy * height - ph * 0.5F)));
      return new Rectangle(x, y, pw, ph);
   }

   private static BufferedImage fit(BufferedImage image, int w, int h) {
      while (image.getWidth() / 2 >= w && image.getHeight() / 2 >= h) {
         image = draw(image, image.getWidth() / 2, image.getHeight() / 2);
      }

      return draw(image, w, h);
   }

   /** Dreht und spiegelt nach der Angabe der Kamera (1 bis 8, wie in Exif). */
   private static AffineTransform turning(int turn, int w, int h) {
      return switch (turn) {
         case 2 -> new AffineTransform(-1.0F, 0.0F, 0.0F, 1.0F, w, 0.0F);
         case 3 -> new AffineTransform(-1.0F, 0.0F, 0.0F, -1.0F, w, h);
         case 4 -> new AffineTransform(1.0F, 0.0F, 0.0F, -1.0F, 0.0F, h);
         case 5 -> new AffineTransform(0.0F, 1.0F, 1.0F, 0.0F, 0.0F, 0.0F);
         case 6 -> new AffineTransform(0.0F, 1.0F, -1.0F, 0.0F, h, 0.0F);
         case 7 -> new AffineTransform(0.0F, -1.0F, -1.0F, 0.0F, h, w);
         case 8 -> new AffineTransform(0.0F, -1.0F, 1.0F, 0.0F, 0.0F, w);
         default -> new AffineTransform();
      };
   }

   public static BufferedImage upright(BufferedImage image, int turn) {
      if (turn < 2 || turn > 8) {
         return image;
      }

      int w = image.getWidth();
      int h = image.getHeight();
      BufferedImage out = new BufferedImage(turn > 4 ? h : w, turn > 4 ? w : h, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = out.createGraphics();
      g.drawImage(image, turning(turn, w, h), null);
      g.dispose();
      return out;
   }

   /** Sucht im Kopf einer JPEG-Datei, wie die Kamera gehalten wurde; 1 = gerade. */
   private static int turned(byte[] d) {
      if (d.length < 4 || (d[0] & 255) != 0xFF || (d[1] & 255) != 0xD8) {
         return 1;
      }

      int at = 2;
      while (at + 4 <= d.length && (d[at] & 255) == 0xFF) {
         int kind = d[at + 1] & 255;
         int size = (d[at + 2] & 255) << 8 | d[at + 3] & 255;
         if (kind == 0xDA || size < 2) {
            break;
         }

         if (kind == 0xE1 && at + 18 <= d.length && d[at + 4] == 'E' && d[at + 5] == 'x' && d[at + 6] == 'i' && d[at + 7] == 'f') {
            return exif(d, at + 10, Math.min(size - 8, d.length - at - 10));
         }

         at += 2 + size;
      }

      return 1;
   }

   private static int exif(byte[] d, int from, int length) {
      if (length < 14) {
         return 1;
      }

      ByteBuffer tiff = ByteBuffer.wrap(d, from, length).slice();
      tiff.order(tiff.get(0) == 'I' ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
      long list = tiff.getInt(4) & 0xFFFFFFFFL;
      if (list < 8L || list + 2L > length) {
         return 1;
      }

      int at = (int)list;
      int n = tiff.getShort(at) & 0xFFFF;
      for (int i = 0; i < n && at + 14 + i * 12 <= length; i++) {
         if (tiff.getShort(at + 2 + i * 12) == 0x0112) {
            int turn = tiff.getShort(at + 10 + i * 12);
            return turn >= 1 && turn <= 8 ? turn : 1;
         }
      }

      return 1;
   }

   public static BufferedImage scale(BufferedImage image, int side) {
      int w = image.getWidth();
      int h = image.getHeight();
      float f = Math.min(1.0F, side / (float)Math.max(w, h));
      int tw = Math.max(1, Math.round(w * f));
      int th = Math.max(1, Math.round(h * f));

      while (w / 2 >= tw && h / 2 >= th) {
         w /= 2;
         h /= 2;
         image = draw(image, w, h);
      }

      return image.getWidth() == tw && image.getHeight() == th && image.getType() == BufferedImage.TYPE_INT_ARGB ? image : draw(image, tw, th);
   }

   private static BufferedImage draw(BufferedImage from, int w, int h) {
      BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = out.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      g.drawImage(from, 0, 0, w, h, null);
      g.dispose();
      return out;
   }

   public static ByteBuffer rgba(BufferedImage image) {
      if (image.getType() != BufferedImage.TYPE_INT_ARGB) {
         image = draw(image, image.getWidth(), image.getHeight());
      }

      int[] argb = ((DataBufferInt)image.getRaster().getDataBuffer()).getData();
      ByteBuffer out = MemoryUtil.memAlloc(argb.length * 4);
      long at = MemoryUtil.memAddress(out);

      for (int p : argb) {
         MemoryUtil.memPutInt(at, p & 0xFF00FF00 | p >> 16 & 255 | (p & 255) << 16);
         at += 4L;
      }

      return out;
   }

   public static byte[] jpeg(BufferedImage image, float quality) throws IOException {
      return jpeg(image, quality, false);
   }

   /** Fuer Fotos: Farben in voller Aufloesung, sonst bekommen die Kanten der Bloecke bunte Saeume. */
   public static byte[] fine(BufferedImage image, float quality) throws IOException {
      return jpeg(image, quality, true);
   }

   private static byte[] jpeg(BufferedImage image, float quality, boolean fine) throws IOException {
      BufferedImage rgb = image;
      if (image.getType() != BufferedImage.TYPE_INT_RGB) {
         rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
         Graphics2D g = rgb.createGraphics();
         g.drawImage(image, 0, 0, null);
         g.dispose();
      }

      ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
      ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 16);

      try (var stream = ImageIO.createImageOutputStream(out)) {
         ImageWriteParam param = writer.getDefaultWriteParam();
         param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
         param.setCompressionQuality(quality);
         IIOMetadata meta = null;
         if (fine) {
            meta = writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(rgb), param);
            Element root = (Element)meta.getAsTree("javax_imageio_jpeg_image_1.0");
            Element first = (Element)root.getElementsByTagName("componentSpec").item(0);
            first.setAttribute("HsamplingFactor", "1");
            first.setAttribute("VsamplingFactor", "1");
            meta.setFromTree("javax_imageio_jpeg_image_1.0", root);
         }

         writer.setOutput(stream);
         writer.write(null, new IIOImage(rgb, null, meta), param);
      } finally {
         writer.dispose();
      }

      return out.toByteArray();
   }

   public static void background(Runnable run) {
      WORKER.execute(run);
   }

   public static InputStream resource(String path) {
      return Pictures.class.getResourceAsStream(path);
   }
}
