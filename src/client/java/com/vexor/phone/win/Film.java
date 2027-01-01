package com.vexor.phone.win;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;

/**
 * Holt das laufende Bild eines unsichtbaren Fensterinhalts von der Grafikkarte in den Speicher. Alles auf einem Faden;
 * auf die Grafikkarte wird nie gewartet.
 */
public final class Film implements AutoCloseable {
   private static final String TEXTURE = "6f15aaf2-d208-4e89-9ab4-489535d34f9c";
   private static final int STILL_DRAWING = 0x887A000A;
   private static final int BGRA = 87;
   private static Pointer device;
   private static Pointer context;
   private static Pointer winrt;
   private final int width;
   private final int height;
   private final Pointer[] copies = new Pointer[2];
   private final Memory mapped = new Memory(16L);
   private Pointer pool;
   private Pointer session;
   private int waiting;
   private int next;

   /** Empfaenger eines fertigen Bildes: blau, gruen, rot, deckend; erste Zeile oben. Der Speicher gilt nur waehrend des Aufrufs. */
   public interface Sink {
      void take(Pointer bgra, int pitch, int width, int height);
   }

   interface D3d11 extends StdCallLibrary {
      D3d11 I = Native.load("d3d11", D3d11.class);

      int D3D11CreateDevice(
         Pointer adapter, int kind, Pointer module, int flags, Pointer levels, int count, int version, PointerByReference device, Pointer level, PointerByReference context
      );

      int CreateDirect3D11DeviceFromDXGIDevice(Pointer dxgi, PointerByReference out);
   }

   private static void device() {
      if (device != null) {
         return;
      }

      PointerByReference d = new PointerByReference();
      PointerByReference c = new PointerByReference();
      Com.check(D3d11.I.D3D11CreateDevice(null, 1, null, 0x20, null, 0, 7, d, null, c), "d3d11");
      device = d.getValue();
      context = c.getValue();
      Pointer dxgi = Com.cast(device, Com.guid("54ec77fa-1377-44e6-8c32-88fd5f44c84c"));
      PointerByReference out = new PointerByReference();
      Com.check(D3d11.I.CreateDirect3D11DeviceFromDXGIDevice(dxgi, out), "d3d device");
      Com.release(dxgi);
      winrt = Com.cast(out.getValue(), Com.guid("a37624ab-8d5f-4650-9d3e-9eae3d9bc670"));
      Com.release(out.getValue());
   }

   /** Gibt die Grafikkarte wieder frei, sobald nichts mehr gefilmt wird. */
   public static void done() {
      Com.release(winrt);
      Com.release(context);
      Com.release(device);
      winrt = null;
      context = null;
      device = null;
   }

   /** Filmt einen Inhalt (Visual) mit hoechstens so vielen Bildern in der Sekunde. */
   public Film(Pointer visual, int width, int height, int rate) {
      device();
      this.width = width;
      this.height = height;
      Pointer items = null;
      Pointer pools = null;
      Pointer item = null;

      try {
         items = Rt.factory("Windows.Graphics.Capture.GraphicsCaptureItem", "a87ebea5-457c-5788-ab47-0cf1d3637e74");
         item = Com.get("capture item", items, 6, visual);
         pools = Rt.factory("Windows.Graphics.Capture.Direct3D11CaptureFramePool", "589b103f-6bbc-5df5-a991-02e28b3b66d5");
         this.pool = Com.get("frame pool", pools, 6, winrt, BGRA, 2, (long)height << 32 | width);
         this.session = Com.get("capture session", this.pool, 10, item);
         this.option("2c39ae40-7d2e-5044-804e-8b6799d4cf9e", 0);
         this.option("f2cdd966-22ae-5ea1-9596-3a289344c3be", 0);
         this.option("67c0ea62-1f85-5061-925a-239be0ac09cb", 10_000_000L / Math.max(1, rate) - 20_000L);

         for (int i = 0; i < this.copies.length; i++) {
            this.copies[i] = this.copy();
         }

         Com.must("start capture", this.session, 6);
      } catch (RuntimeException e) {
         this.close();
         throw e;
      } finally {
         Com.release(item);
         Com.release(items);
         Com.release(pools);
      }
   }

   /** Stellt etwas ein, falls dieses Windows es kennt. */
   private void option(String face, Object value) {
      Pointer p = Com.cast(this.session, Com.guid(face));
      if (p != null) {
         Com.call(p, 7, value);
         Com.release(p);
      }
   }

   private Pointer copy() {
      Memory d = new Memory(44L);
      int[] v = {this.width, this.height, 1, 1, BGRA, 1, 0, 3, 0, 0x20000, 0};
      d.write(0L, v, 0, v.length);
      return Com.get("staging", device, 5, d, null);
   }

   /** Holt das neueste Bild ab, falls eines fertig ist. */
   public boolean next(Sink sink) {
      Pointer frame = null;

      while (true) {
         Pointer newer = Com.get("next frame", this.pool, 7);
         if (newer == null) {
            break;
         }

         drop(frame);
         frame = newer;
      }

      if (frame != null) {
         try {
            Pointer surface = Com.get("surface", frame, 6);
            Pointer access = Com.cast(surface, Com.guid("a9b3d012-3df2-4ee3-b8d1-8695f457d3c1"));
            Pointer texture = Com.get("texture", access, 3, Com.guid(TEXTURE));
            int slot = this.next;
            this.next ^= 1;
            this.waiting = this.waiting & ~(1 << slot) | 1 << slot;
            Com.call(context, 46, this.copies[slot], 0, 0, 0, 0, texture, 0, this.box());
            Com.call(context, 111);
            Com.release(texture);
            Com.release(access);
            Com.release(surface);
         } finally {
            drop(frame);
         }
      }

      boolean fresh = false;

      for (int i = 0; i < 2; i++) {
         int slot = this.next ^ 1 ^ i;
         if ((this.waiting & 1 << slot) != 0) {
            int code = Com.call(context, 14, this.copies[slot], 0, 1, 0x100000, this.mapped);
            if (code == STILL_DRAWING) {
               continue;
            }

            Com.check(code, "map");

            try {
               sink.take(this.mapped.getPointer(0L), this.mapped.getInt(8L), this.width, this.height);
            } finally {
               Com.call(context, 15, this.copies[slot], 0);
            }

            this.waiting = i == 0 ? 0 : this.waiting & ~(1 << slot);
            fresh = true;
            break;
         }
      }

      return fresh;
   }

   private Memory box;

   private Memory box() {
      if (this.box == null) {
         this.box = new Memory(24L);
         this.box.write(0L, new int[]{0, 0, 0, this.width, this.height, 1}, 0, 6);
      }

      return this.box;
   }

   private static void drop(Pointer frame) {
      if (frame != null) {
         Rt.close(frame);
         Com.release(frame);
      }
   }

   @Override
   public void close() {
      if (this.session != null) {
         Rt.close(this.session);
         Com.release(this.session);
         this.session = null;
      }

      if (this.pool != null) {
         Rt.close(this.pool);
         Com.release(this.pool);
         this.pool = null;
      }

      for (int i = 0; i < this.copies.length; i++) {
         Com.release(this.copies[i]);
         this.copies[i] = null;
      }
   }
}
