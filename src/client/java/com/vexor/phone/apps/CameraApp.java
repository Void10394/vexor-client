package com.vexor.phone.apps;

import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.PhoneApps;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.cam.CameraEvents;
import com.vexor.phone.cam.Lens;
import com.vexor.phone.cam.Recorder;
import com.vexor.phone.cam.Shots;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Note;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Kamera: Fotos, Selfies und Videos mit Zoom, Filtern, Raster und Selbstausloeser. */
public final class CameraApp extends App {
   private static final float[] STOPS = {0.5F, 1.0F, 2.0F, 5.0F};
   private static final float NEAREST = 0.5F;
   private static final float FARTHEST = 10.0F;
   private static final int[] LATER = {0, 3, 10};
   private static final int FILTERS = 7;
   private static final int VIEW = Ui.id("cam-view");
   private static final int BLACK = 0xFF000000;
   private static final int LIVE = 0xFFFF3B4E;
   private boolean film;
   private boolean across;
   private boolean front;
   private boolean grid;
   private boolean calm = true;
   private boolean mic;
   private boolean strip;
   private int later;
   private int filter;
   private float zoom = 1.0F;
   /** Sekunden bis zum Ausloesen, 0 = keiner laeuft. */
   private float count;
   private float blink;
   private float flip;
   private float hint;
   private int prints = -1;
   private float fly = 1.0F;
   private boolean fresh;
   private Shots.Shot known;
   private boolean wasBusy;
   private float turnedX;
   private float turnedY;
   /** Sucher: x, y, Breite, Hoehe. */
   private final float[] v = new float[4];

   public CameraApp() {
      super("camera");
   }

   @Override
   public String name() {
      return Tx.t("Camera", "Kamera");
   }

   @Override
   public boolean fixed() {
      return true;
   }

   @Override
   public boolean fullscreen() {
      return true;
   }

   @Override
   public boolean landscape() {
      return this.across;
   }

   @Override
   public float toastBottom() {
      return this.across ? 276.0F : this.film ? 636.0F : 566.0F;
   }

   @Override
   public String category() {
      return Tx.t("Photo & video", "Foto und Video");
   }

   @Override
   public String about() {
      return Tx.t(
         "Photos, selfies and videos of your world: sharp zoom, seven looks, self-timer and game sound.",
         "Fotos, Selfies und Videos aus deiner Welt: scharfer Zoom, sieben Looks, Selbstauslöser und Spielton."
      );
   }

   @Override
   public void opened() {
      JsonObject o = Data.section(Data.here, "camera");
      this.grid = Data.flag(o, "grid", false);
      this.calm = Data.flag(o, "calm", true);
      this.mic = Data.flag(o, "mic", false);
      // Den Hinweis braucht man nur am Anfang; wer ihn dreimal gesehen oder schon benutzt hat, kennt ihn.
      long told = Data.number(o, "told", 0L);
      this.hint = told < 3L ? 7.0F : 0.0F;
      if (told < 3L) {
         Data.putHere("camera", "told", told + 1L);
      }

      this.zoom = 1.0F;
      this.strip = false;
      this.prints = Lens.prints();
      Shots.refresh();
   }

   @Override
   public void closed() {
      this.count = 0.0F;
      this.flip = 0.0F;
      this.front = false;
      this.across = false;
      Recorder.stop();
      Lens.shut();
   }

   @Override
   public boolean back() {
      if (Recorder.running() || this.count > 0.0F) {
         this.shutter();
         return true;
      }

      if (this.strip) {
         this.strip = false;
         return true;
      }

      return false;
   }

   @Override
   public void tick() {
      if (Recorder.running() && (Phone.mode() == Phone.Mode.AWAY || Phone.os.current() != this)) {
         Recorder.stop();
      }

      String t = Recorder.trouble();
      boolean busy = Recorder.busy();
      if (!t.isEmpty()) {
         this.wasBusy = false;
         this.tell(Tx.t("Video not saved", "Video nicht gespeichert"), t);
      } else if (this.wasBusy && !busy) {
         this.tell(Tx.t("Video saved", "Video gespeichert"), Tx.t("You can find it in Photos.", "Du findest es in „Fotos“."));
      }

      this.wasBusy = busy;
   }

   private void tell(String title, String text) {
      if (Phone.mode() != Phone.Mode.AWAY && Phone.os.showing(this.id)) {
         Phone.os.ui.toast(title + (title.startsWith("Video n") ? ": " + text : ""));
      } else {
         Phone.os.notify(new Note("photos", "video", title, text, null, null));
      }
   }

   // ------------------------------------------------------------ Bedienung

   private void keep(String key, boolean on) {
      Data.putHere("camera", key, on);
      Sounds.play(Sounds.TICK);
   }

   private void shutter() {
      if (this.count > 0.0F) {
         this.count = 0.0F;
         return;
      }

      if (this.film && Recorder.running()) {
         Recorder.stop();
         Sounds.play(Sounds.RECORDED);
         return;
      }

      if (LATER[this.later] > 0) {
         this.count = LATER[this.later];
         Sounds.play(Sounds.TICK);
      } else {
         this.fire();
      }
   }

   private void fire() {
      if (this.film) {
         if (Recorder.possible() && !Recorder.busy()) {
            Sounds.play(Sounds.RECORD);
            Recorder.start(this.across ? 1920 : 1080, this.across ? 1080 : 1920, this.mic);
         }
      } else {
         Lens.shoot();
         Sounds.play(Sounds.SHUTTER);
         this.blink = 1.0F;
      }
   }

   private void turnAround() {
      if (this.flip <= 0.0F) {
         this.flip = 1.0F;
         Sounds.play(Sounds.TICK);
      }
   }

   private void mode(boolean film) {
      if (this.film != film && !Recorder.busy()) {
         this.film = film;
         this.count = 0.0F;
         Sounds.play(Sounds.TICK);
      }
   }

   /** Klick, waehrend man sich mit der Kamera umsieht. */
   @Override
   public void click(int button) {
      if (button == 1) {
         this.shutter();
      } else if (button == 2) {
         this.turnAround();
      }
   }

   @Override
   public boolean wheel(float steps) {
      this.zoom = Math.max(NEAREST, Math.min(FARTHEST, this.zoom * (float)Math.pow(1.13, steps)));
      for (float s : STOPS) {
         if (Math.abs(this.zoom / s - 1.0F) < 0.055F) {
            this.zoom = s;
         }
      }

      return true;
   }

   @Override
   public boolean key(int scancode, boolean down) {
      if (down && (scancode == 44 || scancode == 40)) {
         this.shutter();
         return true;
      }

      return false;
   }

   private void step(Ui ui) {
      if (CameraEvents.takeLeftSelfie()) {
         this.front = false;
      }

      this.hint = Math.max(0.0F, this.hint - ui.dt);
      this.blink = Math.max(0.0F, this.blink - ui.dt * 4.2F);
      if (this.flip > 0.0F) {
         float was = this.flip;
         this.flip = Math.max(0.0F, this.flip - ui.dt * 2.9F);
         if (was > 0.5F && this.flip <= 0.5F) {
            this.front = !this.front;
         }
      }

      if (this.count > 0.0F) {
         float was = this.count;
         this.count -= ui.dt;
         if (this.count <= 0.0F) {
            this.count = 0.0F;
            this.fire();
         } else if (Math.ceil(was) != Math.ceil(this.count)) {
            Sounds.play(Sounds.TICK);
         }
      }

      if (Lens.prints() != this.prints) {
         this.prints = Lens.prints();
         this.fly = 0.0F;
         this.fresh = true;
         this.known = Shots.latest();
      }

      this.fly = Math.min(1.0F, this.fly + ui.dt * 2.3F);
      String t = Lens.trouble();
      if (!t.isEmpty()) {
         ui.toast(Tx.t("Photo not saved: ", "Foto nicht gespeichert: ") + t);
      }
   }

   // ------------------------------------------------------------ Bild

   @Override
   public void draw(Ui ui) {
      Canvas c = ui.c;
      c.rect(0.0F, 0.0F, ui.width(), ui.height(), 0.0F, BLACK);
      int narrow = this.film ? 1080 : 1440;
      if (!Phone.os.locked()) {
         Lens.want(this.across ? 1920 : narrow, this.across ? narrow : 1920, this.front, this.zoom, this.filter, this.film && this.calm);
      }

      if (this.film && !Phone.os.locked()) {
         Recorder.arm(this.across ? 1920 : 1080, this.across ? 1080 : 1920);
      }

      Lens.samples(this.strip);
      this.step(ui);
      this.finder(ui);
      boolean live = Recorder.running();
      boolean aim = Phone.aiming();
      if (this.film && !Recorder.possible()) {
         this.sorry(c);
      } else {
         if (live) {
            this.clock(ui);
         } else {
            c.push();
            c.alpha(ui.anim(Ui.id("cam-tools"), aim ? 0.35F : 1.0F, 14.0F));
            this.tools(ui);
            c.pop();
         }

         if (this.strip && !live) {
            this.looks(ui);
         } else {
            this.zooms(ui);
         }
      }

      this.count(ui);
      if (aim) {
         this.hints(c, live);
      } else if (!live) {
         this.modes(ui);
      }

      this.controls(ui, aim, live);
      this.print(c);
   }

   /** Setzt den Sucher an seinen Platz und zeigt das Bild. Ziehen dreht den Blick, ein Klick gibt die Maus frei zum Umsehen. */
   private void finder(Ui ui) {
      Canvas c = ui.c;
      float[] want = this.across
         ? this.film ? new float[]{64.0F, 0.0F, 693.3F, 390.0F} : new float[]{150.0F, 0.0F, 520.0F, 390.0F}
         : this.film ? new float[]{0.0F, 50.0F, 390.0F, 693.3F} : new float[]{0.0F, 112.0F, 390.0F, 520.0F};
      int base = Ui.id("cam-rect", this.across ? 1 : 0);

      for (int i = 0; i < 4; i++) {
         this.v[i] = ui.anim(base + i * 2, want[i], 13.0F);
      }

      float x = this.v[0];
      float y = this.v[1];
      float w = this.v[2];
      float h = this.v[3];
      boolean held = ui.drag(VIEW, x, y, w, h);
      if (held && ui.dragging()) {
         this.look(ui, h);
      } else {
         this.turnedX = 0.0F;
         this.turnedY = 0.0F;
      }

      if (ui.tappedOn(VIEW)) {
         if (this.strip) {
            this.strip = false;
         } else {
            Phone.aim();
            if (this.hint > 0.0F) {
               this.hint = 0.0F;
               Data.putHere("camera", "told", 3L);
            }
         }
      }

      Tex t = Lens.picture();
      c.push();
      if (this.flip > 0.0F) {
         c.scale(Math.max(0.02F, Math.abs((float)Math.cos(Math.PI * (1.0F - this.flip)))), 1.0F, x + w * 0.5F, y + h * 0.5F);
      }

      if (t != null) {
         // Zeigt den mittleren Teil, solange das Format noch wechselt.
         float have = t.width / (float)t.height;
         float ask = w / h;
         float u = Math.min(1.0F, ask / have) * 0.5F;
         float q = Math.min(1.0F, have / ask) * 0.5F;
         c.photo(t, x, y, w, h, 14.0F, 0.5F - u, 0.5F - q, 0.5F + u, 0.5F + q, 0, 0.0F);
      } else {
         c.rect(x, y, w, h, 14.0F, 0xFF0D0E14);
      }

      if (this.grid) {
         for (int i = 1; i < 3; i++) {
            c.rect(x + w * i / 3.0F - 0.5F, y, 1.0F, h, 0.0F, 0x59FFFFFF);
            c.rect(x, y + h * i / 3.0F - 0.5F, w, 1.0F, 0.0F, 0x59FFFFFF);
         }
      }

      if (this.flip > 0.0F) {
         c.rect(x, y, w, h, 14.0F, Look.alpha(BLACK, 0.55F * (float)Math.sin(Math.PI * this.flip)));
      }

      c.pop();
      if (this.blink > 0.0F) {
         c.rect(x, y, w, h, 14.0F, Look.alpha(BLACK, this.blink));
      }

      float aim = ui.anim(Ui.id("cam-aim"), Phone.aiming() ? 1.0F : 0.0F, 16.0F);
      if (aim > 0.01F) {
         corners(c, x + 14.0F + (1.0F - aim) * 14.0F, y + 14.0F + (1.0F - aim) * 14.0F, w - 28.0F - (1.0F - aim) * 28.0F, h - 28.0F - (1.0F - aim) * 28.0F, Look.alpha(Look.WHITE, aim * 0.9F));
      }

      if (this.hint > 0.0F && !Phone.aiming() && Phone.open() && this.count <= 0.0F && !(this.film && !Recorder.possible())) {
         String s = Tx.t("Click the picture to look around", "Klick ins Bild und schau dich um");
         float a = Math.min(1.0F, this.hint) * Math.min(1.0F, (7.0F - this.hint) * 2.0F);
         float tw = Type.width(Face.BOLD, 14.0F, s) + 30.0F;
         c.rect(x + (w - tw) * 0.5F, y + h * 0.5F - 18.0F, tw, 36.0F, 18.0F, Look.alpha(0xFF0B0C12, 0.62F * a));
         c.centered(Face.BOLD, 14.0F, s, x + w * 0.5F, y + h * 0.5F, Look.alpha(Look.WHITE, a));
      }
   }

   private static void corners(Canvas c, float x, float y, float w, float h, int color) {
      float l = 26.0F;
      float t = 3.0F;

      for (int i = 0; i < 4; i++) {
         float cx = (i & 1) == 0 ? x : x + w;
         float cy = (i & 2) == 0 ? y : y + h;
         c.rect((i & 1) == 0 ? cx : cx - l, (i & 2) == 0 ? cy : cy - t, l, t, t * 0.5F, color);
         c.rect((i & 1) == 0 ? cx : cx - t, (i & 2) == 0 ? cy : cy - l, t, l, t * 0.5F, color);
      }
   }

   /** Der Finger schiebt das Bild: genau so weit dreht sich der Blick. */
   private void look(Ui ui, float h) {
      LocalPlayer p = Minecraft.getInstance().player;
      if (p == null) {
         return;
      }

      float each = Lens.angle() / h / 0.15F;
      float dx = ui.dragX() - this.turnedX;
      float dy = ui.dragY() - this.turnedY;
      this.turnedX += dx;
      this.turnedY += dy;
      p.turn(-dx * each, (this.front ? dy : -dy) * each);
   }

   private void sorry(Canvas c) {
      float cx = this.v[0] + this.v[2] * 0.5F;
      float cy = this.v[1] + this.v[3] * 0.5F;
      c.rect(this.v[0], this.v[1], this.v[2], this.v[3], 14.0F, 0xCC07080C);
      c.icon(Icon.VIDEO_OFF, cx, cy - 44.0F, 38.0F, Look.WHITE);
      c.centered(Face.BOLD, 18.0F, Tx.t("Videos need Windows", "Videos brauchen Windows"), cx, cy + 4.0F, Look.WHITE);
      c.paragraph(
         Face.TEXT,
         14.0F,
         Tx.t("Recording uses the video encoder of Windows 10 and 11. Photos work everywhere.", "Aufnehmen geht mit dem Video-Baustein von Windows 10 und 11. Fotos gehen überall."),
         cx - 140.0F,
         cy + 36.0F,
         280.0F,
         20.0F,
         0xCCFFFFFF,
         true
      );
   }

   // ------------------------------------------------------------ Knoepfe

   private boolean tool(Ui ui, String name, Icon icon, float cx, float cy, boolean on, String label) {
      Canvas c = ui.c;
      int id = Ui.id("cam-" + name);
      boolean hit = ui.tap(id, cx - 23.0F, cy - 23.0F, 46.0F, 46.0F);
      float t = ui.anim(id + 2, on ? 1.0F : 0.0F, 18.0F);
      int ink = Canvas.mix(0xFFFFFFFF, 0xFF11131C, t);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.1F, cx, cy);
      c.circle(cx, cy, 18.5F, Canvas.mix(0x6B14161F, 0xFFFFFFFF, t));
      if (icon != null) {
         c.icon(icon, cx, cy, 20.0F, ink);
      } else {
         // Drei Farbkreise: die Looks.
         c.ring(cx, cy - 3.6F, 5.2F, 1.7F, 0.0F, 1.0F, ink);
         c.ring(cx - 3.8F, cy + 2.8F, 5.2F, 1.7F, 0.0F, 1.0F, ink);
         c.ring(cx + 3.8F, cy + 2.8F, 5.2F, 1.7F, 0.0F, 1.0F, ink);
      }

      if (label != null) {
         float w = Type.width(Face.BOLD, 10.5F, label) + 8.0F;
         c.rect(cx + 6.0F, cy + 6.0F, w, 15.0F, 7.5F, Look.accent);
         c.centered(Face.BOLD, 10.5F, label, cx + 6.0F + w * 0.5F, cy + 13.5F, Look.onAccent());
      }

      c.pop();
      return hit;
   }

   private void tools(Ui ui) {
      // Hoch stehen sie in einer Reihe oben, quer in der Spalte links neben dem Bild.
      float ax = this.across ? 30.0F : 34.0F;
      float ay = this.across ? 40.0F : 82.0F;
      float dx = this.across ? 0.0F : 46.0F;
      float dy = this.across ? 46.0F : 0.0F;
      if (this.film) {
         if (this.tool(ui, "calm", Icon.HAND, ax, ay, this.calm, null)) {
            this.calm = !this.calm;
            this.keep("calm", this.calm);
            ui.toast(this.calm ? Tx.t("Steady picture: walking does not shake it", "Ruhiges Bild: Gehen wackelt nicht") : Tx.t("Steady picture off", "Ruhiges Bild aus"));
         }

         if (this.tool(ui, "mic", this.mic ? Icon.MIC : Icon.MIC_OFF, ax + dx, ay + dy, this.mic, null)) {
            this.mic = !this.mic;
            this.keep("mic", this.mic);
            ui.toast(
               this.mic
                  ? Tx.t("Your microphone is recorded too", "Dein Mikrofon wird mit aufgenommen")
                  : Tx.t("Only game sound, no microphone", "Nur Spielton, kein Mikrofon")
            );
         }
      } else if (this.tool(ui, "later", Icon.CLOCK, ax, ay, this.later > 0, this.later > 0 ? Integer.toString(LATER[this.later]) : null)) {
         this.later = (this.later + 1) % LATER.length;
         Sounds.play(Sounds.TICK);
      }

      float k = this.film ? 2.0F : 1.0F;
      if (this.tool(ui, "grid", Icon.RASTER, ax + dx * k, ay + dy * k, this.grid, null)) {
         this.grid = !this.grid;
         this.keep("grid", this.grid);
      }

      float bx = this.across ? 30.0F : 310.0F;
      float by = this.across ? 304.0F : 82.0F;
      if (this.tool(ui, "looks", null, bx, by, this.strip || this.filter > 0, null)) {
         this.strip = !this.strip;
         Sounds.play(Sounds.TICK);
      }

      if (this.tool(ui, "turn", Icon.TURN, bx + dx, by + dy, false, null)) {
         this.across = !this.across;
         this.strip = false;
         Sounds.play(Sounds.TICK);
      }
   }

   private static String look(int i) {
      return switch (i) {
         case 1 -> Tx.t("Vivid", "Lebendig");
         case 2 -> Tx.t("Golden", "Golden");
         case 3 -> Tx.t("Cool", "Kühl");
         case 4 -> Tx.t("Mono", "Schwarzweiß");
         case 5 -> "Retro";
         case 6 -> Tx.t("Night", "Nacht");
         default -> Tx.t("Natural", "Natürlich");
      };
   }

   /** Streifen mit kleinen Vorschauen, in denen jeder Look schon zu sehen ist. */
   private void looks(Ui ui) {
      Canvas c = ui.c;
      float cx = this.v[0] + this.v[2] * 0.5F;
      float bottom = this.v[1] + this.v[3] - (this.across ? 56.0F : this.film ? 52.0F : 12.0F);
      float w = 46.0F;
      float h = 61.0F;
      float all = FILTERS * (w + 7.0F) - 7.0F;
      float x = cx - all * 0.5F;
      c.rect(x - 10.0F, bottom - h - 38.0F, all + 20.0F, h + 46.0F, 20.0F, 0x8C0B0C12);
      c.centered(Face.BOLD, 13.0F, look(this.filter), cx, bottom - h - 22.0F, Look.WHITE);
      Tex t = Lens.sample();

      for (int i = 0; i < FILTERS; i++) {
         float at = x + i * (w + 7.0F);
         int id = Ui.id("cam-look", i);
         if (ui.tap(id, at - 3.0F, bottom - h - 6.0F, w + 6.0F, h + 12.0F)) {
            this.filter = i;
            Sounds.play(Sounds.TICK);
         }

         if (t != null) {
            c.photo(t, at, bottom - h, w, h, 9.0F, 0.0F, 0.0F, 1.0F, 1.0F, i, 0.3F);
         }

         float on = ui.anim(id + 2, i == this.filter ? 1.0F : 0.0F, 18.0F);
         if (on > 0.01F) {
            c.stroke(at - 1.5F, bottom - h - 1.5F, w + 3.0F, h + 3.0F, 10.5F, 2.4F, Look.alpha(Look.WHITE, on));
         }
      }
   }

   private static String times(float z) {
      String s = Math.abs(z - Math.round(z)) < 0.05F ? Integer.toString(Math.round(z)) : String.format(Tx.locale(), "%.1f", z);
      return s + "×";
   }

   private void zooms(Ui ui) {
      Canvas c = ui.c;
      float cx = this.v[0] + this.v[2] * 0.5F;
      float cy = this.v[1] + this.v[3] - (this.across ? 84.0F : this.film ? 72.0F : 30.0F);
      float each = 40.0F;
      float all = each * STOPS.length;
      c.rect(cx - all * 0.5F - 3.0F, cy - 20.0F, all + 6.0F, 40.0F, 20.0F, 0x590B0C12);
      int near = 0;

      for (int i = 1; i < STOPS.length; i++) {
         if (Math.abs(Math.log(this.zoom / STOPS[i])) < Math.abs(Math.log(this.zoom / STOPS[near]))) {
            near = i;
         }
      }

      for (int i = 0; i < STOPS.length; i++) {
         float x = cx - all * 0.5F + (i + 0.5F) * each;
         int id = Ui.id("cam-zoom", i);
         if (ui.tap(id, x - each * 0.5F, cy - 22.0F, each, 44.0F)) {
            this.zoom = STOPS[i];
            Sounds.play(Sounds.TICK);
         }

         float on = ui.anim(id + 2, i == near ? 1.0F : 0.0F, 16.0F);
         c.circle(x, cy, 13.0F + 4.5F * on, Canvas.mix(0x59000000, 0xB3000000, on));
         String s = i == near ? times(this.zoom) : STOPS[i] < 1.0F ? Tx.german ? "0,5" : ".5" : Integer.toString(Math.round(STOPS[i]));
         c.centered(Face.BOLD, 11.5F + 1.5F * on, s, x, cy, Canvas.mix(Look.WHITE, 0xFFFFD66B, on));
      }
   }

   private void modes(Ui ui) {
      Canvas c = ui.c;
      float cx = this.across ? this.v[0] + this.v[2] * 0.5F : 195.0F;
      float cy = this.across ? 346.0F : this.film ? 712.0F : 680.0F;
      cy = ui.anim(Ui.id("cam-modes", this.across ? 1 : 0), cy, 13.0F);
      float w = 172.0F;
      c.rect(cx - w * 0.5F, cy - 17.0F, w, 34.0F, 17.0F, 0x9914161F);
      float at = ui.anim(Ui.id("cam-mode"), this.film ? 1.0F : 0.0F, 16.0F);
      c.rect(cx - w * 0.5F + 3.0F + at * (w * 0.5F - 3.0F), cy - 14.0F, w * 0.5F - 3.0F, 28.0F, 14.0F, 0x40FFFFFF);

      for (int i = 0; i < 2; i++) {
         float x = cx + (i - 0.5F) * w * 0.5F;
         if (ui.tap(Ui.id("cam-to", i), x - w * 0.25F, cy - 22.0F, w * 0.5F, 44.0F)) {
            this.mode(i == 1);
         }

         c.centered(Face.BOLD, 13.0F, i == 0 ? Tx.t("PHOTO", "FOTO") : "VIDEO", x, cy, i == 1 == this.film ? 0xFFFFD66B : Look.WHITE);
      }
   }

   private void controls(Ui ui, boolean aim, boolean live) {
      Canvas c = ui.c;
      float sx = this.across ? 800.0F : 195.0F;
      float sy = this.across ? 195.0F : 784.0F;
      float px = this.across ? 800.0F : 58.0F;
      float py = this.across ? 330.0F : 784.0F;
      float fx = this.across ? 800.0F : 332.0F;
      float fy = this.across ? 60.0F : 784.0F;
      int id = Ui.id("cam-shutter");
      if (ui.tap(id, sx - 40.0F, sy - 40.0F, 80.0F, 80.0F)) {
         this.shutter();
      }

      float p = Math.max(ui.press(id), this.blink * 0.8F);
      float red = ui.anim(id + 2, this.film ? 1.0F : 0.0F, 15.0F);
      float stop = ui.anim(id + 4, live ? 1.0F : 0.0F, 15.0F);
      c.ring(sx, sy, 34.0F, 3.6F, 0.0F, 1.0F, Look.WHITE);
      if (Recorder.saving() || this.film && Recorder.busy() && !live) {
         ui.spinner(sx, sy, 14.0F, Look.WHITE);
      } else {
         float r = (28.5F - 15.0F * stop) * (1.0F - p * 0.1F);
         c.rect(sx - r, sy - r, r * 2.0F, r * 2.0F, r * (1.0F - 0.55F * stop), Canvas.mix(Look.WHITE, LIVE, red));
      }

      c.push();
      c.alpha(ui.anim(Ui.id("cam-side"), live ? 0.0F : aim ? 0.35F : 1.0F, 14.0F));
      if (!live) {
         int gallery = Ui.id("cam-gallery");
         boolean hit = ui.tap(gallery, px - 30.0F, py - 30.0F, 60.0F, 60.0F);
         c.push();
         c.scale(1.0F - ui.press(gallery) * 0.08F, px, py);
         this.last(c, px - 25.0F, py - 25.0F, 50.0F);
         c.pop();
         if (hit) {
            Phone.os.open("photos");
            if (Shots.latest() != null) {
               PhoneApps.PHOTOS.latest();
            }
         }

         int flipId = Ui.id("cam-flip");
         if (ui.tap(flipId, fx - 30.0F, fy - 30.0F, 60.0F, 60.0F)) {
            this.turnAround();
         }

         c.push();
         c.scale(1.0F - ui.press(flipId) * 0.08F, fx, fy);
         c.circle(fx, fy, 25.0F, 0x2EFFFFFF);
         c.rotate(ui.anim(flipId + 2, this.front ? 180.0F : 0.0F, 10.0F), fx, fy);
         c.icon(Icon.FLIP, fx, fy, 27.0F, Look.WHITE);
         c.pop();
      }

      c.pop();
   }

   /** Das letzte Foto oder Video in der Ecke. */
   private void last(Canvas c, float x, float y, float s) {
      Shots.Shot l = Shots.latest();
      Tex t = l == null ? null : Shots.picture(l, 240);
      if (this.fresh && t != null && !l.equals(this.known)) {
         this.fresh = false;
      }

      if (this.fresh && this.fly > 0.98F && Lens.still() != null) {
         t = Lens.still();
      }

      c.rect(x, y, s, s, 13.0F, 0x2EFFFFFF);
      if (t != null) {
         c.cover(t, x, y, s, s, 13.0F, true);
      } else {
         c.icon(Icon.IMAGE, x + s * 0.5F, y + s * 0.5F, 24.0F, 0xB3FFFFFF);
      }

      c.stroke(x, y, s, s, 13.0F, 1.2F, 0x59FFFFFF);
   }

   /** Das neue Foto fliegt aus dem Sucher in die Ecke. */
   private void print(Canvas c) {
      Tex t = Lens.still();
      if (this.fly >= 1.0F || t == null) {
         return;
      }

      float k = Ui.ease(this.fly);
      float px = this.across ? 775.0F : 33.0F;
      float py = this.across ? 305.0F : 759.0F;
      float x = this.v[0] + (px - this.v[0]) * k;
      float y = this.v[1] + (py - this.v[1]) * k;
      float w = this.v[2] + (50.0F - this.v[2]) * k;
      float h = this.v[3] + (50.0F - this.v[3]) * k;
      c.push();
      c.alpha(Math.min(1.0F, this.fly * 6.0F));
      c.shadow(x, y + 6.0F, w, h, 14.0F, 18.0F, 0x80000000);
      c.cover(t, x, y, w, h, 14.0F, true);
      c.pop();
   }

   private void clock(Ui ui) {
      Canvas c = ui.c;
      String s = Tx.duration((long)Recorder.seconds());
      float w = Type.width(Face.BOLD, 15.0F, s) + 40.0F;
      float cx = this.v[0] + this.v[2] * 0.5F;
      float cy = this.v[1] + (this.across ? 26.0F : 32.0F);
      c.rect(cx - w * 0.5F, cy - 15.0F, w, 30.0F, 15.0F, 0xE6E8283C);
      float glow = 0.55F + 0.45F * (float)Math.sin(ui.time * 5.0F);
      c.circle(cx - w * 0.5F + 16.0F, cy, 4.5F, Look.alpha(Look.WHITE, glow));
      c.bold(15.0F, s, cx - w * 0.5F + 27.0F, cy + 5.3F, Look.WHITE);
   }

   private void count(Ui ui) {
      if (this.count <= 0.0F) {
         return;
      }

      Canvas c = ui.c;
      float cx = this.v[0] + this.v[2] * 0.5F;
      float cy = this.v[1] + this.v[3] * 0.45F;
      float part = this.count - (float)Math.floor(this.count);
      c.push();
      c.scale(0.86F + 0.22F * part, cx, cy);
      c.alpha(Math.min(1.0F, part * 4.0F + 0.25F));
      String s = String.format(Locale.ROOT, "%d", (int)Math.ceil(this.count));
      c.centered(Face.CLOCK, 150.0F, s, cx + 3.0F, cy + 4.0F, 0x59000000);
      c.centered(Face.CLOCK, 150.0F, s, cx, cy, Look.WHITE);
      c.pop();
   }

   /** Beim Umsehen gehoeren die Tasten der Maus der Kamera: das steht hier. */
   private void hints(Canvas c, boolean live) {
      float cx = this.across ? this.v[0] + this.v[2] * 0.5F : 195.0F;
      float cy = this.across ? 346.0F : this.film ? 712.0F : 684.0F;
      float w = this.across ? 330.0F : 342.0F;
      c.rect(cx - w * 0.5F, cy - 18.0F, w, 36.0F, 18.0F, 0x8C0B0C12);
      String[] names = {
         this.film ? live ? Tx.t("Stop", "Stopp") : Tx.t("Record", "Aufnehmen") : Tx.t("Photo", "Foto"), Tx.t("Menu", "Menü"), "Zoom"
      };

      float[] wide = new float[3];
      float all = 0.0F;

      for (int i = 0; i < 3; i++) {
         wide[i] = 21.0F + Type.width(Face.BOLD, 13.0F, names[i]);
         all += wide[i];
      }

      float gap = (w - all) / 4.0F;
      float x = cx - w * 0.5F + gap;

      for (int i = 0; i < 3; i++) {
         mouse(c, x + 6.5F, cy, i);
         c.bold(13.0F, names[i], x + 21.0F, cy + 4.7F, Look.WHITE);
         x += wide[i] + gap;
      }
   }

   /** Kleine Maus: 0 = linke Taste, 1 = rechte Taste, 2 = Rad. */
   private static void mouse(Canvas c, float cx, float cy, int part) {
      float w = 13.0F;
      float h = 19.0F;
      float x = cx - w * 0.5F;
      float y = cy - h * 0.5F;
      if (part < 2) {
         c.clip(part == 0 ? x : cx, y, w * 0.5F, h * 0.45F);
         c.rect(x, y, w, h, 6.0F, 0xFFFFD66B);
         c.unclip();
      }

      c.stroke(x, y, w, h, 6.0F, 1.4F, Look.WHITE);
      if (part == 2) {
         c.rect(cx - 1.4F, y + 3.6F, 2.8F, 6.0F, 1.4F, 0xFFFFD66B);
      }
   }
}
