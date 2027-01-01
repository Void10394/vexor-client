package com.vexor.phone.ui;

import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import java.util.ArrayList;
import java.util.List;

/**
 * Bedienung des Handys. Apps zeichnen sich in jedem Bild neu und fragen dabei, ob sie beruehrt wurden.
 *
 * Alle beruehrbaren Felder melden sich beim Zeichnen an. Ein Druck gilt dem obersten Feld des letzten Bildes an dieser Stelle,
 * deshalb gehen Beruehrungen nie durch ein Fenster hindurch auf das, was darunter liegt.
 */
public final class Ui {
   private static final int TAP = 0;
   private static final int DRAG = 1;
   private static final int SCROLL = 2;
   private static final int BLOCK = 3;

   private static final class Zone {
      int id;
      int kind;
      float x0;
      float y0;
      float x1;
      float y1;
      Scroll scroll;
      /** Sichtbare Hoehe des Rollbereichs, in den Richtungen der App. */
      float room;
   }

   /** Wer die echte Tastatur bekommt, solange kein eigenes Textfeld offen ist: zum Beispiel eine Webseite. */
   public interface Typist {
      /** Wird dort gerade geschrieben? Dann gehoeren ihm alle Tasten ausser Escape. */
      boolean writing();

      void type(int codepoint);

      void paste(String text);

      /**
       * Taste nach ihrem Platz (scancode) und ihrem Zeichen (keycode), dazu Alt 1, Strg 2, Umschalt 8.
       *
       * @param again sie ist noch vom letzten Mal unten und wiederholt sich nur
       * @return false, wenn sie ihm nichts bedeutet
       */
      boolean key(int scancode, int keycode, int mods, boolean down, boolean again);
   }

   public final Canvas c = new Canvas("ui");
   private Typist typist;
   private Typist coming;
   public float dt;
   /** Sekunden fuer laufende Bewegungen; beginnt jede Stunde von vorn, sonst wuerden sie nach langem Spielen ruckeln. */
   public float time;
   private double clock;
   private List<Zone> zones = new ArrayList<>();
   private List<Zone> before = new ArrayList<>();
   private int count;
   private int countBefore;
   private float x;
   private float y;
   private boolean down;
   private boolean dragging;
   private float startX;
   private float startY;
   private float lastX;
   private float lastY;
   private float speedX;
   private float speedY;
   private long downAt;
   private int hot;
   private int hotKind;
   private Scroll hotScroll;
   private int tapped;
   private int longPressed;
   private boolean longDone;
   private int released;
   private float releasedX;
   private float releasedY;
   private float releasedVx;
   private float releasedVy;
   private final Int2FloatOpenHashMap values = new Int2FloatOpenHashMap();
   private Field focus;
   private long focusAt;
   private String toast = "";
   private float toastLeft;
   /** Hoehe der eingeblendeten Tastatur; Apps halten diesen Platz frei. */
   public float keyboard;
   /** Quer gehaltenes Handy: Fingerwege zaehlen dann in den Richtungen der App. */
   public boolean turned;
   /** Der Bereich zum Rollen, in dem gerade gezeichnet wird. */
   private Scroll inside;
   private Field lifted;
   /** Nur zeichnen, nicht bedienen: gilt fuer alles, was unter einer offenen App oder einem Fenster liegt. */
   public boolean passive;

   public Ui() {
      this.values.defaultReturnValue(Float.NaN);
   }

   public static int id(String name) {
      return name.hashCode() | 1;
   }

   public static int id(String name, int index) {
      return (name.hashCode() * 31 + index * 7919) | 1;
   }

   // ------------------------------------------------------------ Eingaben

   public void press(float px, float py) {
      this.x = this.lastX = this.startX = px;
      this.y = this.lastY = this.startY = py;
      this.down = true;
      this.dragging = false;
      this.longDone = false;
      this.speedX = 0.0F;
      this.speedY = 0.0F;
      this.downAt = System.nanoTime();
      this.hot = 0;
      this.hotKind = BLOCK;
      this.hotScroll = null;

      for (int i = this.countBefore - 1; i >= 0; i--) {
         Zone z = this.before.get(i);
         if (px >= z.x0 && px < z.x1 && py >= z.y0 && py < z.y1) {
            if (z.kind == SCROLL) {
               if (this.hotScroll == null) {
                  this.hotScroll = z.scroll;
                  z.scroll.held = true;
                  z.scroll.velocity = 0.0F;
                  z.scroll.goal = Float.NaN;
               }

               if (this.hot == 0) {
                  continue;
               }

               break;
            }

            if (this.hot == 0) {
               this.hot = z.id;
               this.hotKind = z.kind;
               if (z.kind != TAP) {
                  break;
               }
            }

            if (this.hotScroll != null || z.kind == BLOCK) {
               break;
            }
         }
      }
   }

   public void move(float px, float py) {
      float dx = px - this.x;
      float dy = py - this.y;
      this.x = px;
      this.y = py;
      if (!this.down) {
         return;
      }

      if (!this.dragging && Math.hypot(px - this.startX, py - this.startY) > 7.0) {
         this.dragging = true;
         if (this.hotKind == TAP && this.hotScroll != null) {
            this.hot = 0;
         }
      }

      if (this.dragging && this.hotScroll != null && this.hotKind != DRAG) {
         this.hotScroll.drag(this.turned ? -dx : dy);
      }
   }

   /** Aus dem Tipp ist etwas anderes geworden, zum Beispiel ein Blaettern: das Feld darunter bekommt nichts mehr. */
   public void letTap() {
      if (this.hotKind == TAP) {
         this.hot = 0;
      }
   }

   public void release(float px, float py) {
      this.move(px, py);
      if (!this.down) {
         return;
      }

      this.down = false;
      if (this.hotScroll != null) {
         if (this.dragging && this.hotKind != DRAG) {
            this.hotScroll.release(this.turned ? -this.speedX : this.speedY);
         } else {
            this.hotScroll.held = false;
            if (this.hotScroll.page > 0.0F) {
               this.hotScroll.release(0.0F);
            }
         }
      }

      if (this.hot != 0) {
         if (this.hotKind == DRAG) {
            this.released = this.hot;
            this.releasedX = px - this.startX;
            this.releasedY = py - this.startY;
            this.releasedVx = this.speedX;
            this.releasedVy = this.speedY;
         }

         if (!this.longDone && this.inside(this.hot, px, py) && (this.hotKind == TAP || !this.dragging)) {
            this.tapped = this.hot;
         }
      }

      this.hot = 0;
      this.hotScroll = null;
   }

   public void wheel(float steps) {
      for (int i = this.countBefore - 1; i >= 0; i--) {
         Zone z = this.before.get(i);
         if (this.x >= z.x0 && this.x < z.x1 && this.y >= z.y0 && this.y < z.y1) {
            if (z.kind == SCROLL) {
               z.scroll.wheel(steps);
               return;
            }

            if (z.kind == BLOCK) {
               return;
            }
         }
      }
   }

   /** Blaettert die grosse Liste, die gerade zu sehen ist, auch ohne Zeiger darauf. */
   public void page(int by) {
      for (int i = this.countBefore - 1; i >= 0; i--) {
         Zone z = this.before.get(i);
         if ((z.x1 - z.x0) * (z.y1 - z.y0) < Canvas.W * Canvas.H * 0.2F) {
            continue;
         }

         if (z.kind == SCROLL) {
            z.scroll.page(by, z.room);
            return;
         }

         if (z.kind == BLOCK) {
            return;
         }
      }
   }

   /** Laesst alles los, zum Beispiel wenn das Handy weggesteckt wird. */
   public void cancel() {
      if (this.hotScroll != null) {
         this.hotScroll.held = false;
      }

      this.down = false;
      this.dragging = false;
      this.hot = 0;
      this.hotScroll = null;
      this.focus = null;
      this.typist = null;
   }

   private boolean inside(int id, float px, float py) {
      for (int i = 0; i < this.countBefore; i++) {
         Zone z = this.before.get(i);
         if (z.id == id && px >= z.x0 - 12.0F && px < z.x1 + 12.0F && py >= z.y0 - 12.0F && py < z.y1 + 12.0F) {
            return true;
         }
      }

      return false;
   }

   // ------------------------------------------------------------ Bild fuer Bild

   public void begin(float dt) {
      this.dt = dt;
      this.clock = (this.clock + dt) % 3600.0;
      this.time = (float)this.clock;
      if (this.down && dt > 0.0F) {
         float blend = Math.min(1.0F, dt * 22.0F);
         this.speedX += ((this.x - this.lastX) / dt - this.speedX) * blend;
         this.speedY += ((this.y - this.lastY) / dt - this.speedY) * blend;
         if (!this.longDone && !this.dragging && this.hot != 0 && System.nanoTime() - this.downAt > 450_000_000L) {
            this.longPressed = this.hot;
         }
      }

      this.lastX = this.x;
      this.lastY = this.y;
      this.count = 0;
   }

   public void end() {
      List<Zone> swap = this.before;
      this.before = this.zones;
      this.zones = swap;
      this.countBefore = this.count;
      this.tapped = 0;
      this.released = 0;
      this.longPressed = 0;
      this.typist = this.coming;
      this.coming = null;
      this.toastLeft = Math.max(0.0F, this.toastLeft - this.dt);
   }

   private Zone zone(int id, int kind, float zx, float zy, float w, float h) {
      if (this.count == this.zones.size()) {
         this.zones.add(new Zone());
      }

      float ax = this.c.outX(zx, zy);
      float ay = this.c.outY(zx, zy);
      float bx = this.c.outX(zx + w, zy + h);
      float by = this.c.outY(zx + w, zy + h);
      Zone z = this.zones.get(this.count++);
      z.id = id;
      z.kind = kind;
      z.x0 = Math.min(ax, bx);
      z.y0 = Math.min(ay, by);
      z.x1 = Math.max(ax, bx);
      z.y1 = Math.max(ay, by);
      z.scroll = null;
      if (this.passive) {
         z.id = 0;
         z.x1 = z.x0;
         return z;
      }

      // Was ausserhalb des sichtbaren Ausschnitts liegt, darf keine Beruehrung bekommen.
      if (!this.c.shows(zx, zy, w, h)) {
         z.x1 = z.x0;
      } else {
         while (z.y0 < z.y1 && !this.c.visible((z.x0 + z.x1) * 0.5F, z.y0 + 0.5F)) {
            z.y0 += 1.0F;
         }

         while (z.y1 > z.y0 && !this.c.visible((z.x0 + z.x1) * 0.5F, z.y1 - 0.5F)) {
            z.y1 -= 1.0F;
         }
      }

      return z;
   }

   /** Wurde das Feld angetippt? */
   public boolean tap(int id, float zx, float zy, float w, float h) {
      this.zone(id, TAP, zx, zy, w, h);
      return this.tapped == id;
   }

   /** Wurde das Feld lange gedrueckt? Danach loest es keinen Tipp mehr aus. */
   public boolean held(int id) {
      if (this.longPressed == id) {
         this.longDone = true;
         this.longPressed = 0;
         return true;
      }

      return false;
   }

   /** Faengt Beruehrungen ab, damit Flaechen darunter nichts bekommen. */
   public boolean block(int id, float zx, float zy, float w, float h) {
      this.zone(id, BLOCK, zx, zy, w, h);
      return this.tapped == id;
   }

   /** Feld, das gezogen werden kann. Liefert true, solange der Finger darauf liegt. */
   public boolean drag(int id, float zx, float zy, float w, float h) {
      this.zone(id, DRAG, zx, zy, w, h);
      return this.hot == id && this.down;
   }

   public boolean dropped(int id) {
      return this.released == id;
   }

   /** Ein kurzer Tipp auf ein ziehbares Feld. */
   public boolean tappedOn(int id) {
      return this.tapped == id;
   }

   public float dragX() {
      return this.turned ? this.wayY() : this.wayX();
   }

   public float dragY() {
      return this.turned ? -this.wayX() : this.wayY();
   }

   private float wayX() {
      return this.down ? this.x - this.startX : this.releasedX;
   }

   private float wayY() {
      return this.down ? this.y - this.startY : this.releasedY;
   }

   public float dropSpeedX() {
      return this.turned ? this.releasedVy : this.releasedVx;
   }

   public float dropSpeedY() {
      return this.turned ? -this.releasedVx : this.releasedVy;
   }

   /** Tempo des Fingers, solange er aufliegt. */
   public float speedX() {
      return this.turned ? this.speedY : this.speedX;
   }

   public float speedY() {
      return this.turned ? -this.speedX : this.speedY;
   }

   public float pointerX() {
      return this.turned ? this.y : this.x;
   }

   public float pointerY() {
      return this.turned ? Canvas.W - this.x : this.y;
   }

   public boolean pointerDown() {
      return this.down;
   }

   /** Sekunden, seit zuletzt etwas beruehrt wurde. */
   public float idle() {
      return this.down ? 0.0F : (System.nanoTime() - this.downAt) / 1.0E9F;
   }

   public boolean dragging() {
      return this.down && this.dragging;
   }

   public float startX() {
      return this.turned ? this.startY : this.startX;
   }

   public float startY() {
      return this.turned ? Canvas.W - this.startX : this.startY;
   }

   /** Breite und Hoehe, in der die App gerade zeichnet. */
   public float width() {
      return this.turned ? Canvas.H : Canvas.W;
   }

   public float height() {
      return this.turned ? Canvas.W : Canvas.H;
   }

   /** 0..1, wie stark das Feld gerade eingedrueckt ist. */
   public float press(int id) {
      return this.anim(id * 31 + 5, this.hot == id && this.down && (this.hotKind != TAP || !this.dragging) ? 1.0F : 0.0F, 26.0F);
   }

   /** Beginnt einen rollbaren Bereich: danach gilt alles in Inhaltskoordinaten, bis {@link #endScroll}. */
   public void beginScroll(Scroll s, float zx, float zy, float w, float h, float content) {
      Zone z = this.zone(0, SCROLL, zx, zy, w, h);
      z.scroll = s;
      z.room = h;
      this.inside = s;
      s.step(content - h, this.dt);
      this.c.push();
      this.c.clip(zx, zy, w, h);
      this.c.translate(0.0F, zy - s.pos);
   }

   public void endScroll() {
      this.inside = null;
      this.c.unclip();
      this.c.pop();
   }

   /** Liegt das Feld, in das man gerade tippt, unter der Tastatur, rollt die Seite so weit, dass es mit dem Knopf darunter zu sehen ist. */
   private void lift(Field f, float zx, float bottom) {
      if (this.focus != f) {
         if (this.lifted == f) {
            this.lifted = null;
         }
      } else if (this.lifted != f && this.inside != null && !this.passive) {
         this.lifted = f;
         float under = this.c.outY(zx, bottom) + 84.0F - (Canvas.H - Keys.HEIGHT);
         if (under > 0.0F) {
            this.inside.to(this.inside.pos + under);
         }
      }
   }

   // ------------------------------------------------------------ Bewegung

   /** Naehert sich dem Ziel; beim ersten Mal steht der Wert gleich dort. */
   public float anim(int id, float target, float speed) {
      float v = this.values.get(id);
      if (Float.isNaN(v)) {
         v = target;
      } else {
         v += (target - v) * (1.0F - (float)Math.exp(-this.dt * speed));
         if (Math.abs(target - v) < 0.0005F) {
            v = target;
         }
      }

      this.values.put(id, v);
      return v;
   }

   public void set(int id, float value) {
      this.values.put(id, value);
   }

   public static float ease(float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      return t * t * (3.0F - 2.0F * t);
   }

   // ------------------------------------------------------------ Eingabefelder

   public Field focus() {
      return this.focus;
   }

   public void focus(Field f) {
      if (this.focus != f) {
         this.focus = f;
         this.focusAt = System.nanoTime();
      }
   }

   /** Meldet sich in jedem Bild neu fuer die Tastatur an. */
   public void typist(Typist t) {
      if (!this.passive) {
         this.coming = t;
      }
   }

   public Typist typist() {
      return this.focus == null ? this.typist : null;
   }

   /** Schreibt gerade jemand, in einem Feld oder auf einer Webseite? */
   public boolean writing() {
      return this.focus != null || this.typist != null && this.typist.writing();
   }

   public void typed(int codepoint) {
      if (this.focus != null) {
         this.focus.insert(Character.toString(codepoint));
         this.focusAt = System.nanoTime();
      }
   }

   public void paste(String s) {
      if (this.focus != null && s != null) {
         this.focus.insert(this.focus.many ? s.replace("\r", "") : s.replace('\n', ' ').replace("\r", ""));
      }
   }

   public void enter() {
      Field f = this.focus;
      if (f != null) {
         if (f.enter != null) {
            f.enter.run();
         } else if (f.many) {
            f.insert("\n");
         } else {
            this.focus = null;
         }
      }
   }

   /** Zeichnet das Feld; ein Tipp setzt die Schreibmarke. */
   public void field(Field f, int id, float zx, float zy, float w, float h, Icon icon) {
      boolean on = this.focus == f;
      this.lift(f, zx, zy + h);
      float glow = this.anim(id + 2, on ? 1.0F : 0.0F, 18.0F);
      this.c.rect(zx, zy, w, h, Math.min(14.0F, h * 0.5F), Look.raised());
      if (glow > 0.01F) {
         this.c.stroke(zx, zy, w, h, Math.min(14.0F, h * 0.5F), 1.5F, Look.alpha(Look.accent, glow));
      }

      float left = zx + 14.0F;
      if (icon != null) {
         this.c.icon(icon, zx + 21.0F, zy + h * 0.5F, 18.0F, Look.sub());
         left += 24.0F;
      }

      float right = zx + w - 14.0F;
      if (f.secret || f.max == -1) {
         right -= 26.0F;
      }

      boolean tapped = this.tap(id, zx, zy, w, h);
      String s = f.secret ? "•".repeat(f.text().length()) : f.text();
      float size = 16.0F;
      float before = Type.width(Face.TEXT, size, s.substring(0, Math.min(s.length(), f.caret())));
      float room = right - left;
      if (before - f.shift > room - 2.0F) {
         f.shift = before - room + 2.0F;
      } else if (before - f.shift < 0.0F) {
         f.shift = before;
      }

      if (Type.width(Face.TEXT, size, s) <= room) {
         f.shift = 0.0F;
      }

      if (tapped) {
         this.focus(f);
         float want = this.x - this.c.outX(left, 0.0F) + f.shift;
         int at = 0;
         float w0 = 0.0F;

         while (at < s.length()) {
            int next = s.offsetByCodePoints(at, 1);
            float a = Type.width(Face.TEXT, size, s.substring(at, next));
            if (w0 + a * 0.5F > want) {
               break;
            }

            w0 += a;
            at = next;
         }

         f.caret(at);
      }

      float base = zy + h * 0.5F + size * 0.36F;
      this.c.clip(left - 1.0F, zy, room + 3.0F, h);
      if (s.isEmpty()) {
         this.c.text(size, f.hint, left, base, Look.faint());
      } else {
         if (on && f.all()) {
            this.c.rect(left - 1.0F, zy + h * 0.5F - 12.0F, Math.min(room, Type.width(Face.TEXT, size, s)) + 2.0F, 24.0F, 4.0F, Look.alpha(Look.accent, 0.4F));
         }

         this.c.text(size, s, left - f.shift, base, Look.text());
      }

      if (on && !f.all() && (System.nanoTime() - this.focusAt) / 500_000_000L % 2L == 0L) {
         this.c.rect(left - f.shift + before, zy + h * 0.5F - 10.0F, 2.0F, 20.0F, 1.0F, Look.accent);
      }

      this.c.unclip();
   }

   /** Anfang und Ende jeder Zeile; bricht an Leerzeichen um, zu lange Woerter mittendrin. */
   private static int[] lines(String s, float size, float max) {
      java.util.ArrayList<Integer> out = new java.util.ArrayList<>();
      int from = 0;
      int space = -1;
      float w = 0.0F;
      float afterSpace = 0.0F;
      int i = 0;

      while (i < s.length()) {
         int cp = s.codePointAt(i);
         int next = i + Character.charCount(cp);
         if (cp == '\n') {
            out.add(from);
            out.add(i);
            from = next;
            space = -1;
            w = 0.0F;
            i = next;
            continue;
         }

         float a = Type.width(Face.TEXT, size, s.substring(i, next));
         w += a;
         if (cp == ' ') {
            space = next;
            afterSpace = w;
         }

         if (w > max && i > from && cp != ' ') {
            int cut = space > from ? space : i;
            out.add(from);
            out.add(cut);
            w = space > from ? w - afterSpace : a;
            from = cut;
            space = -1;
         }

         i = next;
      }

      out.add(from);
      out.add(s.length());
      return out.stream().mapToInt(Integer::intValue).toArray();
   }

   /**
    * Mehrzeiliges Feld ohne eigenen Rahmen. Es waechst mit dem Text; ein Tipp setzt die Schreibmarke.
    *
    * @return so hoch ist der Text gerade
    */
   public float area(Field f, int id, float zx, float zy, float w, float room, float size, float line) {
      f.size = size;
      f.rows = lines(f.text(), size, w);
      int rows = f.rows.length / 2;
      boolean on = this.focus == f;
      if (this.tap(id, zx - 8.0F, zy - 9.0F, w + 16.0F, Math.max(room, rows * line + 12.0F) + 8.0F)) {
         this.focus(f);
         int row = Math.max(0, Math.min(rows - 1, (int)((this.y - this.c.outY(0.0F, zy)) / line)));
         f.caret(f.at(row, this.x - this.c.outX(zx, 0.0F)));
      }

      if (f.text().isEmpty()) {
         this.c.text(size, f.hint, zx, zy + line * 0.5F + size * 0.36F, Look.faint());
      }

      for (int i = 0; i < rows; i++) {
         float y = zy + i * line;
         if (!this.c.shows(zx, y, w, line)) {
            continue;
         }

         String s = f.text().substring(f.rows[i * 2], f.rows[i * 2 + 1]);
         if (on && f.all()) {
            this.c.rect(zx - 1.0F, y + 1.0F, Type.width(Face.TEXT, size, s) + 3.0F, line - 2.0F, 3.0F, Look.alpha(Look.accent, 0.4F));
         }

         this.c.text(size, s, zx, y + line * 0.5F + size * 0.36F, Look.text());
      }

      if (on && !f.all() && (System.nanoTime() - this.focusAt) / 500_000_000L % 2L == 0L) {
         int row = f.row();
         float x = zx + Type.width(Face.TEXT, size, f.text().substring(f.rows[row * 2], Math.max(f.rows[row * 2], f.caret())));
         this.c.rect(x, zy + row * line + line * 0.5F - size * 0.65F, 2.0F, size * 1.3F, 1.0F, Look.accent);
      }

      return rows * line;
   }

   // ------------------------------------------------------------ Bausteine

   public void toast(String s) {
      this.toast = s;
      this.toastLeft = 2.6F;
   }

   void drawToast(float width, float bottom) {
      float a = this.anim(id("toast"), this.toastLeft > 0.0F ? 1.0F : 0.0F, 14.0F);
      if (a > 0.01F && !this.toast.isEmpty()) {
         float max = 310.0F;
         List<String> lines = Type.wrap(Face.TEXT, 14.0F, this.toast, max - 36.0F);
         float widest = 0.0F;

         for (String l : lines) {
            widest = Math.max(widest, Type.width(Face.TEXT, 14.0F, l));
         }

         float w = widest + 36.0F;
         float h = lines.size() * 19.0F + 19.0F;
         float ty = bottom - this.keyboard - h + (1.0F - a) * 18.0F;
         this.c.push();
         this.c.alpha(a);
         this.c.shadow((width - w) * 0.5F, ty + 4.0F, w, h, 18.0F, 16.0F, 0x66000000);
         this.c.rect((width - w) * 0.5F, ty, w, h, Math.min(20.0F, h * 0.5F), 0xF22A2E3D);
         this.c.paragraph(Face.TEXT, 14.0F, this.toast, (width - max) * 0.5F + 18.0F, ty + 23.5F, max - 36.0F, 19.0F, Look.WHITE, true);
         this.c.pop();
      }
   }

   /** Weicher Kreis dort, wo der Finger aufgesetzt hat. */
   void drawTouch() {
      float t = (System.nanoTime() - this.downAt) / 4.2E8F;
      if (this.downAt == 0L || t < 0.0F || t >= 1.0F) {
         return;
      }

      float out = 1.0F - (1.0F - t) * (1.0F - t);
      this.c.circle(this.startX, this.startY, 9.0F + 27.0F * out, Look.alpha(Look.dark ? 0xFFFFFFFF : 0xFF20253A, 0.17F * (1.0F - t)));
   }

   public static final int PRIMARY = 0;
   public static final int SECONDARY = 1;
   public static final int DANGER = 2;
   public static final int GHOST = 3;

   public boolean button(int id, String label, float zx, float zy, float w, float h, int style) {
      return this.button(id, label, null, zx, zy, w, h, style, true);
   }

   public boolean button(int id, String label, Icon icon, float zx, float zy, float w, float h, int style, boolean enabled) {
      boolean hit = enabled && this.tap(id, zx, zy, w, h);
      float p = this.press(id);
      this.c.push();
      this.c.scale(1.0F - p * 0.035F, zx + w * 0.5F, zy + h * 0.5F);
      if (!enabled) {
         this.c.alpha(0.42F);
      }

      float r = Math.min(h * 0.3F, 14.0F);
      int color = Look.text();
      switch (style) {
         case PRIMARY -> {
            this.c.rect(zx, zy, w, h, r, Look.accent);
            color = Look.onAccent();
         }
         case DANGER -> {
            this.c.rect(zx, zy, w, h, r, Look.RED);
            color = Look.WHITE;
         }
         case SECONDARY -> this.c.rect(zx, zy, w, h, r, Look.raised());
         default -> color = Look.accent;
      }

      if (p > 0.01F && style != GHOST) {
         this.c.rect(zx, zy, w, h, r, Look.alpha(0xFF000000, p * 0.16F));
      }

      float size = h >= 44.0F ? 16.0F : 14.0F;
      float tw = Type.width(Face.BOLD, size, label);
      float total = tw + (icon == null ? 0.0F : size + 9.0F);
      float at = zx + (w - total) * 0.5F;
      if (icon != null) {
         this.c.icon(icon, at + size * 0.55F, zy + h * 0.5F, size + 4.0F, color);
         at += size + 9.0F;
      }

      this.c.bold(size, label, at, zy + h * 0.5F + size * 0.355F, color);
      this.c.pop();
      return hit;
   }

   /** Rundes Symbol; background 0 = ohne Flaeche. */
   public boolean iconButton(int id, Icon icon, float cx, float cy, float size, int color, int background) {
      float r = Math.max(22.0F, size * 0.5F);
      boolean hit = this.tap(id, cx - r, cy - r, r * 2.0F, r * 2.0F);
      float p = this.press(id);
      this.c.push();
      this.c.scale(1.0F - p * 0.12F, cx, cy);
      if (background != 0) {
         this.c.circle(cx, cy, size * 0.5F, background);
      }

      this.c.icon(icon, cx, cy, background != 0 ? size * 0.5F : size, color);
      this.c.pop();
      return hit;
   }

   public boolean toggle(int id, boolean on, float zx, float zy) {
      boolean hit = this.tap(id, zx - 6.0F, zy - 8.0F, 62.0F, 46.0F);
      float t = this.anim(id + 4, on ? 1.0F : 0.0F, 18.0F);
      this.c.rect(zx, zy, 50.0F, 30.0F, 15.0F, Canvas.mix(Look.dark ? 0xFF3A3A3E : 0xFFD2D2D7, Look.accent, t));
      this.c.shadow(zx + 3.0F + t * 20.0F, zy + 4.5F, 24.0F, 24.0F, 12.0F, 4.0F, 0x55000000);
      this.c.circle(zx + 15.0F + t * 20.0F, zy + 15.0F, 12.0F, Look.WHITE);
      return hit;
   }

   /** Regler von 0 bis 1; liefert den neuen Wert. */
   public float slider(int id, float value, float zx, float zy, float w) {
      if (this.drag(id, zx - 10.0F, zy - 16.0F, w + 20.0F, 38.0F)) {
         float ax = this.c.outX(zx, zy);
         float ay = this.c.outY(zx, zy);
         float dx = this.c.outX(zx + w, zy) - ax;
         float dy = this.c.outY(zx + w, zy) - ay;
         value = Math.max(0.0F, Math.min(1.0F, ((this.x - ax) * dx + (this.y - ay) * dy) / (dx * dx + dy * dy)));
      }

      float p = this.press(id);
      this.c.rect(zx, zy, w, 6.0F, 3.0F, Look.raised());
      this.c.rect(zx, zy, Math.max(6.0F, w * value), 6.0F, 3.0F, Look.accent);
      this.c.shadow(zx + w * value - 10.0F, zy - 6.0F, 20.0F, 20.0F, 10.0F, 5.0F, 0x66000000);
      this.c.circle(zx + w * value, zy + 3.0F, 10.0F + p * 2.0F, Look.WHITE);
      return value;
   }

   public int segments(int id, String[] names, int index, float zx, float zy, float w) {
      float h = 38.0F;
      float each = (w - 6.0F) / names.length;
      this.c.rect(zx, zy, w, h, 12.0F, Look.raised());
      float at = this.anim(id, index, 18.0F);
      this.c.rect(zx + 3.0F + at * each, zy + 3.0F, each, h - 6.0F, 9.5F, Look.dark ? 0xFF55555A : Look.WHITE);

      for (int i = 0; i < names.length; i++) {
         if (this.tap(id(names[i], id + i), zx + 3.0F + i * each, zy, each, h)) {
            index = i;
         }

         this.c.centered(Face.BOLD, 13.5F, names[i], zx + 3.0F + (i + 0.5F) * each, zy + h * 0.5F, i == index ? Look.text() : Look.sub());
      }

      return index;
   }

   public void spinner(float cx, float cy, float r, int color) {
      float t = this.time * 1.15F;
      float open = 0.18F + 0.5F * (0.5F + 0.5F * (float)Math.sin(this.time * 3.1F));
      this.c.ring(cx, cy, r, Math.max(2.0F, r * 0.2F), t, t + open, color);
   }

   /** Zahl in einem roten Punkt, oben rechts an einem Symbol. */
   public void badge(int n, float cx, float cy) {
      if (n > 0) {
         String s = n > 99 ? "99+" : Integer.toString(n);
         float w = Math.max(20.0F, Type.width(Face.BOLD, 12.0F, s) + 11.0F);
         this.c.rect(cx - w * 0.5F, cy - 10.0F, w, 20.0F, 10.0F, Look.RED);
         this.c.centered(Face.BOLD, 12.0F, s, cx, cy, Look.WHITE);
      }
   }

   /** Kopfzeile einer App mit Zurueck-Pfeil; liefert true, wenn er getippt wurde. */
   public boolean header(String title, boolean back) {
      this.c.rect(0.0F, 0.0F, Canvas.W, 98.0F, 0.0F, Look.alpha(Look.bg(), 0.94F));
      boolean hit = back && this.iconButton(id("header-back"), Icon.BACK, 26.0F, 74.0F, 24.0F, Look.accent, 0);
      this.c.centered(Face.BOLD, 17.0F, Type.fit(Face.BOLD, 17.0F, title, 230.0F), Canvas.W * 0.5F, 74.0F, Look.text());
      this.c.rect(0.0F, 97.5F, Canvas.W, 0.75F, 0.0F, Look.line());
      return hit;
   }

   /** Leerer Zustand mit Symbol, Titel und Erklaerung. */
   public void empty(Icon icon, String title, String text, float cy) {
      this.empty(icon, title, text, cy, Look.accent);
   }

   /** Mit dem Zeichen in der Farbe der App. */
   public void empty(Icon icon, String title, String text, float cy, int tint) {
      this.c.circle(Canvas.W * 0.5F, cy - 50.0F, 36.0F, Look.alpha(tint, 0.13F));
      this.c.icon(icon, Canvas.W * 0.5F, cy - 50.0F, 34.0F, tint);
      this.c.centered(Face.BOLD, 18.0F, title, Canvas.W * 0.5F, cy + 8.0F, Look.text());
      this.c.paragraph(Face.TEXT, 14.0F, text, 48.0F, cy + 38.0F, Canvas.W - 96.0F, 20.0F, Look.sub(), true);
   }
}
