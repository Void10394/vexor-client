package com.vexor.phone.ui;

import com.vexor.phone.gfx.Art;
import com.vexor.phone.gfx.Canvas;
import java.nio.file.Path;
import java.util.List;

/** Eine App auf dem Handy. Sie zeichnet sich in jedem Bild ganz neu, solange sie zu sehen ist. */
public abstract class App {
   public final String id;

   protected App(String id) {
      this.id = id;
   }

   public abstract String name();

   /** Die Kachel allein; beim Oeffnen einer App dehnt sie sich zur ganzen Karte. */
   public final void backdrop(Canvas c, float x, float y, float w, float h, float r) {
      int[] t = Art.tile(this.id);
      c.tile(x, y, w, h, r, t[0], t[1]);
   }

   /** Das Zeichen auf der Kachel, in ein Quadrat der Kantenlaenge s. */
   public final void glyph(Canvas c, float x, float y, float s) {
      c.stamp(this.id, x, y, s);
   }

   /** Das Symbol als Quadrat der Kantenlaenge s. */
   public final void icon(Canvas c, float x, float y, float s) {
      this.backdrop(c, x, y, s, s, s * 0.27F);
      this.glyph(c, x, y, s);
   }

   public abstract void draw(Ui ui);

   /** Kurzer Text fuer den App Store. */
   public String about() {
      return "";
   }

   public String category() {
      return "";
   }

   /** Fest eingebaut: immer da, nicht entfernbar. */
   public boolean fixed() {
      return false;
   }

   public void opened() {
   }

   public void closed() {
   }

   /** Zurueck innerhalb der App; false = es gibt nichts zurueck, dann schliesst sie sich. */
   public boolean back() {
      return false;
   }

   /** Taste der Tastatur, wenn kein Textfeld offen ist. */
   public boolean key(int scancode, boolean down) {
      return false;
   }

   /** Maustaste, waehrend die Maus dem Spiel gehoert (siehe Phone.aim): 1 = links, 2 = Mitte. */
   public void click(int button) {
   }

   /** Mausrad; false = es rollt wie ueblich die Liste unter dem Zeiger. */
   public boolean wheel(float steps) {
      return false;
   }

   /**
    * Die Tasten zum Blaettern, auch waehrend man mit dem Handy in der Hand weiterspielt.
    *
    * @param by 1 = weiter, -1 = zurueck
    * @param again die Taste ist noch vom letzten Mal unten
    * @return false = es rollt wie ueblich die Liste, die gerade zu sehen ist
    */
   public boolean page(int by, boolean again) {
      return false;
   }

   /** Eine App zum Zuschauen: Wer sie mit in die Hand nimmt, erfaehrt anfangs, mit welchen Tasten er blaettert. */
   public boolean feed() {
      return false;
   }

   /** Dateien, die der Spieler mit der Maus ins Spiel zieht, waehrend die App offen ist; false = damit kann sie nichts anfangen. */
   public boolean drop(List<Path> files) {
      return false;
   }

   /** Zwanzigmal je Sekunde, auch wenn die App nicht zu sehen ist. */
   public void tick() {
   }

   public int badge() {
      return 0;
   }

   /** Spiele, Kamera und Videos fuellen den ganzen Bildschirm und wollen helle Statuszeichen. */
   public boolean fullscreen() {
      return false;
   }

   /** Farbe von Uhr und Statuszeichen, solange die App offen ist; 0 = so wie es zum hellen oder dunklen Handy passt. */
   public int status() {
      return 0;
   }

   /** Quer gehaltenes Handy: die App zeichnet dann in 844 x 390 Punkten. */
   public boolean landscape() {
      return false;
   }

   /** Unterkante kurzer Meldungen; Apps schieben sie hoch, wenn dort etwas Wichtiges steht. */
   public float toastBottom() {
      return this.landscape() ? 366.0F : 770.0F;
   }
}
