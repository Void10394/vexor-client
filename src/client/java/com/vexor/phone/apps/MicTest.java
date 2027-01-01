package com.vexor.phone.apps;

import com.vexor.phone.audio.Mic;
import com.vexor.phone.audio.Voice;
import java.util.List;

/** Mikrofonprobe in den Einstellungen: hoert nur hin, solange sie eingeschaltet und zu sehen ist. */
final class MicTest {
   private volatile List<String> names = List.of();
   private volatile boolean looked;
   private volatile long wanted;
   private volatile String name = "";
   private volatile float level;
   private volatile boolean none;
   private volatile Thread thread;

   /** Sucht die angeschlossenen Mikrofone im Hintergrund. */
   void look() {
      this.looked = false;
      Thread.ofPlatform().daemon().name("Vexor-Phone-Mikrofone").start(() -> {
         this.names = Mic.names();
         this.looked = true;
      });
   }

   List<String> names() {
      return this.names;
   }

   boolean looked() {
      return this.looked;
   }

   boolean none() {
      return this.none;
   }

   /** Windows nennt sie zum Beispiel "OpenAL Soft on Mikrofon (USB Audio)". */
   static String pretty(String s) {
      return s.replaceFirst("^OpenAL Soft on ", "");
   }

   /** Wie laut es gerade ist, 0 bis 1. Muss in jedem Bild gerufen werden, sonst geht das Mikrofon wieder zu. */
   float level(String mic) {
      this.name = mic;
      this.wanted = System.nanoTime();
      if (this.thread == null) {
         Thread t = new Thread(this::run, "Vexor-Phone-Mikrofonprobe");
         t.setDaemon(true);
         this.thread = t;
         t.start();
      }

      return this.level;
   }

   private void run() {
      Mic mic = null;
      String open = null;

      try {
         while (System.nanoTime() - this.wanted < 400_000_000L) {
            String want = this.name;
            if (!want.equals(open)) {
               if (mic != null) {
                  mic.close();
               }

               mic = Mic.open(want, Voice.RATE);
               open = want;
               this.none = mic == null;
               this.wanted = System.nanoTime();
            }

            if (mic != null) {
               short[] in = mic.read(Voice.RATE / 10);
               if (in.length > 0) {
                  this.level = Math.max(this.level * 0.7F, Math.min(1.0F, Voice.loudness(in) * 5.0F));
               }
            }

            Thread.sleep(30L);
         }
      } catch (InterruptedException e) {
         // Das Spiel geht zu.
      } finally {
         if (mic != null) {
            mic.close();
         }

         this.level = 0.0F;
         this.thread = null;
      }
   }
}
