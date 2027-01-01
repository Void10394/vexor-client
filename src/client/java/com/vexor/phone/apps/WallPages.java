package com.vexor.phone.apps;

import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.PhoneApps;
import com.vexor.phone.Prefs;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Rows;
import com.vexor.phone.ui.Spring;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import com.vexor.phone.ui.Walls;
import com.vexor.phone.ui.Walls.Wall;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import org.joml.Vector4f;

/** Hintergrund aussuchen: ein Bild vom PC, ein eigenes Foto, eigene Farben oder eine der Vorlagen. */
final class WallPages implements CropPage.Result {
   private static final Vector4f BLACK = new Vector4f(0.0F, 0.0F, 0.0F, 1.0F);
   /** Fertig zugeschnittene Bilder; sie bleiben auch dann, wenn das Original verschwindet. */
   private static final Path DIR = Data.DIR.resolve("hintergrund");
   private static final int MOST = 12;
   private static final float W = 106.0F;
   private static final float H = 190.0F;
   private static final int[] RAINBOW = {0xFFFF3B3B, 0xFFFFE23B, 0xFF3BFF5C, 0xFF3BF5FF, 0xFF3B5CFF, 0xFFF53BFF, 0xFFFF3B3B};
   private final SettingsApp app;
   private final Canvas helper = new Canvas("previews");
   private volatile List<Path> own = List.of();
   private boolean looked;
   private CropPage crop;
   /** Dieselbe Seite, bis sie ganz hinausgeglitten ist. */
   private CropPage sheet;
   private final Spring slide = new Spring(0.0F);

   private int style;
   private final float[][] hsb = new float[2][3];
   private int which;
   private final Tex[] small = new Tex[7];
   private final String[] drawn = new String[7];

   WallPages(SettingsApp app) {
      this.app = app;
   }

   // ------------------------------------------------------------ Uebersicht

   void look() {
      this.looked = true;
      Pictures.background(() -> {
         List<Path> found = new ArrayList<>();
         if (Files.isDirectory(DIR)) {
            try (Stream<Path> files = Files.list(DIR)) {
               files.filter(f -> f.getFileName().toString().endsWith(".jpg")).forEach(found::add);
            } catch (IOException e) {
               Data.LOG.warn("[Vexor] Hintergrund: Ordner nicht lesbar: {}", e.toString());
            }
         }

         found.sort(Comparator.comparing((Path f) -> f.getFileName().toString()).reversed());
         this.own = List.copyOf(found);
      });
   }

   void main(Ui ui, Rows r) {
      if (!this.looked) {
         this.look();
      }

      r.group(3);
      if (r.row(Icon.FOLDER, Look.BLUE, Tx.t("Picture from this PC", "Bild von diesem PC"), "")) {
         Pick.choose(this::edit);
      }

      if (r.row(Icon.IMAGE, 0xFF22B8A6, Tx.t("From Photos", "Aus „Fotos“"), "")) {
         PhoneApps.PHOTOS.pick(this.app.id, this::edit);
      }

      if (r.row(Icon.PALETTE, 0xFF8B5CF6, Tx.t("Your own colors", "Eigene Farben"), "")) {
         this.start();
         this.app.colors();
      }

      r.note(Tx.t("Or simply drag a picture onto the game while your phone is open.", "Oder zieh ein Bild einfach ins Spiel, solange dein Handy offen ist."));
      List<Path> mine = this.own;
      if (!mine.isEmpty()) {
         r.title(Tx.t("Your pictures", "Deine Bilder"));
         for (int i = 0; i < mine.size(); i++) {
            this.mine(ui, mine.get(i), i, 18.0F + i % 3 * (W + 18.0F), r.y() + i / 3 * (H + 18.0F));
         }

         r.space((mine.size() + 2) / 3 * (H + 18.0F));
      }

      r.title(Tx.t("From Vexor", "Von Vexor"));
      for (int i = 0; i < Walls.ALL.length; i++) {
         this.preset(ui, i, 18.0F + i % 3 * (W + 18.0F), r.y() + i / 3 * (H + 34.0F));
      }

      r.space((Walls.ALL.length + 2) / 3 * (H + 34.0F));
   }

   private void mine(Ui ui, Path file, int index, float x, float y) {
      Canvas c = ui.c;
      if (!c.shows(x, y, W, H)) {
         return;
      }

      int id = Ui.id("wall-own", index);
      boolean hit = ui.tap(id, x, y, W, H);
      boolean away = ui.tap(id + 3, x + W - 34.0F, y, 34.0F, 34.0F);
      boolean soft = Walls.soft(file.toString());
      Tex t = Pictures.file(file, soft ? 40 : 420);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.04F, x + W * 0.5F, y + H * 0.5F);
      c.rect(x, y, W, H, 18.0F, Look.raised());
      if (t != null) {
         c.cover(t, x, y, W, H, 18.0F, true);
         if (Walls.dark(file.toString())) {
            c.rect(x, y, W, H, 18.0F, Walls.DIM);
         }
      }

      this.mark(c, x, y, Prefs.photo.equals(file.toString()));
      c.circle(x + W - 16.0F, y + 16.0F, 11.0F, 0xA6000000);
      c.icon(Icon.CLOSE, x + W - 16.0F, y + 16.0F, 11.0F, Look.WHITE);
      c.pop();
      if (away) {
         Phone.os.ask(
            Modal.ask(Tx.t("Remove this picture?", "Dieses Bild entfernen?"), Tx.t("The original on your PC stays where it is.", "Das Original auf deinem PC bleibt, wo es ist."))
               .add(Tx.t("Cancel", "Abbrechen"), null)
               .add(Tx.t("Remove", "Entfernen"), null, true, () -> this.remove(file))
         );
      } else if (hit) {
         this.use(file);
      }
   }

   private void preset(Ui ui, int i, float x, float y) {
      Canvas c = ui.c;
      if (!c.shows(x, y, W, H + 30.0F)) {
         return;
      }

      int id = Ui.id("wall", i);
      if (ui.tap(id, x, y, W, H)) {
         Prefs.setHere("photo", "");
         Prefs.set("wallpaper", i);
         Sounds.play(Sounds.TICK);
      }

      c.push();
      c.scale(1.0F - ui.press(id) * 0.04F, x + W * 0.5F, y + H * 0.5F);
      c.opaque(Phone.os.walls.preview(this.helper, i), x, y, W, H, 18.0F, 0.0F, 0.08F, 1.0F, 0.91F, -1);
      this.mark(c, x, y, Prefs.wallpaper == i && Prefs.photo.isEmpty());
      c.pop();
      c.centered(Face.TEXT, 13.0F, Walls.ALL[i].name(), x + W * 0.5F, y + H + 14.0F, Look.sub());
   }

   private void mark(Canvas c, float x, float y, boolean on) {
      c.stroke(x, y, W, H, 18.0F, on ? 3.0F : 1.0F, on ? Look.accent : 0x24FFFFFF);
      if (on) {
         c.circle(x + W - 17.0F, y + H - 17.0F, 11.0F, Look.accent);
         c.icon(Icon.CHECK, x + W - 17.0F, y + H - 17.0F, 14.0F, Look.onAccent());
      }
   }

   private void use(Path file) {
      Prefs.setHere("photo", file.toString());
      Sounds.play(Sounds.TICK);
   }

   private void remove(Path file) {
      if (Prefs.photo.equals(file.toString())) {
         Prefs.setHere("photo", "");
      }

      List<Path> rest = new ArrayList<>(this.own);
      rest.remove(file);
      this.own = List.copyOf(rest);
      Pictures.background(() -> {
         try {
            Files.deleteIfExists(file);
         } catch (IOException e) {
            Data.LOG.warn("[Vexor] Hintergrund: Bild liess sich nicht loeschen: {}", e.toString());
         }
      });
   }

   // ------------------------------------------------------------ Zuschnitt

   boolean cropping() {
      return this.crop != null;
   }

   void edit(Path picture) {
      if (this.crop != null && this.crop.saving()) {
         return;
      }

      this.drop();
      this.crop = new CropPage(picture, this.helper);
      this.sheet = this.crop;
      Phone.os.ui.focus(null);
   }

   private void drop() {
      if (this.sheet != null) {
         this.sheet.close();
      }

      this.sheet = null;
      this.crop = null;
      this.slide.jump(0.0F);
   }

   /** Die App geht zu: nichts bleibt halb offen. */
   void leave() {
      if (this.crop != null && !this.crop.saving()) {
         this.drop();
      }
   }

   boolean wheel(float steps) {
      if (this.crop == null) {
         return false;
      }

      this.crop.wheel(steps);
      return true;
   }

   void overlay(Ui ui) {
      if (this.sheet == null) {
         return;
      }

      this.slide.step(this.crop != null ? 1.0F : 0.0F, 17.0F, ui.dt);
      if (this.crop == null && this.slide.pos < 0.004F) {
         this.drop();
         return;
      }

      boolean was = ui.passive;
      ui.passive = was || this.crop == null;
      ui.c.push();
      ui.c.translate(0.0F, (1.0F - this.slide.pos) * Canvas.H);
      this.sheet.draw(ui, this);
      ui.c.pop();
      ui.passive = was;
   }

   @Override
   public void cancel() {
      if (this.crop != null && !this.crop.saving()) {
         this.crop = null;
      }
   }

   @Override
   public void set(CropPage page) {
      page.saving(true);
      float x = page.x();
      float y = page.y();
      float zoom = page.zoom();
      Path to = DIR.resolve(System.currentTimeMillis() + (page.blur() ? Walls.SOFT : "") + (page.dim() ? Walls.DARK : "") + ".jpg");
      Pictures.background(() -> {
         boolean good;

         try {
            BufferedImage cut = Pictures.crop(Files.readAllBytes(page.source), x, y, zoom, (int)Canvas.W * Canvas.SCALE, (int)Canvas.H * Canvas.SCALE);
            good = cut != null;
            if (good) {
               Files.createDirectories(DIR);
               Files.write(to, Pictures.fine(cut, 0.93F));
            }
         } catch (IOException | RuntimeException | OutOfMemoryError e) {
            Data.LOG.warn("[Vexor] Hintergrund: Bild liess sich nicht zuschneiden: {}", e.toString());
            good = false;
         }

         boolean done = good;
         Minecraft.getInstance().execute(() -> this.finish(page, to, done));
      });
   }

   private void finish(CropPage page, Path file, boolean good) {
      page.saving(false);
      if (!good) {
         Phone.os.ui.toast(Tx.t("This picture could not be used.", "Dieses Bild ließ sich nicht übernehmen."));
         return;
      }

      List<Path> now = new ArrayList<>(this.own);
      now.add(0, file);
      this.own = List.copyOf(now);
      this.use(file);
      while (this.own.size() > MOST) {
         this.remove(this.own.get(this.own.size() - 1));
      }

      if (this.crop == page) {
         this.crop = null;
      }

      Phone.os.ui.toast(Tx.t("This is your new wallpaper", "Das ist jetzt dein Hintergrund"));
   }

   // ------------------------------------------------------------ Eigene Farben

   private void start() {
      Wall w = Walls.now();
      this.style = w.style();
      this.split(0, w.one());
      this.split(1, w.two());
      this.which = 0;
   }

   private void split(int i, int color) {
      Color.RGBtoHSB(color >> 16 & 255, color >> 8 & 255, color & 255, this.hsb[i]);
   }

   private int color(int i) {
      return 0xFF000000 | Color.HSBtoRGB(this.hsb[i][0], this.hsb[i][1], this.hsb[i][2]);
   }

   void colors(Ui ui, Rows r) {
      Canvas c = ui.c;
      float y = r.y();
      c.shadow(20.0F, y + 6.0F, 150.0F, 325.0F, 24.0F, 18.0F, 0x59000000);
      c.opaque(this.paint(0, this.style, 300, 650), 20.0F, y, 150.0F, 325.0F, 24.0F, 0.0F, 0.0F, 1.0F, 1.0F, -1);
      c.centered(Face.CLOCK, 38.0F, Tx.clock(), 95.0F, y + 66.0F, Look.WHITE);
      c.stroke(20.0F, y, 150.0F, 325.0F, 24.0F, 1.0F, 0x33FFFFFF);
      for (int i = 0; i < 6; i++) {
         float tx = 188.0F + i % 2 * 95.0F;
         float ty = y + i / 2 * 111.0F;
         int id = Ui.id("wall-style", i);
         if (ui.tap(id, tx, ty, 87.0F, 103.0F)) {
            this.style = i;
            Sounds.play(Sounds.TICK);
         }

         c.push();
         c.scale(1.0F - ui.press(id) * 0.04F, tx + 43.5F, ty + 51.5F);
         c.opaque(this.paint(1 + i, i, 174, 206), tx, ty, 87.0F, 103.0F, 17.0F, 0.0F, 0.0F, 1.0F, 1.0F, -1);
         c.stroke(tx, ty, 87.0F, 103.0F, 17.0F, i == this.style ? 3.0F : 1.0F, i == this.style ? Look.accent : 0x24FFFFFF);
         c.pop();
      }

      r.space(346.0F);
      y = r.y();
      this.which = ui.segments(Ui.id("wall-which"), new String[]{Tx.t("Color 1", "Farbe 1"), Tx.t("Color 2", "Farbe 2")}, this.which, 20.0F, y, Canvas.W - 40.0F);
      float[] v = this.hsb[this.which];
      int pure = 0xFF000000 | Color.HSBtoRGB(v[0], 1.0F, 1.0F);
      v[0] = this.track(ui, 0, Tx.t("Color", "Farbton"), v[0], y + 62.0F, RAINBOW, pure);
      int full = 0xFF000000 | Color.HSBtoRGB(v[0], v[1], 1.0F);
      v[1] = this.track(ui, 1, Tx.t("Strength", "Kräftigkeit"), v[1], y + 126.0F, new int[]{0xFFFFFFFF, 0xFF000000 | Color.HSBtoRGB(v[0], 1.0F, 1.0F)}, full);
      v[2] = this.track(ui, 2, Tx.t("Brightness", "Helligkeit"), v[2], y + 190.0F, new int[]{0xFF000000, full}, this.color(this.which));
      r.space(262.0F);
      if (ui.button(Ui.id("wall-use"), Tx.t("Use these colors", "Festlegen"), 20.0F, r.y(), Canvas.W - 40.0F, 50.0F, Ui.PRIMARY)) {
         Data.put("settings", "wallStyle", this.style);
         Data.put("settings", "wallOne", this.color(0));
         Data.put("settings", "wallTwo", this.color(1));
         Prefs.setHere("photo", "");
         Prefs.set("wallpaper", Walls.OWN);
         ui.toast(Tx.t("This is your new wallpaper", "Das ist jetzt dein Hintergrund"));
      }

      r.space(66.0F);
   }

   /** Rechnet eine Vorschau nur dann neu, wenn sich etwas geaendert hat. */
   private Tex paint(int slot, int style, int w, int h) {
      String want = style + "|" + this.color(0) + "|" + this.color(1);
      if (this.small[slot] == null) {
         this.small[slot] = Tex.target("own wallpaper " + slot, w, h, false);
      }

      if (!want.equals(this.drawn[slot])) {
         this.drawn[slot] = want;
         this.helper.begin(this.small[slot]);
         this.helper.wallpaper(style, this.color(0), this.color(1), 3.0F, null);
         this.helper.end(BLACK);
      }

      return this.small[slot];
   }

   /** Regler mit Farbverlauf. */
   private float track(Ui ui, int index, String name, float value, float y, int[] colors, int knob) {
      Canvas c = ui.c;
      float x = 24.0F;
      float w = Canvas.W - 48.0F;
      float h = 26.0F;
      int id = Ui.id("wall-track", index);
      if (ui.drag(id, x - 8.0F, y + 8.0F, w + 16.0F, h + 16.0F) || ui.tappedOn(id)) {
         value = Math.max(0.0F, Math.min(1.0F, (ui.pointerX() - x - h * 0.5F) / (w - h)));
      }

      c.text(13.0F, name, x + 2.0F, y + 6.0F, Look.sub());
      float top = y + 15.0F;
      c.rect(x, top, h, h, h * 0.5F, colors[0]);
      c.rect(x + w - h, top, h, h, h * 0.5F, colors[colors.length - 1]);
      float each = (w - h) / (colors.length - 1);
      for (int i = 0; i + 1 < colors.length; i++) {
         c.horizontal(x + h * 0.5F + i * each, top, each + (i + 2 < colors.length ? 0.5F : 0.0F), h, 0.0F, colors[i], colors[i + 1]);
      }

      c.stroke(x, top, w, h, h * 0.5F, 1.0F, 0x2EFFFFFF);
      float kx = x + h * 0.5F + (w - h) * value;
      float ky = top + h * 0.5F;
      c.shadow(kx - 16.0F, ky - 14.0F, 32.0F, 32.0F, 16.0F, 7.0F, 0x73000000);
      c.circle(kx, ky, 16.0F, Look.WHITE);
      c.circle(kx, ky, 12.5F, knob);
      return value;
   }
}
