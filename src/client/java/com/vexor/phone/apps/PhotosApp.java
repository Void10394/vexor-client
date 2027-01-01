package com.vexor.phone.apps;

import com.mojang.blaze3d.Blaze3D;
import com.vexor.phone.Phone;
import com.vexor.phone.PhoneApps;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.cam.Movie;
import com.vexor.phone.cam.Shots;
import com.vexor.phone.cam.Shots.Shot;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Spring;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Alle Fotos und Videos der Kamera. Andere Apps koennen hier auch ein Bild aussuchen lassen. */
public final class PhotosApp extends App {
   /** Wohin man ein Foto schicken kann; Apps tragen sich selbst ein. */
   public record Target(String app, Icon icon, String english, String german, Consumer<Path> send) {
   }

   public static final List<Target> TARGETS = new ArrayList<>();
   private static final float CELL = (Canvas.W - 4.0F) / 3.0F;
   private static final float TOP = 168.0F;
   private static final int VIEW = Ui.id("photos-view");
   private static final int SIDE = 1688;
   private final Scroll scroll = new Scroll();
   private final Spring grow = new Spring(0.0F);
   private final Spring slide = new Spring(0.0F);
   private int kind;
   private Shot open;
   private boolean shown;
   private float fromX;
   private float fromY;
   private boolean bars = true;
   private boolean across;
   private float zoom = 1.0F;
   private float panX;
   private float panY;
   private float grabX;
   private float grabY;
   private Movie movie;
   private Shot playing;
   private boolean resume;
   private Consumer<Path> picker;
   private String pickedFor;
   private boolean jump;

   public PhotosApp() {
      super("photos");
   }

   @Override
   public String name() {
      return Tx.t("Photos", "Fotos");
   }

   @Override
   public boolean fixed() {
      return true;
   }

   @Override
   public boolean fullscreen() {
      return this.shown;
   }

   @Override
   public boolean landscape() {
      return this.across && this.shown;
   }

   @Override
   public String category() {
      return Tx.t("Photo & video", "Foto und Video");
   }

   @Override
   public String about() {
      return Tx.t("Everything you shot with the camera, large and ready to share.", "Alles, was du mit der Kamera aufgenommen hast, groß und zum Teilen.");
   }

   @Override
   public void opened() {
      Shots.refresh();
      this.close(false);
      this.scroll.top();
   }

   @Override
   public void closed() {
      this.stopMovie();
      this.shown = false;
      this.across = false;
      this.picker = null;
      this.pickedFor = null;
   }

   /** Laesst den Spieler ein Foto aussuchen und kehrt danach in die App zurueck. */
   public void pick(String app, Consumer<Path> to) {
      Phone.os.open(this);
      this.kind = 1;
      this.picker = to;
      this.pickedFor = app;
   }

   /** Zeigt gleich die neueste Aufnahme. */
   public void latest() {
      this.kind = 0;
      this.jump = true;
   }

   private List<Shot> list() {
      List<Shot> all = Shots.all();
      if (this.kind == 0 && this.picker == null) {
         return all;
      }

      boolean film = this.kind == 2 && this.picker == null;
      List<Shot> out = new ArrayList<>();

      for (Shot s : all) {
         if (s.film() == film) {
            out.add(s);
         }
      }

      return out;
   }

   @Override
   public boolean back() {
      if (this.shown) {
         if (this.across) {
            this.across = false;
         } else {
            this.close(true);
         }

         return true;
      }

      if (this.picker != null) {
         String app = this.pickedFor;
         this.picker = null;
         Phone.os.open(app);
         return true;
      }

      return false;
   }

   private void open(Shot s, float x, float y) {
      this.open = s;
      this.shown = true;
      this.bars = true;
      this.fromX = x;
      this.fromY = y;
      this.grow.jump(0.0F);
      this.slide.jump(0.0F);
      this.reset();
      Sounds.play(Sounds.TICK);
   }

   private void reset() {
      this.zoom = 1.0F;
      this.panX = 0.0F;
      this.panY = 0.0F;
   }

   private void close(boolean moving) {
      this.shown = false;
      this.across = false;
      this.reset();
      this.stopMovie();
      if (!moving) {
         this.grow.jump(0.0F);
         this.open = null;
      }
   }

   private void stopMovie() {
      if (this.movie != null) {
         this.movie.close();
         this.movie = null;
      }

      this.playing = null;
   }

   @Override
   public void tick() {
      // Steckt das Handy in der Tasche, laeuft kein Video weiter.
      if (this.movie != null && Phone.mode() == Phone.Mode.AWAY && this.movie.playing()) {
         this.movie.play(false);
      }
   }

   @Override
   public boolean wheel(float steps) {
      if (!this.shown || this.open == null) {
         return false;
      }

      if (this.open.film()) {
         this.step(steps > 0.0F ? -1 : 1);
         return true;
      }

      this.zoom = Math.max(1.0F, Math.min(6.0F, this.zoom * (float)Math.pow(1.2, steps)));
      if (this.zoom < 1.05F) {
         this.reset();
      }

      return true;
   }

   @Override
   public boolean drop(List<Path> files) {
      if (this.picker != null) {
         return false;
      }

      List<Path> good = Pick.pictures(files);
      if (!good.isEmpty()) {
         this.close(true);
         Shots.keep(good);
      }

      return true;
   }

   @Override
   public boolean key(int scancode, boolean down) {
      if (!down || !this.shown) {
         return false;
      }

      if (scancode == 80 || scancode == 79) {
         this.step(scancode == 80 ? -1 : 1);
         return true;
      }

      if (scancode == 44 && this.movie != null) {
         this.movie.play(!this.movie.playing());
         return true;
      }

      return false;
   }

   /** Blaettert zur Nachbaraufnahme. */
   @Override
   public boolean page(int by, boolean again) {
      if (this.shown && !again) {
         this.step(by);
      }

      return this.shown;
   }

   private void step(int way) {
      List<Shot> l = this.list();
      int to = l.indexOf(this.open) + way;
      if (this.open != null && to >= 0 && to < l.size() && Math.abs(this.slide.pos) < 40.0F) {
         this.open = l.get(to);
         this.slide.jump(way * (this.landscape() ? Canvas.H : Canvas.W));
         this.reset();
         this.stopMovie();
      }
   }

   // ------------------------------------------------------------ Uebersicht

   @Override
   public void draw(Ui ui) {
      Canvas c = ui.c;
      List<Shot> l = this.list();
      if (this.jump && Shots.loaded() && !l.isEmpty()) {
         this.jump = false;
         this.open(l.get(0), Canvas.W * 0.5F - CELL * 0.5F, Canvas.H * 0.5F - CELL * 0.5F);
      }

      if (this.open != null && !l.contains(this.open)) {
         this.close(false);
      }

      this.grow.step(this.shown ? 1.0F : 0.0F, 17.0F, ui.dt);
      if (!this.shown && this.grow.pos < 0.01F) {
         this.open = null;
      }

      boolean covered = this.shown && this.grow.pos > 0.995F;
      if (!covered || !this.landscape() && this.open == null) {
         boolean was = ui.passive;
         ui.passive = was || this.shown;
         this.overview(ui, l);
         ui.passive = was;
      }

      if (this.open != null) {
         this.viewer(ui, l);
      }
   }

   private void overview(Ui ui, List<Shot> l) {
      Canvas c = ui.c;
      c.rect(0.0F, 0.0F, ui.width(), ui.height(), 0.0F, Look.bg());
      if (this.landscape()) {
         return;
      }

      if (l.isEmpty() && Shots.loaded()) {
         ui.empty(
            Icon.IMAGE,
            this.kind == 2 ? Tx.t("No videos yet", "Noch keine Videos") : Tx.t("No photos yet", "Noch keine Fotos"),
            Tx.t("Open the camera and shoot something.", "Öffne die Kamera und nimm etwas auf."),
            430.0F
         );
         if (ui.button(Ui.id("photos-camera"), Tx.t("Open camera", "Kamera öffnen"), Icon.CAMERA, 105.0F, 520.0F, 180.0F, 46.0F, Ui.PRIMARY, true)) {
            Phone.os.open("camera");
         }
      }

      int rows = (l.size() + 2) / 3;
      ui.beginScroll(this.scroll, 0.0F, TOP, Canvas.W, Canvas.H - TOP, rows * (CELL + 2.0F) + 40.0F);

      for (int i = 0; i < l.size(); i++) {
         float x = i % 3 * (CELL + 2.0F);
         float y = i / 3 * (CELL + 2.0F);
         if (!c.shows(x, y, CELL, CELL)) {
            continue;
         }

         Shot s = l.get(i);
         int id = Ui.id("photos-cell", i);
         boolean hit = ui.tap(id, x, y, CELL, CELL);
         Tex t = Shots.picture(s, 300);
         c.rect(x, y, CELL, CELL, 0.0F, Look.raised());
         if (t != null) {
            c.cover(t, x, y, CELL, CELL, 0.0F, true);
         }

         if (s.film()) {
            c.vertical(x, y + CELL - 34.0F, CELL, 34.0F, 0.0F, 0x00000000, 0x8C000000);
            c.icon(Icon.VIDEO, x + 16.0F, y + CELL - 13.0F, 17.0F, Look.WHITE);
         }

         float p = ui.press(id);
         if (p > 0.01F) {
            c.rect(x, y, CELL, CELL, 0.0F, Look.alpha(0xFF000000, p * 0.25F));
         }

         if (hit) {
            if (this.picker != null) {
               Consumer<Path> to = this.picker;
               String app = this.pickedFor;
               this.picker = null;
               Phone.os.open(app);
               to.accept(s.file());
            } else {
               this.open(s, x, TOP + y - this.scroll.pos);
            }
         }
      }

      ui.endScroll();
      c.rect(0.0F, 0.0F, Canvas.W, TOP - 4.0F, 0.0F, Look.alpha(Look.bg(), 0.96F));
      if (this.picker != null) {
         c.bold(28.0F, Tx.t("Choose a photo", "Foto auswählen"), 20.0F, 92.0F, Look.text());
         if (ui.button(Ui.id("photos-cancel"), Tx.t("Cancel", "Abbrechen"), 20.0F, 112.0F, 110.0F, 36.0F, Ui.SECONDARY)) {
            this.back();
         }

         return;
      }

      c.bold(32.0F, this.name(), 20.0F, 92.0F, Look.text());
      long films = Shots.all().stream().filter(Shot::film).count();
      long photos = Shots.all().size() - films;
      c.right(
         Face.TEXT,
         13.5F,
         photos + (photos == 1L ? Tx.t(" photo", " Foto") : Tx.t(" photos", " Fotos")) + " · " + films + (films == 1L ? " Video" : Tx.t(" videos", " Videos")),
         Canvas.W - 20.0F,
         91.0F,
         Look.sub()
      );
      this.kind = ui.segments(
         Ui.id("photos-kind"), new String[]{Tx.t("All", "Alle"), Tx.t("Photos", "Fotos"), "Videos"}, this.kind, 20.0F, 112.0F, Canvas.W - 40.0F
      );
   }

   // ------------------------------------------------------------ Gross

   private void viewer(Ui ui, List<Shot> l) {
      Canvas c = ui.c;
      float w = ui.width();
      float h = ui.height();
      float k = Ui.ease(this.grow.pos);
      boolean live = this.shown;
      boolean was = ui.passive;
      ui.passive = was || !live;
      c.rect(0.0F, 0.0F, w, h, 0.0F, Look.alpha(0xFF000000, k));
      int at = l.indexOf(this.open);
      boolean held = ui.drag(VIEW, 0.0F, 44.0F, w, h - 44.0F - (this.bars ? 96.0F : 26.0F));
      float shift = 0.0F;
      float fall = 0.0F;
      if (this.zoom > 1.0F) {
         if (held && ui.dragging()) {
            this.panX += ui.dragX() - this.grabX;
            this.panY += ui.dragY() - this.grabY;
         }

         this.grabX = held ? ui.dragX() : 0.0F;
         this.grabY = held ? ui.dragY() : 0.0F;
      } else if (held && ui.dragging()) {
         shift = ui.dragX();
         if (at == 0 && shift > 0.0F || at == l.size() - 1 && shift < 0.0F) {
            shift *= 0.35F;
         }

         fall = Math.abs(ui.dragY()) > Math.abs(ui.dragX()) * 1.4F ? Math.max(0.0F, ui.dragY()) : 0.0F;
         if (fall > 0.0F) {
            shift = 0.0F;
         }
      }

      if (ui.dropped(VIEW) && this.zoom <= 1.0F) {
         float dx = ui.dragX();
         float dy = ui.dragY();
         if (dy > 110.0F && dy > Math.abs(dx) * 1.4F) {
            this.close(true);
         } else if (dx < -70.0F || ui.dropSpeedX() < -500.0F) {
            this.turn(l, at, 1, dx, w);
         } else if (dx > 70.0F || ui.dropSpeedX() > 500.0F) {
            this.turn(l, at, -1, dx, w);
         } else if (Math.abs(dx) > 1.0F) {
            this.slide.jump(dx);
         }
      } else if (ui.tappedOn(VIEW)) {
         if (this.open != null && this.open.film() && this.movie != null) {
            this.movie.play(!this.movie.playing());
            this.bars = true;
         } else {
            this.bars = !this.bars;
         }
      }

      if (this.open == null) {
         ui.passive = was;
         return;
      }

      this.slide.step(0.0F, 16.0F, ui.dt);
      float off = shift + this.slide.pos;
      at = l.indexOf(this.open);
      if (Math.abs(off) > 1.0F) {
         int side = off > 0.0F ? at - 1 : at + 1;
         if (side >= 0 && side < l.size()) {
            this.place(ui, l.get(side), off - Math.signum(off) * (w + 18.0F), 0.0F, k, false);
         }
      } else if (live && at + 1 < l.size()) {
         // Das naechste schon laden, damit Blaettern ohne Warten geht.
         Shots.picture(l.get(at + 1), SIDE);
      }

      this.place(ui, this.open, off, fall, k, true);
      float shownBars = ui.anim(Ui.id("photos-bars"), this.bars && live ? 1.0F : 0.0F, 16.0F) * k;
      if (shownBars > 0.01F) {
         c.push();
         c.alpha(shownBars);
         ui.passive = was || !live || !this.bars;
         this.bars(ui, w, h);
         c.pop();
      }

      ui.passive = was;
   }

   private void turn(List<Shot> l, int at, int way, float dx, float w) {
      int to = at + way;
      if (to < 0 || to >= l.size()) {
         this.slide.jump(dx * 0.35F);
         return;
      }

      this.open = l.get(to);
      this.slide.jump(dx + way * (w + 18.0F));
      this.reset();
      this.stopMovie();
   }

   /** Zeichnet eine Aufnahme eingepasst; die offene waechst aus ihrer Kachel heraus. */
   private void place(Ui ui, Shot s, float off, float fall, float k, boolean main) {
      Canvas c = ui.c;
      float w = ui.width();
      float h = ui.height();
      Tex t = Shots.picture(s, main ? SIDE : 300);
      Tex quick = t != null ? t : Shots.picture(s, 300);
      if (main && s.film() && this.shown && Movie.possible()) {
         if (this.movie == null || !s.equals(this.playing)) {
            if (Math.abs(this.slide.pos) < 60.0F && this.grow.pos > 0.7F) {
               this.stopMovie();
               this.movie = Movie.open(s.file());
               this.playing = s;
            }
         } else if (this.movie.picture() != null) {
            quick = this.movie.picture();
         }
      }

      if (quick == null) {
         ui.spinner(w * 0.5F + off, h * 0.5F, 13.0F, 0xB3FFFFFF);
         return;
      }

      float aspect = quick.width / (float)quick.height;
      float room = this.landscape() ? h : h - 44.0F;
      float fw = Math.min(w, room * aspect);
      float fh = fw / aspect;
      float fx = (w - fw) * 0.5F;
      float fy = (h - fh) * 0.5F;
      float x = main ? this.fromX + (fx - this.fromX) * k : fx;
      float y = main ? this.fromY + (fy - this.fromY) * k : fy;
      float pw = main ? CELL + (fw - CELL) * k : fw;
      float ph = main ? CELL + (fh - CELL) * k : fh;
      c.push();
      c.translate(off, fall * 0.8F);
      float z = 1.0F - Math.min(0.25F, fall / 900.0F);
      if (main && this.zoom > 1.0F) {
         z = ui.anim(Ui.id("photos-zoom"), this.zoom, 18.0F);
         float mx = Math.max(0.0F, (fw * z - w) * 0.5F);
         float my = Math.max(0.0F, (fh * z - h) * 0.5F);
         this.panX = Math.max(-mx, Math.min(mx, this.panX));
         this.panY = Math.max(-my, Math.min(my, this.panY));
         c.translate(this.panX, this.panY);
      } else if (main) {
         z *= ui.anim(Ui.id("photos-zoom"), 1.0F, 18.0F);
      }

      c.scale(z, w * 0.5F, h * 0.5F);
      c.cover(quick, x, y, pw, ph, 0.0F, true);
      c.pop();
      if (main && s.film() && this.movie != null && this.movie.failed()) {
         c.centered(Face.BOLD, 15.0F, Tx.t("This video cannot be played.", "Dieses Video lässt sich nicht abspielen."), w * 0.5F, h * 0.5F, Look.WHITE);
      } else if (main && s.film() && this.movie != null && this.movie.ready() && !this.movie.playing()) {
         c.circle(w * 0.5F + off, h * 0.5F, 34.0F, 0x8C0B0C12);
         c.icon(Icon.PLAY, w * 0.5F + off + 2.0F, h * 0.5F, 30.0F, Look.WHITE);
      }
   }

   private void bars(Ui ui, float w, float h) {
      Canvas c = ui.c;
      if (!this.landscape()) {
         c.vertical(0.0F, 0.0F, w, 118.0F, 0.0F, 0xB3000000, 0x00000000);
         if (ui.iconButton(Ui.id("photos-back"), Icon.BACK, 26.0F, 74.0F, 24.0F, Look.WHITE, 0)) {
            this.close(true);
         }

         c.centered(Face.BOLD, 15.0F, Tx.when(this.open.time()), w * 0.5F, 74.0F, Look.WHITE);
      }

      c.vertical(0.0F, h - 150.0F, w, 150.0F, 0.0F, 0x00000000, 0xCC000000);
      float y = h - 50.0F;
      Movie m = this.movie;
      if (this.open.film() && m != null && m.ready() && m.length() > 0.0) {
         float at = (float)Math.min(1.0, m.position() / m.length());
         int id = Ui.id("photos-time");
         float wide = w - 148.0F;
         float now = ui.slider(id, at, 74.0F, y - 44.0F, wide);
         if (ui.dragging() && Math.abs(now - at) > 0.002F) {
            m.seek(now * m.length());
         } else if (ui.tappedOn(id)) {
            m.seek(now * m.length());
         }

         c.centered(Face.TEXT, 12.5F, Tx.duration((long)m.position()), 38.0F, y - 41.0F, Look.WHITE);
         c.centered(Face.TEXT, 12.5F, Tx.duration(Math.round(m.length())), w - 38.0F, y - 41.0F, Look.WHITE);
      }

      List<Runnable> run = new ArrayList<>();
      List<Icon> icons = new ArrayList<>();
      if (!this.open.film() && !TARGETS.isEmpty()) {
         icons.add(Icon.SHARE);
         run.add(this::share);
      }

      if (!this.open.film()) {
         icons.add(Icon.WALL);
         Path file = this.open.file();
         run.add(() -> PhoneApps.SETTINGS.wallpaper(file));
      }

      icons.add(Icon.TURN);
      run.add(() -> this.across = !this.across);
      icons.add(Icon.FOLDER);
      run.add(() -> {
         Blaze3D.openPath(Shots.DIR);
         ui.toast(Tx.t("Folder opened on your PC", "Ordner auf dem PC geöffnet"));
      });
      icons.add(Icon.TRASH);
      run.add(this::askDelete);

      for (int i = 0; i < icons.size(); i++) {
         float x = w * (i + 0.5F) / icons.size();
         if (ui.iconButton(Ui.id("photos-do", i), icons.get(i), x, y, 25.0F, Look.WHITE, 0)) {
            run.get(i).run();
            break;
         }
      }
   }

   private void share() {
      Path file = this.open.file();
      Modal m = Modal.sheet(Tx.t("Share photo", "Foto teilen"));

      for (Target t : TARGETS) {
         App a = Phone.os.app(t.app());
         if (a != null && Phone.os.has(a)) {
            m.add(Tx.t(t.english(), t.german()), t.icon(), false, () -> t.send().accept(file));
         }
      }

      this.across = false;
      Phone.os.ask(m);
   }

   private void askDelete() {
      Shot s = this.open;
      this.across = false;
      Phone.os
         .ask(
            Modal.ask(
                  s.film() ? Tx.t("Delete video?", "Video löschen?") : Tx.t("Delete photo?", "Foto löschen?"),
                  Tx.t("The file is removed from your PC for good.", "Die Datei wird endgültig von deinem PC gelöscht.")
               )
               .add(Tx.t("Cancel", "Abbrechen"), null)
               .add(Tx.t("Delete", "Löschen"), null, true, () -> {
                  if (s.film()) {
                     this.stopMovie();
                  }

                  this.close(true);
                  Shots.delete(s);
               })
         );
   }
}
