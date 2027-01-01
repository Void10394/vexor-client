package com.vexor.phone.win;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.LongByReference;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.vexor.phone.Data;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Hoert genau das mit, was Minecraft selbst ausgibt, und sonst nichts: andere Programme (Musik, Sprachanrufe, Browser) sind nie
 * dabei. Das kann Windows ab Version 2004.
 */
public final class GameSound implements AutoCloseable {
   public static final int RATE = 48000;
   private static final int LOOPBACK = 0x00020000;
   private static final int EVENT = 0x00040000;
   private static final int CONVERT = 0x80000000;
   private static final Memory CLIENT = Com.guid("1CB9AD4C-DBFA-4c32-B178-C2F568A703B2");
   private static final Memory CAPTURE = Com.guid("C8ADBD64-E71E-48a0-A4DE-185C395CD317");

   /** Stereo, zwei Werte je Zeitpunkt; time = Uhr des Systems in 100 Nanosekunden. */
   public record Packet(long time, short[] pcm) {
   }

   private interface Mmdev extends StdCallLibrary {
      Mmdev I = Native.load("Mmdevapi", Mmdev.class);

      int ActivateAudioInterfaceAsync(WString device, Pointer iid, Pointer parameters, Pointer handler, PointerByReference operation);
   }

   public final ConcurrentLinkedQueue<Packet> packets = new ConcurrentLinkedQueue<>();
   private final Thread thread;
   private final CountDownLatch begun = new CountDownLatch(1);
   private volatile boolean running = true;
   private volatile boolean works;
   private volatile String why = "";

   private GameSound() {
      this.thread = new Thread(this::run, "Vexor-Phone-Spielton");
      this.thread.setDaemon(true);
      this.thread.setPriority(Thread.MAX_PRIORITY - 1);
      this.thread.start();
   }

   /** @return null, wenn Windows das nicht kann; die Aufnahme laeuft dann ohne Spielton */
   public static GameSound open() {
      GameSound s = new GameSound();

      try {
         if (s.begun.await(3L, TimeUnit.SECONDS) && s.works) {
            return s;
         }
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      }

      Data.LOG.warn("[Vexor] Kamera: Spielton nicht verfuegbar: {}", s.why);
      s.close();
      return null;
   }

   private void run() {
      Pointer client = null;
      Pointer capture = null;
      HANDLE event = null;
      Com.enter(true);

      try {
         client = activate();
         Memory format = new Memory(18L);
         format.setShort(0L, (short)1);
         format.setShort(2L, (short)2);
         format.setInt(4L, RATE);
         format.setInt(8L, RATE * 4);
         format.setShort(12L, (short)4);
         format.setShort(14L, (short)16);
         format.setShort(16L, (short)0);
         Com.must("Mithoeren einrichten", client, 3, 0, LOOPBACK | EVENT | CONVERT, 200_000L, 0L, format, null);
         event = Kernel32.INSTANCE.CreateEvent(null, false, false, null);
         Com.must("Signal setzen", client, 13, event);
         capture = Com.get("Mithoeren holen", client, 14, CAPTURE);
         Com.must("Mithoeren starten", client, 10);
         this.works = true;
         this.begun.countDown();

         while (this.running) {
            Kernel32.INSTANCE.WaitForSingleObject(event, 50);
            this.drain(capture);
         }

         Com.call(client, 11);
      } catch (Throwable e) {
         this.why = e.toString();
         this.works = false;
         this.begun.countDown();
      } finally {
         Com.release(capture);
         Com.release(client);
         if (event != null) {
            Kernel32.INSTANCE.CloseHandle(event);
         }

         Com.leave();
      }
   }

   private void drain(Pointer capture) {
      IntByReference frames = new IntByReference();

      while (Com.call(capture, 5, frames) >= 0 && frames.getValue() > 0) {
         PointerByReference data = new PointerByReference();
         IntByReference flags = new IntByReference();
         LongByReference place = new LongByReference();
         LongByReference time = new LongByReference();
         if (Com.call(capture, 3, data, frames, flags, place, time) < 0) {
            return;
         }

         int n = frames.getValue();
         boolean silent = (flags.getValue() & 2) != 0;
         short[] pcm = silent || data.getValue() == null ? new short[n * 2] : data.getValue().getShortArray(0L, n * 2);
         Com.call(capture, 4, n);
         long now = System.nanoTime() / 100L;
         long at = time.getValue();
         // Fehlt die Zeit oder passt sie nicht zur Uhr, gilt der Zeitpunkt des Eintreffens.
         if ((flags.getValue() & 4) != 0 || Math.abs(now - at) > 20_000_000L) {
            at = now - n * 10_000_000L / RATE;
         }

         if (this.packets.size() < 1000) {
            this.packets.add(new Packet(at, pcm));
         }
      }
   }

   /** Fragt Windows nach dem Ton dieses einen Programms. Die Antwort kommt auf einem Faden von Windows. */
   private static Pointer activate() throws InterruptedException {
      Memory which = new Memory(12L);
      which.setInt(0L, 1);
      which.setInt(4L, (int)ProcessHandle.current().pid());
      which.setInt(8L, 0);
      Memory value = new Memory(24L);
      value.clear();
      value.setShort(0L, (short)65);
      value.setInt(8L, 12);
      value.setPointer(16L, which);
      CountDownLatch answered = new CountDownLatch(1);
      Com.Handler handler = new Com.Handler("41D949AB-9862-444A-80F6-C261334DA5EB", (self, operation, nothing) -> {
         answered.countDown();
         return 0;
      });
      PointerByReference operation = new PointerByReference();
      Com.check(
         Mmdev.I.ActivateAudioInterfaceAsync(new WString("VAD\\Process_Loopback"), CLIENT, value, handler.pointer(), operation), "Spielton anfragen"
      );

      try {
         if (!answered.await(2L, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Windows antwortet nicht");
         }

         IntByReference result = new IntByReference();
         PointerByReference client = new PointerByReference();
         Com.must("Spielton holen", operation.getValue(), 3, result, client);
         Com.check(result.getValue(), "Spielton");
         return client.getValue();
      } finally {
         Com.release(operation.getValue());
         // Haelt das Antwort-Objekt am Leben, bis Windows fertig ist.
         java.lang.ref.Reference.reachabilityFence(handler);
         java.lang.ref.Reference.reachabilityFence(which);
      }
   }

   @Override
   public void close() {
      this.running = false;
   }
}
