package com.vexor.phone.audio;

import com.vexor.phone.Data;
import com.vexor.phone.Prefs;
import java.nio.ShortBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALCCapabilities;
import org.lwjgl.openal.EXTDisconnect;
import org.lwjgl.openal.EXTThreadLocalContext;
import org.lwjgl.system.MemoryUtil;

/**
 * Lautsprecher des Handys: eigenes OpenAL-Geraet auf eigenem Faden, voellig getrennt von der Klangausgabe des Spiels.
 * Oeffnet beim ersten Ton dasselbe Geraet wie das Spiel und schliesst es nach einer Minute Stille wieder. Wechselt das Spiel sein
 * Geraet, zum Beispiel weil mitten im Anruf ein Kopfhoerer eingesteckt wurde, geht es dort an derselben Stelle weiter.
 */
public final class Speaker {
   private static final LinkedBlockingQueue<Runnable> WORK = new LinkedBlockingQueue<>();
   private static final Runnable NOTHING = () -> {
   };
   private static final List<Voice> VOICES = new ArrayList<>();
   private static final List<Stream> STREAMS = new ArrayList<>();
   private static final int MOST_VOICES = 24;
   private static final int MOST_PARTS = 32;
   private static final long SECOND = 1_000_000_000L;
   private static volatile Thread thread;
   private static long device;
   private static long context;
   /** Zaehlt die geoeffneten Geraete: Klaenge, die in ein frueheres kopiert wurden, muessen noch einmal hinein. */
   private static int round;
   /** Meldet dieses Geraet, wenn es verschwindet? */
   private static boolean reports;
   /** Name des Geraets, das das Spiel gerade benutzt; null, solange es keines genannt hat. */
   private static volatile String wanted;
   private static String opened;
   /** Falsch, solange sich kein Ausgabegeraet oeffnen laesst. */
   private static volatile boolean works = true;
   private static volatile float master = 1.0F;

   private Speaker() {
   }

   /** Ein kurzer Klang, der einmal in die Tonausgabe kopiert wird und dann beliebig oft klingt. */
   static final class Clip {
      final short[] pcm;
      final int rate;
      final boolean stereo;
      private int buffer;
      private int owner;

      Clip(short[] pcm, int rate, boolean stereo) {
         this.pcm = pcm;
         this.rate = rate;
         this.stereo = stereo;
      }

      private int buffer() {
         if (this.owner != round) {
            this.buffer = copy(this.pcm, this.rate, this.stereo);
            this.owner = round;
         }

         return this.buffer;
      }
   }

   private static int copy(short[] pcm, int rate, boolean stereo) {
      int buffer = AL10.alGenBuffers();
      ShortBuffer data = MemoryUtil.memAllocShort(pcm.length);
      data.put(pcm).flip();
      AL10.alBufferData(buffer, stereo ? AL10.AL_FORMAT_STEREO16 : AL10.AL_FORMAT_MONO16, data, rate);
      MemoryUtil.memFree(data);
      return buffer;
   }

   /** Ein laufender Klang; {@link #stop} wirkt auch, bevor er begonnen hat. */
   public static final class Voice {
      private final Clip clip;
      private final float pitch;
      private final boolean loop;
      private int source;
      /** Ab diesem Abtastwert geht es auf einem neuen Geraet weiter. */
      private int at;
      private volatile boolean stopped;
      private volatile float gain;
      private float set;

      /** Einer, der nie klingt. */
      public Voice() {
         this(null, 0.0F, 1.0F, false);
      }

      private Voice(Clip clip, float gain, float pitch, boolean loop) {
         this.clip = clip;
         this.gain = gain;
         this.pitch = pitch;
         this.loop = loop;
      }

      public void stop() {
         this.stopped = true;
         wake();
      }

      public void volume(float gain) {
         this.gain = gain;
      }

      private void start() {
         this.source = AL10.alGenSources();
         AL10.alSourcei(this.source, AL10.AL_BUFFER, this.clip.buffer());
         AL10.alSourcei(this.source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
         AL10.alSourcei(this.source, AL10.AL_LOOPING, this.loop ? AL10.AL_TRUE : AL10.AL_FALSE);
         AL10.alSourcef(this.source, AL10.AL_PITCH, this.pitch);
         this.set = this.gain * master;
         AL10.alSourcef(this.source, AL10.AL_GAIN, this.set);
         if (this.at > 0) {
            AL10.alSourcei(this.source, AL11.AL_SAMPLE_OFFSET, this.at);
         }

         AL10.alSourcePlay(this.source);
      }

      /** @return falsch, wenn er zu Ende ist */
      private boolean pump() {
         if (this.source == 0) {
            if (this.stopped) {
               return false;
            }

            this.start();
            return true;
         }

         if (this.stopped || AL10.alGetSourcei(this.source, AL10.AL_SOURCE_STATE) == AL10.AL_STOPPED) {
            AL10.alSourceStop(this.source);
            AL10.alDeleteSources(this.source);
            return false;
         }

         float want = this.gain * master;
         if (Math.abs(this.set - want) > 0.004F) {
            this.set = want;
            AL10.alSourcef(this.source, AL10.AL_GAIN, want);
         }

         return true;
      }
   }

   static Voice play(Clip clip, float gain, float pitch, boolean loop) {
      Voice v = new Voice(clip, gain, pitch, loop);
      run(() -> {
         if (!v.stopped && VOICES.size() < MOST_VOICES) {
            VOICES.add(v);
         }
      });
      return v;
   }

   /** Fortlaufender Ton: Stimme im Anruf, Ton eines Videos, Sprachnachricht. */
   public static final class Stream {
      private record Part(int buffer, short[] pcm) {
      }

      private final int rate;
      private final int channels;
      /** Erst ab so viel Vorrat (in Abtastwerten) beginnt oder setzt er wieder ein. */
      private final int cushion;
      private final ArrayDeque<short[]> waiting = new ArrayDeque<>();
      private final ArrayDeque<Part> queued = new ArrayDeque<>();
      private volatile long written;
      private volatile long played;
      private volatile float gain = 1.0F;
      private volatile boolean paused;
      private volatile boolean closed;
      private boolean flush;
      /** Abtastwerte vor dem ersten Stueck, das OpenAL noch hat. */
      private long done;
      private int source;
      /** Seit wann etwas daliegt, das noch auf mehr Vorrat wartet. */
      private long since;

      private Stream(int rate, boolean stereo, int cushion) {
         this.rate = rate;
         this.channels = stereo ? 2 : 1;
         this.cushion = cushion;
      }

      public void write(short[] samples) {
         if (!this.closed && samples.length > 0) {
            synchronized (this) {
               this.written += samples.length / this.channels;
               this.waiting.add(samples);
            }

            wake();
         }
      }

      /** Noch nicht gespielt, in Sekunden. */
      public float ahead() {
         return Math.max(0L, this.written - this.played) / (float)this.rate;
      }

      /** Schon gespielt, in Sekunden; daran richtet sich das Bild eines Videos aus. */
      public double position() {
         return this.played / (double)this.rate;
      }

      public void volume(float gain) {
         this.gain = gain;
      }

      public void pause(boolean on) {
         this.paused = on;
         wake();
      }

      /** Verwirft alles Vorbereitete, zum Beispiel beim Springen; gezaehlt wird wieder von null an. */
      public void clear() {
         synchronized (this) {
            this.waiting.clear();
            this.written = 0L;
            this.played = 0L;
            this.flush = true;
         }

         wake();
      }

      public void close() {
         this.closed = true;
         wake();
      }

      private synchronized void pump() {
         if (this.source == 0) {
            this.source = AL10.alGenSources();
            AL10.alSourcei(this.source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
         }

         if (this.flush) {
            AL10.alSourceStop(this.source);
            this.recycle(this.queued.size());
            AL10.alSourceRewind(this.source);
            this.emptied();
         }

         this.recycle(AL10.alGetSourcei(this.source, AL10.AL_BUFFERS_PROCESSED));
         int fresh = 0;
         for (short[] next; this.queued.size() < MOST_PARTS && (next = this.waiting.poll()) != null; fresh++) {
            int buffer = copy(next, this.rate, this.channels == 2);
            AL10.alSourceQueueBuffers(this.source, buffer);
            this.queued.add(new Part(buffer, next));
         }

         AL10.alSourcef(this.source, AL10.AL_GAIN, this.gain * master);
         int state = AL10.alGetSourcei(this.source, AL10.AL_SOURCE_STATE);
         if (state == AL10.AL_STOPPED) {
            // Leergelaufen. Fuer OpenAL gilt jetzt auch als gespielt, was gerade erst dazukam; das Zurueckspulen nimmt das zurueck.
            this.recycle(this.queued.size() - fresh);
            AL10.alSourceRewind(this.source);
            state = AL10.AL_INITIAL;
         }

         long now = System.nanoTime();
         if (this.paused) {
            this.since = 0L;
            if (state == AL10.AL_PLAYING) {
               AL10.alSourcePause(this.source);
            }
         } else if (state == AL10.AL_PLAYING || this.queued.isEmpty()) {
            this.since = 0L;
         } else {
            this.since = this.since == 0L ? now : this.since;
            // Kommt lange nichts mehr nach, klingt auch ein kurzer Rest.
            if (state == AL10.AL_PAUSED || this.written - this.done >= this.cushion || now - this.since > 2L * SECOND * this.cushion / this.rate) {
               AL10.alSourcePlay(this.source);
            }
         }

         int offset = state == AL10.AL_INITIAL ? 0 : AL10.alGetSourcei(this.source, AL11.AL_SAMPLE_OFFSET);
         this.played = Math.max(this.played, this.done + offset);
      }

      /** Nimmt die ersten {@code n} Stuecke zurueck; sie sind gespielt. */
      private void recycle(int n) {
         for (int i = 0; i < n && !this.queued.isEmpty(); i++) {
            AL10.alSourceUnqueueBuffers(this.source);
            Part p = this.queued.poll();
            AL10.alDeleteBuffers(p.buffer);
            this.done += p.pcm.length / this.channels;
         }
      }

      private void emptied() {
         this.flush = false;
         this.done = 0L;
         this.since = 0L;
      }

      /** Das Geraet ist weg: was dort noch nicht zu hoeren war, kommt auf dem naechsten dran. */
      private synchronized void leave() {
         this.source = 0;
         if (this.flush) {
            this.queued.clear();
            this.emptied();
            return;
         }

         int heard = (int)(this.played - this.done) * this.channels;
         ArrayDeque<short[]> rest = new ArrayDeque<>();
         for (Part p : this.queued) {
            int skip = Math.min(heard, p.pcm.length);
            heard -= skip;
            if (skip < p.pcm.length) {
               rest.add(skip == 0 ? p.pcm : Arrays.copyOfRange(p.pcm, skip, p.pcm.length));
            }
         }

         this.queued.clear();
         while (!rest.isEmpty()) {
            this.waiting.addFirst(rest.pollLast());
         }

         this.done = this.played;
         this.since = 0L;
      }

      /** Ohne Ausgabegeraet vergeht die Zeit trotzdem: ein Video laeuft stumm weiter. */
      private synchronized void pass(long nanos) {
         if (this.flush) {
            this.emptied();
         }

         if (this.paused) {
            return;
         }

         long n = Math.min(this.written - this.played, nanos * this.rate / SECOND);
         this.played += n;
         this.done = this.played;
         int left = (int)n * this.channels;
         while (left > 0 && !this.waiting.isEmpty()) {
            short[] first = this.waiting.poll();
            if (first.length > left) {
               this.waiting.addFirst(Arrays.copyOfRange(first, left, first.length));
            }

            left -= first.length;
         }
      }

      private void free() {
         if (this.source != 0) {
            AL10.alSourceStop(this.source);
            this.recycle(this.queued.size());
            AL10.alDeleteSources(this.source);
            this.source = 0;
         }
      }
   }

   /** @param cushion Vorrat in Sekunden, bevor es losgeht (gleicht Ruckler der Leitung aus) */
   public static Stream stream(int rate, boolean stereo, float cushion) {
      Stream s = new Stream(rate, stereo, Math.round(cushion * rate));
      run(() -> STREAMS.add(s));
      return s;
   }

   // ------------------------------------------------------------ Vom Spiel

   /** So laut ist das Handy gerade, 0 bis 1; Webseiten richten sich danach. */
   public static float loudness() {
      return master;
   }

   /** Laesst sich etwas hoeren? Falsch, wenn sich an diesem PC gerade kein Ausgabegeraet oeffnen laesst. */
   public static boolean works() {
      return works;
   }

   /** Vom Spielfaden: Lautstaerke des Handys mal Gesamtlautstaerke von Minecraft. */
   public static void follow() {
      Minecraft mc = Minecraft.getInstance();
      master = Prefs.volume * mc.options.getSoundSourceVolume(SoundSource.MASTER);
   }

   /** Das Spiel hat seine Tonausgabe (neu) geoeffnet. @param name das Geraet; leer oder "(None)", wenn es keines gibt */
   public static void device(String name) {
      wanted = name == null || name.equals("(None)") ? "" : name;
      wake();
   }

   // ------------------------------------------------------------ Faden

   private static void wake() {
      if (thread != null) {
         WORK.offer(NOTHING);
      }
   }

   private static synchronized void run(Runnable work) {
      WORK.offer(work);
      if (thread == null) {
         thread = new Thread(Speaker::loop, "Vexor-Phone-Ton");
         thread.setDaemon(true);
         thread.start();
      }
   }

   private static void loop() {
      long busy = System.nanoTime();
      long last = busy;
      long tried = 0L;
      long told = 0L;

      while (true) {
         try {
            boolean idle = VOICES.isEmpty() && STREAMS.isEmpty();
            Runnable next = WORK.poll(idle ? 1000L : context == 0L ? 100L : STREAMS.isEmpty() ? 25L : 8L, TimeUnit.MILLISECONDS);

            while (next != null) {
               next.run();
               next = WORK.poll();
            }

            long now = System.nanoTime();
            long passed = Math.min(now - last, SECOND / 5L);
            last = now;
            if (context != 0L && stale()) {
               leave();
            }

            if (VOICES.isEmpty() && STREAMS.isEmpty()) {
               if (now - busy > 60L * SECOND) {
                  shut();
               }

               continue;
            }

            busy = now;
            if (context == 0L && (works || now - tried > 3L * SECOND)) {
               tried = now;
               open();
            }

            if (context != 0L) {
               pump();
            } else {
               pass(passed);
            }
         } catch (Throwable e) {
            long now = System.nanoTime();
            if (told == 0L || now - told > 30L * SECOND) {
               told = now;
               Data.LOG.warn("[Vexor] Handy: Tonausgabe gestoert: {}", e.toString());
            }
         }
      }
   }

   private static void pump() {
      VOICES.removeIf(v -> !v.pump());
      for (Iterator<Stream> it = STREAMS.iterator(); it.hasNext(); ) {
         Stream s = it.next();
         if (s.closed) {
            s.free();
            it.remove();
         } else {
            s.pump();
         }
      }

      AL10.alGetError();
   }

   /** Kein Geraet: kurze Klaenge fallen aus, Dauerklaenge warten, Videos laufen stumm. */
   private static void pass(long nanos) {
      VOICES.removeIf(v -> v.stopped || !v.loop);
      STREAMS.removeIf(s -> s.closed);
      for (Stream s : STREAMS) {
         s.pass(nanos);
      }
   }

   /** Hat das Spiel inzwischen ein anderes Geraet, oder ist das offene verschwunden? */
   private static boolean stale() {
      String want = wanted;
      return want != null && !want.equals(opened) || reports && ALC10.alcGetInteger(device, EXTDisconnect.ALC_CONNECTED) == 0;
   }

   private static void leave() {
      for (Voice v : VOICES) {
         if (v.source != 0) {
            v.at = AL10.alGetSourcei(v.source, AL11.AL_SAMPLE_OFFSET);
            v.source = 0;
         }
      }

      VOICES.removeIf(v -> !v.loop);
      STREAMS.forEach(Stream::leave);
      shut();
   }

   private static void open() {
      opened = wanted;
      String name = opened != null ? opened : Minecraft.getInstance().options.soundDevice().get();

      try {
         device = name == null || name.isEmpty() ? 0L : ALC10.alcOpenDevice(name);
         if (device == 0L) {
            device = ALC10.alcOpenDevice((CharSequence)null);
         }

         if (device == 0L) {
            throw new IllegalStateException("kein Ausgabegeraet");
         }

         ALCCapabilities caps = ALC.createCapabilities(device);
         if (!caps.ALC_EXT_thread_local_context) {
            throw new IllegalStateException("OpenAL ohne eigenen Kontext je Faden");
         }

         context = ALC10.alcCreateContext(device, (int[])null);
         // Nur fuer diesen Faden: der Kontext des Spiels bleibt, wie er ist.
         if (context == 0L || !EXTThreadLocalContext.alcSetThreadContext(context)) {
            throw new IllegalStateException("kein OpenAL-Kontext");
         }

         AL.createCapabilities(caps);
         reports = caps.ALC_EXT_disconnect;
         round++;
         Data.LOG.info("[Vexor] Handy: Ton ueber {}", name == null || name.isEmpty() ? "das in Windows eingestellte Geraet" : name);
         if (!works) {
            works = true;
            Data.LOG.info("[Vexor] Handy: Tonausgabe wieder da");
         }
      } catch (RuntimeException | LinkageError e) {
         shut();
         if (works) {
            works = false;
            Data.LOG.warn("[Vexor] Handy: keine Tonausgabe: {}", e.toString());
         }
      }
   }

   private static void shut() {
      if (context != 0L) {
         EXTThreadLocalContext.alcSetThreadContext(0L);
         AL.setCurrentThread(null);
         ALC10.alcDestroyContext(context);
         context = 0L;
      }

      if (device != 0L) {
         ALC10.alcCloseDevice(device);
         device = 0L;
      }
   }
}
