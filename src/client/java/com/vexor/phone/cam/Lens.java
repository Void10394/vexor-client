package com.vexor.phone.cam;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.vexor.compat.Compat;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;

/**
 * Das Objektiv des Handys.
 *
 * Es zeichnet sich ein eigenes Bild der Welt, bis zu 60-mal je Sekunde und genau in der Groesse, die Sucher, Foto oder Video
 * brauchen. Die normale Ansicht des Spiels bleibt dabei unberuehrt: hinter dem Handy steht die Welt still, waehrend der Sucher
 * zoomt oder den Spieler selbst zeigt. Geht das nicht (Shaderpack, anderer Mod im Weg), nimmt es stattdessen das normale Bild
 * und bewegt fuer Zoom und Selfie die Kamera des Spiels.
 *
 * Wer ein Bild braucht (Kamera, Videoanruf), ruft beim Zeichnen {@link #want}. Fragt eine Viertelsekunde lang niemand mehr, ist
 * das Objektiv zu und kostet nichts.
 */
public final class Lens {
   /** Tauscht die Texturen zweier Ziele; wer das Ziel des Spiels kennt, zeichnet dann in unseres. */
   public interface Swap {
      void vexor$swap(RenderTarget other);
   }

   /** Weitere Ziele des Spiels, die zum Hauptbild passen muessen. */
   public interface Extra {
      RenderTarget vexor$target();
   }

   /** Laesst das Spiel neu bestimmen, welche Chunks zu sehen sind. */
   public interface Sight {
      void vexor$lookAgain();
   }

   /** Ein Satz Ziele in einer eigenen Groesse. */
   private static final class Room {
      final TextureTarget main;
      final TextureTarget hud;
      final TextureTarget outline;

      Room(int w, int h) {
         this.main = new TextureTarget("Vexor Phone view", w, h, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
         this.hud = new TextureTarget("Vexor Phone view hud", w, h, null, GpuFormat.D32_FLOAT);
         this.outline = new TextureTarget("Vexor Phone view outline", w, h, GpuFormat.RGBA8_UNORM, null);
      }

      void swap(Minecraft mc) {
         ((Swap)Compat.getMainRenderTarget(mc)).vexor$swap(this.main);
         ((Swap)((Extra)mc.gameRenderer).vexor$target()).vexor$swap(this.hud);
         ((Swap)((Extra)mc.levelRenderer).vexor$target()).vexor$swap(this.outline);
      }

      void close() {
         this.main.destroyBuffers();
         this.hud.destroyBuffers();
         this.outline.destroyBuffers();
      }
   }

   public static final int GUARD_SECTIONS = 1;
   public static final int GUARD_CHUNKS = 2;
   public static final int GUARD_DEBUG = 4;
   public static final int GUARD_VIEW = 8;
   public static final int GUARD_GRAPH = 16;
   public static final int GUARD_GUI = 32;
   public static final int GUARD_GUI_DRAW = 64;
   /** Sodium rechnet selbst aus, was zu sehen ist; die Rechnung des Spiels laeuft dann oft gar nicht erst. */
   private static final int GUARDS = FabricLoader.getInstance().isModLoaded("sodium") ? 127 & ~GUARD_GRAPH : 127;

   private static final long STALE = 250_000_000L;
   /** Abstand der Selfie-Kamera zum Gesicht, und wie viel tiefer sie haengt. */
   private static final float[] SELFIE = {1.35F, 0.12F};
   /** Bildwinkel bei 1x, von oben nach unten. */
   private static final float ANGLE = 70.0F;
   private static final Canvas LAB = new Canvas("lab");
   /** Kann das Objektiv selbst zeichnen? Bleibt es, bis einmal etwas schiefgeht. */
   private static boolean able = true;
   /** Zeichnet das Objektiv gerade selbst, oder nimmt es das Bild des Spiels? */
   private static boolean own = true;
   private static boolean checked;
   private static int guards;
   private static boolean big;
   private static boolean photo;
   private static boolean shooting;
   private static boolean plain;
   private static boolean exposed;
   private static Room room;
   private static double cost = 3.0E6;
   private static long wanted = Long.MIN_VALUE / 2;
   private static int width = 1440;
   private static int height = 1920;
   private static boolean front;
   private static boolean calm;
   private static float zoom = 1.0F;
   private static int filter;
   private static boolean samples;
   /** Fuer den Videoanruf: ein kleineres Bild und seltener eines. */
   private static boolean modest;
   private static float zoomNow = 1.0F;
   private static float angle = ANGLE;
   /** Nur ohne eigenes Bild: wie viel vom Zoom die Kamera des Spiels uebernimmt; vor dem Gesicht alles, in der Hand nichts. */
   private static float share;
   private static float fovZoom = 1.0F;
   private static long zoomAt;
   private static CameraType before;
   private static Tex frame;
   private static Tex sample;
   private static Tex still;
   private static long developed;
   private static long grain;
   private static volatile String trouble = "";
   private static volatile int prints;

   private Lens() {
   }

   /**
    * Haelt das Objektiv offen; gilt bis kurz nach dem letzten Aufruf.
    *
    * @param calm kein Wackeln beim Gehen (fuer Videos)
    */
   public static void want(int width, int height, boolean front, float zoom, int filter, boolean calm) {
      if (!on()) {
         zoomNow = zoom;
      }

      wanted = System.nanoTime();
      Lens.width = width;
      Lens.height = height;
      Lens.front = front;
      Lens.zoom = zoom;
      Lens.filter = filter;
      Lens.calm = calm;
      modest = false;
   }

   /** Haelt das Objektiv fuer einen Videoanruf offen: 25 kleinere Bilder je Sekunde, das Spiel merkt davon fast nichts. */
   public static void call(boolean front) {
      want(528, 1152, front, 1.0F, 0, true);
      modest = true;
   }

   /** Haelt das Objektiv fuer eine Webseite offen, sparsam wie beim Videoanruf. */
   public static void page(int width, int height, boolean front, float zoom) {
      want(width, height, front, zoom, 0, true);
      modest = true;
   }

   /** Zaehlt die fertigen Bilder; daran merkt ein Anruf, dass es ein neues zu senden gibt. */
   public static long frames() {
      return grain;
   }

   /** Auch ein kleines, ungefiltertes Bild bereithalten, fuer die Vorschau der Filter. */
   public static void samples(boolean on) {
      samples = on;
   }

   public static void shut() {
      wanted = Long.MIN_VALUE / 2;
      shooting = false;
      plain = false;
      follow(Minecraft.getInstance());
   }

   public static boolean on() {
      return System.nanoTime() - wanted < STALE && Phone.mode() != Phone.Mode.AWAY;
   }

   /** Das Spiel zeichnet gerade die Welt fuer das Handy, nicht fuer das Fenster. */
   public static boolean big() {
      return big;
   }

   public static Tex picture() {
      return frame;
   }

   public static Tex sample() {
      return sample;
   }

   /** Das letzte Foto, solange es noch auf der Grafikkarte liegt. */
   public static Tex still() {
      return still;
   }

   /** Zaehlt die fertigen Fotos; daran merkt die App, dass ein neues da ist. */
   public static int prints() {
      return prints;
   }

   /** Was zuletzt schiefging, einmal abgeholt. */
   public static String trouble() {
      String t = trouble;
      trouble = "";
      return t;
   }

   /** Ein Foto mit dem naechsten Bild. */
   public static void shoot() {
      if (own) {
         shooting = true;
      } else {
         plain = true;
      }
   }

   // ------------------------------------------------------------ Eigenes Bild

   /** Von den Sperren im Spiel: gilt gerade das eigene Bild? Merkt sich, dass die Sperre arbeitet. */
   public static boolean guard(int bit) {
      if (big) {
         guards |= bit;
      }

      return big;
   }

   /** In jedem Bild, bevor das Spiel seine Kamera ausrichtet. */
   public static void before(Minecraft mc) {
      long now = System.nanoTime();
      if (!on()) {
         rest(now);
         zoomAt = now;
         return;
      }

      // Ein Shaderpack haengt mit all seinen Zwischenbildern am Fenster; ein zweites Bild daneben wuerde es jedes Mal neu aufbauen.
      boolean may = able && !Shaders.on();
      if (may != own) {
         own = may;
         share = 0.0F;
         Data.LOG.info("[Vexor] Kamera: {}", may ? "eigenes Bild" : "nimmt das Bild des Spiels, ein Shaderpack ist an");
      }

      if (!own || mc.level == null || mc.player == null) {
         return;
      }

      float dt = Math.min(0.1F, (now - zoomAt) / 1.0E9F);
      zoomAt = now;
      zoomNow += (zoom - zoomNow) * (1.0F - (float)Math.exp(-dt * 14.0F));
      if (Math.abs(zoomNow / zoom - 1.0F) < 0.002F) {
         zoomNow = zoom;
      }

      if (shooting) {
         shooting = false;
         photo(mc);
      } else if (due(now)) {
         view(mc, now);
      }
   }

   private static boolean due(long now) {
      if (Recorder.running()) {
         return Recorder.due(now) && now - developed > cost * 1.4;
      }

      if (modest) {
         return now - developed >= Math.max(39_000_000L, (long)(cost * 4.0));
      }

      return now - developed >= Math.max(Phone.open() ? 13_500_000L : 32_000_000L, (long)(cost * 2.5));
   }

   private static void view(Minecraft mc, long now) {
      boolean film = Recorder.running();
      float part = film || modest ? 1.0F : (Phone.open() ? 780.0F : 390.0F) / Math.min(width, height);
      int w = Math.round(width * part);
      int h = Math.round(height * part);
      if (room == null || room.main.width != w || room.main.height != h) {
         if (room != null) {
            room.close();
         }

         room = new Room(w, h);
      }

      developed = now;
      grain++;
      photo = false;
      if (pass(mc, room)) {
         if (film) {
            Recorder.frame(frame, now);
         }

         cost += (System.nanoTime() - now - cost) * 0.1;
      }
   }

   /** Ein Foto zeichnet die Welt anderthalbmal so gross und verkleinert dann: so werden alle Kanten glatt. */
   private static void photo(Minecraft mc) {
      long from = System.nanoTime();
      Room dark = new Room(width * 3 / 2, height * 3 / 2);
      photo = true;

      try {
         if (pass(mc, dark)) {
            print(still);
            Data.LOG.info("[Vexor] Kamera: Foto {}x{} in {} ms", width, height, (System.nanoTime() - from) / 1_000_000L);
         } else {
            plain = true;
         }
      } finally {
         photo = false;
         dark.close();
      }
   }

   private static boolean pass(Minecraft mc, Room to) {
      Window window = mc.getWindow();
      int w = window.getWidth();
      int h = window.getHeight();
      CameraType usual = mc.options.getCameraType();
      DeltaTracker delta = mc.getDeltaTracker();
      Sight sight = (Sight)mc.levelExtractor;
      boolean swapped = false;
      exposed = false;
      big = true;

      try {
         mc.options.setCameraType(front ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
         window.setWidth(to.main.width);
         window.setHeight(to.main.height);
         to.swap(mc);
         swapped = true;
         sight.vexor$lookAgain();
         mc.gameRenderer.update(delta);
         mc.gameRenderer.extract(delta, true);
         if (front) {
            Glow.aim(mc, delta.getGameTimeDeltaPartialTick(true));
         } else {
            Glow.off();
         }

         try (var drawing = mc.levelRenderer.collectPerFrameRenderThreadGizmos()) {
            mc.gameRenderer.render();
         }
      } catch (Throwable e) {
         RenderSystem.isRenderingLevel = false;
         RenderSystem.getModelViewStack().clear();
         exposed = false;
         simple("Fehler beim Zeichnen", e);
      } finally {
         if (swapped) {
            to.swap(mc);
         }

         window.setWidth(w);
         window.setHeight(h);
         mc.options.setCameraType(usual);
         sight.vexor$lookAgain();
         big = false;
      }

      if (!checked && own) {
         checked = true;
         if ((guards & GUARDS) != GUARDS) {
            simple("eine Sperre fehlt (" + Integer.toBinaryString(guards) + ")", null);
         }
      }

      return exposed;
   }

   /** Ab jetzt ohne eigenes Bild. */
   private static void simple(String why, Throwable e) {
      able = false;
      own = false;
      checked = true;
      share = 0.0F;
      Data.LOG.info("[Vexor] Kamera: nimmt das Bild des Spiels, {}", why, e);
   }

   private static void rest(long now) {
      if (room != null && now - wanted > 3_000_000_000L) {
         room.close();
         room = null;
      }

      if (frame != null && now - wanted > 20_000_000_000L) {
         frame.close();
         frame = null;
         if (sample != null) {
            sample.close();
            sample = null;
         }

         if (still != null) {
            still.close();
            still = null;
         }
      }
   }

   // ------------------------------------------------------------ Kamera des Spiels

   /** Schaut die Kamera gerade auf den Spieler zurueck? */
   public static boolean selfie() {
      return own ? big && front : before != null;
   }

   /** Mit Shaderpack: das Bild ist ein Ausschnitt aus dem Fenster und damit nur so scharf wie dieses. */
   public static boolean borrowed() {
      return !own;
   }

   /** Nach jedem Bild, nur ohne eigenes Bild: setzt die Selfie-Ansicht und stellt danach die alte wieder her. */
   public static void follow(Minecraft mc) {
      boolean want = !own && front && on() && Phone.open() && mc.player != null;
      CameraType now = mc.options.getCameraType();
      if (want) {
         if (before == null) {
            before = now;
            view(mc, CameraType.THIRD_PERSON_FRONT);
         } else if (now != CameraType.THIRD_PERSON_FRONT) {
            // Der Spieler hat selbst umgeschaltet: seine Wahl gilt.
            before = null;
            front = false;
            CameraEvents.leftSelfie();
         }
      } else if (before != null) {
         if (now == CameraType.THIRD_PERSON_FRONT) {
            view(mc, before);
         }

         before = null;
      }
   }

   private static void view(Minecraft mc, CameraType type) {
      boolean first = mc.options.getCameraType().isFirstPerson();
      mc.options.setCameraType(type);
      if (first != type.isFirstPerson()) {
         mc.gameRenderer.checkEntityPostEffect(type.isFirstPerson() ? mc.getCameraEntity() : null);
      }
   }

   private static float zoomed(float degrees, float by) {
      double half = Math.tan(Math.toRadians(degrees * 0.5)) / by;
      return Math.max(1.0F, Math.min(150.0F, (float)Math.toDegrees(2.0 * Math.atan(half))));
   }

   /** Bildwinkel fuer die Kamera des Spiels. */
   public static float fov(float original) {
      if (own) {
         return big ? angle = zoomed(ANGLE, zoomNow) : original;
      }

      long now = System.nanoTime();
      float dt = Math.min(0.1F, (now - zoomAt) / 1.0E9F);
      boolean on = on();
      zoomAt = now;
      float k = 1.0F - (float)Math.exp(-dt * 14.0F);
      zoomNow += ((on ? zoom : 1.0F) - zoomNow) * k;
      share += ((on && Phone.open() ? 1.0F : 0.0F) - share) * k;
      if (Math.abs(zoomNow - (on ? zoom : 1.0F)) < 0.002F) {
         zoomNow = on ? zoom : 1.0F;
      }

      fovZoom = (float)Math.pow(zoomNow, share);
      if (Math.abs(fovZoom - 1.0F) < 0.001F) {
         fovZoom = 1.0F;
      }

      float shown = fovZoom == 1.0F ? original : zoomed(original, fovZoom);
      angle = shown;
      return shown;
   }

   /** Bildwinkel des Suchers von oben nach unten, in Grad. */
   public static float angle() {
      return angle;
   }

   /** Wie fein die Maus beim Umsehen dreht: je groesser der Zoom, desto langsamer. */
   public static double turning() {
      return Phone.aiming() && zoomNow > 1.0F ? 1.0 / zoomNow : 1.0;
   }

   /** Abstand der Selfie-Kamera: eine Armlaenge statt vier Bloecke. */
   public static float distance(float usual) {
      return selfie() ? usual * SELFIE[0] / 4.0F : usual;
   }

   /** Die Selfie-Kamera haengt etwas tiefer als die Augen, dann sitzt das Gesicht nicht genau in der Mitte. */
   public static float lower() {
      return selfie() ? SELFIE[1] : 0.0F;
   }

   /** Kein Wackeln beim Gehen und bei Treffern. */
   public static boolean calm() {
      return calm && (own ? big : on() && (Phone.open() || Recorder.running()));
   }

   /** Der schwarze Rahmen um den angeschauten Block gehoert nicht aufs Bild. */
   public static boolean clean() {
      return own ? big : on() && (Phone.open() || Recorder.running());
   }

   // ------------------------------------------------------------ Entwickeln

   /** Welt und Effekte sind gezeichnet, Anzeigen und Handy noch nicht. */
   public static void expose(RenderTarget main) {
      if (big) {
         if (photo) {
            still = size(still, "still", width, height);
            develop(main, still, filter);
         } else {
            frame = size(frame, "camera", main.width, main.height);
            develop(main, frame, filter);
            samples(main);
         }

         exposed = true;
         return;
      }

      if (plain && on()) {
         plain = false;
         still = size(still, "still", width, height);
         develop(main, still, filter);
         print(still);
      }

      if (own || !on()) {
         return;
      }

      long now = System.nanoTime();
      boolean film = Recorder.running();
      if (film ? !Recorder.due(now) : now - developed < (modest ? 39_000_000L : Phone.open() ? 7_400_000L : 15_000_000L)) {
         return;
      }

      developed = now;
      grain++;
      frame = size(frame, "camera", width, height);
      develop(main, frame, filter);
      samples(main);
      if (film) {
         Recorder.frame(frame, now);
      }
   }

   private static void samples(RenderTarget main) {
      if (samples) {
         sample = size(sample, "sample", 150, 200);
         develop(main, sample, 0);
      }
   }

   private static Tex size(Tex have, String label, int w, int h) {
      if (have != null && have.width == w && have.height == h && !have.closed()) {
         return have;
      }

      if (have != null) {
         have.close();
      }

      return Tex.target(label, w, h, false);
   }

   private static void develop(RenderTarget main, Tex to, int look) {
      float have = main.width / (float)main.height;
      float want = to.width / (float)to.height;
      float crop = big ? 1.0F : Math.max(1.0F, zoomNow / fovZoom);
      float u = Math.min(1.0F, want / have) * 0.5F / crop;
      float v = Math.min(1.0F, have / want) * 0.5F / crop;
      LAB.begin(to.view(), to.width, to.height, 1.0F);
      LAB.photo(
         Tex.borrowed(main.getColorTextureView(), main.width, main.height, true, true),
         0.0F,
         0.0F,
         to.width,
         to.height,
         0.0F,
         0.5F - u,
         0.5F - v,
         0.5F + u,
         0.5F + v,
         look,
         grain % 97L / 97.0F
      );
      LAB.end(null);
   }

   /** Holt das Bild von der Grafikkarte und schreibt es im Hintergrund als Datei. */
   private static void print(Tex t) {
      prints++;
      int w = t.width;
      int h = t.height;
      GpuBuffer copy = RenderSystem.getDevice().createBuffer(() -> "Vexor Phone photo", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, (long)w * h * 4L);
      RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(t.texture(), copy, 0L, () -> {
         int[] rows = new int[w * h];

         try (var view = copy.map(true, false)) {
            view.data().order(ByteOrder.nativeOrder()).asIntBuffer().get(rows);
         }

         copy.close();
         Pictures.background(() -> save(rows, w, h));
      }, 0);
   }

   private static void save(int[] rows, int w, int h) {
      try {
         BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
         int[] out = ((DataBufferInt)image.getRaster().getDataBuffer()).getData();

         for (int y = 0; y < h; y++) {
            int from = (h - 1 - y) * w;
            int to = y * w;

            for (int x = 0; x < w; x++) {
               int p = rows[from + x];
               out[to + x] = (p & 255) << 16 | p & 0xFF00 | p >> 16 & 255;
            }
         }

         Path file = Shots.next(".jpg");
         Files.createDirectories(file.getParent());
         Files.write(file, Pictures.fine(image, 0.94F));
         Shots.refresh();
      } catch (Throwable e) {
         Data.LOG.warn("[Vexor] Kamera: Foto liess sich nicht speichern", e);
         trouble = e.getMessage() == null ? e.toString() : e.getMessage();
      }
   }
}
