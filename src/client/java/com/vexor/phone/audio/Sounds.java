package com.vexor.phone.audio;

import com.vexor.phone.Prefs;

/** Alle kurzen Klaenge des Handys. Berechnet wird ein Klang beim Einschalten im Hintergrund, danach liegt er bereit. */
public final class Sounds {
   public static final int TICK = 0;
   public static final int KEY = 1;
   public static final int OPEN = 2;
   public static final int CLOSE = 3;
   public static final int UNLOCK = 4;
   public static final int LOCK = 5;
   public static final int NOTE = 6;
   public static final int SENT = 7;
   public static final int RECEIVED = 8;
   public static final int SHUTTER = 9;
   public static final int RECORD = 10;
   public static final int RECORDED = 11;
   public static final int HANG_UP = 12;
   public static final int LIKE = 13;
   public static final int RING = 14;
   public static final int CALLING = 15;
   public static final int SHARD = 16;
   public static final int JUMP = 17;
   public static final int SLIDE = 18;
   public static final int LANE = 19;
   public static final int CRASH = 20;
   public static final int POWER = 21;
   public static final int FLAP = 22;
   public static final int POINT = 23;
   public static final int START = 24;
   public static final int RECORD_BEST = 25;
   /** Danach spricht man auf die Mailbox. */
   public static final int BEEP = 26;
   public static final int SPRING = 27;
   public static final int CUT = 28;
   public static final int SQUISH = 29;
   public static final int HOP = 30;
   public static final int THUD = 31;
   public static final int GLASS = 32;
   public static final int PIECE = 33;
   public static final int DEPLOY = 34;
   public static final int HORN = 35;
   public static final int DART = 36;
   private static final int COUNT = 37;
   private static final Speaker.Clip[] CLIPS = new Speaker.Clip[COUNT];

   private Sounds() {
   }

   /** Aus dem Hintergrund, einmal. */
   public static void load() {
      for (int i = 0; i < COUNT; i++) {
         CLIPS[i] = make(i);
      }
   }

   /** Bedienklang; schweigt, wenn die Toene abgeschaltet sind. */
   public static void play(int id) {
      if (Prefs.sounds) {
         effect(id, 1.0F, 1.0F);
      }
   }

   /** Klang eines Spiels oder der Kamera: haengt nur an der Lautstaerke. */
   public static void effect(int id, float gain, float pitch) {
      Speaker.Clip c = CLIPS[id];
      if (c != null) {
         Speaker.play(c, gain, pitch, false);
      }
   }

   /** Laeuft, bis jemand ihn anhaelt (Klingeln, Freizeichen). */
   public static Speaker.Voice loop(int id, float gain) {
      Speaker.Clip c = CLIPS[id];
      return c == null ? new Speaker.Voice() : Speaker.play(c, gain, 1.0F, true);
   }

   private static Speaker.Clip make(int id) {
      return switch (id) {
         case TICK -> new Synth(0.05F).noise(0.0F, 0.012F, 3200.0F, 1800.0F, 0.7F, 0.5F, 0.0005F, 0.004F).tone(0.0F, 0.03F, 1500.0F, 1100.0F, 0.16F, 0.0008F, 0.008F, 0).clip(0.2F);
         case KEY -> new Synth(0.04F).noise(0.0F, 0.01F, 2400.0F, 1500.0F, 0.8F, 0.4F, 0.0005F, 0.003F).tone(0.0F, 0.02F, 900.0F, 700.0F, 0.12F, 0.0008F, 0.006F, 0).clip(0.15F);
         case OPEN -> new Synth(0.24F).noise(0.0F, 0.2F, 500.0F, 2600.0F, 0.9F, 0.10F, 0.05F, 0.07F).tone(0.0F, 0.16F, 420.0F, 660.0F, 0.07F, 0.02F, 0.06F, 0).clip(0.28F);
         case CLOSE -> new Synth(0.24F).noise(0.0F, 0.2F, 2200.0F, 450.0F, 0.9F, 0.09F, 0.02F, 0.07F).tone(0.0F, 0.14F, 600.0F, 380.0F, 0.06F, 0.01F, 0.05F, 0).clip(0.26F);
         case UNLOCK -> new Synth(0.7F).noise(0.0F, 0.01F, 3000.0F, 2000.0F, 0.8F, 0.4F, 0.0005F, 0.003F).bell(0.01F, Synth.note(83), 0.12F, 0.09F).bell(0.075F, Synth.note(90), 0.10F, 0.12F).room(0.2F, 0.6F, false).clip(0.42F);
         case LOCK -> new Synth(0.16F).noise(0.0F, 0.02F, 1600.0F, 700.0F, 0.6F, 0.6F, 0.0005F, 0.006F).tone(0.0F, 0.09F, 260.0F, 150.0F, 0.3F, 0.001F, 0.02F, 0).clip(0.4F);
         case NOTE -> new Synth(1.6F).bell(0.0F, Synth.note(81), 0.17F, 0.16F).bell(0.11F, Synth.note(88), 0.16F, 0.18F).bell(0.22F, Synth.note(85), 0.13F, 0.30F).room(0.3F, 1.1F, false).clip(0.8F);
         case SENT -> new Synth(0.3F).noise(0.0F, 0.16F, 900.0F, 4200.0F, 0.8F, 0.10F, 0.03F, 0.05F).tone(0.03F, 0.12F, 700.0F, 1240.0F, 0.10F, 0.01F, 0.04F, 0).clip(0.45F);
         case RECEIVED -> new Synth(0.5F).bell(0.0F, Synth.note(86), 0.13F, 0.06F).bell(0.07F, Synth.note(79), 0.13F, 0.10F).room(0.2F, 0.5F, false).clip(0.6F);
         case SHUTTER -> new Synth(0.22F)
            .noise(0.0F, 0.02F, 5200.0F, 2600.0F, 0.5F, 0.9F, 0.0005F, 0.005F)
            .noise(0.055F, 0.05F, 3400.0F, 1300.0F, 0.6F, 0.7F, 0.001F, 0.011F)
            .tone(0.055F, 0.05F, 320.0F, 190.0F, 0.18F, 0.001F, 0.012F, 0)
            .clip(0.75F);
         case RECORD -> new Synth(0.32F).tone(0.0F, 0.08F, 880.0F, 880.0F, 0.2F, 0.004F, 0.06F, 0).tone(0.1F, 0.14F, 1174.7F, 1174.7F, 0.2F, 0.004F, 0.07F, 0).clip(0.5F);
         case RECORDED -> new Synth(0.32F).tone(0.0F, 0.08F, 1174.7F, 1174.7F, 0.2F, 0.004F, 0.06F, 0).tone(0.1F, 0.14F, 880.0F, 880.0F, 0.2F, 0.004F, 0.07F, 0).clip(0.5F);
         case HANG_UP -> new Synth(0.9F)
            .tone(0.0F, 0.16F, 466.2F, 466.2F, 0.16F, 0.006F, 0.0F, 0)
            .tone(0.24F, 0.16F, 392.0F, 392.0F, 0.16F, 0.006F, 0.0F, 0)
            .tone(0.48F, 0.26F, 311.1F, 311.1F, 0.16F, 0.006F, 0.14F, 0)
            .room(0.15F, 0.5F, false)
            .clip(0.6F);
         case LIKE -> new Synth(0.35F).tone(0.0F, 0.1F, 520.0F, 1040.0F, 0.18F, 0.004F, 0.05F, 0).bell(0.07F, Synth.note(93), 0.09F, 0.07F).clip(0.5F);
         case RING -> ring();
         case CALLING -> new Synth(4.0F).tone(0.0F, 0.42F, 440.0F, 440.0F, 0.10F, 0.03F, 0.0F, 0).tone(0.0F, 0.42F, 554.4F, 554.4F, 0.07F, 0.03F, 0.0F, 0).tone(0.6F, 0.42F, 440.0F, 440.0F, 0.10F, 0.03F, 0.0F, 0).tone(0.6F, 0.42F, 659.3F, 659.3F, 0.07F, 0.03F, 0.0F, 0).clip(0.55F);
         case SHARD -> new Synth(0.4F).bell(0.0F, Synth.note(88), 0.13F, 0.05F).bell(0.045F, Synth.note(95), 0.12F, 0.09F).clip(0.75F);
         case JUMP -> new Synth(0.32F).tone(0.0F, 0.22F, 280.0F, 720.0F, 0.18F, 0.008F, 0.10F, 1).noise(0.0F, 0.2F, 700.0F, 2400.0F, 0.9F, 0.10F, 0.03F, 0.07F).clip(0.6F);
         case SLIDE -> new Synth(0.4F).noise(0.0F, 0.36F, 2600.0F, 500.0F, 0.7F, 0.30F, 0.02F, 0.12F).clip(0.6F);
         case LANE -> new Synth(0.16F).noise(0.0F, 0.13F, 900.0F, 2600.0F, 0.8F, 0.18F, 0.02F, 0.035F).clip(0.45F);
         case CRASH -> new Synth(1.2F)
            .noise(0.0F, 0.9F, 2600.0F, 160.0F, 0.6F, 0.9F, 0.001F, 0.18F)
            .tone(0.0F, 0.6F, 190.0F, 38.0F, 0.7F, 0.001F, 0.18F, 0)
            .bell(0.0F, 340.0F, 0.12F, 0.12F)
            .room(0.3F, 1.0F, false)
            .clip(1.1F);
         case POWER -> new Synth(0.9F).bell(0.0F, Synth.note(76), 0.12F, 0.09F).bell(0.07F, Synth.note(80), 0.12F, 0.10F).bell(0.14F, Synth.note(83), 0.12F, 0.11F).bell(0.21F, Synth.note(88), 0.14F, 0.2F).room(0.3F, 0.9F, false).clip(0.85F);
         case FLAP -> new Synth(0.2F).noise(0.0F, 0.17F, 500.0F, 1500.0F, 0.7F, 0.42F, 0.02F, 0.045F).tone(0.0F, 0.1F, 240.0F, 380.0F, 0.10F, 0.01F, 0.04F, 0).clip(0.7F);
         case POINT -> new Synth(0.45F).bell(0.0F, Synth.note(84), 0.13F, 0.06F).bell(0.07F, Synth.note(91), 0.14F, 0.12F).clip(0.75F);
         case START -> new Synth(0.9F).tone(0.0F, 0.5F, 130.0F, 520.0F, 0.12F, 0.05F, 0.3F, 2).noise(0.0F, 0.5F, 300.0F, 3000.0F, 0.8F, 0.10F, 0.2F, 0.3F).bell(0.42F, Synth.note(88), 0.13F, 0.15F).room(0.25F, 0.8F, false).clip(0.8F);
         case SPRING -> new Synth(0.5F).tone(0.0F, 0.34F, 170.0F, 760.0F, 0.2F, 0.006F, 0.16F, 1).tone(0.02F, 0.3F, 260.0F, 1130.0F, 0.08F, 0.01F, 0.12F, 0).clip(0.7F);
         case CUT -> new Synth(0.22F).noise(0.0F, 0.17F, 2200.0F, 7600.0F, 0.6F, 0.34F, 0.012F, 0.045F).tone(0.01F, 0.1F, 1900.0F, 3100.0F, 0.05F, 0.004F, 0.03F, 0).clip(0.6F);
         case SQUISH -> new Synth(0.26F).noise(0.0F, 0.2F, 1500.0F, 380.0F, 0.45F, 0.5F, 0.002F, 0.05F).tone(0.0F, 0.12F, 300.0F, 120.0F, 0.22F, 0.002F, 0.04F, 0).clip(0.65F);
         case HOP -> new Synth(0.16F).tone(0.0F, 0.11F, 330.0F, 520.0F, 0.2F, 0.004F, 0.045F, 1).noise(0.0F, 0.04F, 1300.0F, 800.0F, 0.8F, 0.2F, 0.001F, 0.012F).clip(0.5F);
         case THUD -> new Synth(0.34F).tone(0.0F, 0.26F, 150.0F, 55.0F, 0.5F, 0.001F, 0.07F, 0).noise(0.0F, 0.1F, 900.0F, 300.0F, 0.6F, 0.4F, 0.001F, 0.025F).clip(0.75F);
         case GLASS -> new Synth(0.7F).noise(0.0F, 0.1F, 6500.0F, 4200.0F, 0.5F, 0.4F, 0.001F, 0.03F).bell(0.0F, 2300.0F, 0.09F, 0.07F).bell(0.05F, 3150.0F, 0.07F, 0.08F).bell(0.11F, 2760.0F, 0.05F, 0.1F).clip(0.6F);
         case PIECE -> new Synth(0.16F).tone(0.0F, 0.1F, 420.0F, 260.0F, 0.3F, 0.001F, 0.022F, 1).noise(0.0F, 0.03F, 2100.0F, 900.0F, 0.7F, 0.5F, 0.0005F, 0.008F).room(0.12F, 0.25F, false).clip(0.6F);
         case DEPLOY -> new Synth(0.5F).tone(0.0F, 0.2F, 190.0F, 80.0F, 0.35F, 0.002F, 0.06F, 0).bell(0.03F, Synth.note(74), 0.09F, 0.08F).bell(0.09F, Synth.note(81), 0.08F, 0.1F).clip(0.65F);
         case HORN -> new Synth(1.3F).tone(0.0F, 0.5F, Synth.note(57), Synth.note(57), 0.13F, 0.05F, 0.4F, 2).tone(0.42F, 0.8F, Synth.note(64), Synth.note(64), 0.15F, 0.05F, 0.45F, 2).tone(0.42F, 0.8F, Synth.note(52), Synth.note(52), 0.1F, 0.05F, 0.45F, 2).room(0.3F, 1.0F, false).clip(0.8F);
         case DART -> new Synth(0.14F).noise(0.0F, 0.1F, 3000.0F, 1100.0F, 0.6F, 0.3F, 0.002F, 0.025F).tone(0.0F, 0.06F, 900.0F, 500.0F, 0.1F, 0.001F, 0.02F, 0).clip(0.35F);
         case BEEP -> new Synth(0.3F).tone(0.0F, 0.26F, 1000.0F, 1000.0F, 0.2F, 0.008F, 0.0F, 0).clip(0.5F);
         default -> new Synth(1.8F)
            .bell(0.0F, Synth.note(76), 0.12F, 0.12F)
            .bell(0.12F, Synth.note(81), 0.12F, 0.12F)
            .bell(0.24F, Synth.note(85), 0.12F, 0.12F)
            .bell(0.36F, Synth.note(88), 0.15F, 0.35F)
            .bell(0.36F, Synth.note(93), 0.08F, 0.35F)
            .room(0.35F, 1.3F, false)
            .clip(0.8F);
      };
   }

   /** Klingelton: kurze eigene Glasmelodie ueber einem weichen Bass, laeuft nahtlos im Kreis. */
   private static Speaker.Clip ring() {
      Synth s = new Synth(4.8F);
      int[] tune = {76, 83, 81, 88, -1, 85, 83, 81, 78, 85, 83, 90, -1, 88, 85, -1};

      for (int i = 0; i < tune.length; i++) {
         if (tune[i] > 0) {
            s.bell(i * 0.15F, Synth.note(tune[i]), 0.16F, 0.13F);
         }
      }

      s.tone(0.0F, 1.1F, Synth.note(45), Synth.note(45), 0.13F, 0.02F, 0.5F, 1);
      s.tone(1.2F, 1.1F, Synth.note(42), Synth.note(42), 0.13F, 0.02F, 0.5F, 1);
      return s.room(0.35F, 1.2F, true).clip(0.95F);
   }
}
