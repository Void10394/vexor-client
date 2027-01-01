package com.vexor.phone.web;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.Blaze3D;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.PhoneApps;
import com.vexor.phone.apps.Pick;
import com.vexor.phone.audio.Speaker;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

/**
 * Eine Webseite, so wie eine App sie zeigt: Bild, Finger, Tastatur, Ton und Rueckfragen. Nur vom Spielfaden benutzen.
 *
 * Sie laeuft nur, solange sie gezeichnet wird. Danach schlaeft sie, und bald gibt sie auch ihren Speicher frei; das letzte
 * Bild und die Adresse bleiben, sodass es beim naechsten Mal an derselben Stelle weitergeht.
 */
public final class Pane implements Ui.Typist {
   /** So lange ohne Bild, dann schlaeft die Seite. */
   private static final long NAP = 300_000_000L;
   /** So lange im Schlaf, dann schliesst sie sich ganz. */
   private static final long KEEP = 75_000_000_000L;
   /** So lange bleibt die Seite wach, die ein Fenster geoeffnet hat: beim Anmelden wartet sie auf dessen Antwort. */
   private static final long PARENT = 300_000_000_000L;
   private static final int RATE = 60;
   /** 1, wenn an dieser Stelle etwas nach oben oder unten rollen kann. */
   private static final String ROLLS = "(()=>{let e=document.elementFromPoint(%.1f,%.1f);for(;e;e=e.parentElement){"
      + "if(/auto|scroll/.test(getComputedStyle(e).overflowY)&&e.scrollHeight>e.clientHeight+4)return 1}"
      + "const d=document.scrollingElement;return d&&d.scrollHeight>innerHeight+4&&getComputedStyle(d).overflowY!='hidden'?1:0})()";
   /**
    * Rollt das, was in der Mitte der Seite steht, fast um seine Hoehe weiter. Liefert 0, wenn dort nichts rollen kann oder die
    * Seite von Video zu Video springt. Ein offenes Textfeld gibt vorher die Tastatur her, sonst schluckt es die Pfeiltaste.
    */
   private static final String PAGE = "(d=>{const a=document.activeElement,r=document.scrollingElement;if(a&&a!==document.body&&a.blur)a.blur();"
      + "if(/(^|\\.)youtube\\.com$/.test(location.hostname)&&location.pathname.startsWith('/shorts'))return 0;"
      + "let e=document.elementFromPoint(innerWidth/2,innerHeight/2);"
      + "while(e&&(e===r||e===document.body||!/auto|scroll/.test(getComputedStyle(e).overflowY)||e.scrollHeight<=e.clientHeight+4))e=e.parentElement;"
      + "if(!e&&r&&r.scrollHeight>innerHeight+4&&getComputedStyle(r).overflowY!='hidden'&&getComputedStyle(document.body).overflowY!='hidden')e=r;"
      + "if(!e)return 0;e.scrollBy({top:d*0.85*(e===r?innerHeight:e.clientHeight),behavior:'smooth'});return 1})(%d)";
   private static final List<Pane> ALL = new ArrayList<>();
   private static final List<Tex> OLD = new ArrayList<>();
   /** Diese Seiten duerfen die Kamera des Handys benutzen, solange das Spiel laeuft. */
   private static final Set<String> SEERS = new HashSet<>();
   private static int number;

   /** Die App, in der die Seite steckt. */
   public interface Owner {
      /** Dorthin kehrt das Handy zurueck, nachdem ein Foto ausgesucht ist. */
      String app();

      /** Die Seite hat ein neues Fenster geoeffnet. */
      void popup(Pane child);

      /** Die Seite hat sich selbst geschlossen. */
      void over(Pane pane);

      /** Meldung der eigenen Player-Seite. */
      default void heard(Pane pane, JsonObject what) {
      }
   }

   private static final View.Host HOST = new View.Host() {
      @Override
      public void popup(View from, View child) {
         game(() -> {
            Pane p = of(from);
            if (p == null) {
               child.close();
            } else {
               Pane c = new Pane(p, child);
               p.owner.popup(c);
            }
         });
      }

      @Override
      public void over(View v) {
         game(() -> {
            Pane p = of(v);
            if (p != null) {
               p.owner.over(p);
            }
         });
      }

      @Override
      public void ask(View v, View.Question q) {
         game(() -> {
            Pane p = of(v);
            if (p == null || p.pestering()) {
               q.answer().give(false, null);
            } else {
               p.questions.add(q);
            }
         });
      }

      @Override
      public void files(View v, boolean many, Consumer<List<Path>> answer) {
         game(() -> {
            Pane p = of(v);
            if (p != null) {
               p.choose(answer);
            }
         });
      }

      @Override
      public void camera(View v, JsonObject what) {
         game(() -> {
            Pane p = of(v);
            if (p != null) {
               p.camera(what);
            }
         });
      }

      @Override
      public void heard(View v, JsonObject what) {
         game(() -> {
            Pane p = of(v);
            if (p != null) {
               p.owner.heard(p, what);
            }
         });
      }

      @Override
      public void refused(View v, String what) {
         game(() -> {
            if (of(v) != null) {
               Phone.os.ui.toast(
                  what.equals("download")
                     ? Tx.t("Downloads don't work on the phone.", "Downloads gehen auf dem Handy nicht.")
                     : Tx.t("This page wanted to open a program on your PC. The phone doesn't allow that.", "Diese Seite wollte ein Programm auf deinem PC öffnen. Das lässt das Handy nicht zu.")
               );
            }
         });
      }
   };

   private Owner owner;
   private final boolean phone;
   private final int id = Ui.id("pane", number++);
   private final long born = System.nanoTime();
   /** Die Seite, die dieses Fenster geoeffnet hat und noch auf es wartet. */
   public Pane parent;
   private View view;
   private String address;
   private String title = "";
   private float zoom = 1.0F;
   private Tex tex;
   private Pixels source;
   /** Das Bild gehoert zur laufenden Seite und nicht mehr zur vorigen. */
   private boolean fresh;
   private int counted;
   private int upper;
   private int lower;
   private boolean awake;
   private long seen;
   private long asleep;
   private boolean touching;
   private float downX;
   private float downY;
   private float fingerX;
   private float fingerY;
   private long movedAt;
   private float wheel;
   private long pagedAt;
   /** Der Finger, den eine Taste wischen laesst: 1 = nach oben, -1 = nach unten, 0 = keiner. */
   private int ghost;
   private long ghostSince;
   private float loud = -1.0F;
   private boolean dark;
   private String trouble;
   private boolean closed;
   private float bar;
   private float barHold;
   private long fullAt;
   /** Farbe unter der Seite, solange sie laedt; 0 = die des Handys. */
   private int ground;
   private final ArrayDeque<Runnable> after = new ArrayDeque<>();
   private final ArrayDeque<View.Question> questions = new ArrayDeque<>();
   private View.Question open;
   private Modal modal;
   private int asks;
   private long asksSince;
   private Eye eye;
   /** Anfragen nach der Kamera, auf die der Spieler noch nicht geantwortet hat, und von wem sie kommen. */
   private final List<Integer> hopes = new ArrayList<>();
   private String hoper = "";
   /** Groesse des Kamerabildes, das sich die Seite wuenscht: lange Seite, Verhaeltnis; oder fest vorgegeben. */
   private int side = 1280;
   private float shape = 16.0F / 9.0F;
   private int fixedW;
   private int fixedH;
   private boolean rear;
   private float lens = 1.0F;
   private boolean flat;

   public Pane(Owner owner, String address, boolean phone) {
      this.owner = owner;
      this.address = address;
      this.phone = phone;
      this.parent = null;
      ALL.add(this);
   }

   private Pane(Pane parent, View child) {
      this.owner = parent.owner;
      this.phone = parent.phone;
      this.address = child.url;
      this.zoom = parent.zoom;
      this.parent = parent;
      this.view = child;
      this.awake = true;
      this.seen = System.nanoTime();
      ALL.add(this);
   }

   /** Ein Fenster der Seite gehoert erst der, die es geoeffnet hat; wer es bei sich aufnimmt, sagt es hier. */
   public void owner(Owner o) {
      this.owner = o;
   }

   /** Die Seite ist immer hell oder immer dunkel, egal wie das Handy eingestellt ist. */
   public Pane ground(int color) {
      this.ground = color;
      return this;
   }

   /** Niemand wartet auf dieses Fenster: Die Seite, aus der es kam, darf ruhen. */
   public void alone() {
      this.parent = null;
   }

   private static void game(Runnable r) {
      Minecraft.getInstance().execute(r);
   }

   private static Pane of(View v) {
      for (Pane p : ALL) {
         if (p.view == v) {
            return p;
         }
      }

      return null;
   }

   /** Gibt es den Baustein auf diesem PC? */
   public static boolean works() {
      return Engine.here();
   }

   /** Oeffnet die Adresse im Browser des PCs. */
   public static void outside(String url) {
      try {
         Blaze3D.openUri(URI.create(url));
         Phone.os.ui.toast(Tx.t("Opened in the browser of your PC", "Im Browser deines PCs geöffnet"));
      } catch (IllegalArgumentException e) {
         Phone.os.ui.toast(Tx.t("This address can't be opened.", "Diese Adresse lässt sich nicht öffnen."));
      }
   }

   // ------------------------------------------------------------ Zustand

   public String url() {
      String u = this.view == null ? null : this.view.url;
      if (u != null && !u.isEmpty() && !u.equals("about:blank")) {
         this.address = u;
      }

      return this.address;
   }

   public String title() {
      if (this.view != null && !this.view.title.isEmpty()) {
         this.title = this.view.title;
      }

      return this.title;
   }

   public boolean loading() {
      return this.view != null && this.view.loading;
   }

   /** Steht dort eine richtige Seite, kein Fehler? */
   public boolean fine() {
      return this.view != null && this.view.begun && !this.view.loading && this.view.error == 0 && this.trouble == null;
   }

   public boolean canBack() {
      return this.view != null && this.view.canBack;
   }

   public boolean canForward() {
      return this.view != null && this.view.canForward;
   }

   public float zoom() {
      return this.zoom;
   }

   public void zoom(float z) {
      this.zoom = z;
   }

   /** Laeuft dort ein Video im Vollbild? */
   public boolean fullscreen() {
      boolean on = this.view != null && this.view.fullscreen;
      if (!on) {
         this.fullAt = 0L;
      } else if (this.fullAt == 0L) {
         this.fullAt = System.nanoTime();
      }

      return on;
   }

   /** Vollbild und breiter als hoch: dann gehoert das Handy quer. */
   public boolean wide() {
      if (!this.fullscreen()) {
         return false;
      }

      Boolean w = this.view.wide;
      return w == null ? System.nanoTime() - this.fullAt > 500_000_000L : w;
   }

   /** Das letzte Bild der Seite oder null, zum Beispiel weil sie nicht geladen hat. */
   public Tex picture() {
      return this.trouble != null || this.view != null && this.view.error != 0 ? null : this.tex;
   }

   /** Farbe am oberen oder unteren Rand der Seite; 0, solange er bunt oder noch nichts da ist. */
   public int edge(boolean low) {
      if (this.trouble != null || this.view != null && this.view.error != 0) {
         return 0;
      }

      if (this.source != null && this.fresh && this.source.count != this.counted) {
         this.counted = this.source.count;
         int a = this.source.edge(false);
         int b = this.source.edge(true);
         // Rollt gerade ein Bild am Rand vorbei, bleibt es bei der letzten ruhigen Farbe.
         this.upper = a == 0 ? this.upper : a;
         this.lower = b == 0 ? this.lower : b;
      }

      return low ? this.lower : this.upper;
   }

   /** Noch gar nichts von der Seite zu sehen. */
   public boolean blank() {
      return this.tex == null && this.trouble == null && works();
   }

   /** 0 = kein Ladebalken, sonst wie weit er ist. */
   public float progress(float dt) {
      if (this.view != null && this.view.loading && this.trouble == null) {
         this.bar = Math.max(0.06F, this.bar >= 1.0F ? 0.06F : this.bar);
         this.bar += (0.93F - this.bar) * (1.0F - (float)Math.exp(-dt * 0.9F));
         this.barHold = 0.3F;
      } else if (this.bar > 0.0F) {
         this.bar = 1.0F;
         this.barHold -= dt;
         if (this.barHold <= 0.0F) {
            this.bar = 0.0F;
         }
      }

      return this.bar;
   }

   // ------------------------------------------------------------ Steuern

   public void go(String url) {
      this.address = url;
      this.title = "";
      this.trouble = null;
      if (this.view != null && !this.view.gone()) {
         this.view.title = "";
         this.view.loading = true;
         this.view.error = 0;
         this.view.go(url);
      }
   }

   public void reload() {
      this.trouble = null;
      if (this.view != null && !this.view.gone()) {
         if (this.view.error != 0) {
            this.go(this.url());
         } else {
            this.view.loading = true;
            this.view.reload();
         }
      }
   }

   public void stop() {
      if (this.view != null) {
         this.view.stop();
      }
   }

   public void forward() {
      if (this.view != null) {
         this.view.forward();
      }
   }

   /** @return false, wenn es auf dieser Seite nichts mehr zurueck gibt */
   public boolean back() {
      if (this.view == null) {
         return false;
      }

      if (this.view.fullscreen) {
         this.view.script("document.exitFullscreen()", null);
         return true;
      }

      if (this.view.canBack) {
         this.view.back();
         return true;
      }

      return false;
   }

   public void script(String js, Consumer<String> result) {
      if (this.view != null) {
         this.view.script(js, result == null ? null : s -> game(() -> result.accept(s)));
      }
   }

   /** Fuehrt etwas auf der Seite aus, das der Spieler gerade angetippt hat; danach darf sie auch Ton abspielen. */
   public void touched(String js) {
      if (this.view != null) {
         this.view.touched(js);
      }
   }

   /** Ein kurzer Tipp auf die Seite, in Punkten des Feldes, in dem sie steht. */
   public void tap(float x, float y) {
      if (this.view != null) {
         this.view.touch(0, x / this.zoom, y / this.zoom);
         this.view.touch(2, x / this.zoom, y / this.zoom);
      }
   }

   /** Loescht alles, was Webseiten auf diesem PC abgelegt haben, auch die Anmeldungen. */
   public static void forget(Runnable done) {
      View v = new View(HOST, "about:blank", false, 64.0F, 64.0F, 1.0F, 1);
      v.forget(() -> {
         v.close();
         game(done);
      });
   }

   public void close() {
      if (!this.closed) {
         this.closed = true;
         this.rest();
         ALL.remove(this);
         if (this.tex != null) {
            OLD.add(this.tex);
            this.tex = null;
         }
      }
   }

   /** Schliesst die Seite und behaelt Bild und Adresse. */
   private void rest() {
      this.blind();
      if (this.view != null) {
         this.url();
         this.title();
         this.view.close();
         this.view = null;
      }

      this.awake = false;
      this.touching = false;
      this.source = null;
      this.fresh = false;
      this.fullAt = 0L;
      this.after.clear();
      this.refuse();
   }

   // ------------------------------------------------------------ Takt

   /** Zwanzigmal je Sekunde: schickt schlafen, was niemand mehr ansieht. */
   public static void tick() {
      if (!OLD.isEmpty()) {
         OLD.forEach(Tex::close);
         OLD.clear();
      }

      if (!ALL.isEmpty()) {
         long now = System.nanoTime();

         for (Pane p : new ArrayList<>(ALL)) {
            p.step(now);
         }
      }
   }

   private void step(long now) {
      this.settle();
      if (this.view == null || now - this.seen < NAP) {
         return;
      }

      if (this.awake) {
         this.awake = false;
         this.asleep = now;
         this.refuse();
         if (this.touching || this.ghost != 0) {
            this.touching = false;
            this.ghost = 0;
            this.view.touch(3, 0.0F, 0.0F);
         }

         this.view.show(false);
      } else if (now - this.asleep > KEEP) {
         this.rest();
      }
   }

   /** Alles zu, zum Beispiel wenn das Spiel endet; danach sind auch neue Anmeldungen gespeichert. */
   public static void shut() {
      for (Pane p : new ArrayList<>(ALL)) {
         p.refuse();
      }

      Engine.shut();
   }

   // ------------------------------------------------------------ Zeichnen

   /** Zeichnet die Seite in das Feld und nimmt dort Finger und Tastatur entgegen. */
   public void draw(Ui ui, float x, float y, float w, float h) {
      if (this.show(ui, x, y, w, h)) {
         this.finger(ui, x, y, w, h, System.nanoTime());
         ui.typist(this);
      }
   }

   /**
    * Zeichnet die Seite nur; Finger und Tastatur bleiben bei der App.
    *
    * @return false, wenn statt der Seite ein Hinweis steht
    */
   public boolean show(Ui ui, float x, float y, float w, float h) {
      long now = System.nanoTime();
      this.seen = now;
      if (now - this.born < PARENT) {
         for (Pane p = this.parent; p != null; p = p.parent) {
            p.seen = now;
         }
      }

      this.flat = w > h;
      Canvas c = ui.c;
      if (!works()) {
         c.rect(x, y, w, h, 0.0F, Look.bg());
         this.missing(ui, x, y, w, h);
         return false;
      }

      try {
         this.wake(w, h);
         this.fetch();
         this.glide(w, h, now);
      } catch (RuntimeException | LinkageError e) {
         this.broke(e);
      }

      if (this.trouble != null) {
         c.rect(x, y, w, h, 0.0F, Look.bg());
         this.stopped(ui, x, y, w, h);
         return false;
      }

      if (this.view.error != 0 && !this.view.loading) {
         c.rect(x, y, w, h, 0.0F, Look.bg());
         this.failed(ui, x, y, w, h);
         return false;
      }

      int under = this.ground == 0 ? Look.bg() : this.ground;
      c.rect(x, y, w, h, 0.0F, under);
      if (this.tex != null) {
         c.opaque(this.tex, x, y, w, h, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, -1);
      }

      float wait = ui.anim(this.id + 11, this.fresh && this.view.begun ? 0.0F : 1.0F, 9.0F);
      if (wait > 0.01F) {
         c.rect(x, y, w, h, 0.0F, Look.alpha(under, this.fresh || this.tex == null ? wait : wait * 0.55F));
         c.push();
         c.alpha(wait);
         ui.spinner(x + w * 0.5F, y + h * 0.5F, 15.0F, this.tex == null && this.ground == 0 ? Look.sub() : Look.WHITE);
         c.pop();
      }

      if (!ui.passive) {
         this.question();
      }

      return true;
   }

   private static float density() {
      return Minecraft.getInstance().getWindow().getHeight() > 1250 ? 2.0F : 1.5F;
   }

   private void wake(float w, float h) {
      if (this.view != null && this.view.gone()) {
         // Von selbst geschlossen: abgestuerzt oder gar nicht erst gestartet.
         if (this.trouble == null) {
            this.trouble = String.valueOf(this.view.trouble);
            this.blind();
            this.refuse();
         }

         return;
      }

      if (this.trouble != null) {
         return;
      }

      float scale = density() * this.zoom;
      if (this.view == null) {
         Engine.language = Tx.german ? "de" : "en-US";
         Engine.dark = this.dark = Look.dark;
         this.view = new View(HOST, this.address, this.phone, w / this.zoom, h / this.zoom, scale, RATE);
         this.awake = true;
         this.loud = -1.0F;
      } else if (!this.awake) {
         this.awake = true;
         this.view.show(true);
      }

      this.view.size(w / this.zoom, h / this.zoom, scale);
      float now = Speaker.loudness();
      if (Math.abs(now - this.loud) > 0.005F) {
         this.loud = now;
         this.view.loud(now);
      }

      if (this.dark != Look.dark) {
         this.dark = Look.dark;
         this.view.dark(this.dark);
      }

      while (!this.after.isEmpty()) {
         this.after.poll().run();
      }
   }

   private void fetch() {
      Pixels p = this.view == null ? null : this.view.pixels();
      if (p == null || !p.ready()) {
         return;
      }

      if (this.source != p) {
         if (this.tex == null || this.tex.width != p.width || this.tex.height != p.height) {
            if (this.tex != null) {
               OLD.add(this.tex);
            }

            this.tex = Tex.image("page", p.width, p.height, true);
         }

         this.source = p;
         this.fresh = false;
         this.counted = -1;
      }

      Tex t = this.tex;
      if (p.fetch((data, top, rows) -> t.write(data, 0, top, p.width, rows), p.height)) {
         this.fresh = true;
      }
   }

   private void broke(Throwable e) {
      Data.LOG.warn("[Vexor] Handy: Webseite angehalten", e);
      this.trouble = e.toString();
      this.blind();
      if (this.view != null) {
         this.view.close();
      }

      this.refuse();
   }

   private void finger(Ui ui, float x, float y, float w, float h, long now) {
      if (this.ghost != 0) {
         return;
      }

      boolean on = ui.drag(this.id, x, y, w, h);
      float px = this.page(ui.pointerX() - x, w);
      float py = this.page(ui.pointerY() - y, h);
      if (on) {
         if (!this.touching) {
            this.touching = true;
            this.press(ui, x, y, w, h);
            this.movedAt = now;
         }

         if (now - this.movedAt > 9_000_000L && ui.dragging()) {
            this.slide(px, py, now);
         }
      } else if (this.touching) {
         this.touching = false;
         this.slide(px, py, now);
         this.lift(px, py);
      } else if (ui.tappedOn(this.id) || ui.dropped(this.id)) {
         // Druecken und Loslassen lagen zwischen zwei Bildern.
         this.press(ui, x, y, w, h);
         if (ui.dropped(this.id) && !ui.tappedOn(this.id)) {
            this.slide(px, py, now);
         }

         this.lift(px, py);
      }

      if (this.wheel != 0.0F) {
         this.view.wheel(px, py, this.wheel);
         this.wheel = 0.0F;
      }
   }

   private void press(Ui ui, float x, float y, float w, float h) {
      this.downX = this.fingerX = this.page(ui.startX() - x, w);
      this.downY = this.fingerY = this.page(ui.startY() - y, h);
      this.view.touch(0, this.fingerX, this.fingerY);
   }

   /**
    * Seiten fuer Computer blaettern manchmal nur mit Mausrad und Pfeiltasten, zum Beispiel von Video zu Video. Gibt es unter
    * dem Finger nichts zu rollen, wird aus dem Wischen deshalb die Pfeiltaste.
    */
   private void lift(float px, float py) {
      View v = this.view;
      v.touch(2, px, py);
      float way = py - this.downY;
      if (!this.phone && !v.writing && Math.abs(way) * this.zoom > 50.0F && Math.abs(way) > Math.abs(px - this.downX) * 1.5F) {
         v.script(String.format(Locale.ROOT, ROLLS, this.downX, this.downY), s -> {
            if ("0".equals(s)) {
               arrow(v, way < 0.0F ? 1 : -1);
            }
         });
      }
   }

   private float page(float at, float room) {
      return Math.max(0.5F, Math.min(room - 0.5F, at)) / this.zoom;
   }

   private void slide(float px, float py, long now) {
      if (Math.abs(px - this.fingerX) > 0.4F || Math.abs(py - this.fingerY) > 0.4F) {
         this.fingerX = px;
         this.fingerY = py;
         this.movedAt = now;
         this.view.touch(1, px, py);
      }
   }

   public void wheel(float steps) {
      if (this.awake) {
         this.wheel += steps;
      }
   }

   /** Das naechste (1) oder vorige Video (-1), auf anderen Seiten ein Stueck weiter oder zurueck. */
   public void page(int by, boolean again) {
      View v = this.view;
      long now = System.nanoTime();
      if (v == null || !this.awake || again && now - this.pagedAt < 600_000_000L) {
         return;
      }

      this.pagedAt = now;
      v.script(String.format(Locale.ROOT, PAGE, by), s -> {
         if (!"0".equals(s)) {
            return;
         }

         if (this.phone) {
            game(() -> {
               if (this.awake && !this.touching && this.ghost == 0) {
                  this.ghost = by;
                  this.ghostSince = 0L;
               }
            });
         } else {
            arrow(v, by);
         }
      });
   }

   /** Ein Wisch ueber die Mitte der Seite, Stueck fuer Stueck wie mit dem Finger: Videoseiten achten darauf, wie schnell er ist. */
   private void glide(float w, float h, long now) {
      if (this.ghost == 0) {
         return;
      }

      boolean begins = this.ghostSince == 0L;
      if (begins) {
         this.ghostSince = this.movedAt = now;
      } else if (now - this.movedAt < 9_000_000L) {
         return;
      }

      float t = Math.min(1.0F, (now - this.ghostSince) / 2.0E8F);
      float px = this.page(w * 0.5F, w);
      float py = this.page(h * (0.5F + this.ghost * (0.25F - 0.5F * t)), h);
      this.movedAt = now;
      this.view.touch(begins ? 0 : 1, px, py);
      if (t >= 1.0F) {
         this.view.touch(2, px, py);
         this.ghost = 0;
      }
   }

   private static void arrow(View v, int by) {
      String key = by > 0 ? "ArrowDown" : "ArrowUp";
      int code = by > 0 ? 40 : 38;
      v.key(key, code, 0, true, null, null);
      v.key(key, code, 0, false, null, null);
   }

   // ------------------------------------------------------------ Eigene Seiten

   private boolean notice(Ui ui, Icon icon, String title, String text, String label, float x, float y, float w, float h) {
      Canvas c = ui.c;
      float cx = x + w * 0.5F;
      float cy = y + h * 0.5F - 50.0F;
      float max = Math.min(300.0F, w - 60.0F);
      c.circle(cx, cy - 60.0F, 36.0F, Look.alpha(Look.accent, 0.13F));
      c.icon(icon, cx, cy - 60.0F, 34.0F, Look.accent);
      c.centered(Face.BOLD, 18.0F, Type.fit(Face.BOLD, 18.0F, title, w - 30.0F), cx, cy, Look.text());
      float used = c.paragraph(Face.TEXT, 14.0F, text, cx - max * 0.5F, cy + 30.0F, max, 20.0F, Look.sub(), true);
      return ui.button(this.id + 21, label, cx - 105.0F, cy + 44.0F + used, 210.0F, 46.0F, Ui.PRIMARY);
   }

   private void missing(Ui ui, float x, float y, float w, float h) {
      if (this.notice(
         ui,
         Icon.GLOBE,
         Tx.t("Not on this PC yet", "Auf diesem PC noch nicht da"),
         Tx.t(
            "Web pages on the phone need the “WebView2 Runtime” by Microsoft. It is part of Windows 11. You can still open this page in the browser of your PC.",
            "Webseiten auf dem Handy brauchen die „WebView2 Runtime“ von Microsoft. In Windows 11 ist sie dabei. Du kannst diese Seite trotzdem im Browser deines PCs öffnen."
         ),
         Tx.t("Open on PC", "Am PC öffnen"),
         x,
         y,
         w,
         h
      )) {
         outside(this.address);
      }
   }

   private void stopped(Ui ui, float x, float y, float w, float h) {
      if (this.notice(
         ui,
         Icon.OFFLINE,
         Tx.t("The page has stopped", "Die Seite hat angehalten"),
         Tx.t("That happens now and then. Just open it again.", "Das passiert ab und zu. Öffne sie einfach neu."),
         Tx.t("Open again", "Neu öffnen"),
         x,
         y,
         w,
         h
      )) {
         this.trouble = null;
         this.view = null;
         this.source = null;
         this.fresh = false;
      }
   }

   private void failed(Ui ui, float x, float y, float w, float h) {
      int e = this.view.error;
      String title;
      String text;
      if (e <= 5) {
         title = Tx.t("This page is not safe", "Diese Seite ist nicht sicher");
         text = Tx.t("It can't prove that it is the real one. The phone won't open it.", "Sie kann nicht beweisen, dass sie die echte ist. Das Handy öffnet sie nicht.");
      } else if (e == 11) {
         title = Tx.t("No internet", "Kein Internet");
         text = Tx.t("Check your connection and try again.", "Prüfe deine Verbindung und versuche es noch einmal.");
      } else if (e == 13) {
         title = Tx.t("Page not found", "Seite nicht gefunden");
         text = Tx.t("Is the address correct, and is your internet working?", "Stimmt die Adresse, und geht dein Internet?");
      } else {
         title = Tx.t("The page doesn't load", "Die Seite lädt nicht");
         text = Tx.t("Is the address correct? If it is, try again in a moment.", "Stimmt die Adresse? Wenn ja, versuche es gleich noch einmal.");
      }

      if (this.notice(ui, e <= 5 ? Icon.UNLOCK : Icon.OFFLINE, title, text, Tx.t("Try again", "Noch einmal"), x, y, w, h)) {
         this.go(this.url());
      }
   }

   // ------------------------------------------------------------ Kamera

   /** In jedem Bild, bevor das Spiel die Welt zeichnet: Die Seite, die gerade zu sehen ist, bekommt ihr Kamerabild. */
   public static void look() {
      Eye.sweep();
      if (Phone.mode() == Phone.Mode.AWAY || Phone.os.locked()) {
         return;
      }

      long now = System.nanoTime();
      for (int i = 0; i < ALL.size(); i++) {
         Pane p = ALL.get(i);
         if (p.eye != null && p.awake && now - p.seen < NAP) {
            p.watch();
            return;
         }
      }
   }

   private void watch() {
      int w = this.fixedW;
      int h = this.fixedH;
      if (w == 0) {
         int brief = Math.round(this.side / this.shape) & ~1;
         w = this.flat ? this.side : brief;
         h = this.flat ? brief : this.side;
      }

      this.eye.look(w, h, this.rear, this.lens);
   }

   private void camera(JsonObject o) {
      if (o.has("off")) {
         this.blind();
         this.hopes.clear();
         return;
      }

      this.wish(o);
      if (!o.has("ask") || this.view == null) {
         return;
      }

      int id = (int)Data.number(o, "ask", 0L);
      String from = View.host(Data.text(o, "from", ""));
      String host = from.isEmpty() ? View.host(this.url()) : from;
      if (SEERS.contains(host)) {
         this.see(id);
         return;
      }

      if (!this.hopes.isEmpty() && this.hoper.equals(host)) {
         // Dieselbe Seite fragt noch einmal, waehrend die Frage schon dasteht: eine Antwort gilt fuer beide.
         this.hopes.add(id);
         return;
      }

      if (this.pestering() || !this.hopes.isEmpty()) {
         this.view.post("{\"vexorCamera\":{\"no\":" + id + "}}");
         return;
      }

      View v = this.view;
      this.hopes.add(id);
      this.hoper = host;
      this.questions.add(new View.Question(View.Question.Kind.CAMERA, host, "", "", (yes, text) -> {
         List<Integer> all = new ArrayList<>(this.hopes);
         this.hopes.clear();
         if (yes) {
            SEERS.add(host);
         }

         if (this.view == v) {
            for (int one : all) {
               if (yes) {
                  this.see(one);
               } else {
                  v.post("{\"vexorCamera\":{\"no\":" + one + "}}");
               }
            }
         }
      }));
   }

   private void see(int id) {
      if (this.eye == null) {
         this.eye = new Eye(this.view);
      }

      this.view.post("{\"vexorCamera\":{\"yes\":" + id + "}}");
   }

   private void wish(JsonObject o) {
      int w = (int)Math.min(1920L, Data.number(o, "w", 0L));
      int h = (int)Math.min(1920L, Data.number(o, "h", 0L));
      boolean fixed = Data.flag(o, "fixed", false) && w >= 64 && h >= 64;
      this.fixedW = fixed ? w & ~1 : 0;
      this.fixedH = fixed ? h & ~1 : 0;
      // Ein Handy haelt man hochkant, also ist auch das Bild hochkant, selbst wenn die Seite an eine Webcam denkt.
      this.side = Math.max(640, Math.min(1280, w <= 0 && h <= 0 ? 1280 : Math.max(w, h))) & ~1;
      this.shape = w > 0 && h > 0 ? Math.min(2.2F, Math.max(w, h) / (float)Math.min(w, h)) : 16.0F / 9.0F;
      if (o.has("back")) {
         this.rear = Data.flag(o, "back", false);
      }
   }

   private void blind() {
      if (this.eye != null) {
         this.eye.close();
         this.eye = null;
      }

      this.lens = 1.0F;
      this.rear = false;
   }

   /** Benutzt die Seite gerade die Kamera des Handys? */
   public boolean filming() {
      return this.eye != null;
   }

   /** Von der Selfie-Kamera zur anderen und zurueck. */
   public void turnCamera() {
      this.rear = !this.rear;
      this.lens = 1.0F;
   }

   public void zoomCamera(float steps) {
      this.lens = Math.max(0.5F, Math.min(10.0F, this.lens * (float)Math.pow(1.13, steps)));
   }

   // ------------------------------------------------------------ Fragen der Seite

   /** Seiten, die ein Fenster nach dem anderen aufmachen, bekommen eine Weile keine mehr. */
   private boolean pestering() {
      long now = System.nanoTime();
      if (now - this.asksSince > 20_000_000_000L) {
         this.asksSince = now;
         this.asks = 0;
      }

      return ++this.asks > 6;
   }

   private void question() {
      if (this.open != null || this.questions.isEmpty() || Phone.os.asking()) {
         return;
      }

      View.Question q = this.questions.poll();
      this.open = q;
      String from = q.from().isEmpty() ? Tx.t("This page", "Diese Seite") : q.from();
      String text = q.text().length() > 400 ? q.text().substring(0, 400) + "…" : q.text();
      Modal m;
      switch (q.kind()) {
         case TELL -> m = Modal.ask(from, text).add("OK", () -> this.answer(q, true, null));
         case CONFIRM -> m = Modal.ask(from, text).add(Tx.t("Cancel", "Abbrechen"), () -> this.answer(q, false, null)).add("OK", () -> this.answer(q, true, null));
         case TYPE -> {
            Field f = new Field("", 500);
            f.set(q.more());
            f.onEnter(() -> {
               this.answer(q, true, f.text());
               Phone.os.back();
            });
            m = Modal.ask(from, text)
               .field(f)
               .add(Tx.t("Cancel", "Abbrechen"), () -> this.answer(q, false, null))
               .add("OK", () -> this.answer(q, true, f.text()));
         }
         default -> {
            boolean mic = q.kind() == View.Question.Kind.MICROPHONE;
            m = Modal.ask(
                  mic ? Tx.t("Allow the microphone?", "Mikrofon erlauben?") : Tx.t("Allow the camera?", "Kamera erlauben?"),
                  mic
                     ? Tx.t(from + " wants to hear you through your real microphone.", from + " möchte dich über dein echtes Mikrofon hören.")
                     : Tx.t(
                        from + " will see what your phone's camera sees: your Minecraft world. Nobody sees your real face.",
                        from + " sieht dann, was die Kamera deines Handys sieht: deine Minecraft-Welt. Dein echtes Gesicht sieht niemand."
                     )
               )
               .add(Tx.t("Don't allow", "Nicht erlauben"), () -> this.answer(q, false, null))
               .add(Tx.t("Allow", "Erlauben"), () -> this.answer(q, true, null));
         }
      }

      this.modal = m;
      Phone.os.ask(m);
   }

   private void answer(View.Question q, boolean yes, String text) {
      if (this.open == q) {
         this.open = null;
         this.modal = null;
      }

      q.answer().give(yes, text);
   }

   /** Wer eine Frage einfach wegtippt, hat Nein gesagt; ohne Antwort bliebe die Seite stehen. */
   private void settle() {
      if (this.open != null && !Phone.os.asking(this.modal)) {
         this.answer(this.open, false, null);
      }
   }

   private void refuse() {
      if (this.open != null) {
         this.answer(this.open, false, null);
      }

      while (!this.questions.isEmpty()) {
         this.questions.poll().answer().give(false, null);
      }
   }

   private void choose(Consumer<List<Path>> answer) {
      Consumer<Path> take = file -> this.after.add(() -> answer.accept(List.of(file)));
      Phone.os.ask(
         Modal.sheet(Tx.t("Choose a picture", "Bild auswählen"))
            .add(Tx.t("From Photos", "Aus „Fotos“"), Icon.IMAGE, false, () -> PhoneApps.PHOTOS.pick(this.owner.app(), take))
            .add(Tx.t("From this PC", "Von diesem PC"), Icon.FOLDER, false, () -> Pick.choose(take))
      );
   }

   // ------------------------------------------------------------ Tastatur

   @Override
   public boolean writing() {
      return this.view != null && this.view.writing;
   }

   @Override
   public void type(int codepoint) {
      if (this.view != null) {
         this.view.type(codepoint);
      }
   }

   @Override
   public void paste(String text) {
      if (this.view != null && text != null && !text.isEmpty()) {
         this.view.insert(text.replace("\r", ""));
      }
   }

   @Override
   public boolean key(int scancode, int keycode, int mods, boolean down, boolean again) {
      View v = this.view;
      if (v == null || !this.awake) {
         return false;
      }

      boolean writing = v.writing;
      boolean ctrl = (mods & 3) == 2;
      boolean alt = (mods & 3) == 1;
      if (scancode == 62) {
         if (down && !again) {
            this.reload();
         }

         return true;
      }

      if (alt && (scancode == 80 || scancode == 79)) {
         if (down && !again && scancode == 80) {
            this.back();
         } else if (down && !again) {
            this.forward();
         }

         return true;
      }

      String name;
      int code;
      String text = null;
      String command = null;
      switch (scancode) {
         case 40, 88 -> {
            name = "Enter";
            code = 13;
            text = "\r";
         }
         case 42 -> {
            if (!writing) {
               return false;
            }

            name = "Backspace";
            code = 8;
         }
         case 43 -> {
            name = "Tab";
            code = 9;
         }
         case 44 -> {
            if (writing) {
               return true;
            }

            name = "Space";
            code = 32;
            text = " ";
         }
         case 74 -> {
            name = "Home";
            code = 36;
         }
         case 75 -> {
            name = "PageUp";
            code = 33;
         }
         case 76 -> {
            name = "Delete";
            code = 46;
         }
         case 77 -> {
            name = "End";
            code = 35;
         }
         case 78 -> {
            name = "PageDown";
            code = 34;
         }
         case 79 -> {
            name = "ArrowRight";
            code = 39;
         }
         case 80 -> {
            name = "ArrowLeft";
            code = 37;
         }
         case 81 -> {
            name = "ArrowDown";
            code = 40;
         }
         case 82 -> {
            name = "ArrowUp";
            code = 38;
         }
         default -> {
            if (keycode >= 'a' && keycode <= 'z') {
               name = "Key" + (char)(keycode - 32);
               code = keycode - 32;
            } else if (keycode >= '0' && keycode <= '9') {
               name = "Digit" + (char)keycode;
               code = keycode;
            } else {
               return writing;
            }

            if (ctrl) {
               command = switch (keycode) {
                  case 'a' -> "selectAll";
                  case 'c' -> "copy";
                  case 'x' -> "cut";
                  case 'z' -> "undo";
                  case 'y' -> "redo";
                  default -> null;
               };
               if (command == null) {
                  // Drucken, Speichern, neues Fenster: das gibt es auf dem Handy nicht.
                  return true;
               }
            } else if (writing || (mods & 3) != 0) {
               // Das Zeichen selbst kommt gleich als Text.
               return writing;
            }
         }
      }

      v.key(name, code, mods, down, again, ctrl ? null : text, command);
      return true;
   }
}
