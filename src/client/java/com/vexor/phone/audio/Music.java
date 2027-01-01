package com.vexor.phone.audio;

import com.vexor.phone.Data;

/** Musik der Spiele. Ein Stueck wird beim ersten Mal im Hintergrund berechnet und laeuft dann nahtlos im Kreis. */
public final class Music {
   public static final int VOIDWAY = 0;
   public static final int SKYHOP = 1;
   public static final int UPSHAFT = 2;
   public static final int BREW = 3;
   public static final int NIGHT = 4;
   public static final int TOSS = 5;
   public static final int ARENA = 6;
   private static final Speaker.Clip[] CLIPS = new Speaker.Clip[7];
   private static final boolean[] MAKING = new boolean[7];
   private static Speaker.Voice voice;
   private static int playing = -1;
   private static float gain;

   private Music() {
   }

   /** Schon vorab berechnen, damit es beim Start gleich losgeht. */
   public static synchronized void prepare(int id) {
      if (CLIPS[id] != null || MAKING[id]) {
         return;
      }

      MAKING[id] = true;
      Thread t = new Thread(() -> {
         long from = System.nanoTime();
         Speaker.Clip clip = switch (id) {
            case VOIDWAY -> voidway();
            case UPSHAFT -> song(134.0F, new int[]{40, 43, 38, 45}, new int[][]{{64, 67, 71}, {62, 67, 71}, {62, 66, 69}, {60, 64, 69}}, new int[]{0, 2, 1, 2, 0, 1, 2, 1},
               new float[]{0, 76, 0.75F, 79, 1.5F, 83, 2.5F, 81, 4, 79, 5, 74, 6, 71, 7, 74, 8, 78, 9, 81, 9.5F, 78, 10.5F, 74, 12, 76, 13, 72, 14, 69, 15, 71}, 3, 1.0F, 0.055F);
            case BREW -> song(116.0F, new int[]{45, 41, 43, 40}, new int[][]{{69, 72, 76}, {65, 69, 72}, {67, 71, 74}, {64, 68, 71}}, new int[]{0, -1, 1, 2, -1, 1, 0, -1},
               new float[]{0, 81, 0.5F, 84, 1.5F, 83, 2, 81, 3, 76, 4, 77, 4.5F, 81, 5.5F, 79, 6, 77, 7, 72, 8, 74, 8.5F, 79, 9.5F, 77, 10, 74, 11, 71, 12, 76, 13, 80, 14, 83, 15, 80}, 0, 0.75F, 0.07F);
            case NIGHT -> song(82.0F, new int[]{38, 45, 41, 43}, new int[][]{{65, 69, 72}, {64, 69, 72}, {65, 69, 76}, {67, 70, 74}}, new int[]{0, 1, 2, 1, -1, 1, 2, 1},
               new float[]{0, 81, 1.5F, 77, 3, 76, 4, 74, 6, 72, 8, 77, 9.5F, 76, 11, 72, 12, 74, 14, 70}, 0, 0.0F, 0.07F);
            case TOSS -> song(108.0F, new int[]{36, 41, 43, 36}, new int[][]{{60, 64, 67}, {60, 65, 69}, {59, 62, 67}, {60, 64, 67}}, new int[]{-1, 0, -1, 1, -1, 2, -1, 1},
               new float[]{0, 72, 0.5F, 76, 1, 79, 2, 77, 2.5F, 76, 3, 74, 4, 77, 5, 81, 6, 79, 7, 77, 8, 74, 8.5F, 77, 9, 79, 10, 83, 11, 79, 12, 76, 13, 74, 14, 72}, 1, 0.8F, 0.09F);
            case ARENA -> song(112.0F, new int[]{38, 36, 34, 33}, new int[][]{{62, 65, 69}, {60, 64, 67}, {58, 62, 65}, {61, 64, 69}}, new int[]{0, 0, 1, 0, 2, 0, 1, 0},
               new float[]{0, 74, 0.5F, 77, 1, 81, 2.5F, 79, 3, 77, 4, 76, 4.5F, 72, 5, 76, 6.5F, 79, 8, 77, 8.5F, 74, 9, 70, 10.5F, 74, 12, 73, 13, 76, 14, 81}, 2, 1.25F, 0.07F);
            default -> skyhop();
         };
         Data.LOG.info("[Vexor] Handy: Musik {} in {} ms", id, (System.nanoTime() - from) / 1_000_000L);
         synchronized (Music.class) {
            CLIPS[id] = clip;
            MAKING[id] = false;
            if (playing == id && voice == null) {
               voice = Speaker.play(clip, gain, 1.0F, true);
            }
         }
      }, "Vexor-Phone-Musik");
      t.setDaemon(true);
      t.setPriority(Thread.MIN_PRIORITY);
      t.start();
   }

   public static synchronized void play(int id, float volume) {
      gain = volume;
      if (playing == id) {
         if (voice != null) {
            voice.volume(volume);
         }

         return;
      }

      stop();
      playing = id;
      if (CLIPS[id] == null) {
         prepare(id);
      } else {
         voice = Speaker.play(CLIPS[id], volume, 1.0F, true);
      }
   }

   public static synchronized void stop() {
      playing = -1;
      if (voice != null) {
         voice.stop();
         voice = null;
      }
   }

   /** 126 Schlaege je Minute, sechzehn Takte in d-Moll: treibender Bass, Glasfiguren und eine Melodie in der zweiten Haelfte. */
   private static Speaker.Clip voidway() {
      float beat = 60.0F / 126.0F;
      float bar = beat * 4.0F;
      Synth s = new Synth(bar * 16.0F);
      int[] root = {38, 34, 41, 36};
      int[][] chord = {{62, 65, 69, 74}, {58, 62, 65, 70}, {60, 65, 69, 72}, {60, 64, 67, 72}};
      int[] figure = {0, 2, 1, 3, 2, 1, 3, 2, 0, 1, 2, 3, 2, 3, 1, 2};
      float[][] tune = {
         {0.0F, 81, 1.5F}, {1.5F, 79, 0.5F}, {2.0F, 77, 1.0F}, {3.0F, 74, 1.0F}, {4.5F, 77, 0.5F}, {5.0F, 79, 1.0F}, {6.0F, 74, 1.75F},
         {8.0F, 77, 1.5F}, {9.5F, 76, 0.5F}, {10.0F, 77, 1.0F}, {11.0F, 81, 1.0F}, {12.0F, 79, 2.5F}, {15.0F, 76, 0.5F}, {15.5F, 72, 0.5F}
      };

      for (int b = 0; b < 16; b++) {
         float at = b * bar;
         int c = b / 2 % 4;
         boolean full = b >= 4;
         for (int i = 0; i < 8; i++) {
            int up = i == 3 || i == 6 ? 12 : 0;
            s.tone(at + i * beat * 0.5F, beat * 0.46F, Synth.note(root[c] + up), Synth.note(root[c] + up), 0.17F, 0.004F, 0.16F, 2);
         }

         for (int i = 0; i < 16; i++) {
            int n = chord[c][figure[i]] + (b % 2 == 1 && i > 11 ? 12 : 0);
            s.tone(at + i * beat * 0.25F, 0.34F, Synth.note(n), Synth.note(n), i % 4 == 0 ? 0.075F : 0.05F, 0.003F, 0.09F, 1);
         }

         if (b % 2 == 0) {
            for (int n : chord[c]) {
               s.tone(at, bar * 2.0F, Synth.note(n - 12), Synth.note(n - 12), 0.032F, 0.5F, 0.0F, 1);
            }
         }

         for (int i = 0; i < 4; i++) {
            if (full || i % 2 == 0) {
               s.kick(at + i * beat, 0.42F);
            }

            if (full) {
               s.noise(at + (i + 0.5F) * beat, 0.05F, 8200.0F, 7000.0F, 0.9F, 0.10F, 0.001F, 0.02F);
            }
         }

         if (full) {
            s.noise(at + beat, 0.16F, 1900.0F, 1500.0F, 0.9F, 0.20F, 0.001F, 0.05F).noise(at + 3.0F * beat, 0.16F, 1900.0F, 1500.0F, 0.9F, 0.20F, 0.001F, 0.05F);
         }
      }

      for (int part = 0; part < 2; part++) {
         for (float[] n : tune) {
            float at = bar * 8.0F + part * bar * 4.0F + n[0] * beat;
            float hz = Synth.note((int)n[1] - (part == 0 ? 0 : 0));
            s.tone(at, n[2] * beat + 0.1F, hz, hz, 0.095F, 0.012F, 0.55F, 3);
            s.tone(at, n[2] * beat + 0.1F, hz * 1.004F, hz * 1.004F, 0.05F, 0.02F, 0.5F, 1);
         }
      }

      return s.room(0.22F, 1.1F, true).clip(0.95F);
   }

   /**
    * Ein eigenes Stueck aus vier Akkorden, acht Takte ohne und acht mit Melodie.
    *
    * @param figure acht Achtel, welcher Ton des Akkords klingt; -1 = Pause
    * @param tune Schlag und Ton im Wechsel, ueber vier Takte
    * @param voice Klang der Melodie: 0 Glocke, sonst die Schwingungsform aus {@link Synth#tone}
    * @param drums Lautstaerke des Schlagzeugs
    */
   private static Speaker.Clip song(float bpm, int[] root, int[][] chord, int[] figure, float[] tune, int voice, float drums, float lead) {
      float beat = 60.0F / bpm;
      float bar = beat * 4.0F;
      Synth s = new Synth(bar * 16.0F);
      for (int b = 0; b < 16; b++) {
         float at = b * bar;
         int c = b % 4;
         s.tone(at, beat * 1.4F, Synth.note(root[c]), Synth.note(root[c]), 0.17F, 0.006F, 0.4F, 1);
         s.tone(at + beat * 1.5F, beat * 0.5F, Synth.note(root[c] + 12), Synth.note(root[c] + 12), 0.09F, 0.006F, 0.2F, 1);
         s.tone(at + beat * 2.0F, beat * 1.8F, Synth.note(root[c] + 7), Synth.note(root[c] + 7), 0.13F, 0.006F, 0.4F, 1);
         for (int n : chord[c]) {
            s.tone(at, bar, Synth.note(n - 12), Synth.note(n - 12), 0.026F, 0.25F, 0.0F, 1);
         }

         for (int i = 0; i < 8; i++) {
            if (figure[i] >= 0) {
               int n = chord[c][figure[i]] + (b % 4 == 3 && i > 5 ? 12 : 0);
               s.tone(at + i * beat * 0.5F, 0.4F, Synth.note(n), Synth.note(n), 0.06F, 0.004F, 0.14F, 1);
            }
         }

         if (drums > 0.0F) {
            s.kick(at, 0.34F * drums).kick(at + beat * 2.0F, 0.30F * drums);
            if (b % 2 == 1) {
               s.kick(at + beat * 2.5F, 0.22F * drums);
            }

            for (int i = 0; i < 4; i++) {
               s.noise(at + (i + 0.5F) * beat, 0.05F, 7800.0F, 6600.0F, 0.9F, 0.07F * drums, 0.001F, 0.02F);
            }

            s.noise(at + beat, 0.15F, 1800.0F, 1400.0F, 0.9F, 0.15F * drums, 0.001F, 0.045F).noise(at + beat * 3.0F, 0.15F, 1800.0F, 1400.0F, 0.9F, 0.15F * drums, 0.001F, 0.045F);
         }
      }

      for (int part = 2; part < 4; part++) {
         for (int i = 0; i < tune.length; i += 2) {
            float at = part * bar * 4.0F + tune[i] * beat;
            float hz = Synth.note((int)tune[i + 1]);
            if (voice == 0) {
               s.bell(at, hz, lead, 0.22F);
            } else {
               s.tone(at, beat, hz, hz, lead, 0.01F, 0.3F, voice);
               s.tone(at, beat, hz * 1.004F, hz * 1.004F, lead * 0.5F, 0.015F, 0.3F, 1);
            }
         }
      }

      return s.room(0.25F, 1.1F, true).clip(0.9F);
   }

   /** 92 Schlaege je Minute in G-Dur: leichte Glocken ueber weichen Akkorden. */
   private static Speaker.Clip skyhop() {
      float beat = 60.0F / 92.0F;
      float bar = beat * 4.0F;
      Synth s = new Synth(bar * 8.0F);
      int[] root = {43, 40, 36, 38};
      int[][] chord = {{67, 71, 74}, {64, 67, 71}, {64, 67, 72}, {66, 69, 74}};
      float[][] tune = {
         {0.0F, 83}, {1.0F, 86}, {1.5F, 88}, {2.5F, 86}, {3.5F, 81}, {4.0F, 83}, {5.5F, 79}, {6.0F, 78}, {7.0F, 74}, {8.0F, 76}, {9.0F, 79}, {9.5F, 81}, {10.5F, 79},
         {11.5F, 84}, {12.0F, 81}, {13.0F, 78}, {14.0F, 74}, {15.0F, 78}
      };

      for (int b = 0; b < 8; b++) {
         float at = b * bar;
         int c = b % 4;
         s.tone(at, bar * 0.9F, Synth.note(root[c]), Synth.note(root[c]), 0.15F, 0.02F, 0.9F, 1);
         s.tone(at + beat * 2.5F, beat * 1.2F, Synth.note(root[c] + 7), Synth.note(root[c] + 7), 0.10F, 0.02F, 0.5F, 1);

         for (int i = 0; i < 8; i++) {
            int n = chord[c][i % 3] - (i % 2 == 0 ? 0 : 12);
            s.tone(at + i * beat * 0.5F, 0.5F, Synth.note(n), Synth.note(n), 0.055F, 0.004F, 0.17F, 1);
         }

         s.noise(at + beat, 0.09F, 5200.0F, 4300.0F, 0.9F, 0.07F, 0.002F, 0.03F).noise(at + beat * 3.0F, 0.09F, 5200.0F, 4300.0F, 0.9F, 0.07F, 0.002F, 0.03F);
         s.kick(at, 0.22F).kick(at + beat * 2.0F, 0.18F);
      }

      for (int part = 0; part < 2; part++) {
         for (float[] n : tune) {
            s.bell(part * bar * 4.0F + n[0] * beat, Synth.note((int)n[1]), part == 0 ? 0.075F : 0.06F, 0.2F);
         }
      }

      return s.room(0.3F, 1.4F, true).clip(0.95F);
   }
}