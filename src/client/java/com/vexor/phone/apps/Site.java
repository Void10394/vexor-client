package com.vexor.phone.apps;

import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Social;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import com.vexor.phone.web.Pane;
import com.vexor.phone.web.View;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

/**
 * Die echte Seite eines Dienstes als Inhalt einer App: oben die Seite, unten ein schmaler Streifen mit Zurueck und Menue.
 * Fenster, die die Seite oeffnet (zum Beispiel zum Anmelden), legen sich mit einem eigenen Kopf darueber.
 */
final class Site implements Pane.Owner {
   static final float TOP = 54.0F;
   static final float LOW = 808.0F;
   private static final float HEAD = 46.0F;
   private static final float NOTCH = 54.0F;
   private static final float STRIP = 34.0F;
   /** Hoehe der Leiste, die dasteht, solange die Seite die Kamera benutzt. */
   static final float CAMERA = 46.0F;
   private static final float[] ZOOMS = {0.5F, 0.65F, 0.8F, 1.0F, 1.25F, 1.5F};
   private final String app;
   private final String home;
   /** So zeigt sich die Seite, wenn niemand etwas anderes will: fuers Handy oder fuer Computer. */
   private final boolean usual;
   /** Zoom, bei dem die Computer-Seite auf das Handy passt. */
   private final float fits;
   private final List<Pane> panes = new ArrayList<>();
   private final Shade upper = new Shade();
   private final Shade lower = new Shade();
   /** Quer gehalten, weil der Spieler es im Menue so wollte. */
   private boolean turned;
   private boolean across;

   Site(String app, String home, boolean phone, float fits) {
      this.app = app;
      this.home = home;
      this.usual = phone;
      this.fits = fits;
   }

   private boolean phone() {
      String want = Data.text(Data.section(Data.here, "web"), "view-" + this.app, "");
      return want.isEmpty() ? this.usual : want.equals("phone");
   }

   private String zoomKey() {
      return "zoom-" + this.app + (this.phone() ? "" : "-pc");
   }

   /** Eine Farbe, die weich zur naechsten wechselt. */
   static final class Shade {
      private int from;
      private int to;
      private float way = 1.0F;

      int follow(int want, float dt) {
         if (want != this.to) {
            this.from = this.to == 0 ? want : this.now();
            this.to = want;
            this.way = 0.0F;
         }

         this.way = Math.min(1.0F, this.way + dt * 5.0F);
         return this.now();
      }

      private int now() {
         return Canvas.mix(this.from, this.to, Ui.ease(this.way));
      }

      /** Zeichen, die sich von dieser Farbe abheben. */
      static int ink(int under) {
         return Look.luminance(under) > 0.6F ? 0xFF11131C : Look.WHITE;
      }
   }

   private Pane front() {
      if (this.panes.isEmpty()) {
         this.begin(this.home);
      }

      return this.panes.get(this.panes.size() - 1);
   }

   private void begin(String url) {
      Pane p = new Pane(this, url, this.phone());
      p.zoom(Data.decimal(Data.section(Data.here, "web"), this.zoomKey(), this.phone() ? 1.0F : this.fits));
      this.panes.add(p);
   }

   /** Dieselbe Seite in der anderen Ansicht; die Anmeldung gilt in beiden. */
   private void other() {
      String url = open(this.panes.get(0).url());
      Data.putHere("web", "view-" + this.app, this.phone() ? "pc" : "phone");
      this.panes.forEach(Pane::close);
      this.panes.clear();
      this.begin(url);
   }

   /** YouTube merkt sich die Computer-Seite in der Adresse; damit kaeme man nie wieder zur Seite fuers Handy. */
   static String open(String url) {
      return url.replace("?app=desktop&", "?").replace("&app=desktop&", "&").replaceFirst("[?&]app=desktop$", "");
   }

   /** Liegt gerade ein Fenster ueber der ersten Seite? */
   boolean covered() {
      return this.panes.size() > 1;
   }

   /** Nimmt ein Fenster auf, das eine andere Seite der App geoeffnet hat. */
   void adopt(Pane child) {
      child.owner(this);
      child.alone();
      this.front();
      this.popup(child);
   }

   /** Oeffnet eine Adresse in einem Fenster ueber der ersten Seite. */
   void window(String url) {
      this.front();
      Pane p = new Pane(this, url, this.phone());
      p.zoom(this.panes.get(0).zoom());
      this.popup(p);
   }

   void script(String js, java.util.function.Consumer<String> result) {
      this.front().script(js, result);
   }

   /** Beginnt wieder auf der ersten Seite. */
   void restart() {
      while (this.panes.size() > 1) {
         this.panes.remove(this.panes.size() - 1).close();
      }

      this.front().go(this.home);
   }

   @Override
   public String app() {
      return this.app;
   }

   @Override
   public void popup(Pane child) {
      if (this.panes.size() > 4) {
         child.close();
      } else {
         this.panes.add(child);
      }
   }

   @Override
   public void over(Pane pane) {
      if (this.panes.size() > 1 && this.panes.remove(pane)) {
         pane.close();
      }
   }

   boolean landscape() {
      return this.across;
   }

   boolean fullscreen() {
      return !this.panes.isEmpty() && this.front().fullscreen();
   }

   int status() {
      return Shade.ink(this.upper.now());
   }

   boolean wheel(float steps) {
      if (Phone.aiming()) {
         this.front().zoomCamera(steps);
      } else {
         this.front().wheel(steps);
      }

      return true;
   }

   void page(int by, boolean again) {
      this.front().page(by, again);
   }

   /** @return false, wenn es nichts mehr zurueck gibt */
   boolean back() {
      if (this.front().back()) {
         return true;
      }

      if (this.panes.size() > 1) {
         this.over(this.front());
         return true;
      }

      if (this.turned) {
         this.turned = false;
         return true;
      }

      return false;
   }

   void draw(Ui ui, float top) {
      Canvas c = ui.c;
      Pane p = this.front();
      if (this.across) {
         this.wide(ui, p);
      } else {
         boolean full = p.fullscreen();
         boolean head = this.panes.size() > 1 && !full;
         float from = top + (head ? HEAD : 0.0F);
         float low = full ? Canvas.H : LOW;
         int up = head || p.blank() ? Look.bg() : full ? 0xFF000000 : p.edge(false) == 0 ? Look.bg() : p.edge(false);
         int down = p.blank() ? Look.bg() : p.edge(true) == 0 ? Look.bg() : p.edge(true);
         int a = this.upper.follow(up, ui.dt);
         int b = this.lower.follow(down, ui.dt);
         boolean film = p.filming() && !full;
         c.rect(0.0F, 0.0F, Canvas.W, from, 0.0F, a);
         p.draw(ui, 0.0F, from, Canvas.W, low - from - (film ? CAMERA : 0.0F));
         bar(ui, p, 0.0F, from, Canvas.W);
         if (head) {
            this.head(ui, p, top);
         }

         if (!full) {
            c.rect(0.0F, LOW, Canvas.W, Canvas.H - LOW, 0.0F, b);
            if (film) {
               c.rect(0.0F, LOW - CAMERA, Canvas.W, CAMERA + 1.0F, 0.0F, b);
               camera(ui, p, 0.0F, LOW - CAMERA, Canvas.W, Shade.ink(b));
            }

            this.strip(ui, p, 34.0F, Canvas.W - 34.0F, LOW + 15.0F, Shade.ink(b));
         }
      }

      // Erst nach dem Zeichnen umschalten, damit ein Bild nie halb hoch und halb quer entsteht.
      this.across = p.wide() || this.turned && !(p.fullscreen() && !p.wide());
   }

   private void wide(Ui ui, Pane p) {
      Canvas c = ui.c;
      if (p.fullscreen()) {
         p.draw(ui, 0.0F, 0.0F, Canvas.H, Canvas.W);
         return;
      }

      int b = this.lower.follow(p.edge(true) == 0 ? Look.bg() : p.edge(true), ui.dt);
      c.rect(0.0F, 0.0F, Canvas.H, Canvas.W, 0.0F, b);
      p.draw(ui, NOTCH, 0.0F, Canvas.H - NOTCH, Canvas.W - STRIP - (p.filming() ? CAMERA : 0.0F));
      bar(ui, p, NOTCH, 0.0F, Canvas.H - NOTCH);
      if (p.filming()) {
         camera(ui, p, NOTCH, Canvas.W - STRIP - CAMERA, Canvas.H - NOTCH, Shade.ink(b));
      }

      this.strip(ui, p, NOTCH + 34.0F, Canvas.H - 44.0F, Canvas.W - STRIP + 15.0F, Shade.ink(b));
   }

   private void strip(Ui ui, Pane p, float left, float right, float y, int ink) {
      boolean can = p.canBack() || this.panes.size() > 1;
      if (ui.iconButton(Ui.id("site-back"), Icon.BACK, left, y, 21.0F, Look.alpha(ink, can ? 0.9F : 0.28F), 0) && can) {
         this.back();
      }

      if (ui.iconButton(Ui.id("site-more"), Icon.MORE, right, y, 22.0F, Look.alpha(ink, 0.9F), 0)) {
         this.menu(p);
      }
   }

   /** Solange die Seite die Kamera benutzt: umdrehen und sich damit umsehen. */
   static void camera(Ui ui, Pane p, float x, float y, float w, int ink) {
      Canvas c = ui.c;
      float cy = y + CAMERA * 0.5F;
      if (Phone.aiming()) {
         c.centered(Face.BOLD, 14.0F, Tx.t("Click: back to the phone · Wheel: zoom", "Klick: zurück zum Handy · Rad: Zoom"), x + w * 0.5F, cy, ink);
         return;
      }

      c.circle(x + 24.0F, cy, 5.0F, 0xFF34C759);
      c.bold(14.0F, Tx.t("Camera", "Kamera"), x + 36.0F, cy + 5.0F, ink);
      float look = Tx.german ? 112.0F : 130.0F;
      float turn = Tx.german ? 100.0F : 78.0F;
      float right = x + w - 14.0F;
      if (ui.button(Ui.id("site-look"), Tx.t("Look around", "Umsehen"), Icon.EYE, right - look, cy - 16.0F, look, 32.0F, Ui.SECONDARY, true)) {
         Phone.aim();
      }

      if (ui.button(Ui.id("site-turn"), Tx.t("Flip", "Drehen"), Icon.FLIP, right - look - 8.0F - turn, cy - 16.0F, turn, 32.0F, Ui.SECONDARY, true)) {
         p.turnCamera();
      }
   }

   private void head(Ui ui, Pane p, float y) {
      Canvas c = ui.c;
      if (ui.iconButton(Ui.id("site-close"), Icon.CLOSE, 30.0F, y + HEAD * 0.5F, 20.0F, Look.text(), 0)) {
         this.over(p);
         return;
      }

      host(c, p.url(), Canvas.W * 0.5F, y + HEAD * 0.5F, 230.0F);
      c.rect(0.0F, y + HEAD - 0.75F, Canvas.W, 0.75F, 0.0F, Look.line());
   }

   /** Schloss und Name der Seite, damit man immer sieht, wo man sich gerade anmeldet. */
   static void host(Canvas c, String url, float cx, float cy, float max) {
      boolean safe = url.startsWith("https://");
      String name = shorten(url);
      String s = Type.fit(Face.BOLD, 15.0F, name, max - 20.0F);
      float w = Type.width(Face.BOLD, 15.0F, s);
      c.icon(safe ? Icon.LOCK : Icon.UNLOCK, cx - w * 0.5F - 4.0F, cy - 0.5F, 13.0F, safe ? Look.sub() : Look.YELLOW);
      c.centered(Face.BOLD, 15.0F, s, cx + 8.0F, cy, Look.text());
   }

   static String shorten(String url) {
      String h = View.host(url);
      return h.startsWith("www.") ? h.substring(4) : h.isEmpty() ? url : h;
   }

   /** Duenner Ladebalken am oberen Rand. */
   static void bar(Ui ui, Pane p, float x, float y, float w) {
      float at = p.progress(ui.dt);
      if (at > 0.0F) {
         ui.c.rect(x, y, w * at, 2.5F, 0.0F, Look.accent);
      }
   }

   private void menu(Pane p) {
      Phone.os.ask(
         Modal.sheet(shorten(p.url()))
            .add(Tx.t("Reload", "Neu laden"), Icon.FLIP, false, p::reload)
            .add(Tx.t("Back to the start", "Zurück zum Anfang"), Icon.HOME, false, this::restart)
            .add(Tx.t("Copy link", "Link kopieren"), Icon.COPY, false, () -> copy(p.url()))
            .add(Tx.t("Send in a chat", "In einem Chat senden"), Icon.SEND, false, () -> send(p.url()))
            .add(this.phone() ? Tx.t("Page for computers", "Seite für Computer") : Tx.t("Page for phones", "Seite fürs Handy"), this.phone() ? Icon.SCREEN : Icon.DEVICE, false, this::other)
            .add(Tx.t("Zoom", "Zoom") + ": " + Math.round(p.zoom() * 100.0F) + " %", Icon.SEARCH, false, () -> this.zoom(p))
            .add(this.turned ? Tx.t("Hold upright", "Hochkant halten") : Tx.t("Turn sideways", "Quer halten"), Icon.TURN, false, () -> this.turned = !this.turned)
            .add(Tx.t("Open on PC", "Am PC öffnen"), Icon.ARROW_OUT, false, () -> Pane.outside(p.url()))
      );
   }

   private void zoom(Pane p) {
      zooms(p, z -> {
         Data.putHere("web", this.zoomKey(), z);
         this.panes.forEach(o -> o.zoom(z));
      });
   }

   static void zooms(Pane p, java.util.function.Consumer<Float> pick) {
      Modal m = Modal.sheet(Tx.t("Zoom", "Zoom"));
      for (float z : ZOOMS) {
         m.add(Math.round(z * 100.0F) + " %", Math.abs(p.zoom() - z) < 0.01F ? Icon.CHECK : null, false, () -> pick.accept(z));
      }

      Phone.os.ask(m);
   }

   static void copy(String url) {
      Minecraft.getInstance().keyboardHandler.setClipboard(url);
      Phone.os.ui.toast(Tx.t("Link copied", "Link kopiert"));
   }

   static void send(String url) {
      MessagesApp.share(chat -> Social.send(chat, url));
   }
}
