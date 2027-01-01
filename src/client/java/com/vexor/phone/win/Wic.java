package com.vexor.phone.win;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.vexor.phone.gfx.Pictures;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

/** Liest Bilder mit den Mitteln von Windows. Damit gehen auch WebP, HEIC und AVIF, die Java nicht kennt. */
public final class Wic {
   private static final String FACTORY = "cacaf262-9370-4615-a13b-9f5539da4c0a";
   private static final String FACTORY_FACE = "ec5ec8a9-c395-4314-9c77-54d7a935ff70";
   private static final String BGRA = "6fddc324-4e03-4bfe-b185-3d77768dc90f";
   private static final long MOST = 120_000_000L;

   private Wic() {
   }

   private interface Shlwapi extends StdCallLibrary {
      Shlwapi I = Native.load("shlwapi", Shlwapi.class);

      Pointer SHCreateMemStream(Pointer data, int size);
   }

   /**
    * @param side laengste Seite nach dem Verkleinern
    * @return null, wenn auch Windows das Bild nicht kennt
    */
   public static BufferedImage read(byte[] data, int side) {
      if (!Com.WINDOWS || data.length < 16) {
         return null;
      }

      boolean entered = Com.enter(true);
      Pointer factory = null;
      Pointer stream = null;
      Pointer decoder = null;
      Pointer frame = null;
      Pointer scaler = null;
      Pointer colors = null;

      try (Memory bytes = new Memory(data.length)) {
         bytes.write(0L, data, 0, data.length);
         factory = Com.create("Bildleser von Windows", FACTORY, FACTORY_FACE);
         stream = Shlwapi.I.SHCreateMemStream(bytes, data.length);
         if (stream == null) {
            return null;
         }

         decoder = Com.get("Bild oeffnen", factory, 4, stream, null, 0);
         frame = Com.get("Bild lesen", decoder, 13, 0);
         IntByReference pw = new IntByReference();
         IntByReference ph = new IntByReference();
         Com.must("Groesse", frame, 3, pw, ph);
         int w = pw.getValue();
         int h = ph.getValue();
         if (w <= 0 || h <= 0 || (long)w * h > MOST) {
            return null;
         }

         int turn = turned(frame);
         Pointer last = frame;
         float f = Math.min(1.0F, side / (float)Math.max(w, h));
         if (f < 1.0F) {
            w = Math.max(1, Math.round(w * f));
            h = Math.max(1, Math.round(h * f));
            scaler = Com.get("Verkleinern", factory, 11);
            Com.must("Verkleinern", scaler, 8, last, w, h, 3);
            last = scaler;
         }

         colors = Com.get("Farben", factory, 10);
         Com.must("Farben", colors, 8, last, Com.guid(BGRA), 0, null, 0.0, 0);
         int size = Math.multiplyExact(w * 4, h);

         try (Memory out = new Memory(size)) {
            Com.must("Bildpunkte", colors, 7, null, w * 4, size, out);
            BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            out.read(0L, ((DataBufferInt)image.getRaster().getDataBuffer()).getData(), 0, w * h);
            return Pictures.upright(image, turn);
         }
      } catch (Com.ComError | ArithmeticException | LinkageError e) {
         return null;
      } finally {
         Com.release(colors);
         Com.release(scaler);
         Com.release(frame);
         Com.release(decoder);
         Com.release(stream);
         Com.release(factory);
         if (entered) {
            Com.leave();
         }
      }
   }

   /** Wie die Kamera gehalten wurde, 1 = gerade. */
   private static int turned(Pointer frame) {
      Pointer meta = null;

      try (Memory value = new Memory(24L)) {
         value.clear();
         meta = Com.get("Angaben zum Bild", frame, 8);
         if (Com.call(meta, 5, new WString("System.Photo.Orientation"), value) < 0 || value.getShort(0L) != 18) {
            return 1;
         }

         return value.getShort(8L);
      } catch (Com.ComError e) {
         return 1;
      } finally {
         Com.release(meta);
      }
   }
}
