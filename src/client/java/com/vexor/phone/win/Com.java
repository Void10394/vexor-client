package com.vexor.phone.win;

import com.sun.jna.CallbackReference;
import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.LongByReference;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.StdCallLibrary.StdCallCallback;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/** Kleine Bruecke zu den Bausteinen von Windows (COM): Aufrufe ueber den Platz in der Methodentabelle. */
public final class Com {
   public static final boolean WINDOWS = Platform.isWindows() && Platform.is64Bit();
   public static final int NO_INTERFACE = 0x80004002;
   private static final String UNKNOWN = "00000000-0000-0000-C000-000000000046";
   private static final String AGILE = "94ea2b94-e9cc-49e0-c0ff-ee64ca8f5b90";

   private Com() {
   }

   interface Ole32 extends StdCallLibrary {
      Ole32 I = Native.load("ole32", Ole32.class);

      int CoInitializeEx(Pointer reserved, int mode);

      void CoUninitialize();

      void CoTaskMemFree(Pointer p);

      Pointer CoTaskMemAlloc(long size);

      int CoCreateInstance(Pointer kind, Pointer outer, int context, Pointer face, PointerByReference out);
   }

   /** Fehler eines Aufrufs mit Schritt und Nummer. */
   public static final class ComError extends RuntimeException {
      private static final long serialVersionUID = 1L;
      public final int code;

      public ComError(String step, int code) {
         super(step + " (0x" + Integer.toHexString(code).toUpperCase(Locale.ROOT) + ")");
         this.code = code;
      }
   }

   /** Meldet den laufenden Faden an; frei = darf von mehreren Faeden benutzt werden, sonst braucht er eine Nachrichtenschleife. */
   static boolean enter(boolean free) {
      return Ole32.I.CoInitializeEx(null, free ? 0 : 2) >= 0;
   }

   static void leave() {
      Ole32.I.CoUninitialize();
   }

   public static Memory guid(String text) {
      String h = text.replace("-", "");
      Memory m = new Memory(16L);
      m.setInt(0L, (int)Long.parseLong(h.substring(0, 8), 16));
      m.setShort(4L, (short)Integer.parseInt(h.substring(8, 12), 16));
      m.setShort(6L, (short)Integer.parseInt(h.substring(12, 16), 16));

      for (int i = 0; i < 8; i++) {
         m.setByte(8L + i, (byte)Integer.parseInt(h.substring(16 + i * 2, 18 + i * 2), 16));
      }

      return m;
   }

   public static int call(Pointer self, int slot, Object... args) {
      Function f = Function.getFunction(self.getPointer(0L).getPointer((long)slot * Native.POINTER_SIZE), Function.ALT_CONVENTION);
      Object[] all = new Object[args.length + 1];
      all[0] = self;
      System.arraycopy(args, 0, all, 1, args.length);
      return f.invokeInt(all);
   }

   public static void check(int code, String step) {
      if (code < 0) {
         throw new ComError(step, code);
      }
   }

   public static void must(String step, Pointer self, int slot, Object... args) {
      check(call(self, slot, args), step);
   }

   /** Ruft auf und liefert das Objekt aus dem letzten Parameter. */
   public static Pointer get(String step, Pointer self, int slot, Object... args) {
      PointerByReference out = new PointerByReference();
      Object[] all = new Object[args.length + 1];
      System.arraycopy(args, 0, all, 0, args.length);
      all[args.length] = out;
      check(call(self, slot, all), step);
      return out.getValue();
   }

   /** Baut einen Baustein von Windows im eigenen Prozess. */
   static Pointer create(String step, String kind, String face) {
      PointerByReference out = new PointerByReference();
      check(Ole32.I.CoCreateInstance(guid(kind), null, 1, guid(face), out), step);
      return out.getValue();
   }

   public static Pointer cast(Pointer self, Memory iid) {
      PointerByReference out = new PointerByReference();
      return call(self, 0, iid, out) < 0 ? null : out.getValue();
   }

   public static void release(Pointer p) {
      if (p != null) {
         call(p, 2);
      }
   }

   static void free(Pointer p) {
      if (p != null) {
         Ole32.I.CoTaskMemFree(p);
      }
   }

   /** Liest einen Text aus einer Eigenschaft und gibt seinen Speicher frei. Leer, wenn es keinen gibt. */
   public static String text(Pointer self, int slot) {
      PointerByReference out = new PointerByReference();
      if (call(self, slot, out) < 0 || out.getValue() == null) {
         return "";
      }

      Pointer p = out.getValue();

      try {
         return p.getWideString(0L);
      } finally {
         free(p);
      }
   }

   /** Liest eine Zahl oder ein Ja/Nein aus einer Eigenschaft; 0, wenn es nicht geht. */
   public static int number(Pointer self, int slot) {
      IntByReference out = new IntByReference();
      return call(self, slot, out) < 0 ? 0 : out.getValue();
   }

   public static long wide(Pointer self, int slot) {
      LongByReference out = new LongByReference();
      return call(self, slot, out) < 0 ? 0L : out.getValue();
   }

   /** Text in Speicher, den Windows selbst wieder freigibt. */
   private static Pointer lend(String text) {
      long size = (text.length() + 1L) * 2L;
      Pointer p = Ole32.I.CoTaskMemAlloc(size);
      if (p != null) {
         p.setWideString(0L, text);
      }

      return p;
   }

   // ------------------------------------------------------------ Eigene Objekte

   interface Query extends StdCallCallback {
      int call(Pointer self, Pointer iid, Pointer out);
   }

   interface Count extends StdCallCallback {
      int call(Pointer self);
   }

   public interface Body extends StdCallCallback {
      int call(Pointer self, Pointer a, Pointer b);
   }

   interface One extends StdCallCallback {
      int call(Pointer self, Pointer a);
   }

   /** Ein in Java geschriebenes COM-Objekt. Muss so lange gehalten werden, wie Windows es braucht. */
   public static final class Handler {
      private final Memory object;
      private final Query query;
      private final Count add;
      private final Count remove;
      private final StdCallCallback[] body;
      private final AtomicInteger refs = new AtomicInteger(1);

      /** Mit genau einer eigenen Methode, so wie es Windows fuer Meldungen will. */
      public Handler(String iid, Body run) {
         this(iid, new StdCallCallback[]{run});
      }

      private Handler(String iid, StdCallCallback... run) {
         byte[] own = guid(iid).getByteArray(0L, 16);
         byte[] unknown = guid(UNKNOWN).getByteArray(0L, 16);
         byte[] agile = guid(AGILE).getByteArray(0L, 16);
         this.query = (self, want, out) -> {
            byte[] w = want.getByteArray(0L, 16);
            if (java.util.Arrays.equals(w, own) || java.util.Arrays.equals(w, unknown) || java.util.Arrays.equals(w, agile)) {
               this.refs.incrementAndGet();
               out.setPointer(0L, self);
               return 0;
            }

            out.setPointer(0L, null);
            return NO_INTERFACE;
         };
         this.add = self -> this.refs.incrementAndGet();
         this.remove = self -> this.refs.decrementAndGet();
         this.body = run;
         long p = Native.POINTER_SIZE;
         this.object = new Memory((4L + run.length) * p);
         this.object.setPointer(0L, this.object.share(p));
         this.object.setPointer(p, CallbackReference.getFunctionPointer(this.query));
         this.object.setPointer(2 * p, CallbackReference.getFunctionPointer(this.add));
         this.object.setPointer(3 * p, CallbackReference.getFunctionPointer(this.remove));

         for (int i = 0; i < run.length; i++) {
            this.object.setPointer((4 + i) * p, CallbackReference.getFunctionPointer(this.body[i]));
         }
      }

      public Pointer pointer() {
         return this.object;
      }

      /** Haelt Windows das Objekt noch fest? */
      public boolean held() {
         return this.refs.get() > 1;
      }

      /** Ein Objekt, das nur feste Angaben liefert: abwechselnd lesen und (wirkungslos) schreiben. */
      public static Handler settings(String iid, Object... values) {
         StdCallCallback[] run = new StdCallCallback[values.length * 2];

         for (int i = 0; i < values.length; i++) {
            Object v = values[i];
            run[i * 2] = (One)(self, out) -> {
               if (v instanceof String s) {
                  out.setPointer(0L, lend(s));
               } else {
                  out.setInt(0L, (Integer)v);
               }

               return 0;
            };
            run[i * 2 + 1] = (One)(self, in) -> 0;
         }

         return new Handler(iid, run);
      }
   }
}
