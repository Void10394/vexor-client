package com.vexor.phone.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.vexor.phone.Battery;
import com.vexor.phone.Data;
import com.vexor.phone.Me;
import com.vexor.phone.Prefs;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.PhoneModel;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.joml.Vector4f;

/**
 * Das Betriebssystem: Sperrbildschirm, Startseite, App-Wechsel, Mitteilungen und die Leiste zum Herunterziehen.
 * Zeichnet alles auf {@link #screen}; das 3D-Handy zeigt diese Textur als Bildschirm.
 */
public final class Os {
   private static final Vector4f BLACK = new Vector4f(0.0F, 0.0F, 0.0F, 1.0F);
   private static final float ICON = 62.0F;
   private static final float GRID_TOP = 340.0F;
   private static final float ROW = 100.0F;
   private static final float CELL = 87.5F;
   private static final float DISPLAY_RADIUS = PhoneModel.SCREEN_RADIUS / PhoneModel.SCREEN_W * Canvas.W;
   private static final String[] DOCK = {"phone", "calls", "messages", "camera"};
   private static final int HOME_BAR = Ui.id("os-home-bar");
   private static final int HOME_BACK = Ui.id("os-home-back");
   private static final int TOP_BAR = Ui.id("os-top-bar");
   private static final int LOCK = Ui.id("os-lock");
   private static final int SHADE = Ui.id("os-shade-grip");
   private static final int BANNER = Ui.id("os-banner");

   /** Ein Platz auf der Startseite mit vorab gerechneten Kennungen. */
   private static final class Slot {
      final App app;
      final int id;
      float x;
      float y;

      Slot(App app) {
         this.app = app;
         this.id = Ui.id("slot-" + app.id);
      }
   }

   /** Eine App als Karte: gross ausgefahren, unterwegs oder auf dem Weg zurueck in ihr Symbol. */
   private static final class Card {
      App app;
      Tex layer;
      final Spring x = new Spring();
      final Spring y = new Spring();
      final Spring w = new Spring();
      final Spring h = new Spring();
      final Spring alpha = new Spring(1.0F);
      boolean fromIcon;

      boolean steady() {
         return this.w.near(Canvas.W, 0.4F) && this.h.near(Canvas.H, 0.4F) && this.x.near(0.0F, 0.4F) && this.y.near(0.0F, 0.4F) && this.alpha.pos > 0.995F;
      }

      float grown() {
         return Math.max(0.0F, Math.min(1.0F, (this.w.pos - ICON) / (Canvas.W - ICON)));
      }

      void put(float px, float py, float pw, float ph) {
         this.x.jump(px);
         this.y.jump(py);
         this.w.jump(pw);
         this.h.jump(ph);
      }
   }

   /** Was die Musik-App der heruntergezogenen Leiste und dem Sperrbildschirm zeigt. */
   public interface MiniPlayer {
      /** Zeichnet in das Feld und liefert false, wenn gerade nichts laeuft. */
      boolean draw(Ui ui, float x, float y, float w, float h);
   }

   /** Was die Wetter-App ausserhalb ihrer eigenen Seite zeigt. */
   public interface Outlook {
      /** Breites Feld auf der Startseite. */
      void card(Ui ui, float x, float y, float w, float h);

      /** Eine Zeile unter der Uhr des Sperrbildschirms. */
      void line(Ui ui, float cx, float cy);
   }

   public final Ui ui = new Ui();
   public final Walls walls = new Walls();
   private final Canvas helper = new Canvas("helper");
   private final Keys keys = new Keys();
   private final Map<String, App> apps = new LinkedHashMap<>();
   private final Map<String, Slot> slots = new LinkedHashMap<>();
   private final List<App> grid = new ArrayList<>();
   private long gridRevision = -1L;
   /** Die Startseite hat so viele Seiten, wie die Apps brauchen; jede fasst sechzehn. */
   private static final int PER_PAGE = 16;
   private int homePage;
   private final Spring homeAt = new Spring(0.0F);
   private boolean homeDrag;
   private float edgeFor;
   private Tex screen;
   private Tex layerA;
   private Tex layerB;
   private Card front;
   private Card leaving;
   private boolean locked = true;
   private final Spring lock = new Spring(0.0F);
   private final Spring shade = new Spring(0.0F);
   private boolean shadeOpen;
   private final Scroll shadeScroll = new Scroll();
   private final Scroll lockScroll = new Scroll();
   private boolean barDown;
   private boolean edit;
   private Slot carried;
   private Modal modal;
   /** Einrichtung beim ersten Start; liegt ueber allem. */
   private App setup;
   private final List<Note> notes = new ArrayList<>();
   private Note banner;
   private float bannerLeft;
   private long pagedAt;
   private final Spring bannerPos = new Spring(0.0F);
   /** Etwas, das weiterlaeuft, waehrend man anderes tut: Anruf, Aufnahme, Musik. Es zeigt sich in der schwarzen Pille oben. */
   public interface Live {
      /** Breite, die der Inhalt braucht, oder 0, wenn gerade nichts laeuft. */
      float width();

      /** Zeichnet auf schwarzem Grund in das Feld. */
      void draw(Ui ui, float x, float y, float w, float h);

      /** Die App dazu; solange sie offen liegt, bleibt die Pille klein. */
      String app();

      /** Ein Tipp auf die Pille. */
      default void open(Os os) {
         os.open(this.app());
      }
   }

   private static final float PILL = 106.0F;
   private static final float PILL_Y = 12.0F;
   private static final float PILL_H = 31.0F;
   /** Das Wichtigste zuerst. */
   public final List<Live> lives = new ArrayList<>();
   private final Spring pill = new Spring(PILL);
   private Live live;
   /** Ist der Vexor-Server gerade erreichbar? */
   public BooleanSupplier online = () -> false;
   /** Sagt auf dem Sperrbildschirm, wie man es gerade entsperrt. */
   public Supplier<String> how = () -> "";
   public MiniPlayer player;
   public Outlook outlook;

   // ------------------------------------------------------------ Apps

   public void register(App app) {
      this.apps.put(app.id, app);
      this.slots.put(app.id, new Slot(app));
      this.gridRevision = -1L;
   }

   public App app(String id) {
      return this.apps.get(id);
   }

   public Iterable<App> all() {
      return this.apps.values();
   }

   public App current() {
      return this.front == null ? null : this.front.app;
   }

   public boolean has(App app) {
      return app.fixed() || Prefs.installed().contains(app.id);
   }

   private List<App> grid() {
      long revision = Data.revision();
      if (revision != this.gridRevision) {
         this.gridRevision = revision;
         this.grid.clear();
         JsonElement order = Data.section(Data.mine, "settings").get("order");
         if (order != null && order.isJsonArray()) {
            for (JsonElement e : order.getAsJsonArray()) {
               this.place(this.apps.get(e.getAsString()));
            }
         }

         this.apps.values().forEach(this::place);
      }

      return this.grid;
   }

   private void place(App a) {
      if (a != null && this.has(a) && !docked(a) && !this.grid.contains(a)) {
         this.grid.add(a);
      }
   }

   private static boolean docked(App a) {
      for (String d : DOCK) {
         if (d.equals(a.id)) {
            return true;
         }
      }

      return false;
   }

   /** Liegt diese App offen und nichts darueber? */
   public boolean showing(String id) {
      return !this.locked && this.setup == null && this.front != null && this.front.app.id.equals(id) && !this.shadeOpen;
   }

   public void open(String id) {
      App a = this.apps.get(id);
      if (a != null) {
         this.open(a);
      }
   }

   public void open(App app) {
      this.unlock();
      this.shadeOpen = false;
      this.edit = false;
      this.modal = null;
      if (this.front != null && this.front.app == app) {
         return;
      }

      Card card;
      if (this.front == null && this.leaving != null && this.leaving.app == app) {
         // Noch auf dem Rueckweg: einfach umkehren.
         card = this.leaving;
         this.leaving = null;
      } else {
         card = new Card();
         card.app = app;
         Slot slot = this.slots.get(app.id);
         card.fromIcon = this.front == null && slot != null && this.has(app);
         if (card.fromIcon) {
            card.put(slot.x, slot.y, ICON, ICON);
         } else {
            card.put(Canvas.W * 0.06F, Canvas.H * 0.06F, Canvas.W * 0.88F, Canvas.H * 0.88F);
            card.alpha.jump(0.0F);
         }

         if (this.front != null) {
            this.leave(false);
         }
      }

      this.ui.focus(null);
      this.front = card;
      app.opened();
      Sounds.play(Sounds.OPEN);
   }

   /** Schliesst die offene App; ihr letztes Bild schrumpft in das Symbol. */
   public void home() {
      if (this.front != null) {
         this.leave(true);
         Sounds.play(Sounds.CLOSE);
      }

      this.shadeOpen = false;
      this.edit = false;
      this.modal = null;
   }

   private void leave(boolean toIcon) {
      Card old = this.front;
      this.front = null;
      this.barDown = false;
      this.ui.focus(null);
      old.fromIcon = toIcon && this.has(old.app);
      this.leaving = old.layer == null ? null : old;
      old.app.closed();
   }

   /** @return false, wenn es nichts mehr gab, zu dem man zurueck kann */
   public boolean back() {
      if (this.setup != null) {
         return this.setup.back();
      }

      if (this.modal != null && !this.modal.closing) {
         this.modal.closing = true;
         this.ui.focus(null);
         return true;
      }

      if (this.ui.focus() != null) {
         this.ui.focus(null);
         return true;
      }

      if (this.shadeOpen) {
         this.shadeOpen = false;
         return true;
      }

      if (this.edit) {
         this.edit = false;
         return true;
      }

      if (this.locked || this.front == null) {
         return false;
      }

      if (!this.front.app.back()) {
         this.home();
      }

      return true;
   }

   public void ask(Modal m) {
      this.ui.focus(m == null ? null : m.field);
      this.modal = m;
   }

   /** Steht gerade irgendeine Rueckfrage offen? */
   public boolean asking() {
      return this.modal != null;
   }

   /** Steht genau diese Rueckfrage noch offen? Geschlossen wird sie auch ohne Antwort, zum Beispiel durch einen Tipp daneben. */
   public boolean asking(Modal m) {
      return this.modal == m && m != null && !m.closing;
   }

   public void setup(App wizard) {
      this.setup = wizard;
      if (wizard != null) {
         wizard.opened();
      }
   }

   public boolean settingUp() {
      return this.setup != null;
   }

   // ------------------------------------------------------------ Sperre

   /** Sperrt das Handy in der Tasche: Wenn es herauskommt, steht der Sperrbildschirm schon da. */
   public void lock() {
      this.locked = true;
      this.lock.jump(0.0F);
      this.shadeOpen = false;
      this.edit = false;
      this.modal = null;
      this.ui.focus(null);
   }

   public void unlock() {
      if (this.locked) {
         this.locked = false;
         Sounds.play(Sounds.UNLOCK);
      }
   }

   public boolean locked() {
      return this.locked;
   }

   // ------------------------------------------------------------ Mitteilungen

   public void notify(Note n) {
      this.notes.removeIf(o -> o.key.equals(n.key));
      this.notes.add(0, n);
      while (this.notes.size() > 40) {
         this.notes.remove(this.notes.size() - 1);
      }

      if (!Prefs.quiet) {
         this.banner = n;
         this.bannerLeft = 5.0F;
         if (!n.sticky) {
            Sounds.play(Sounds.NOTE);
         }
      }
   }

   public void clear(String key) {
      this.notes.removeIf(o -> o.key.equals(key));
      if (this.banner != null && this.banner.key.equals(key)) {
         this.bannerLeft = 0.0F;
      }
   }

   /** Raeumt alles weg, was diese App gemeldet hat; was noch klingelt, bleibt. */
   public void seen(App app) {
      this.notes.removeIf(o -> !o.sticky && o.app.equals(app.id));
      if (this.banner != null && !this.banner.sticky && this.banner.app.equals(app.id)) {
         this.bannerLeft = 0.0F;
      }
   }

   public List<Note> notes() {
      return this.notes;
   }

   /** Mitteilung, die gerade oben einschwebt; auch ausserhalb des Handys zu sehen. */
   public Note banner() {
      return this.bannerLeft > 0.0F ? this.banner : null;
   }

   /** Laeuft auch, wenn das Handy steckt und nichts gezeichnet wird. */
   public void pass(float seconds) {
      if (this.banner != null && !this.banner.sticky) {
         this.bannerLeft = Math.max(0.0F, this.bannerLeft - seconds);
      }
   }

   /** Oeffnet, was die eingeblendete Mitteilung meint. */
   public void followBanner() {
      Note n = this.banner();
      if (n != null) {
         this.follow(n);
      }
   }

   private void follow(Note n) {
      this.notes.remove(n);
      this.bannerLeft = 0.0F;
      this.shadeOpen = false;
      this.unlock();
      if (n.open != null) {
         n.open.run();
      } else {
         this.open(n.app);
      }
   }

   // ------------------------------------------------------------ Tasten

   public boolean key(int scancode, boolean down) {
      if (this.setup != null) {
         return this.setup.key(scancode, down);
      }

      if (this.locked) {
         if (down && (scancode == 44 || scancode == 40)) {
            this.unlock();
            return true;
         }

         return false;
      }

      return this.front != null && !this.shadeOpen && this.modal == null && this.front.app.key(scancode, down);
   }

   /** Liegt die Startseite frei? */
   private boolean resting() {
      return this.setup == null && !this.locked && this.front == null && !this.shadeOpen && this.modal == null;
   }

   private int homePages() {
      return Math.max(1, (this.grid().size() + PER_PAGE - 1) / PER_PAGE);
   }

   private void turnHome(int by) {
      int to = Math.max(0, Math.min(this.homePages() - 1, this.homePage + by));
      if (to != this.homePage) {
         this.homePage = to;
         Sounds.play(Sounds.TICK);
      }
   }

   /** Wischen zwischen den Seiten und die Punkte darunter. */
   private void pages() {
      Ui ui = this.ui;
      int pages = this.homePages();
      this.homePage = Math.min(this.homePage, pages - 1);
      if (pages > 1 && !ui.passive && !this.edit) {
         if (ui.dragging() && !this.homeDrag && ui.startY() > 60.0F && ui.startY() < 730.0F && Math.abs(ui.dragX()) > Math.abs(ui.dragY()) * 1.3F && Math.abs(ui.dragX()) > 12.0F) {
            this.homeDrag = true;
            ui.letTap();
         }

         if (this.homeDrag && ui.pointerDown()) {
            float at = this.homePage - ui.dragX() / Canvas.W;
            at = at < 0.0F ? at * 0.35F : at > pages - 1 ? pages - 1 + (at - pages + 1) * 0.35F : at;
            this.homeAt.jump(at);
         } else if (this.homeDrag) {
            this.homeDrag = false;
            float way = ui.pointerX() - ui.startX();
            if (Math.abs(way) > 55.0F) {
               this.turnHome(way < 0.0F ? 1 : -1);
            }
         }
      } else {
         this.homeDrag = false;
      }

      if (!this.homeDrag) {
         this.homeAt.pos += (this.homePage - this.homeAt.pos) * (1.0F - (float)Math.exp(-ui.dt * 14.0F));
      }

      if (pages > 1) {
         for (int i = 0; i < pages; i++) {
            float near = Math.max(0.0F, 1.0F - Math.abs(this.homeAt.pos - i));
            ui.c.circle(Canvas.W * 0.5F + (i - (pages - 1) * 0.5F) * 13.0F, 728.0F, 2.8F, Look.alpha(Look.WHITE, 0.4F + 0.6F * near));
         }
      }
   }

   /** Mausrad: zuerst die offene App, dann die Liste unter dem Zeiger. */
   public void wheel(float steps) {
      boolean free = this.setup == null && !this.locked && this.front != null && !this.shadeOpen && this.modal == null;
      if (this.resting()) {
         this.turnHome(steps < 0.0F ? 1 : -1);
      } else if (!free || !this.front.app.wheel(steps)) {
         this.ui.wheel(steps);
      }
   }

   /**
    * Die Tasten zum Blaettern. Sie gehen auch, waehrend man mit dem Handy in der Hand weiterspielt; ist es dort noch gesperrt,
    * entsperrt es der erste Druck.
    */
   public void page(int by, boolean again) {
      long now = System.nanoTime();
      if (again && now - this.pagedAt < 220_000_000L) {
         return;
      }

      this.pagedAt = now;
      if (this.setup == null && this.locked) {
         if (!again) {
            this.unlock();
         }

         return;
      }

      if (this.resting()) {
         this.turnHome(by);
         return;
      }

      boolean free = this.setup == null && this.front != null && !this.shadeOpen && this.modal == null;
      if (!free || !this.front.app.page(by, again)) {
         this.ui.page(by);
      }
   }

   /** Dateien, die mit der Maus ins Spiel gezogen wurden. Liefert true, wenn die offene App sie genommen hat. */
   public boolean drop(List<Path> files) {
      this.unlock();
      this.shadeOpen = false;
      this.modal = null;
      return this.front != null && this.front.app.drop(files);
   }

   /** Zwanzigmal je Sekunde. */
   public void tick() {
      for (App a : this.apps.values()) {
         a.tick();
      }
   }

   /** Haelt der Spieler das Handy quer? */
   public boolean landscape() {
      return !this.locked && this.setup == null && this.front != null && this.front.app.landscape();
   }

   /** Beim Weglegen: nichts bleibt halb gezogen. */
   public void letGo() {
      this.ui.cancel();
      this.barDown = false;
      this.carried = null;
      this.edit = false;
   }

   // ------------------------------------------------------------ Zeichnen

   public Tex screen() {
      return this.screen;
   }

   private static Tex full(String label) {
      return Tex.target(label, (int)Canvas.W * Canvas.SCALE, (int)Canvas.H * Canvas.SCALE, false);
   }

   public void draw(float dt) {
      Ui ui = this.ui;
      Canvas c = ui.c;
      if (this.screen == null) {
         this.screen = full("screen");
         this.layerA = full("app a");
         this.layerB = full("app b");
      }

      Pictures.upload();
      this.walls.ensure(this.helper);
      ui.begin(dt);
      this.step(dt);
      // Unter dem Sperrbildschirm ruht die App: Ein Video spielt erst weiter, wenn man es auch sieht.
      if (this.setup == null && this.front != null && (!this.locked || this.lock.pos > 0.01F || this.front.layer == null)) {
         this.app(this.front);
      }

      c.begin(this.screen);
      if (this.setup != null) {
         this.setup.draw(ui);
      } else {
         float gone = Ui.ease(this.lock.pos);
         boolean covered = this.front != null && this.leaving == null && this.front.steady() && !this.barDown;
         if (covered) {
            c.layer(this.front.layer, 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, -1);
         } else {
            c.opaque(this.walls.sharp(), 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, -1);
            this.home(gone);
            if (this.leaving != null) {
               this.card(this.leaving);
            }

            if (this.front != null) {
               this.card(this.front);
            }
         }

         boolean over = this.shade.pos > 0.004F;
         if (this.front != null) {
            ui.passive = this.locked || over;
            this.homeBar();
            ui.passive = false;
         }

         if (gone < 0.999F) {
            this.lockScreen(gone);
         }

         if (over) {
            this.shade();
         }
      }

      this.keys.draw(ui);
      if (this.modal != null && !this.modal.draw(ui)) {
         this.modal = null;
      }

      this.top();
      this.bannerCard();
      this.toast();
      if (this.front == null || !this.front.app.fullscreen() || this.locked) {
         ui.drawTouch();
      }

      c.end(BLACK);
      ui.end();
   }

   private void toast() {
      App a = this.setup != null ? this.setup : this.locked || this.front == null ? null : this.front.app;
      Canvas c = this.ui.c;
      if (a != null && a.landscape()) {
         c.push();
         c.translate(Canvas.W, 0.0F);
         c.rotate(90.0F, 0.0F, 0.0F);
         this.ui.drawToast(Canvas.H, a.toastBottom());
         c.pop();
      } else {
         this.ui.drawToast(Canvas.W, a == null ? 726.0F : a.toastBottom());
      }
   }

   private void step(float dt) {
      this.pass(dt);
      this.lock.step(this.locked ? 0.0F : 1.0F, 15.0F, dt);
      this.shade.step(this.shadeOpen ? 1.0F : 0.0F, 17.0F, dt);
      this.bannerPos.step(this.bannerLeft > 0.0F ? 1.0F : 0.0F, 15.0F, dt);
      if (this.front != null) {
         Card f = this.front;
         if (this.barDown && this.ui.pointerDown()) {
            this.ui.turned = f.app.landscape();
            float up = Math.max(0.0F, -this.ui.dragY());
            float side = this.ui.dragX() * 0.8F;
            float s = 1.0F - 0.5F * (1.0F - (float)Math.exp(-up / 330.0F));
            float x = Canvas.W * (1.0F - s) * 0.5F;
            float y = Canvas.H * (1.0F - s) * 0.5F;
            f.w.step(Canvas.W * s, 40.0F, dt);
            f.h.step(Canvas.H * s, 40.0F, dt);
            f.x.step(this.ui.turned ? x + up * 0.3F : x + side, 40.0F, dt);
            f.y.step(this.ui.turned ? y + side : y - up * 0.3F, 40.0F, dt);
            this.ui.turned = false;
         } else {
            f.x.step(0.0F, 17.0F, dt);
            f.y.step(0.0F, 17.0F, dt);
            f.w.step(Canvas.W, 17.0F, dt);
            f.h.step(Canvas.H, 17.0F, dt);
         }

         f.alpha.step(1.0F, 22.0F, dt);
      }

      Card l = this.leaving;
      if (l != null) {
         if (l.fromIcon) {
            Slot slot = this.slots.get(l.app.id);
            l.x.step(slot.x, 15.0F, dt);
            l.y.step(slot.y, 15.0F, dt);
            l.w.step(ICON, 15.0F, dt);
            l.h.step(ICON, 15.0F, dt);
            if (l.w.near(ICON, 0.6F) && l.h.near(ICON, 1.0F)) {
               this.leaving = null;
            }
         } else if (this.front == null || this.front.alpha.pos > 0.985F) {
            // Bleibt voll sichtbar liegen, bis die neue App sie ganz verdeckt.
            this.leaving = null;
         }
      }
   }

   /** Zeichnet die App in ihre eigene Ebene, damit sie jederzeit als Karte wandern kann. */
   private void app(Card card) {
      if (card.layer == null) {
         card.layer = this.leaving != null && this.leaving.layer == this.layerA ? this.layerB : this.layerA;
      }

      Ui ui = this.ui;
      Canvas c = ui.c;
      c.begin(card.layer);
      ui.passive = this.locked || this.shade.pos > 0.02F || this.modal != null;
      if (card.app.landscape()) {
         ui.turned = true;
         c.translate(Canvas.W, 0.0F);
         c.rotate(90.0F, 0.0F, 0.0F);
      }

      card.app.draw(ui);
      ui.turned = false;
      ui.passive = false;
      c.end(BLACK);
   }

   private void card(Card d) {
      Canvas c = this.ui.c;
      float grown = d.grown();
      float x = d.x.pos;
      float y = d.y.pos;
      float w = d.w.pos;
      float h = d.h.pos;
      float a = d.alpha.pos;
      float icon = ICON * 0.27F;
      float r = d.fromIcon ? icon + (DISPLAY_RADIUS - icon) * Math.min(1.0F, grown * 1.6F) : DISPLAY_RADIUS * w / Canvas.W;
      if (d == this.front && !d.fromIcon) {
         c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.alpha(0xFF000000, a * 0.45F));
      }

      c.push();
      c.alpha(a);
      c.shadow(x, y + 10.0F, w, h, r, 8.0F + 28.0F * grown, Look.alpha(0xFF000000, 0.5F * (1.0F - grown * grown * grown)));
      // Die Karte zeigt immer den oberen Teil in voller Breite; beim Schrumpfen faellt unten weg, was nicht mehr passt.
      float part = Math.min(1.0F, h / w * Canvas.W / Canvas.H);
      c.layer(d.layer, x, y, w, h, r, 0.0F, 0.0F, 1.0F, part, -1);
      float k = d.fromIcon ? 1.0F - Ui.ease(grown / 0.4F) : 0.0F;
      if (k > 0.003F) {
         // Die Kachel dehnt sich mit der Karte, das Zeichen darauf behaelt seine Form.
         c.alpha(k);
         d.app.backdrop(c, x, y, w, h, r);
         c.translate(x, y + (h - w) * 0.5F);
         c.scale(w / ICON, 0.0F, 0.0F);
         d.app.glyph(c, 0.0F, 0.0F, ICON);
      }

      c.pop();
   }

   // ------------------------------------------------------------ Startseite

   private void home(float unlocked) {
      Ui ui = this.ui;
      Canvas c = ui.c;
      float cover = this.front == null ? this.leaving != null ? this.leaving.grown() : 0.0F : this.front.grown() * this.front.alpha.pos;
      ui.passive = this.locked || this.front != null || this.shade.pos > 0.02F || this.modal != null;
      c.push();
      c.alpha(unlocked * (1.0F - 0.55F * cover));
      c.scale((1.12F - 0.12F * unlocked) * (1.0F - 0.07F * cover), Canvas.W * 0.5F, Canvas.H * 0.5F);
      // Weicher Schatten oben und unten, damit Schrift auf jedem Bild lesbar bleibt.
      c.vertical(-20.0F, -20.0F, Canvas.W + 40.0F, 170.0F, 0.0F, 0x66000000, 0x00000000);
      c.vertical(-20.0F, 600.0F, Canvas.W + 40.0F, 270.0F, 0.0F, 0x00000000, 0x59000000);
      if (ui.block(HOME_BACK, 0.0F, 54.0F, Canvas.W, 676.0F)) {
         this.edit = false;
      }

      if (ui.held(HOME_BACK)) {
         this.edit = true;
         Sounds.play(Sounds.TICK);
      }

      this.widgets();
      List<App> list = this.grid();
      this.pages();

      for (int i = 0; i < list.size(); i++) {
         Slot s = this.slots.get(list.get(i).id);
         if (s != this.carried) {
            s.x = ui.anim(s.id + 11, 20.0F + CELL * (i % 4) + (CELL - ICON) * 0.5F + i / PER_PAGE * Canvas.W, 15.0F) - this.homeAt.pos * Canvas.W;
            s.y = ui.anim(s.id + 13, GRID_TOP + ROW * (i % PER_PAGE / 4), 15.0F);
            if (s.x > -ICON - 20.0F && s.x < Canvas.W + 20.0F) {
               this.slot(s, true, i);
            }
         }
      }

      this.dock();
      if (this.carried != null) {
         this.carry(list);
      }

      if (this.edit && ui.button(Ui.id("os-edit-done"), Tx.t("Done", "Fertig"), Canvas.W - 108.0F, 70.0F, 80.0F, 34.0F, Ui.PRIMARY)) {
         this.edit = false;
      }

      c.pop();
      ui.passive = false;
   }

   private void widgets() {
      Ui ui = this.ui;
      Canvas c = ui.c;
      if (this.outlook != null) {
         int id = Ui.id("os-weather");
         boolean hit = ui.tap(id, 20.0F, 60.0F, 350.0F, 116.0F);
         c.push();
         c.scale(1.0F - ui.press(id) * 0.025F, Canvas.W * 0.5F, 118.0F);
         this.outlook.card(ui, 20.0F, 60.0F, 350.0F, 116.0F);
         c.pop();
         if (hit) {
            this.open("weather");
         }
      }

      float y = 188.0F;
      this.glass(20.0F, y, 169.0F, 132.0F, 24.0F, 0.34F);
      c.text(Face.BOLD, 14.0F, Tx.weekday(), 38.0F, y + 30.0F, Canvas.mix(Look.accent, Look.WHITE, 0.45F));
      c.text(Face.CLOCK, 52.0F, Tx.day(), 36.0F, y + 80.0F, Look.WHITE);
      c.text(13.5F, Tx.month(), 38.0F, y + 100.0F, 0xE6FFFFFF);
      c.text(12.0F, Tx.week(), 38.0F, y + 118.0F, 0xA6FFFFFF);
      this.glass(201.0F, y, 169.0F, 132.0F, 24.0F, 0.34F);
      c.shadow(217.0F, y + 18.0F, 46.0F, 46.0F, 13.0F, 9.0F, 0x66000000);
      c.face(Me.texture(Me.skin()), 217.0F, y + 16.0F, 46.0F, 13.0F);
      c.bold(15.0F, Type.fit(Face.BOLD, 15.0F, Me.name(), 137.0F), 217.0F, y + 82.0F, Look.WHITE);
      c.text(12.5F, Type.fit(Face.TEXT, 12.5F, Me.place(), 137.0F), 217.0F, y + 99.0F, 0xCCFFFFFF);
      c.icon(Icon.CLOCK, 223.5F, y + 113.6F, 12.5F, 0xA6FFFFFF);
      c.text(12.0F, Me.played(), 234.0F, y + 118.0F, 0xA6FFFFFF);
   }

   private void dock() {
      float x = 12.0F;
      float w = Canvas.W - 24.0F;
      this.glass(x, 736.0F, w, 92.0F, 27.0F, 0.30F);

      for (int i = 0; i < DOCK.length; i++) {
         Slot s = this.slots.get(DOCK[i]);
         if (s != null) {
            s.x = x + 8.0F + (w - 16.0F) / DOCK.length * (i + 0.5F) - ICON * 0.5F;
            s.y = 751.0F;
            this.slot(s, false, i);
         }
      }
   }

   private void slot(Slot s, boolean named, int index) {
      Ui ui = this.ui;
      Canvas c = ui.c;
      if (named && this.edit) {
         if (ui.drag(s.id, s.x - 6.0F, s.y - 4.0F, ICON + 12.0F, ICON + 26.0F) && ui.dragging()) {
            this.carried = s;
         }
      } else if (ui.tap(s.id, s.x - 8.0F, s.y - 6.0F, ICON + 16.0F, named ? ICON + 30.0F : ICON + 12.0F)) {
         this.open(s.app);
      } else if (ui.held(s.id)) {
         this.edit = true;
         Sounds.play(Sounds.TICK);
      }

      // Solange die App als Karte unterwegs ist, bleibt ihr Platz leer: die Karte ist das Symbol.
      if (this.front != null && this.front.app == s.app && this.front.fromIcon || this.leaving != null && this.leaving.app == s.app && this.leaving.fromIcon) {
         return;
      }

      c.push();
      if (this.edit && named) {
         c.rotate((float)Math.sin(ui.time * 13.0F + index * 1.7F) * 1.7F, s.x + ICON * 0.5F, s.y + ICON * 0.5F);
      }

      c.scale(1.0F - ui.press(s.id) * 0.08F, s.x + ICON * 0.5F, s.y + ICON * 0.5F);
      this.face(s, named);
      if (this.edit && named && !s.app.fixed()) {
         boolean hit = ui.tap(s.id + 17, s.x - 14.0F, s.y - 14.0F, 32.0F, 32.0F);
         c.circle(s.x + 1.0F, s.y + 1.0F, 11.0F, 0xFF3A3F52);
         c.rect(s.x - 4.5F, s.y - 0.25F, 11.0F, 2.5F, 1.25F, Look.WHITE);
         if (hit) {
            this.askRemove(s.app);
         }
      }

      c.pop();
   }

   private void face(Slot s, boolean named) {
      Canvas c = this.ui.c;
      c.shadow(s.x, s.y + 4.0F, ICON, ICON, ICON * 0.27F, 9.0F, 0x59000000);
      s.app.icon(c, s.x, s.y, ICON);
      this.ui.badge(s.app.badge(), s.x + ICON - 3.0F, s.y + 3.0F);
      if (named) {
         String n = Type.fit(Face.TEXT, 12.0F, s.app.name(), CELL - 4.0F);
         float x = s.x + (ICON - Type.width(Face.TEXT, 12.0F, n)) * 0.5F;
         c.shadow(x + 3.0F, s.y + ICON + 9.0F, Type.width(Face.TEXT, 12.0F, n) - 6.0F, 7.0F, 3.5F, 8.0F, 0x59000000);
         c.text(12.0F, n, x + 0.6F, s.y + ICON + 17.6F, 0x73000000);
         c.text(12.0F, n, x, s.y + ICON + 17.0F, Look.WHITE);
      }
   }

   /** Ein Symbol haengt am Finger; die anderen machen Platz. */
   private void carry(List<App> list) {
      Ui ui = this.ui;
      Slot s = this.carried;
      boolean on = ui.drag(s.id, 0.0F, 54.0F, Canvas.W, 676.0F);
      s.x = ui.pointerX() - ICON * 0.5F;
      s.y = ui.pointerY() - ICON * 0.5F;
      ui.set(s.id + 11, s.x + this.homeAt.pos * Canvas.W);
      // Am Rand festgehalten: weiter auf die naechste Seite.
      boolean edge = ui.pointerX() > Canvas.W - 22.0F || ui.pointerX() < 22.0F;
      this.edgeFor = edge ? this.edgeFor + ui.dt : 0.0F;
      if (this.edgeFor > 0.6F) {
         this.edgeFor = 0.0F;
         this.turnHome(ui.pointerX() < 22.0F ? -1 : 1);
      }

      ui.set(s.id + 13, s.y);
      int col = Math.max(0, Math.min(3, (int)((ui.pointerX() - 20.0F) / CELL)));
      int row = Math.max(0, Math.min(3, (int)((ui.pointerY() - GRID_TOP + 10.0F) / ROW)));
      int target = Math.min(list.size() - 1, this.homePage * PER_PAGE + row * 4 + col);
      if (list.indexOf(s.app) != target) {
         list.remove(s.app);
         list.add(target, s.app);
      }

      Canvas c = ui.c;
      c.push();
      c.scale(1.14F, s.x + ICON * 0.5F, s.y + ICON * 0.5F);
      this.face(s, false);
      c.pop();
      if (!on) {
         this.carried = null;
         JsonArray order = new JsonArray();
         list.forEach(a -> order.add(a.id));
         Data.put("settings", "order", order);
         Sounds.play(Sounds.TICK);
      }
   }

   public void askRemove(App app) {
      this.ask(
         Modal.ask(
               Tx.t("Remove “" + app.name() + "”?", "„" + app.name() + "“ entfernen?"),
               Tx.t(
                  "Your progress stays saved. You can get the app back in the App Store at any time.",
                  "Dein Fortschritt bleibt gespeichert. Du kannst die App jederzeit wieder aus dem App Store holen."
               )
            )
            .add(Tx.t("Cancel", "Abbrechen"), null)
            .add(Tx.t("Remove", "Entfernen"), null, true, () -> Prefs.install(app.id, false))
      );
   }

   /** Mattes Glas: die weiche Kopie des Hintergrunds, dazu ein Hauch Dunkel und eine helle Kante. */
   public void glass(float x, float y, float w, float h, float r, float tint) {
      Canvas c = this.ui.c;
      c.opaque(this.walls.soft(), x, y, w, h, r, x / Canvas.W, y / Canvas.H, (x + w) / Canvas.W, (y + h) / Canvas.H, -1);
      c.rect(x, y, w, h, r, Look.alpha(0xFF0A0A0B, tint));
      c.stroke(x, y, w, h, r, 1.0F, 0x24FFFFFF);
   }

   // ------------------------------------------------------------ Leisten

   /** Strich am unteren Rand: hochziehen oder antippen fuehrt zur Startseite. */
   private void homeBar() {
      Ui ui = this.ui;
      if (ui.keyboard > 1.0F) {
         this.barDown = false;
         return;
      }

      Canvas c = ui.c;
      c.push();
      if (this.front.app.landscape()) {
         ui.turned = true;
         c.translate(Canvas.W, 0.0F);
         c.rotate(90.0F, 0.0F, 0.0F);
      }

      float w = ui.width();
      float h = ui.height();
      this.barDown = ui.drag(HOME_BAR, w * 0.5F - 150.0F, h - 24.0F, 300.0F, 24.0F);
      float p = ui.press(HOME_BAR);
      // Ueber Filmen und Spielen tritt der Strich zurueck, sobald niemand mehr etwas beruehrt.
      float shown = ui.anim(HOME_BAR + 2, !this.front.steady() ? 0.0F : this.front.app.fullscreen() && ui.idle() > 2.5F ? 0.35F : 1.0F, 8.0F);
      int color = this.front.app.fullscreen() || Look.dark ? Look.WHITE : 0xFF101218;
      c.rect(w * 0.5F - 68.0F - p * 6.0F, h - 12.0F, 136.0F + p * 12.0F, 5.0F, 2.5F, Look.alpha(color, (0.62F + p * 0.3F) * shown));
      boolean go = ui.dropped(HOME_BAR) && (ui.dragY() < -46.0F || ui.dropSpeedY() < -380.0F) || ui.tappedOn(HOME_BAR);
      ui.turned = false;
      c.pop();
      if (go) {
         this.home();
      }
   }

   private void top() {
      Ui ui = this.ui;
      Canvas c = ui.c;
      boolean open = this.setup != null || this.front != null && this.front.grown() > 0.9F && !this.locked && this.shade.pos < 0.5F;
      App a = this.setup != null ? this.setup : this.front == null ? null : this.front.app;
      if (!open || !a.landscape()) {
         int color = open && a.status() != 0 ? a.status() : open && !a.fullscreen() && !Look.dark ? 0xFF11131C : Look.WHITE;
         ui.passive = this.setup != null || this.locked || this.modal != null;
         boolean pull = ui.drag(TOP_BAR, 0.0F, 0.0F, Canvas.W, this.shadeOpen ? 0.0F : 38.0F);
         if (pull && ui.dragY() > 26.0F || ui.tappedOn(TOP_BAR)) {
            this.shadeOpen = true;
            ui.focus(null);
         }

         if (this.lock.pos > 0.5F || this.setup != null) {
            c.bold(16.0F, Tx.clock(), 34.0F, 33.0F, color);
         }

         ui.passive = false;
         this.symbols(color);
      }

      this.pill();
   }

   /** Der Ausschnitt fuer die Kamera; laeuft etwas weiter, wird er breiter und zeigt es. */
   private void pill() {
      Ui ui = this.ui;
      Canvas c = ui.c;
      Live now = null;
      for (Live l : this.lives) {
         if (l.width() > 0.0F && !this.showing(l.app())) {
            now = l;
            break;
         }
      }

      if (now != null) {
         this.live = now;
      }

      float want = now == null ? PILL : Math.max(PILL, now.width());
      float w = this.pill.step(want, 17.0F, ui.dt);
      float x = (Canvas.W - w) * 0.5F;
      if (now != null) {
         int id = Ui.id("os-pill");
         ui.passive = this.setup != null || this.modal != null;
         if (ui.tap(id, x, PILL_Y - 6.0F, w, PILL_H + 12.0F)) {
            now.open(this);
         }

         ui.passive = false;
      }

      c.rect(x, PILL_Y, w, PILL_H, PILL_H * 0.5F, 0xFF000000);
      float k = this.live == null ? 0.0F : Math.max(0.0F, Math.min(1.0F, (w - PILL) / Math.max(1.0F, this.live.width() - PILL)));
      if (k > 0.02F && this.live.width() > 0.0F) {
         c.push();
         c.alpha(k * k);
         this.live.draw(ui, x, PILL_Y, w, PILL_H);
         c.pop();
      } else {
         c.circle(Canvas.W * 0.5F + 34.0F, PILL_Y + PILL_H * 0.5F, 5.2F, 0xFF0C0E17);
         c.circle(Canvas.W * 0.5F + 34.0F, PILL_Y + PILL_H * 0.5F, 2.4F, 0xFF141A33);
         c.circle(Canvas.W * 0.5F + 33.2F, PILL_Y + PILL_H * 0.5F - 0.8F, 0.9F, 0xFF2D3A66);
      }
   }

   /** Verbindung, Ruhezeichen und Akku oben rechts. */
   private void symbols(int color) {
      Canvas c = this.ui.c;
      float x = Canvas.W - 30.0F;
      int percent = Battery.percent();
      boolean charging = Battery.charging();
      int fill = charging ? Look.GREEN : percent <= 20 ? Look.RED : color;
      c.rect(x - 0.6F, 24.6F, 2.0F, 4.8F, 1.0F, Look.alpha(color, 0.5F));
      c.stroke(x - 27.5F, 20.7F, 25.5F, 12.6F, 4.2F, 1.1F, Look.alpha(color, 0.5F));
      c.rect(x - 25.6F, 22.6F, Math.max(2.5F, 21.7F * percent / 100.0F), 8.8F, 2.5F, fill);
      x -= 34.0F;
      if (charging) {
         c.icon(Icon.BOLT, x - 4.0F, 27.0F, 12.0F, Look.GREEN);
         x -= 12.0F;
      }

      boolean room = this.pill.pos < 150.0F;
      if (Prefs.percent && room) {
         String s = percent + "%";
         float w = Type.width(Face.BOLD, 13.0F, s);
         c.bold(13.0F, s, x - w, 31.7F, color);
         x -= w + 8.0F;
      }

      if (!room) {
         return;
      }

      boolean on = this.online.getAsBoolean();
      c.icon(on ? Icon.WIFI : Icon.OFFLINE, x - 8.0F, 26.5F, 17.0F, on ? color : Look.alpha(color, 0.6F));
      if (Prefs.quiet) {
         c.icon(Icon.MOON, x - 30.0F, 27.0F, 14.0F, color);
      }
   }

   // ------------------------------------------------------------ Sperrbildschirm

   private void lockScreen(float gone) {
      Ui ui = this.ui;
      Canvas c = ui.c;
      ui.passive = !this.locked;
      if (this.front != null) {
         c.push();
         c.alpha(1.0F - gone);
         c.opaque(this.walls.sharp(), 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, -1);
         c.pop();
      }

      boolean held = ui.drag(LOCK, 0.0F, 0.0F, Canvas.W, Canvas.H);
      float up = held ? Math.max(0.0F, -ui.dragY()) : 0.0F;
      if (ui.dropped(LOCK) && (ui.dragY() < -90.0F || ui.dropSpeedY() < -420.0F) || ui.tappedOn(LOCK)) {
         this.unlock();
      }

      float pulled = ui.anim(LOCK + 2, up, held ? 60.0F : 12.0F);
      c.push();
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.alpha(0xFF000000, 0.22F * (1.0F - gone)));
      c.alpha((1.0F - Ui.ease(gone * 1.5F)) * (1.0F - Math.min(0.75F, pulled / 420.0F)));
      c.translate(0.0F, -gone * 260.0F - pulled * 0.6F);
      c.icon(gone * 3.0F + pulled / 200.0F > 0.4F ? Icon.UNLOCK : Icon.LOCK, Canvas.W * 0.5F, 82.0F, 20.0F, 0xE6FFFFFF);
      c.centered(Face.TEXT, 18.0F, Tx.today(), Canvas.W * 0.5F, 122.0F, 0xF2FFFFFF);
      c.centered(Face.CLOCK, 104.0F, Tx.clock(), Canvas.W * 0.5F, 190.0F, Look.WHITE);
      if (this.outlook != null) {
         this.outlook.line(ui, Canvas.W * 0.5F, 266.0F);
      }

      this.lockNotes(this.player != null && this.player.draw(ui, 16.0F, 638.0F, Canvas.W - 32.0F, 96.0F) ? 630.0F : 720.0F);
      c.translate(0.0F, pulled * 0.6F);
      this.lockButton(Icon.PHONE, 58.0F, "phone");
      this.lockButton(Icon.CAMERA, Canvas.W - 58.0F, "camera");
      float bob = (float)Math.sin(ui.time * 2.4F) * 3.0F;
      c.icon(Icon.UP, Canvas.W * 0.5F, 768.0F + bob, 20.0F, 0xB3FFFFFF);
      c.centered(Face.TEXT, 14.0F, this.how.get(), Canvas.W * 0.5F, 795.0F, 0xCCFFFFFF);
      c.pop();
      ui.passive = false;
   }

   private void lockButton(Icon icon, float cx, String app) {
      Ui ui = this.ui;
      int id = Ui.id("os-lock-" + app);
      boolean hit = ui.tap(id, cx - 30.0F, 745.0F, 60.0F, 60.0F);
      ui.c.push();
      ui.c.scale(1.0F + ui.press(id) * 0.12F, cx, 775.0F);
      this.glass(cx - 26.0F, 749.0F, 52.0F, 52.0F, 26.0F, 0.35F);
      ui.c.icon(icon, cx, 775.0F, 24.0F, Look.WHITE);
      ui.c.pop();
      if (hit) {
         this.open(app);
      }
   }

   private void lockNotes(float bottom) {
      if (this.notes.isEmpty()) {
         return;
      }

      Ui ui = this.ui;
      float h = Math.min(bottom - 320.0F, this.notes.size() * 82.0F);
      ui.beginScroll(this.lockScroll, 0.0F, bottom - h, Canvas.W, h, this.notes.size() * 82.0F);

      for (int i = 0; i < this.notes.size(); i++) {
         if (this.noteCard(this.notes.get(i), 14.0F, i * 82.0F, Canvas.W - 28.0F, "lock", i)) {
            break;
         }
      }

      ui.endScroll();
   }

   /** @return true, wenn sie getippt oder geschlossen wurde; die Liste hat sich dann geaendert */
   private boolean noteCard(Note n, float x, float y, float w, String place, int index) {
      Ui ui = this.ui;
      Canvas c = ui.c;
      if (!c.shows(x, y, w, 74.0F)) {
         return false;
      }

      int id = Ui.id("note-" + place, index);
      boolean hit = ui.tap(id, x, y, w - 44.0F, 74.0F);
      boolean away = ui.tap(id + 2, x + w - 44.0F, y, 44.0F, 74.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.02F, x + w * 0.5F, y + 37.0F);
      c.opaque(this.walls.soft(), x, y, w, 74.0F, 22.0F, 0.05F, 0.4F, 0.95F, 0.52F, -1);
      c.rect(x, y, w, 74.0F, 22.0F, 0x9E141416);
      c.stroke(x, y, w, 74.0F, 22.0F, 1.0F, 0x1FFFFFFF);
      this.noteText(n, x, y, w - 40.0F);
      c.icon(Icon.CLOSE, x + w - 23.0F, y + 37.0F, 14.0F, 0x99FFFFFF);
      c.pop();
      if (hit) {
         this.follow(n);
      } else if (away) {
         this.notes.remove(n);
      }

      return hit || away;
   }

   private void noteText(Note n, float x, float y, float w) {
      Canvas c = this.ui.c;
      App app = this.apps.get(n.app);
      Tex face = n.face == null ? null : n.face.get();
      if (face != null) {
         c.face(face, x + 15.0F, y + 17.0F, 40.0F, 12.0F);
         if (app != null) {
            app.icon(c, x + 41.0F, y + 43.0F, 19.0F);
         }
      } else if (app != null) {
         app.icon(c, x + 15.0F, y + 17.0F, 40.0F);
      }

      String when = Tx.ago(n.at);
      float ww = Type.width(Face.TEXT, 12.0F, when);
      c.text(12.0F, when, x + w - ww - 8.0F, y + 30.0F, 0x99FFFFFF);
      c.bold(15.0F, Type.fit(Face.BOLD, 15.0F, n.title, w - 82.0F - ww), x + 68.0F, y + 31.0F, Look.WHITE);
      c.text(14.0F, Type.fit(Face.TEXT, 14.0F, n.text, w - 78.0F), x + 68.0F, y + 52.0F, 0xD9FFFFFF);
   }

   private void bannerCard() {
      if (this.bannerPos.pos < 0.01F || this.banner == null) {
         return;
      }

      Ui ui = this.ui;
      Canvas c = ui.c;
      c.push();
      if (this.landscape()) {
         ui.turned = true;
         c.translate(Canvas.W, 0.0F);
         c.rotate(90.0F, 0.0F, 0.0F);
         c.translate((Canvas.H - Canvas.W) * 0.5F, -34.0F);
      }

      float x = 10.0F;
      float y = -90.0F + 138.0F * Ui.ease(this.bannerPos.pos);
      float w = Canvas.W - 20.0F;
      Note n = this.banner;
      ui.passive = this.bannerLeft <= 0.0F;
      boolean held = ui.drag(BANNER, x, y, w, 74.0F);
      // Ein klingelnder Anruf laesst sich nicht wegwischen, er hat zwei Knoepfe.
      if (!n.sticky && (held && ui.dragY() < -14.0F || ui.dropped(BANNER) && ui.dragY() < -8.0F)) {
         this.bannerLeft = 0.0F;
      }

      boolean tapped = ui.tappedOn(BANNER);
      c.shadow(x, y + 8.0F, w, 74.0F, 24.0F, 24.0F, 0x99000000);
      c.rect(x, y, w, 74.0F, 24.0F, 0xF51C1C1F);
      c.stroke(x, y, w, 74.0F, 24.0F, 1.0F, 0x24FFFFFF);
      this.noteText(n, x, y, n.yes == null ? w : w - 108.0F);
      Runnable run = null;
      if (n.yes != null) {
         boolean ringing = n.app.equals("calls") || n.app.equals("phone");
         if (ui.iconButton(Ui.id("os-banner-no"), ringing ? Icon.HANG_UP : Icon.CLOSE, x + w - 86.0F, y + 37.0F, 46.0F, Look.WHITE, Look.RED)) {
            run = n.no;
         }

         if (ui.iconButton(Ui.id("os-banner-yes"), !ringing ? Icon.CHECK : n.app.equals("calls") ? Icon.VIDEO : Icon.PHONE, x + w - 32.0F, y + 37.0F, 46.0F, Look.WHITE, 0xFF22B573)) {
            run = n.yes;
         }
      }

      ui.passive = false;
      ui.turned = false;
      c.pop();
      if (run != null) {
         run.run();
      } else if (tapped) {
         this.follow(n);
      }
   }

   // ------------------------------------------------------------ Leiste zum Herunterziehen

   private void shade() {
      Ui ui = this.ui;
      Canvas c = ui.c;
      c.push();
      c.translate(0.0F, (this.shade.pos - 1.0F) * Canvas.H);
      if (ui.block(Ui.id("os-shade"), 0.0F, 0.0F, Canvas.W, Canvas.H)) {
         this.shadeOpen = false;
      }

      c.opaque(this.walls.soft(), 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, -1);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0xB307080E);
      c.text(Face.CLOCK, 46.0F, Tx.clock(), 24.0F, 108.0F, Look.WHITE);
      c.right(Face.TEXT, 14.0F, Tx.today(), Canvas.W - 24.0F, 104.0F, 0xCCFFFFFF);
      this.quick(0, Icon.MOON, Tx.t("Quiet", "Ruhe"), Prefs.quiet, () -> Prefs.set("quiet", !Prefs.quiet));
      this.quick(1, Icon.EYE, Tx.t("Dark", "Dunkel"), Prefs.dark, () -> Prefs.set("dark", !Prefs.dark));
      this.quick(2, Prefs.sounds ? Icon.BELL : Icon.MUTE, Tx.t("Sounds", "Töne"), Prefs.sounds, () -> Prefs.setHere("sounds", !Prefs.sounds));
      this.quick(3, Icon.GEAR, Tx.t("Settings", "Optionen"), false, () -> this.open("settings"));
      float y = 236.0F;
      Prefs.brightness = this.level(Ui.id("os-bright"), Icon.SUN, Prefs.brightness, 0.25F, y, "brightness");
      Prefs.volume = this.level(Ui.id("os-volume"), Prefs.volume > 0.01F ? Icon.VOLUME : Icon.MUTE, Prefs.volume, 0.0F, y + 62.0F, "volume");
      y += 130.0F;
      if (this.player != null && this.player.draw(ui, 16.0F, y, Canvas.W - 32.0F, 96.0F)) {
         y += 108.0F;
      }

      if (this.notes.isEmpty()) {
         c.icon(Icon.BELL, Canvas.W * 0.5F, y + 92.0F, 30.0F, 0x66FFFFFF);
         c.centered(Face.TEXT, 15.0F, Tx.t("No notifications", "Keine Mitteilungen"), Canvas.W * 0.5F, y + 124.0F, 0x99FFFFFF);
      } else {
         c.bold(15.0F, Tx.t("Notifications", "Mitteilungen"), 24.0F, y + 24.0F, Look.WHITE);
         if (ui.button(Ui.id("os-clear"), Tx.t("Clear all", "Alle löschen"), Canvas.W - 130.0F, y + 2.0F, 114.0F, 32.0F, Ui.GHOST)) {
            this.notes.clear();
         }

         float top = y + 40.0F;
         ui.beginScroll(this.shadeScroll, 0.0F, top, Canvas.W, 796.0F - top, this.notes.size() * 82.0F);

         for (int i = 0; i < this.notes.size(); i++) {
            if (this.noteCard(this.notes.get(i), 14.0F, i * 82.0F, Canvas.W - 28.0F, "shade", i)) {
               break;
            }
         }

         ui.endScroll();
      }

      boolean grip = ui.drag(SHADE, 0.0F, 800.0F, Canvas.W, 44.0F);
      c.rect(Canvas.W * 0.5F - 26.0F, 826.0F, 52.0F, 5.0F, 2.5F, 0x99FFFFFF);
      if (grip && ui.dragY() < -20.0F || ui.tappedOn(SHADE)) {
         this.shadeOpen = false;
      }

      c.pop();
   }

   private void quick(int index, Icon icon, String name, boolean on, Runnable run) {
      Ui ui = this.ui;
      Canvas c = ui.c;
      float cx = 20.0F + CELL * (index + 0.5F);
      float cy = 158.0F;
      int id = Ui.id("os-quick", index);
      boolean hit = ui.tap(id, cx - 38.0F, cy - 30.0F, 76.0F, 84.0F);
      float t = ui.anim(id + 2, on ? 1.0F : 0.0F, 18.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.08F, cx, cy);
      c.circle(cx, cy, 28.0F, Canvas.mix(0x2EFFFFFF, Look.accent, t));
      c.icon(icon, cx, cy, 25.0F, t > 0.5F ? Look.onAccent() : Look.WHITE);
      c.pop();
      c.centered(Face.TEXT, 12.5F, name, cx, cy + 43.0F, 0xE6FFFFFF);
      if (hit) {
         run.run();
         Sounds.play(Sounds.TICK);
      }
   }

   /** Breiter Balken zum Ziehen; gespeichert wird erst beim Loslassen. */
   private float level(int id, Icon icon, float value, float low, float y, String key) {
      Ui ui = this.ui;
      Canvas c = ui.c;
      float x = 20.0F;
      float w = Canvas.W - 40.0F;
      if (ui.drag(id, x, y, w, 50.0F)) {
         value = low + (1.0F - low) * Math.max(0.0F, Math.min(1.0F, (ui.pointerX() - x - 25.0F) / (w - 50.0F)));
      }

      if (ui.dropped(id) || ui.tappedOn(id)) {
         Prefs.setHere(key, Math.round(value * 100.0F) / 100.0F);
      }

      float f = (value - low) / (1.0F - low);
      c.rect(x, y, w, 50.0F, 25.0F, 0x2EFFFFFF);
      c.rect(x, y, 50.0F + (w - 50.0F) * f, 50.0F, 25.0F, 0xF2FFFFFF);
      c.icon(icon, x + 26.0F, y + 25.0F, 21.0F, 0xFF1A1D28);
      return value;
   }
}
