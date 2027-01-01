package com.vexor.phone.ui;

import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Prefs;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import org.joml.Vector4f;

/** Hintergrundbilder: einmal gerechnet, danach nur noch gezeigt. Dazu eine weiche Kopie fuer Flaechen aus mattem Glas. */
public final class Walls {
   public record Wall(String english, String german, int style, int one, int two) {
      public String name() {
         return Tx.t(this.english, this.german);
      }
   }

   public static final Wall[] ALL = {
      new Wall("Night", "Nacht", 0, 0xFF2F5A8C, 0xFF1B2A44), new Wall("Northern Lights", "Nordlicht", 1, 0xFF2BFFB0, 0xFF6A6BFF),
      new Wall("Crystal", "Kristall", 2, 0xFF8FA0FF, 0xFF3A1F9E), new Wall("Ember Dunes", "Glutdünen", 3, 0xFFFFB38A, 0xFFB02A6B),
      new Wall("Grid", "Raster", 4, 0xFFFF5CC8, 0xFF7A5CFF), new Wall("Lagoon", "Lagune", 0, 0xFF12C2C2, 0xFF2563EB),
      new Wall("Amethyst", "Amethyst", 2, 0xFFF0A8FF, 0xFF6B1FA0), new Wall("Polar Dunes", "Eisdünen", 3, 0xFFCFE8FF, 0xFF1E3A8A),
      new Wall("Graphite", "Graphit", 5, 0xFF4A4F63, 0xFF1A1C26), new Wall("Plum", "Pflaume", 5, 0xFF8B5CF6, 0xFF2E1065),
      new Wall("Void", "Leere", 0, 0xFF5B5BFF, 0xFFB14BFF)
   };
   /** Statt einer Nummer aus {@link #ALL}: selbst gemischte Farben. */
   public static final int OWN = 100;
   /** So viel dunkler wird ein Bild auf Wunsch. */
   public static final int DIM = 0x73000000;
   /** Endungen im Dateinamen eigener Bilder: weichgezeichnet, abgedunkelt. Die Datei selbst bleibt scharf. */
   public static final String SOFT = "-weich";
   public static final String DARK = "-dunkel";
   private static final Vector4f BLACK = new Vector4f(0.0F, 0.0F, 0.0F, 1.0F);
   private final Tex[] small = new Tex[ALL.length];
   private Tex sharp;
   private Tex soft;
   private String shown = "";

   public Tex sharp() {
      return this.sharp;
   }

   public Tex soft() {
      return this.soft;
   }

   public static boolean soft(String file) {
      return file.endsWith(SOFT + ".jpg") || file.endsWith(SOFT + DARK + ".jpg");
   }

   public static boolean dark(String file) {
      return file.endsWith(DARK + ".jpg");
   }

   /** Der gewaehlte Hintergrund ohne Bild. */
   public static Wall now() {
      if (Prefs.wallpaper != OWN) {
         return ALL[Math.floorMod(Prefs.wallpaper, ALL.length)];
      }

      JsonObject s = Data.section(Data.mine, "settings");
      return new Wall(
         "", "", (int)Math.max(0L, Math.min(5L, Data.number(s, "wallStyle", 0L))), (int)Data.number(s, "wallOne", ALL[0].one), (int)Data.number(s, "wallTwo", ALL[0].two)
      );
   }

   /** Vor dem Zeichnen der Oberflaeche: rechnet nur, wenn sich die Auswahl geaendert hat. */
   void ensure(Canvas c) {
      String file = Prefs.photo;
      Wall w = file.isEmpty() ? now() : null;
      String want = w != null ? w.style + "|" + w.one + "|" + w.two : file;
      if (this.sharp != null && want.equals(this.shown)) {
         return;
      }

      Tex photo = file.isEmpty() ? null : Pictures.wallpaper(file);
      boolean loading = !file.isEmpty() && photo == null && !Pictures.wallpaperFailed(file);
      if (loading && this.sharp != null) {
         // Bis das neue Bild da ist, bleibt das alte.
         return;
      }

      if (this.sharp == null) {
         this.sharp = Tex.target("wallpaper", (int)Canvas.W * Canvas.SCALE, (int)Canvas.H * Canvas.SCALE, false);
         this.soft = Tex.target("wallpaper soft", (int)Canvas.W / 2, (int)Canvas.H / 2, false);
      }

      this.shown = loading ? "" : want;
      c.begin(this.sharp);
      if (photo != null) {
         c.cover(photo, 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, true);
         if (dark(file)) {
            c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, DIM);
         }
      } else {
         w = now();
         c.wallpaper(w.style, w.one, w.two, 3.0F, null);
      }

      c.end(BLACK);
      this.blur(c);
      if (photo != null && soft(file)) {
         c.begin(this.sharp);
         c.opaque(this.soft, 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, -1);
         c.end(BLACK);
         this.blur(c);
      }
   }

   private void blur(Canvas c) {
      c.begin(this.soft);
      c.wallpaper(100, -1, 0, 0.0F, this.sharp);
      c.end(BLACK);
   }

   /** Kleine Vorschau fuer die Auswahl. */
   public Tex preview(Canvas helper, int index) {
      if (this.small[index] == null) {
         Wall w = ALL[index];
         this.small[index] = Tex.target("wallpaper " + index, 260, 562, false);
         helper.begin(this.small[index]);
         helper.wallpaper(w.style, w.one, w.two, 3.0F, null);
         helper.end(BLACK);
      }

      return this.small[index];
   }
}
