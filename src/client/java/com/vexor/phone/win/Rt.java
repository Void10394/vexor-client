package com.vexor.phone.win;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;

/** Zugang zu den neueren Bausteinen von Windows (WinRT). Alles Weitere laeuft ueber {@link Com}. */
public final class Rt {
   private Rt() {
   }

   interface Combase extends StdCallLibrary {
      Combase I = Native.load("combase", Combase.class);

      int RoInitialize(int mode);

      void RoUninitialize();

      int RoGetActivationFactory(Pointer name, Pointer face, PointerByReference out);

      int RoActivateInstance(Pointer name, PointerByReference out);

      int WindowsCreateString(WString text, int length, PointerByReference out);

      int WindowsDeleteString(Pointer text);
   }

   interface Messaging extends StdCallLibrary {
      Messaging I = Native.load("CoreMessaging", Messaging.class);

      int CreateDispatcherQueueController(Pointer options, PointerByReference out);
   }

   /** Meldet den laufenden Faden an; er braucht danach eine Nachrichtenschleife. */
   public static boolean enter() {
      return Combase.I.RoInitialize(0) >= 0;
   }

   public static void leave() {
      Combase.I.RoUninitialize();
   }

   /** Warteschlange von Windows fuer den laufenden Faden; ohne sie zeichnet er nichts. */
   public static Pointer queue() {
      Memory options = new Memory(12L);
      options.setInt(0L, 12);
      options.setInt(4L, 2);
      options.setInt(8L, 0);
      PointerByReference out = new PointerByReference();
      Com.check(Messaging.I.CreateDispatcherQueueController(options, out), "queue");
      return out.getValue();
   }

   private static Pointer name(String text) {
      PointerByReference out = new PointerByReference();
      Com.check(Combase.I.WindowsCreateString(new WString(text), text.length(), out), "string");
      return out.getValue();
   }

   public static Pointer factory(String type, String face) {
      Pointer n = name(type);

      try {
         PointerByReference out = new PointerByReference();
         Com.check(Combase.I.RoGetActivationFactory(n, Com.guid(face), out), type);
         return out.getValue();
      } finally {
         Combase.I.WindowsDeleteString(n);
      }
   }

   /** Baut ein Objekt und liefert die gewuenschte Schnittstelle. */
   public static Pointer make(String type, String face) {
      Pointer n = name(type);

      try {
         PointerByReference out = new PointerByReference();
         Com.check(Combase.I.RoActivateInstance(n, out), type);
         Pointer first = out.getValue();
         Pointer p = Com.cast(first, Com.guid(face));
         Com.release(first);
         if (p == null) {
            throw new Com.ComError(type, Com.NO_INTERFACE);
         }

         return p;
      } finally {
         Combase.I.WindowsDeleteString(n);
      }
   }

   /** Schliesst ein Objekt, das sich schliessen laesst. */
   public static void close(Pointer p) {
      if (p != null) {
         Pointer c = Com.cast(p, Com.guid("30d5a829-7fa4-4026-83bb-d75bae4ea99e"));
         if (c != null) {
            Com.call(c, 6);
            Com.release(c);
         }
      }
   }
}
