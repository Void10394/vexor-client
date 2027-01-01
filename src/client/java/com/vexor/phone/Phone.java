package com.vexor.phone;

import com.vexor.compat.Compat;
import com.vexor.compat.Diag;
import com.vexor.phone.apps.SetupApp;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.audio.Speaker;
import com.vexor.phone.cam.Lens;
import com.vexor.phone.cam.Recorder;
import com.vexor.phone.gfx.Gpu;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.net.Call;
import com.vexor.phone.net.Cloud;
import com.vexor.phone.net.Remote;
import com.vexor.phone.ui.Os;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.web.Engine;
import com.vexor.phone.web.Pane;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;

/**
 * Das Handy als Ganzes: immer dabei, egal in welcher Welt oder auf welchem Server.
 *
 * Drei Zustaende: in der Tasche, in der Hand (man spielt normal weiter) und vor dem Gesicht (Maus und Tasten gehoeren dem Handy).
 * Es schickt nichts an den Minecraft-Server und greift nicht in Bewegung, Kampf oder Sicht ein.
 */
public final class Phone {
   public enum Mode {
      AWAY, HOLD, OPEN
   }

   public static final Os os = new Os();
   private static final PhoneView VIEW = new PhoneView(os);
   private static final Set<String> GERMAN = Set.of("bar", "fra_de", "ksh", "nds_de", "sxu", "swg");
   private static Mode mode = Mode.AWAY;
   private static KeyMapping keyOpen;
   private static KeyMapping keyHold;
   private static KeyMapping keyNext;
   private static KeyMapping keyPrevious;
   private static boolean ready;
   private static boolean broken;
   private static boolean warmed;
   private static long lastFrame;
   private static long lastSecond;
   private static boolean usedBefore;
   private static long awaySince;
   private static boolean rested = true;
   /** Das Handy ist vor dem Gesicht, aber die Maus dreht den Blick statt den Finger: so zielt man mit der Kamera. */
   private static boolean aiming;
   /** War Umschalt gehalten, als die Handytaste herunterging? Bis zum naechsten Takt kann es schon losgelassen sein. */
   private static Boolean shifted;
   /** Die Taste, die gerade ankommt, ist nur die Wiederholung einer gehaltenen. */
   private static boolean again;

   private Phone() {
   }

   static void start(KeyMapping open, KeyMapping hold, KeyMapping next, KeyMapping previous) {
      keyOpen = open;
      keyHold = hold;
      keyNext = next;
      keyPrevious = previous;
      os.how = Phone::howToUnlock;
      Data.load();
      Prefs.apply();
      language();
      Battery.load();
      PhoneApps.register(os);
      os.online = Cloud::online;
      Engine.log = e -> Data.LOG.warn("[Vexor] Handy: Browser: {}", e.toString());
      Cloud.start();
      Thread t = new Thread(() -> {
         try {
            Type.load();
            Sounds.load();
            Remote.freshen();
         } catch (Throwable e) {
            Data.LOG.error("[Vexor] Handy: Vorbereitung fehlgeschlagen", e);
         }

         ready = true;
      }, "Vexor-Phone-Start");
      t.setDaemon(true);
      t.setPriority(Thread.MIN_PRIORITY);
      t.start();
   }

   /** Die Sprache von Minecraft: Deutsch mit all seinen Mundarten, sonst Englisch. Beim Einrichten und in den Einstellungen festlegbar. */
   public static void language() {
      String want = Data.text(Data.section(Data.here, "settings"), "language", "auto");
      if (!want.equals("auto")) {
         Tx.german = want.equals("de");
         return;
      }

      var options = Minecraft.getInstance().options;
      String game = options == null || options.languageCode == null ? "" : options.languageCode;
      Tx.german = game.startsWith("de_") || GERMAN.contains(game);
   }

   /** Legt die Sprache fest: "de", "en" oder "auto". */
   public static void language(String choice) {
      Data.putHere("settings", "language", choice);
      language();
   }

   // ------------------------------------------------------------ Zustand

   public static Mode mode() {
      return mode;
   }

   public static boolean open() {
      return mode == Mode.OPEN;
   }

   /** Laeuft es ueberhaupt? Nach einem Fehler bleibt es aus. */
   public static boolean works() {
      return ready && !broken;
   }

   /** Auf welcher Seite die Hand mit dem Handy ist. */
   static boolean rightHand() {
      return Prefs.rightSide != PhoneView.leftHanded();
   }

   /** Holt das Handy vor das Gesicht. */
   public static void show() {
      Minecraft mc = Minecraft.getInstance();
      if (broken || !ready || mode == Mode.OPEN || mc.player == null) {
         return;
      }

      boolean direct = mode == Mode.AWAY && os.banner() != null;
      leaveBag();
      mode = Mode.OPEN;
      language();
      if (!(Compat.screen(mc) instanceof PhoneScreen)) {
         Compat.setScreen(mc, new PhoneScreen());
      }

      Cloud.hurry();
      if (direct) {
         // Gerade kam eine Mitteilung: das Handy geht gleich an der richtigen Stelle auf.
         os.followBanner();
      } else if (!Prefs.setUp && !os.settingUp() && !Call.busy()) {
         SetupApp.first();
      }
   }

   /** Behaelt es in der Hand, das Spiel laeuft normal weiter. */
   public static void hold() {
      if (broken || !ready || Minecraft.getInstance().player == null) {
         return;
      }

      leaveBag();
      mode = Mode.HOLD;
      aiming = false;
      os.letGo();
      closeScreen();
      hint();
   }

   /** Die ersten Male steht auf dem Handy, mit welchen Tasten man es in der Hand weiterblaettert. */
   private static void hint() {
      int told = (int)Data.number(Data.section(Data.here, "settings"), "pageHints", 0L);
      if (told < 4 && !os.locked() && !os.settingUp() && os.current() != null && os.current().feed() && !pageKeys().isEmpty()) {
         Data.putHere("settings", "pageHints", told + 1);
         os.ui.toast(Tx.t("Next: ", "Weiter: ") + name(keyNext) + Tx.t(" · Back: ", " · Zurück: ") + name(keyPrevious));
      }
   }

   public static void putAway() {
      if (mode == Mode.AWAY) {
         return;
      }

      mode = Mode.AWAY;
      aiming = false;
      awaySince = System.nanoTime();
      os.letGo();
      Sounds.play(Sounds.CLOSE);
      closeScreen();
   }

   // ------------------------------------------------------------ Umsehen mit der Kamera

   public static boolean aiming() {
      return aiming;
   }

   /** Gibt die Maus dem Spiel: man sieht sich um und kann gehen, das Handy bleibt vor dem Gesicht. */
   public static void aim() {
      if (mode == Mode.OPEN && !aiming && os.current() != null) {
         aiming = true;
         os.letGo();
         closeScreen();
      }
   }

   /** Zurueck zum Finger. */
   public static void touch() {
      if (aiming) {
         aiming = false;
         Compat.setScreen(Minecraft.getInstance(), new PhoneScreen());
      }
   }

   /** @return true, wenn die Maustaste dem Handy gehoert */
   public static boolean mouse(int button, boolean down) {
      if (!aiming || Compat.screen(Minecraft.getInstance()) != null) {
         return false;
      }

      if (down && button == 3) {
         touch();
      } else if (down && os.current() != null) {
         os.current().click(button);
      }

      return true;
   }

   public static boolean wheel(float steps) {
      if (!aiming || Compat.screen(Minecraft.getInstance()) != null) {
         return false;
      }

      os.wheel(steps);
      return true;
   }

   /** Escape oder ein Fensterwechsel beim Umsehen fuehrt zum Finger zurueck, nicht ins Pausenmenue. */
   public static boolean pause() {
      boolean was = aiming;
      touch();
      return was;
   }

   private static void followAim(Minecraft mc) {
      if (!aiming) {
         return;
      }

      if (mode != Mode.OPEN) {
         aiming = false;
      } else if (Compat.screen(mc) instanceof PhoneScreen) {
         aiming = false;
      } else if (Compat.screen(mc) != null) {
         // Inventar, Chat, Tod: das Handy geht zur Seite.
         hold();
      } else if (!Lens.on()) {
         touch();
      }
   }

   private static void leaveBag() {
      if (mode != Mode.AWAY) {
         return;
      }

      lock();
      Sounds.play(Sounds.OPEN);
   }

   /** Aus der Tasche kommt es gesperrt; ein Klick oder ein Wisch genuegt. Waehrend eines Anrufs bleibt es offen, da zaehlt jede Sekunde. */
   private static void lock() {
      long after = switch ((int)Data.number(Data.section(Data.here, "settings"), "lockAfter", 0L)) {
         case 1 -> 120_000_000_000L;
         case 2 -> Long.MAX_VALUE;
         default -> 0L;
      };
      if (!usedBefore || !Call.busy() && System.nanoTime() - awaySince > after) {
         os.lock();
      }

      usedBefore = true;
   }

   private static String howToUnlock() {
      if (mode != Mode.HOLD) {
         return Tx.t("Click or swipe up to open", "Klicken oder hochwischen");
      }

      String key = keyNext.isUnbound() ? keyName(false) : name(keyNext);
      return Tx.t(key + " to unlock", key + " zum Entsperren");
   }

   private static void closeScreen() {
      Minecraft mc = Minecraft.getInstance();
      if (Compat.screen(mc) instanceof PhoneScreen) {
         Compat.setScreen(mc, null);
      }
   }

   /** Das Spiel hat den Bildschirm des Handys geschlossen oder ersetzt (Tod, Truhe, Verbindung weg). */
   static void screenGone() {
      if (mode == Mode.OPEN && !aiming) {
         mode = Mode.AWAY;
         awaySince = System.nanoTime();
         os.letGo();
      }
   }

   public static void rumble(float strength) {
      VIEW.rumble(strength);
   }

   public static PhoneView view() {
      return VIEW;
   }

   /** Beschriftung der Taste, wie sie auf der Tastatur des Spielers steht. */
   public static String keyName(boolean hold) {
      if (!hold) {
         return keyOpen.getTranslatedKeyMessage().getString();
      }

      return keyHold.isUnbound() ? Tx.t("Shift", "Umschalt") + " + " + keyName(false) : keyHold.getTranslatedKeyMessage().getString();
   }

   private static String name(KeyMapping key) {
      return key.getTranslatedKeyMessage().getString();
   }

   /** Die beiden Tasten zum Blaettern oder leer, wenn der Spieler eine davon freigemacht hat. */
   public static String pageKeys() {
      return keyNext.isUnbound() || keyPrevious.isUnbound() ? "" : name(keyPrevious) + " / " + name(keyNext);
   }

   /** 1 = weiter, -1 = zurueck, 0 = eine andere Taste. */
   static int page(KeyEvent event) {
      return keyNext.matches(event) ? 1 : keyPrevious.matches(event) ? -1 : 0;
   }

   public static String version() {
      return FabricLoader.getInstance().getModContainer("fpsextra").map(m -> m.getMetadata().getVersion().getFriendlyString()).map(v -> v.substring(v.lastIndexOf('-') + 1)).orElse("");
   }

   static KeyMapping keyOpen() {
      return keyOpen;
   }

   static KeyMapping keyHold() {
      return keyHold;
   }

   /** Jede Taste kommt hier vorbei, bevor das Spiel sie sieht. Liefert true, wenn sie nichts ausloesen soll. */
   public static boolean key(int action, KeyEvent event) {
      again = action == -1;
      if (action == 0 || !works()) {
         return false;
      }

      int way = page(event);
      if (way != 0 && mode == Mode.HOLD && Compat.screen(Minecraft.getInstance()) == null) {
         // Solange das Handy in der Hand ist, gehoeren diese beiden Tasten ihm; danach wieder allen anderen.
         os.page(way, again);
         return true;
      }

      if (!keyOpen.matches(event) && !keyHold.matches(event)) {
         return false;
      }

      if (!again) {
         shifted = event.hasShiftDown();
         return false;
      }

      // Wer die Handytaste gedrueckt haelt, meint einmal: sonst ginge das Handy im Takt der Wiederholungen auf und zu.
      Screen screen = Compat.screen(Minecraft.getInstance());
      return screen == null || screen instanceof PhoneScreen && !os.ui.writing();
   }

   static boolean again() {
      return again;
   }

   // ------------------------------------------------------------ Takt

   static void tick(Minecraft mc) {
      if (broken) {
         return;
      }

      while (keyOpen.consumeClick()) {
         boolean shift = shifted == null ? mc.hasShiftDown() : shifted;
         shifted = null;
         if (mode == Mode.OPEN) {
            putAway();
         } else if (shift && keyHold.isUnbound()) {
            if (mode == Mode.HOLD) {
               putAway();
            } else {
               hold();
            }
         } else {
            show();
         }
      }

      while (keyHold.consumeClick()) {
         if (mode == Mode.HOLD) {
            putAway();
         } else {
            hold();
         }
      }

      // Hier kommen sie nur an, wenn jemand sie auf eine Maustaste gelegt hat.
      while (keyNext.consumeClick()) {
         turnPage(1);
      }

      while (keyPrevious.consumeClick()) {
         turnPage(-1);
      }

      LocalPlayer p = mc.player;
      if (p == null && mode != Mode.AWAY) {
         putAway();
      }

      if (p != null) {
         Updates.tick();
      }

      followAim(mc);

      Speaker.follow();
      try {
         Cloud.tick();
         Call.tick();
      com.vexor.phone.net.Duel.tick();
         os.tick();
      } catch (Throwable e) {
         fail(e, "Takt");
      }

      Pane.tick();
      long now = System.nanoTime();
      if (now - lastSecond > 1_000_000_000L) {
         lastSecond = now;
         Battery.second(mode == Mode.OPEN, mode != Mode.AWAY);
         if (mc.level != null) {
            Me.count();
         }

         if (mode == Mode.AWAY) {
            os.pass(1.0F);
         }

         Pictures.background(() -> Data.flush(false));
      }
   }

   private static void turnPage(int way) {
      if (mode == Mode.HOLD && works()) {
         os.page(way, false);
      }
   }

   static void stop() {
      Recorder.stop();
      Cloud.stop();
      Data.flush(true);
      Pane.shut();
      Recorder.finish();
   }

   // ------------------------------------------------------------ Bild

   /** Vor jedem Bild des Spiels: hier entsteht das Bild der Handykamera. */
   public static void beforeWorld() {
      if (works()) {
         try {
            Call.frame();
            Pane.look();
            Lens.before(Minecraft.getInstance());
         } catch (Throwable e) {
            fail(e, "Objektiv");
         }
      }
   }

   /** Welt und Hand sind fertig, die Anzeigen des Spiels kommen noch: hier liegt das Handy in der Hand. */
   public static void beforeGui() {
      if (!works()) {
         return;
      }

      try {
         Lens.expose(Compat.getMainRenderTarget(Minecraft.getInstance()));
      } catch (Throwable e) {
         fail(e, "Objektiv");
      }

      if (mode != Mode.OPEN && !Lens.big()) {
         draw();
      }
   }

   /** Alles ist gezeichnet: das Handy vor dem Gesicht liegt ueber allem. */
   public static void beforeBlit() {
      if (mode == Mode.OPEN) {
         draw();
      }

      if (works()) {
         try {
            Lens.follow(Minecraft.getInstance());
            Recorder.follow();
            PhoneHud.frame(os);
         } catch (Throwable e) {
            fail(e, "Hinweis");
         }
      }
   }

   private static void draw() {
      if (broken || !ready) {
         return;
      }

      long now = System.nanoTime();
      float dt = Math.min(0.1F, (now - lastFrame) / 1.0E9F);
      lastFrame = now;
      try {
         if (!warmed) {
            warmed = true;
            Gpu.warm();
         }

         if (!VIEW.visible()) {
            if (!rested && now - awaySince > 20_000_000_000L) {
               rested = true;
               VIEW.rest();
            }

            return;
         }

         rested = false;
         VIEW.frame(dt);
      } catch (Throwable e) {
         fail(e, "Bild");
      }
   }

   /** Ein Fehler schaltet das Handy ab, nicht das Spiel. */
   private static void fail(Throwable e, String where) {
      broken = true;
      Data.LOG.error("[Vexor] Handy abgeschaltet, Fehler im {}", where, e);
      Diag.report(e, "Phone " + where);
      mode = Mode.AWAY;
      aiming = false;
      Recorder.stop();
      Lens.shut();
      Pane.shut();
      closeScreen();
   }

   /** Haende des Spiels, die gerade nicht zu sehen sein duerfen. */
   public static boolean hides(boolean mainHand) {
      if (mode == Mode.AWAY && VIEW.out() < 0.35F || broken) {
         return false;
      }

      if (VIEW.close()) {
         return true;
      }

      // Die Hand, die das Handy haelt, kann nichts anderes halten.
      boolean right = VIEW.onRight();
      return mainHand == (right != PhoneView.leftHanded());
   }
}
