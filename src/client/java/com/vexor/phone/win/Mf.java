package com.vexor.phone.win;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.LongByReference;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;
import java.nio.file.Path;

/**
 * Media Foundation, der Videobaustein von Windows: schreibt H.264 mit dem Encoder der Grafikkarte in MP4-Dateien und liest sie
 * wieder. Alle Zeiten zaehlen in Schritten von 100 Nanosekunden. Jeder Faden, der etwas davon benutzt, ruft vorher {@link #enter}.
 */
public final class Mf {
   private static final Memory MAJOR = Com.guid("48eba18e-f8c9-4687-bf11-0a74c9f96a8f");
   private static final Memory SUB = Com.guid("f7e34c9a-42e8-4714-b74b-cb29d72c35e5");
   private static final Memory BITRATE = Com.guid("20332624-fb0d-4d9e-bd0d-cbf6786c102e");
   private static final Memory INTERLACE = Com.guid("e2724bb8-e676-4806-b4b2-a8d6efb44ccd");
   private static final Memory SIZE = Com.guid("1652c33d-d6b2-4012-b834-72030849a37d");
   private static final Memory RATE = Com.guid("c459a2e8-3d2c-4e44-b132-fee5156c7bb0");
   private static final Memory ASPECT = Com.guid("c6376a1e-8d0a-4027-be45-6d9a0ad39bb6");
   private static final Memory PROFILE = Com.guid("ad76a80b-2d5c-4e0b-b375-64e520137036");
   private static final Memory STRIDE = Com.guid("644b4e48-1e02-4516-b0eb-c01ca9d49ac6");
   private static final Memory INDEPENDENT = Com.guid("c9173739-5e56-461c-b713-46fb995cb95f");
   private static final Memory RANGE = Com.guid("c21b8ee5-b956-4071-8daf-325edf5cab11");
   private static final Memory MATRIX = Com.guid("3e23d450-2c75-4d25-a00e-b91670d12327");
   private static final Memory PRIMARIES = Com.guid("dbfbe4d7-0740-4ee0-8192-850ab0e21935");
   private static final Memory TRANSFER = Com.guid("5fb0fce9-be5c-4935-a811-ec838f8eed93");
   private static final Memory APERTURE = Com.guid("d7388766-18fe-48c6-a177-ee894867c8c4");
   private static final Memory CHANNELS = Com.guid("37e48bf5-645e-4c5b-89de-ada9e29b696a");
   private static final Memory SAMPLES = Com.guid("5faeeae7-0290-4c31-9e8a-c534f68d9dba");
   private static final Memory BITS = Com.guid("f2deb57f-40fa-4764-aa33-ed4f2d1ff669");
   private static final Memory BLOCK = Com.guid("322de230-9eeb-43bd-ab7a-ff412251541d");
   private static final Memory SPEED = Com.guid("1aab75c8-cfef-451c-ab95-ac034b8e1731");
   private static final Memory VIDEO = Com.guid("73646976-0000-0010-8000-00AA00389B71");
   private static final Memory AUDIO = Com.guid("73647561-0000-0010-8000-00AA00389B71");
   private static final Memory H264 = Com.guid("34363248-0000-0010-8000-00AA00389B71");
   private static final Memory NV12 = Com.guid("3231564E-0000-0010-8000-00AA00389B71");
   private static final Memory AAC = Com.guid("00001610-0000-0010-8000-00AA00389B71");
   private static final Memory PCM = Com.guid("00000001-0000-0010-8000-00AA00389B71");
   private static final Memory HARDWARE = Com.guid("a634a91c-822b-41b9-a494-4de4643612b0");
   private static final Memory GROUP = Com.guid("95f31b26-95a4-41aa-9303-246a7fc6eef1");
   private static final Memory LENGTH = Com.guid("6c990d33-bb8e-477a-8598-0d5d96fcd88a");
   private static final Memory NONE = Com.guid("00000000-0000-0000-0000-000000000000");
   private static final int FIRST_VIDEO = 0xFFFFFFFC;
   private static final int FIRST_AUDIO = 0xFFFFFFFD;
   private static final int SOURCE = 0xFFFFFFFF;

   private Mf() {
   }

   private interface Plat extends StdCallLibrary {
      Plat I = Native.load("mfplat", Plat.class);

      int MFStartup(int version, int flags);

      int MFShutdown();

      int MFCreateAttributes(PointerByReference out, int size);

      int MFCreateMediaType(PointerByReference out);

      int MFCreateSample(PointerByReference out);

      int MFCreateMemoryBuffer(int size, PointerByReference out);
   }

   private interface ReadWrite extends StdCallLibrary {
      ReadWrite I = Native.load("mfreadwrite", ReadWrite.class);

      int MFCreateSinkWriterFromURL(WString url, Pointer stream, Pointer attributes, PointerByReference out);

      int MFCreateSourceReaderFromURL(WString url, Pointer attributes, PointerByReference out);
   }

   public static void enter() {
      Com.enter(true);
      Com.check(Plat.I.MFStartup(0x00020070, 1), "MFStartup");
   }

   public static void leave() {
      Plat.I.MFShutdown();
      Com.leave();
   }

   private static Pointer attributes(int size) {
      PointerByReference out = new PointerByReference();
      Com.check(Plat.I.MFCreateAttributes(out, size), "MFCreateAttributes");
      return out.getValue();
   }

   private static Pointer type(Memory major, Memory sub) {
      PointerByReference out = new PointerByReference();
      Com.check(Plat.I.MFCreateMediaType(out), "MFCreateMediaType");
      Pointer t = out.getValue();
      set(t, MAJOR, major);
      set(t, SUB, sub);
      return t;
   }

   private static void set(Pointer attributes, Memory key, int value) {
      Com.must("SetUINT32", attributes, 21, key, value);
   }

   private static void set(Pointer attributes, Memory key, int high, int low) {
      Com.must("SetUINT64", attributes, 22, key, (long)high << 32 | low & 0xFFFFFFFFL);
   }

   private static void set(Pointer attributes, Memory key, Memory value) {
      Com.must("SetGUID", attributes, 24, key, value);
   }

   private static int number(Pointer attributes, Memory key, int otherwise) {
      IntByReference out = new IntByReference();
      return Com.call(attributes, 7, key, out) < 0 ? otherwise : out.getValue();
   }

   private static void colors(Pointer type) {
      set(type, MATRIX, 1);
      set(type, RANGE, 2);
      set(type, PRIMARIES, 2);
      set(type, TRANSFER, 5);
   }

   // ------------------------------------------------------------ Schreiben

   /** Eine MP4-Datei im Entstehen: Bilder als NV12, Ton als 16 Bit Stereo mit 48000 Werten je Sekunde. */
   public static final class Writer {
      private final Pointer writer;
      private final int video;
      private final int audio;

      public Writer(Path file, int width, int height, int rate, int bitrate, boolean sound, boolean hardware) {
         Pointer options = attributes(2);
         PointerByReference out = new PointerByReference();

         try {
            set(options, HARDWARE, hardware ? 1 : 0);
            Com.check(ReadWrite.I.MFCreateSinkWriterFromURL(new WString(file.toAbsolutePath().toString()), null, options, out), "Videodatei anlegen");
         } finally {
            Com.release(options);
         }

         this.writer = out.getValue();
         boolean done = false;

         try {
            this.video = this.video(width, height, rate, bitrate);
            this.audio = sound ? this.audio() : -1;
            Com.must("Aufnahme beginnen", this.writer, 5);
            done = true;
         } finally {
            if (!done) {
               Com.release(this.writer);
            }
         }
      }

      private int video(int width, int height, int rate, int bitrate) {
         Pointer to = type(VIDEO, H264);
         Pointer from = null;
         Pointer tuning = null;

         try {
            set(to, BITRATE, bitrate);
            set(to, INTERLACE, 2);
            set(to, SIZE, width, height);
            set(to, RATE, rate, 1);
            set(to, ASPECT, 1, 1);
            set(to, PROFILE, 100);
            colors(to);
            IntByReference index = new IntByReference();
            Com.must("Videospur anlegen", this.writer, 3, to, index);
            from = type(VIDEO, NV12);
            set(from, INTERLACE, 2);
            set(from, SIZE, width, height);
            set(from, RATE, rate, 1);
            set(from, ASPECT, 1, 1);
            set(from, STRIDE, width);
            set(from, INDEPENDENT, 1);
            colors(from);
            // Jede Sekunde ein ganzes Bild, damit man im Video schnell springen kann.
            tuning = attributes(1);
            set(tuning, GROUP, rate);
            if (Com.call(this.writer, 4, index.getValue(), from, tuning) < 0) {
               Com.must("Encoder einrichten", this.writer, 4, index.getValue(), from, null);
            }

            return index.getValue();
         } finally {
            Com.release(to);
            Com.release(from);
            Com.release(tuning);
         }
      }

      private int audio() {
         Pointer to = type(AUDIO, AAC);
         Pointer from = null;

         try {
            set(to, BITS, 16);
            set(to, SAMPLES, 48000);
            set(to, CHANNELS, 2);
            set(to, SPEED, 24000);
            IntByReference index = new IntByReference();
            Com.must("Tonspur anlegen", this.writer, 3, to, index);
            from = type(AUDIO, PCM);
            set(from, BITS, 16);
            set(from, SAMPLES, 48000);
            set(from, CHANNELS, 2);
            set(from, BLOCK, 4);
            set(from, SPEED, 192000);
            set(from, INDEPENDENT, 1);
            Com.must("Ton einrichten", this.writer, 4, index.getValue(), from, null);
            return index.getValue();
         } finally {
            Com.release(to);
            Com.release(from);
         }
      }

      public boolean sound() {
         return this.audio >= 0;
      }

      public void picture(Pointer nv12, int bytes, long time, long duration) {
         Pointer buffer = buffer(bytes);

         try {
            PointerByReference to = new PointerByReference();
            Com.must("Bild sperren", buffer, 3, to, null, null);
            copy(nv12, to.getValue(), bytes);
            Com.call(buffer, 4);
            Com.must("Bildgroesse", buffer, 6, bytes);
            this.write(this.video, buffer, time, duration);
         } finally {
            Com.release(buffer);
         }
      }

      public void sound(short[] pcm, long time, long duration) {
         Pointer buffer = buffer(pcm.length * 2);

         try {
            PointerByReference to = new PointerByReference();
            Com.must("Ton sperren", buffer, 3, to, null, null);
            to.getValue().write(0L, pcm, 0, pcm.length);
            Com.call(buffer, 4);
            Com.must("Tonlaenge", buffer, 6, pcm.length * 2);
            this.write(this.audio, buffer, time, duration);
         } finally {
            Com.release(buffer);
         }
      }

      private void write(int stream, Pointer buffer, long time, long duration) {
         PointerByReference out = new PointerByReference();
         Com.check(Plat.I.MFCreateSample(out), "MFCreateSample");
         Pointer sample = out.getValue();

         try {
            Com.must("AddBuffer", sample, 42, buffer);
            Com.must("SetSampleTime", sample, 36, time);
            Com.must("SetSampleDuration", sample, 38, duration);
            Com.must("In die Datei schreiben", this.writer, 6, stream, sample);
         } finally {
            Com.release(sample);
         }
      }

      /** Schreibt alles Wartende und macht die Datei abspielbar. */
      public void finish() {
         Com.must("Video abschliessen", this.writer, 11);
      }

      public void close() {
         Com.release(this.writer);
      }
   }

   private static Pointer buffer(int bytes) {
      PointerByReference out = new PointerByReference();
      Com.check(Plat.I.MFCreateMemoryBuffer(bytes, out), "MFCreateMemoryBuffer");
      return out.getValue();
   }

   static void copy(Pointer from, Pointer to, int bytes) {
      org.lwjgl.system.MemoryUtil.memCopy(Pointer.nativeValue(from), Pointer.nativeValue(to), bytes);
   }

   // ------------------------------------------------------------ Lesen

   /** Ein Stueck Bild oder Ton aus einer Datei. */
   public static final class Piece {
      public long time;
      /** Nichts mehr da. */
      public boolean end;
      private Pointer sample;
      private Pointer buffer;
      public Pointer data;
      public int bytes;

      public void close() {
         if (this.buffer != null) {
            Com.call(this.buffer, 4);
            Com.release(this.buffer);
            this.buffer = null;
         }

         Com.release(this.sample);
         this.sample = null;
         this.data = null;
      }
   }

   public static final class Reader {
      private final Pointer reader;
      public int width;
      public int height;
      /** Bytes je Zeile und Zeilen bis zu den Farbwerten; Windows rundet beides auf. */
      public int stride;
      public int rows;
      public long length;
      public final boolean sound;
      public int samples;
      public int channels;

      public Reader(Path file, boolean withSound) {
         PointerByReference out = new PointerByReference();
         Com.check(ReadWrite.I.MFCreateSourceReaderFromURL(new WString(file.toAbsolutePath().toString()), null, out), "Video oeffnen");
         this.reader = out.getValue();
         boolean done = false;

         try {
            Pointer want = type(VIDEO, NV12);

            try {
               Com.must("Video entpacken", this.reader, 7, FIRST_VIDEO, null, want);
            } finally {
               Com.release(want);
            }

            this.shape();
            this.sound = withSound && this.tone();
            if (!this.sound) {
               Com.call(this.reader, 4, FIRST_AUDIO, 0);
            }

            Memory value = new Memory(24L);
            value.clear();
            if (Com.call(this.reader, 12, SOURCE, LENGTH, value) >= 0) {
               this.length = value.getLong(8L);
            }

            done = true;
         } finally {
            if (!done) {
               Com.release(this.reader);
            }
         }
      }

      private boolean tone() {
         Pointer want = type(AUDIO, PCM);

         try {
            set(want, BITS, 16);
            if (Com.call(this.reader, 7, FIRST_AUDIO, null, want) < 0) {
               return false;
            }
         } finally {
            Com.release(want);
         }

         Pointer have = Com.get("Tonart", this.reader, 6, FIRST_AUDIO);

         try {
            this.samples = number(have, SAMPLES, 48000);
            this.channels = number(have, CHANNELS, 2);
            return this.channels == 1 || this.channels == 2;
         } finally {
            Com.release(have);
         }
      }

      private void shape() {
         Pointer have = Com.get("Bildart", this.reader, 6, FIRST_VIDEO);

         try {
            LongByReference size = new LongByReference();
            Com.must("Bildgroesse", have, 8, SIZE, size);
            int w = (int)(size.getValue() >>> 32);
            int h = (int)size.getValue();
            this.stride = Math.abs(number(have, STRIDE, w));
            this.rows = h;
            this.width = w;
            this.height = h;
            Memory area = new Memory(16L);
            IntByReference got = new IntByReference();
            if (Com.call(have, 15, APERTURE, area, 16, got) >= 0 && got.getValue() == 16) {
               this.width = Math.min(w, area.getInt(8L));
               this.height = Math.min(h, area.getInt(12L));
            }
         } finally {
            Com.release(have);
         }
      }

      public Piece picture() {
         return this.read(FIRST_VIDEO);
      }

      public Piece tones() {
         return this.read(FIRST_AUDIO);
      }

      private Piece read(int stream) {
         IntByReference index = new IntByReference();
         IntByReference flags = new IntByReference();
         LongByReference time = new LongByReference();
         PointerByReference out = new PointerByReference();

         while (true) {
            Com.must("Video lesen", this.reader, 9, stream, 0, index, flags, time, out);
            int f = flags.getValue();
            if (stream == FIRST_VIDEO && (f & 0x20) != 0) {
               this.shape();
            }

            Piece p = new Piece();
            p.time = time.getValue();
            p.sample = out.getValue();
            p.end = (f & 2) != 0;
            if (p.sample != null) {
               p.buffer = Com.get("Stueck zusammenfassen", p.sample, 41);
               PointerByReference data = new PointerByReference();
               IntByReference bytes = new IntByReference();
               Com.must("Stueck lesen", p.buffer, 3, data, null, bytes);
               p.data = data.getValue();
               p.bytes = bytes.getValue();
               return p;
            }

            if (p.end) {
               return p;
            }
         }
      }

      public void seek(long time) {
         Memory value = new Memory(24L);
         value.clear();
         value.setShort(0L, (short)20);
         value.setLong(8L, time);
         Com.must("Springen", this.reader, 8, NONE, value);
      }

      public void close() {
         Com.release(this.reader);
      }
   }
}
