package com.vexor.phone.apps;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.apps.Site.Shade;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Remote;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Nav;
import com.vexor.phone.ui.Rows;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Spring;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import com.vexor.phone.web.Pane;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Der Browser des Handys: Adresszeile unten, Tabs, Favoriten und Verlauf. Alles davon bleibt auf diesem PC. */
public final class WebApp extends App {
   private static final int MOST_TABS = 12;
   private static final int MOST_PAST = 300;
   private static final float TOP = 54.0F;
   private static final float LOW = 768.0F;
   private static final float CARD_W = 172.0F;
   private static final float CARD_H = 218.0F;
   private static final float STEP = CARD_H + 44.0F;
   private static final float NOTCH = 54.0F;
   private static final float STRIP = 34.0F;
   private static final int PILL = Ui.id("web-pill");
   private static final int[] COLORS = {0xFF4DA3FF, 0xFF34C98F, 0xFFFF9F43, 0xFFFF6B81, 0xFF9B7BFF, 0xFF2BC4D8, 0xFFE0689A, 0xFF7A8BA8};
   private static final String[][] ENGINES = {
      {"DuckDuckGo", "https://duckduckgo.com/?q="},
      {"Google", "https://www.google.com/search?q="},
      {"Bing", "https://www.bing.com/search?q="},
      {"Startpage", "https://www.startpage.com/sp/search?query="},
      {"Ecosia", "https://www.ecosia.org/search?q="}
   };
   private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N}_-]+(\\.[\\p{L}\\p{N}_-]+)*\\.\\p{L}{2,}(:\\d{1,5})?([/?#]\\S*)?");
   private static final Pattern NUMBER = Pattern.compile("(localhost|\\d{1,3}(\\.\\d{1,3}){3})(:\\d{1,5})?([/?#]\\S*)?");
   /** Sucht das groesste Symbol der Seite, das kein SVG ist. */
   private static final String ICON = "(()=>{let b='',s=0;for(const l of document.querySelectorAll('link[rel]')){const r=l.rel.toLowerCase();"
      + "if(!/icon/.test(r)||/mask/.test(r))continue;const u=l.href;if(!u.startsWith('https:')||/\\.(svg|ico)(\\?|$)/i.test(u)||/svg/.test(l.type))continue;"
      + "let z=r.includes('apple')?180:32;const m=/(\\d+)x/.exec(l.sizes&&l.sizes.value||'');if(m)z=+m[1];if(z>512)z=100;if(z>s){s=z;b=u}}return b})()";

   private enum Page {
      ROOT, HISTORY, OPTIONS
   }

   private record Place(String url, String title, long at) {
   }

   private final class Tab implements Pane.Owner {
      Pane pane;
      Tab opener;
      String url;
      String title;
      String noted = "";
      boolean desktop;

      Tab(String url, String title) {
         this.url = url;
         this.title = title;
      }

      boolean blank() {
         return this.pane == null && this.url.isEmpty();
      }

      String url() {
         return this.pane == null ? this.url : this.pane.url();
      }

      String title() {
         String t = this.pane == null ? this.title : this.pane.title();
         return !t.isEmpty() ? t : this.blank() ? Tx.t("New tab", "Neuer Tab") : Site.shorten(this.url());
      }

      void go(String to) {
         this.url = to;
         if (this.pane == null) {
            this.pane = new Pane(this, to, !this.desktop);
         } else {
            this.pane.go(to);
         }
      }

      @Override
      public String app() {
         return WebApp.this.id;
      }

      @Override
      public void popup(Pane child) {
         if (WebApp.this.tabs.size() >= MOST_TABS) {
            child.close();
            WebApp.this.full();
            return;
         }

         Tab t = new Tab(child.url(), "");
         child.owner(t);
         t.pane = child;
         t.opener = this;
         t.desktop = this.desktop;
         WebApp.this.tabs.add(WebApp.this.tabs.indexOf(this) + 1, t);
         WebApp.this.current = t;
         WebApp.this.save();
      }

      @Override
      public void over(Pane p) {
         WebApp.this.close(this);
      }
   }

   private final Nav<Page> nav = new Nav<>(Page.ROOT);
   private final List<Tab> tabs = new ArrayList<>();
   private final List<Place> marks = new ArrayList<>();
   private final List<Place> past = new ArrayList<>();
   private final Field address = new Field("", 2000);
   private final Scroll startScroll = new Scroll();
   private final Scroll findScroll = new Scroll();
   private final Scroll cards = new Scroll();
   private final Scroll pastScroll = new Scroll();
   private final Scroll optionScroll = new Scroll();
   private final Spring grid = new Spring(0.0F);
   private final Shade upper = new Shade();
   private float optionHeight;
   private boolean overview;
   private boolean turned;
   private boolean across;
   private boolean typing;
   private boolean loaded;
   private Tab current;

   public WebApp() {
      super("web");
      this.address.onEnter(this::enter);
   }

   @Override
   public String name() {
      return "Browser";
   }

   @Override
   public boolean fixed() {
      return true;
   }

   @Override
   public String category() {
      return Tx.t("Browser", "Browser");
   }

   @Override
   public String about() {
      return Tx.t(
         "The whole web on your phone, with tabs, favorites and history. All of it stays on this PC.",
         "Das ganze Internet auf deinem Handy, mit Tabs, Favoriten und Verlauf. Alles davon bleibt auf diesem PC."
      );
   }

   @Override
   public boolean landscape() {
      return this.across;
   }

   @Override
   public boolean fullscreen() {
      return this.current != null && this.current.pane != null && this.current.pane.fullscreen();
   }

   @Override
   public int status() {
      return this.nav.top() != Page.ROOT || this.overview || this.typing || this.current == null || this.current.blank() ? 0 : Shade.ink(this.upper.follow(this.tint(), 0.0F));
   }

   /** Steht gerade eine Seite da, ohne Uebersicht, Menue oder Suche darueber? */
   private boolean reading() {
      return this.nav.top() == Page.ROOT && !this.overview && !this.typing && this.current != null && this.current.pane != null;
   }

   @Override
   public boolean wheel(float steps) {
      if (this.reading()) {
         if (Phone.aiming()) {
            this.current.pane.zoomCamera(steps);
         } else {
            this.current.pane.wheel(steps);
         }

         return true;
      }

      return false;
   }

   /** Beim Umsehen mit der Kamera fuehrt jeder Klick zum Finger zurueck. */
   @Override
   public void click(int button) {
      Phone.touch();
   }

   @Override
   public boolean page(int by, boolean again) {
      if (this.reading()) {
         this.current.pane.page(by, again);
         return true;
      }

      return false;
   }

   @Override
   public boolean feed() {
      return this.reading();
   }

   @Override
   public boolean back() {
      if (this.nav.pop()) {
         return true;
      }

      if (this.overview) {
         this.overview = false;
         return true;
      }

      Tab t = this.current;
      if (t == null) {
         return false;
      }

      if (t.pane != null && t.pane.back()) {
         return true;
      }

      if (this.turned) {
         this.turned = false;
         return true;
      }

      if (t.opener != null) {
         this.close(t);
         return true;
      }

      if (!t.blank()) {
         this.clear(t);
         return true;
      }

      return false;
   }

   // ------------------------------------------------------------ Von aussen

   /** Oeffnet die Adresse in einem neuen Tab. */
   public void visit(String url) {
      this.load();
      Phone.os.open(this);
      this.nav.reset(Page.ROOT);
      this.overview = false;
      if (!this.current.blank()) {
         this.add();
      }

      this.current.go(url);
      this.save();
   }

   // ------------------------------------------------------------ Merken

   private static JsonObject store() {
      return Data.section(Data.here, "web");
   }

   private static List<Place> read(String key) {
      List<Place> out = new ArrayList<>();
      JsonElement e = store().get(key);
      if (e != null && e.isJsonArray()) {
         for (JsonElement p : e.getAsJsonArray()) {
            if (p.isJsonObject()) {
               JsonObject o = p.getAsJsonObject();
               out.add(new Place(Data.text(o, "u", ""), Data.text(o, "t", ""), Data.number(o, "at", 0L)));
            }
         }
      }

      return out;
   }

   private static void write(String key, List<Place> list) {
      JsonArray a = new JsonArray();
      for (Place p : list) {
         JsonObject o = new JsonObject();
         o.addProperty("u", p.url);
         o.addProperty("t", p.title);
         if (p.at > 0L) {
            o.addProperty("at", p.at);
         }

         a.add(o);
      }

      Data.putHere("web", key, a);
   }

   private void load() {
      if (this.loaded) {
         return;
      }

      this.loaded = true;
      if (store().has("marks")) {
         this.marks.addAll(read("marks"));
      } else {
         this.marks.add(new Place("https://minecraft.wiki/", "Minecraft Wiki", 0L));
         this.marks.add(new Place("https://modrinth.com/", "Modrinth", 0L));
         this.marks.add(new Place("https://www.minecraft.net/", "Minecraft", 0L));
         this.marks.add(new Place("https://www.wikipedia.org/", "Wikipedia", 0L));
      }

      this.past.addAll(read("past"));
      for (Place p : read("tabs")) {
         if (this.tabs.size() < MOST_TABS) {
            this.tabs.add(new Tab(p.url, p.title));
         }
      }

      if (this.tabs.isEmpty()) {
         this.tabs.add(new Tab("", ""));
      }

      this.current = this.tabs.get((int)Math.max(0L, Math.min(this.tabs.size() - 1L, Data.number(store(), "tab", 0L))));
   }

   private void save() {
      List<Place> list = new ArrayList<>();
      for (Tab t : this.tabs) {
         list.add(new Place(t.url(), t.blank() ? "" : t.title(), 0L));
      }

      write("tabs", list);
      Data.putHere("web", "tab", this.tabs.indexOf(this.current));
   }

   /** Schreibt fertige Seiten in den Verlauf; das merkt auch Wechsel, bei denen die Seite nicht neu laedt. */
   private void follow() {
      Tab t = this.current;
      if (t.pane == null || !t.pane.fine()) {
         return;
      }

      String url = t.pane.url();
      String title = t.title();
      if (!url.equals(t.noted)) {
         t.noted = url;
         this.past.removeIf(p -> p.url.equals(url));
         this.past.add(0, new Place(url, title, System.currentTimeMillis()));
         while (this.past.size() > MOST_PAST) {
            this.past.remove(this.past.size() - 1);
         }

         write("past", this.past);
         this.save();
         String host = Site.shorten(url);
         t.pane.script(ICON, s -> icon(host, s));
      } else if (!this.past.isEmpty() && this.past.get(0).url.equals(url) && !this.past.get(0).title.equals(title)) {
         this.past.set(0, new Place(url, title, this.past.get(0).at));
         write("past", this.past);
         this.save();
      }
   }

   private static void icon(String host, String json) {
      try {
         String url = json == null ? "" : JsonParser.parseString(json).getAsString();
         if (url.startsWith("https://") && url.length() < 600) {
            JsonObject all = Data.section(store(), "icons");
            if (!url.equals(Data.text(all, host, ""))) {
               synchronized (Data.class) {
                  all.addProperty(host, url);
                  while (all.size() > 250) {
                     all.remove(all.keySet().iterator().next());
                  }
               }

               Data.changedHere();
            }
         }
      } catch (RuntimeException e) {
         // Dann bleibt es beim Buchstaben.
      }
   }

   // ------------------------------------------------------------ Tabs

   private void full() {
      Phone.os.ui.toast(Tx.t("Close a tab first, " + MOST_TABS + " are open.", "Schließe zuerst einen Tab, es sind schon " + MOST_TABS + " offen."));
   }

   private void add() {
      if (this.tabs.size() >= MOST_TABS) {
         // Der aelteste, den gerade niemand ansieht, macht Platz.
         Tab old = this.tabs.get(0) == this.current ? this.tabs.get(1) : this.tabs.get(0);
         this.remove(old);
      }

      Tab t = new Tab("", "");
      this.tabs.add(t);
      this.current = t;
      this.startScroll.top();
      this.save();
   }

   private void remove(Tab t) {
      this.tabs.remove(t);
      if (t.pane != null) {
         t.pane.close();
      }

      for (Tab o : this.tabs) {
         if (o.opener == t) {
            o.opener = null;
         }
      }
   }

   private void close(Tab t) {
      int at = this.tabs.indexOf(t);
      if (at < 0) {
         return;
      }

      Tab next = t.opener;
      this.remove(t);
      if (this.tabs.isEmpty()) {
         this.tabs.add(new Tab("", ""));
      }

      if (this.current == t) {
         this.current = next != null ? next : this.tabs.get(Math.min(at, this.tabs.size() - 1));
      }

      this.save();
   }

   /** Zurueck auf die Startseite, im selben Tab. */
   private void clear(Tab t) {
      if (t.pane != null) {
         t.pane.close();
         t.pane = null;
      }

      t.url = "";
      t.title = "";
      t.noted = "";
      this.save();
   }

   private void swipe(int by) {
      int at = this.tabs.indexOf(this.current) + by;
      if (at >= 0 && at < this.tabs.size()) {
         this.current = this.tabs.get(at);
         this.save();
      }
   }

   // ------------------------------------------------------------ Adresse

   private static String[] engine() {
      String want = Data.text(store(), "search", ENGINES[0][0]);
      for (String[] e : ENGINES) {
         if (e[0].equals(want)) {
            return e;
         }
      }

      return ENGINES[0];
   }

   private static String search(String words) {
      return engine()[1] + URLEncoder.encode(words, StandardCharsets.UTF_8);
   }

   /** Die Adresse, wenn der Text wie eine aussieht, sonst null. */
   private static String address(String s) {
      String low = s.toLowerCase(Locale.ROOT);
      if ((low.startsWith("https://") || low.startsWith("http://")) && s.indexOf(' ') < 0 && s.length() > 9) {
         return s;
      }

      return NUMBER.matcher(s).matches() ? "http://" + s : NAME.matcher(s).matches() ? "https://" + s : null;
   }

   private void enter() {
      String s = this.address.text().strip();
      Phone.os.ui.focus(null);
      if (!s.isEmpty()) {
         String url = address(s);
         this.current.go(url != null ? url : search(s));
         this.save();
      }
   }

   private void edit(Ui ui) {
      this.address.hint = Tx.t("Search or enter address", "Suchen oder Adresse eingeben");
      this.address.set(this.current.blank() ? "" : this.current.url());
      this.address.selectAll();
      this.findScroll.top();
      ui.focus(this.address);
   }

   private boolean marked(String url) {
      return this.marks.stream().anyMatch(p -> p.url.equals(url));
   }

   private void mark(String url, String title) {
      if (this.marked(url)) {
         this.marks.removeIf(p -> p.url.equals(url));
         Phone.os.ui.toast(Tx.t("Removed from favorites", "Aus den Favoriten entfernt"));
      } else {
         this.marks.add(new Place(url, title, 0L));
         Phone.os.ui.toast(Tx.t("Added to favorites", "Zu den Favoriten hinzugefügt"));
      }

      write("marks", this.marks);
   }

   // ------------------------------------------------------------ Zeichnen

   private int tint() {
      Pane p = this.current.pane;
      if (p == null || p.blank() || p.edge(false) == 0) {
         return Look.bg();
      }

      return p.edge(false);
   }

   @Override
   public void draw(Ui ui) {
      this.load();
      this.follow();
      this.typing = this.nav.top() == Page.ROOT && ui.focus() == this.address;
      this.nav.draw(ui, page -> {
         switch (page) {
            case ROOT -> this.root(ui);
            case HISTORY -> this.history(ui);
            case OPTIONS -> this.options(ui);
         }
      });
      Pane p = this.current.pane;
      boolean root = this.nav.top() == Page.ROOT && !this.overview && !this.typing && p != null;
      this.across = root && (p.wide() || this.turned && !(p.fullscreen() && !p.wide()));
   }

   private void root(Ui ui) {
      Canvas c = ui.c;
      Tab t = this.current;
      if (this.across && t.pane != null) {
         this.wide(ui, t);
         return;
      }

      float k = this.grid.step(this.overview ? 1.0F : 0.0F, 17.0F, ui.dt);
      if (k > 0.003F) {
         this.overview(ui, Math.min(1.0F, k));
         return;
      }

      if (t.pane == null && !t.url.isEmpty()) {
         t.pane = new Pane(t, t.url, !t.desktop);
      }

      if (t.pane == null) {
         c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
         this.start(ui, this.startScroll, TOP, LOW);
      } else {
         boolean full = t.pane.fullscreen();
         float low = full ? Canvas.H : LOW;
         c.rect(0.0F, 0.0F, Canvas.W, TOP, 0.0F, this.upper.follow(full ? 0xFF000000 : this.tint(), ui.dt));
         boolean film = t.pane.filming() && !full;
         t.pane.draw(ui, 0.0F, TOP, Canvas.W, low - TOP - (film ? Site.CAMERA : 0.0F));
         if (full) {
            return;
         }

         if (film) {
            c.rect(0.0F, LOW - Site.CAMERA, Canvas.W, Site.CAMERA + 1.0F, 0.0F, Look.bg());
            Site.camera(ui, t.pane, 0.0F, LOW - Site.CAMERA, Canvas.W, Look.text());
         }
      }

      this.bar(ui, t);
      if (this.typing) {
         this.find(ui);
      }
   }

   private void wide(Ui ui, Tab t) {
      Canvas c = ui.c;
      Pane p = t.pane;
      if (p.fullscreen()) {
         p.draw(ui, 0.0F, 0.0F, Canvas.H, Canvas.W);
         return;
      }

      c.rect(0.0F, 0.0F, Canvas.H, Canvas.W, 0.0F, Look.bg());
      p.draw(ui, NOTCH, 0.0F, Canvas.H - NOTCH, Canvas.W - STRIP - (p.filming() ? Site.CAMERA : 0.0F));
      Site.bar(ui, p, NOTCH, 0.0F, Canvas.H - NOTCH);
      if (p.filming()) {
         Site.camera(ui, p, NOTCH, Canvas.W - STRIP - Site.CAMERA, Canvas.H - NOTCH, Look.text());
      }

      float y = Canvas.W - STRIP + 15.0F;
      if (ui.iconButton(Ui.id("web-back"), Icon.BACK, NOTCH + 34.0F, y, 21.0F, Look.alpha(Look.text(), 0.9F), 0)) {
         this.back();
      }

      Site.host(c, p.url(), 200.0F, y, 200.0F);
      if (ui.iconButton(Ui.id("web-more"), Icon.MORE, Canvas.H - 44.0F, y, 22.0F, Look.alpha(Look.text(), 0.9F), 0)) {
         this.menu(t);
      }
   }

   /** Untere Leiste: zurueck, Adresse, Tabs, Menue. */
   private void bar(Ui ui, Tab t) {
      Canvas c = ui.c;
      Pane p = t.pane;
      float y = 795.0F;
      c.rect(0.0F, LOW, Canvas.W, Canvas.H - LOW, 0.0F, Look.bg());
      c.rect(0.0F, LOW, Canvas.W, 0.75F, 0.0F, Look.line());
      boolean can = !t.blank();
      if (ui.iconButton(Ui.id("web-back"), Icon.BACK, 30.0F, y, 23.0F, can ? Look.accent : Look.faint(), 0) && can) {
         this.back();
      }

      float grow = ui.anim(Ui.id("web-can-forward"), p != null && p.canForward() ? 1.0F : 0.0F, 14.0F);
      if (grow > 0.02F) {
         c.push();
         c.alpha(grow);
         if (ui.iconButton(Ui.id("web-forward"), Icon.FORWARD, 32.0F + 36.0F * grow, y, 23.0F, Look.accent, 0) && p != null) {
            p.forward();
         }

         c.pop();
      }

      float x0 = 56.0F + 36.0F * grow;
      float x1 = 286.0F;
      this.pill(ui, t, x0, x1, y);
      int tabs = Ui.id("web-tabs");
      if (ui.tap(tabs, 292.0F, y - 22.0F, 42.0F, 44.0F)) {
         this.overview = true;
         this.cards.jump(Math.max(0.0F, this.tabs.indexOf(t) / 2 * STEP - 160.0F));
      }

      c.push();
      c.scale(1.0F - ui.press(tabs) * 0.12F, 313.0F, y);
      c.stroke(302.5F, y - 10.5F, 21.0F, 21.0F, 6.0F, 2.0F, Look.accent);
      c.centered(Face.BOLD, 12.5F, Integer.toString(this.tabs.size()), 313.0F, y, Look.accent);
      c.pop();
      if (ui.iconButton(Ui.id("web-more"), Icon.MORE, 360.0F, y, 23.0F, Look.accent, 0)) {
         this.menu(t);
      }
   }

   private void pill(Ui ui, Tab t, float x0, float x1, float y) {
      Canvas c = ui.c;
      Pane p = t.pane;
      float w = x1 - x0;
      boolean held = ui.drag(PILL, x0, y - 21.0F, w, 42.0F);
      float shift = held && ui.dragging() ? Math.max(-60.0F, Math.min(60.0F, ui.dragX() * 0.5F)) : 0.0F;
      shift = ui.anim(PILL + 6, shift, 24.0F);
      c.push();
      c.translate(shift, 0.0F);
      c.rect(x0, y - 21.0F, w, 42.0F, 15.0F, Canvas.mix(Look.raised(), Look.text(), ui.press(PILL) * 0.08F));
      if (t.blank()) {
         c.icon(Icon.SEARCH, x0 + 21.0F, y, 16.0F, Look.sub());
         c.text(Face.TEXT, 15.0F, Type.fit(Face.TEXT, 15.0F, Tx.t("Search or enter address", "Suchen oder Adresse"), w - 50.0F), x0 + 37.0F, y + 5.3F, Look.sub());
      } else {
         Site.host(c, t.url(), x0 + (w - 30.0F) * 0.5F + 6.0F, y, w - 54.0F);
         float at = p.progress(ui.dt);
         if (at > 0.0F) {
            c.clip(x0, y - 21.0F, w, 42.0F);
            c.rect(x0 + 13.0F, y + 18.0F, (w - 26.0F) * at, 2.5F, 1.25F, Look.accent);
            c.unclip();
         }

         if (ui.iconButton(Ui.id("web-reload"), p.loading() ? Icon.CLOSE : Icon.FLIP, x1 - 21.0F, y, 17.0F, Look.sub(), 0)) {
            if (p.loading()) {
               p.stop();
            } else {
               p.reload();
            }
         }
      }

      c.pop();
      if (ui.tappedOn(PILL)) {
         this.edit(ui);
      } else if (ui.dropped(PILL)) {
         if (ui.dragY() < -40.0F && Math.abs(ui.dragX()) < 60.0F) {
            this.overview = true;
         } else if (Math.abs(ui.dragX()) > 55.0F) {
            this.swipe(ui.dragX() < 0.0F ? 1 : -1);
         }
      }
   }

   // ------------------------------------------------------------ Startseite

   private static void letter(Canvas c, String url, float x, float y, float size) {
      String host = Site.shorten(url);
      Tex t = Remote.web(Data.text(Data.section(store(), "icons"), host, ""), 128);
      if (t != null) {
         c.rect(x, y, size, size, size * 0.27F, Look.WHITE);
         c.cover(t, x, y, size, size, size * 0.27F, false);
         return;
      }

      int color = COLORS[Math.floorMod(host.hashCode(), COLORS.length)];
      c.tile(x, y, size, size, size * 0.27F, Canvas.mix(color, 0xFFFFFFFF, 0.2F), color);
      String s = host.isEmpty() ? "?" : host.substring(0, host.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
      c.centered(Face.BOLD, size * 0.48F, s, x + size * 0.5F, y + size * 0.5F, Look.WHITE);
   }

   /** Favoriten und zuletzt besuchte Seiten. */
   private void start(Ui ui, Scroll scroll, float top, float low) {
      Canvas c = ui.c;
      int rows = (this.marks.size() + 3) / 4;
      int recent = Math.min(8, this.past.size());
      float content = 62.0F + Math.max(1, rows) * 102.0F + (recent > 0 ? 54.0F + recent * 58.0F : 0.0F) + 60.0F;
      ui.beginScroll(scroll, 0.0F, top, Canvas.W, low - top, content);
      c.bold(25.0F, Tx.t("Favorites", "Favoriten"), 20.0F, 38.0F, Look.text());
      float y = 62.0F;
      if (this.marks.isEmpty()) {
         c.paragraph(Face.TEXT, 14.0F, Tx.t("Open a page and tap ··· to add it here.", "Öffne eine Seite und tippe auf ···, um sie hier abzulegen."), 20.0F, y + 16.0F, 340.0F, 20.0F, Look.sub(), false);
      }

      for (int i = 0; i < this.marks.size(); i++) {
         Place m = this.marks.get(i);
         float x = 20.0F + i % 4 * 91.0F;
         float my = y + i / 4 * 102.0F;
         int id = Ui.id("web-mark", i);
         boolean hit = ui.tap(id, x - 8.0F, my - 4.0F, 78.0F, 96.0F);
         c.push();
         c.scale(1.0F - ui.press(id) * 0.08F, x + 31.0F, my + 31.0F);
         letter(c, m.url, x, my, 62.0F);
         c.pop();
         c.centered(Face.TEXT, 12.0F, Type.fit(Face.TEXT, 12.0F, m.title, 84.0F), x + 31.0F, my + 77.0F, Look.text());
         if (ui.held(id)) {
            Phone.os.ask(Modal.sheet(m.title).add(Tx.t("Remove from favorites", "Aus den Favoriten entfernen"), Icon.TRASH, true, () -> this.mark(m.url, m.title)));
         } else if (hit) {
            this.open(m.url);
         }
      }

      y += Math.max(1, rows) * 102.0F;
      if (recent > 0) {
         c.bold(19.0F, Tx.t("Recently visited", "Zuletzt besucht"), 20.0F, y + 30.0F, Look.text());
         int all = Ui.id("web-all");
         boolean show = ui.tap(all, 290.0F, y + 8.0F, 90.0F, 34.0F);
         c.right(Face.BOLD, 14.5F, Tx.t("Show all", "Alle"), Canvas.W - 20.0F, y + 29.0F, Look.accent);
         y += 46.0F;

         for (int i = 0; i < recent; i++) {
            this.line(ui, "web-past", i, this.past.get(i), y);
            y += 58.0F;
         }

         if (show) {
            this.pastScroll.top();
            this.nav.push(Page.HISTORY);
         }
      }

      ui.endScroll();
   }

   private void open(String url) {
      Phone.os.ui.focus(null);
      this.current.go(url);
      this.save();
   }

   private boolean line(Ui ui, String name, int index, Place p, float y) {
      Canvas c = ui.c;
      if (!c.shows(0.0F, y, Canvas.W, 58.0F)) {
         return false;
      }

      int id = Ui.id(name, index);
      boolean hit = ui.tap(id, 8.0F, y, Canvas.W - 16.0F, 58.0F);
      float k = ui.press(id);
      if (k > 0.01F) {
         c.rect(10.0F, y + 2.0F, Canvas.W - 20.0F, 54.0F, 14.0F, Look.alpha(Look.text(), k * 0.06F));
      }

      letter(c, p.url, 20.0F, y + 10.0F, 38.0F);
      c.text(Face.BOLD, 15.0F, Type.fit(Face.BOLD, 15.0F, p.title.isEmpty() ? Site.shorten(p.url) : p.title, 290.0F), 72.0F, y + 26.0F, Look.text());
      c.text(12.5F, Type.fit(Face.TEXT, 12.5F, Site.shorten(p.url) + (p.at > 0L ? " · " + Tx.when(p.at) : ""), 290.0F), 72.0F, y + 44.0F, Look.sub());
      if (hit) {
         this.nav.reset(Page.ROOT);
         this.open(p.url);
      }

      return hit;
   }

   // ------------------------------------------------------------ Suchen

   /** Liegt ueber der Seite, solange jemand in die Adresszeile schreibt. */
   private void find(Ui ui) {
      Canvas c = ui.c;
      float low = Canvas.H - Math.max(ui.keyboard, Canvas.H - LOW);
      float bar = low - 60.0F;
      ui.block(Ui.id("web-find"), 0.0F, 0.0F, Canvas.W, Canvas.H);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
      String s = this.address.text().strip();
      if (s.isEmpty() || this.address.all()) {
         this.start(ui, this.findScroll, TOP, bar);
      } else {
         List<Place> hits = this.hits(s);
         ui.beginScroll(this.findScroll, 0.0F, TOP, Canvas.W, bar - TOP, 20.0F + 58.0F * (hits.size() + 1));
         String url = address(s);
         float y = 10.0F;
         int id = Ui.id("web-search");
         boolean hit = ui.tap(id, 8.0F, y, Canvas.W - 16.0F, 58.0F);
         c.rect(10.0F, y + 2.0F, Canvas.W - 20.0F, 54.0F, 14.0F, Look.alpha(Look.accent, 0.12F + ui.press(id) * 0.12F));
         c.icon(url != null ? Icon.GLOBE : Icon.SEARCH, 39.0F, y + 29.0F, 22.0F, Look.accent);
         c.text(Face.BOLD, 15.0F, Type.fit(Face.BOLD, 15.0F, s, 290.0F), 72.0F, y + 26.0F, Look.text());
         c.text(12.5F, url != null ? Tx.t("Open this page", "Diese Seite öffnen") : Tx.t("Search with ", "Suchen mit ") + engine()[0], 72.0F, y + 44.0F, Look.sub());
         y += 62.0F;

         for (int i = 0; i < hits.size(); i++) {
            this.line(ui, "web-hit", i, hits.get(i), y);
            y += 58.0F;
         }

         ui.endScroll();
         if (hit) {
            this.enter();
         }
      }

      c.rect(0.0F, bar, Canvas.W, Canvas.H - bar, 0.0F, Look.bg());
      c.rect(0.0F, bar, Canvas.W, 0.75F, 0.0F, Look.line());
      ui.field(this.address, Ui.id("web-address"), 14.0F, bar + 9.0F, 280.0F, 42.0F, Icon.SEARCH);
      int cancel = Ui.id("web-cancel");
      if (ui.tap(cancel, 298.0F, bar + 9.0F, 84.0F, 42.0F)) {
         ui.focus(null);
      }

      c.centered(Face.BOLD, 15.0F, Tx.t("Cancel", "Abbrechen"), 340.0F, bar + 30.0F, Look.accent);
   }

   private List<Place> hits(String s) {
      String low = s.toLowerCase(Locale.ROOT);
      List<Place> out = new ArrayList<>();

      for (List<Place> from : List.of(this.marks, this.past)) {
         for (Place p : from) {
            if (out.size() < 7 && (p.title.toLowerCase(Locale.ROOT).contains(low) || p.url.toLowerCase(Locale.ROOT).contains(low)) && out.stream().noneMatch(o -> o.url.equals(p.url))) {
               out.add(p);
            }
         }
      }

      return out;
   }

   // ------------------------------------------------------------ Uebersicht der Tabs

   private void overview(Ui ui, float k) {
      Canvas c = ui.c;
      float room = LOW - TOP;
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Canvas.mix(Look.bg(), Look.card(), Look.dark ? 0.6F : 0.0F));
      int rows = (this.tabs.size() + 1) / 2;
      ui.beginScroll(this.cards, 0.0F, TOP, Canvas.W, room, 14.0F + rows * STEP + 10.0F);
      Tab close = null;
      Tab pick = null;

      for (int i = 0; i < this.tabs.size(); i++) {
         Tab t = this.tabs.get(i);
         float x = 16.0F + i % 2 * (CARD_W + 14.0F);
         float y = 14.0F + i / 2 * STEP;
         if (!c.shows(x, y, CARD_W, STEP)) {
            continue;
         }

         int id = Ui.id("web-tab", i);
         if (ui.tap(id, x, y, CARD_W, CARD_H + 26.0F)) {
            pick = t;
         }

         if (t != this.current || k > 0.998F) {
            c.push();
            c.scale(1.0F - ui.press(id) * 0.04F, x + CARD_W * 0.5F, y + CARD_H * 0.5F);
            this.card(c, t, x, y, CARD_W, CARD_H, 18.0F);
            c.pop();
            if (t == this.current) {
               c.stroke(x - 3.0F, y - 3.0F, CARD_W + 6.0F, CARD_H + 6.0F, 21.0F, 2.5F, Look.accent);
            }
         }

         c.centered(Face.TEXT, 12.5F, Type.fit(Face.TEXT, 12.5F, t.title(), CARD_W - 10.0F), x + CARD_W * 0.5F, y + CARD_H + 17.0F, Look.text());
         if (k > 0.9F && ui.iconButton(Ui.id("web-close", i), Icon.CLOSE, x + CARD_W - 19.0F, y + 19.0F, 26.0F, Look.WHITE, 0x99000000)) {
            close = t;
         }
      }

      ui.endScroll();
      int at = this.tabs.indexOf(this.current);
      if (k <= 0.998F) {
         // Die offene Seite schrumpft in ihre Karte oder waechst aus ihr heraus.
         float x = (16.0F + at % 2 * (CARD_W + 14.0F)) * k;
         float y = TOP + (14.0F + at / 2 * STEP - this.cards.pos) * k;
         float w = Canvas.W + (CARD_W - Canvas.W) * k;
         float h = room + (CARD_H - room) * k;
         this.card(c, this.current, x, y, w, h, 18.0F * k);
      }

      c.push();
      c.alpha(k);
      c.rect(0.0F, LOW, Canvas.W, Canvas.H - LOW, 0.0F, Look.bg());
      c.rect(0.0F, LOW, Canvas.W, 0.75F, 0.0F, Look.line());
      String count = this.tabs.size() + (this.tabs.size() == 1 ? Tx.t(" tab", " Tab") : Tx.t(" tabs", " Tabs"));
      c.text(Face.TEXT, 14.5F, count, 24.0F, 800.0F, Look.sub());
      boolean add = ui.iconButton(Ui.id("web-add"), Icon.PLUS, Canvas.W * 0.5F, 795.0F, 44.0F, Look.accent, Look.raised());
      int done = Ui.id("web-done");
      if (ui.tap(done, 300.0F, 773.0F, 90.0F, 44.0F)) {
         this.overview = false;
      }

      c.right(Face.BOLD, 16.0F, Tx.t("Done", "Fertig"), Canvas.W - 24.0F, 800.5F, Look.accent);
      c.pop();
      if (close != null) {
         this.close(close);
      } else if (pick != null) {
         this.current = pick;
         this.overview = false;
         this.save();
      } else if (add) {
         if (this.tabs.size() >= MOST_TABS) {
            this.full();
         } else {
            this.add();
            this.overview = false;
         }
      }
   }

   private void card(Canvas c, Tab t, float x, float y, float w, float h, float r) {
      Tex p = t.pane == null ? null : t.pane.picture();
      c.shadow(x, y + 6.0F, w, h, r, 16.0F, Look.dark ? 0x80000000 : 0x30101426);
      if (p != null) {
         float part = Math.min(1.0F, h / w * p.width / p.height);
         c.opaque(p, x, y, w, h, r, 0.0F, 0.0F, 1.0F, part, -1);
         return;
      }

      c.rect(x, y, w, h, r, Look.raised());
      if (t.blank()) {
         c.icon(Icon.GLOBE, x + w * 0.5F, y + h * 0.5F, 46.0F, Look.faint());
      } else {
         letter(c, t.url(), x + w * 0.5F - 28.0F, y + h * 0.5F - 28.0F, 56.0F);
      }
   }

   // ------------------------------------------------------------ Menue

   private void menu(Tab t) {
      Modal m = Modal.sheet(t.blank() ? this.name() : Site.shorten(t.url()));
      if (!t.blank()) {
         String url = t.url();
         String title = t.title();
         boolean has = this.marked(url);
         m.add(has ? Tx.t("Remove from favorites", "Aus den Favoriten entfernen") : Tx.t("Add to favorites", "Zu den Favoriten"), Icon.STAR, false, () -> this.mark(url, title))
            .add(Tx.t("Copy link", "Link kopieren"), Icon.COPY, false, () -> Site.copy(url))
            .add(Tx.t("Send in a chat", "In einem Chat senden"), Icon.SEND, false, () -> Site.send(url))
            .add(t.desktop ? Tx.t("Page for phones", "Seite fürs Handy") : Tx.t("Page for computers", "Seite für Computer"), t.desktop ? Icon.DEVICE : Icon.SCREEN, false, () -> this.desktop(t))
            .add(Tx.t("Zoom", "Zoom") + ": " + Math.round(t.pane.zoom() * 100.0F) + " %", Icon.SEARCH, false, () -> Site.zooms(t.pane, z -> t.pane.zoom(z)))
            .add(this.turned ? Tx.t("Hold upright", "Hochkant halten") : Tx.t("Turn sideways", "Quer halten"), Icon.TURN, false, () -> this.turned = !this.turned)
            .add(Tx.t("Open on PC", "Am PC öffnen"), Icon.ARROW_OUT, false, () -> Pane.outside(url));
      }

      m.add(Tx.t("New tab", "Neuer Tab"), Icon.PLUS, false, this::add)
         .add(Tx.t("History", "Verlauf"), Icon.CLOCK, false, () -> {
            this.pastScroll.top();
            this.nav.push(Page.HISTORY);
         })
         .add(Tx.t("Settings", "Einstellungen"), Icon.GEAR, false, () -> this.nav.push(Page.OPTIONS));
      Phone.os.ask(m);
   }

   private void desktop(Tab t) {
      String url = Site.open(t.url());
      t.desktop = !t.desktop;
      if (t.pane != null) {
         t.pane.close();
      }

      t.pane = new Pane(t, url, !t.desktop);
   }

   // ------------------------------------------------------------ Verlauf und Einstellungen

   private void history(Ui ui) {
      Canvas c = ui.c;
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
      if (this.past.isEmpty()) {
         ui.empty(Icon.CLOCK, Tx.t("No history", "Kein Verlauf"), Tx.t("Pages you visit show up here.", "Hier stehen die Seiten, die du besucht hast."), 380.0F);
      } else {
         ui.beginScroll(this.pastScroll, 0.0F, 98.0F, Canvas.W, Canvas.H - 98.0F, 16.0F + this.past.size() * 58.0F + 40.0F);
         for (int i = 0; i < this.past.size(); i++) {
            if (this.line(ui, "web-old", i, this.past.get(i), 8.0F + i * 58.0F)) {
               break;
            }
         }

         ui.endScroll();
      }

      if (ui.header(Tx.t("History", "Verlauf"), true)) {
         this.nav.pop();
      }

      if (!this.past.isEmpty()) {
         int id = Ui.id("web-clear");
         boolean hit = ui.tap(id, 306.0F, 54.0F, 84.0F, 40.0F);
         c.right(Face.BOLD, 15.0F, Tx.t("Clear", "Löschen"), Canvas.W - 18.0F, 79.3F, Look.accent);
         if (hit) {
            this.wipe();
         }
      }
   }

   private void wipe() {
      Phone.os.ask(
         Modal.ask(Tx.t("Clear history?", "Verlauf löschen?"), Tx.t("Your favorites and open tabs stay.", "Deine Favoriten und offenen Tabs bleiben."))
            .add(Tx.t("Cancel", "Abbrechen"), null)
            .add(Tx.t("Clear", "Löschen"), null, true, () -> {
               this.past.clear();
               write("past", this.past);
               this.keepIcons();
            })
      );
   }

   /** Auch die gemerkten Symbole verraten, wo man war: es bleiben nur die der Favoriten. */
   private void keepIcons() {
      JsonObject all = Data.section(store(), "icons");
      synchronized (Data.class) {
         List<String> gone = new ArrayList<>(all.keySet());
         this.marks.forEach(p -> gone.remove(Site.shorten(p.url)));
         gone.forEach(all::remove);
      }

      Data.changedHere();
   }

   private void options(Ui ui) {
      Canvas c = ui.c;
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
      ui.beginScroll(this.optionScroll, 0.0F, 98.0F, Canvas.W, Canvas.H - 98.0F, this.optionHeight + 40.0F);
      Rows r = new Rows(ui, "web-options", 0.0F);
      r.title(Tx.t("Search with", "Suchen mit"));
      r.group(ENGINES.length);
      String now = engine()[0];
      for (String[] e : ENGINES) {
         if (r.choice(e[0], e[0].equals(now))) {
            Data.putHere("web", "search", e[0]);
         }
      }

      r.title(Tx.t("Privacy", "Privatsphäre"));
      r.group(2);
      if (r.action(Icon.CLOCK, Tx.t("Clear history", "Verlauf löschen"), false)) {
         this.wipe();
      }

      if (r.action(Icon.TRASH, Tx.t("Delete website data", "Daten der Webseiten löschen"), true)) {
         this.forget();
      }

      r.note(
         Tx.t(
            "Tabs, favorites, history and sign-ins stay on this PC. Vexor never receives any of it. Downloads are turned off on the phone.",
            "Tabs, Favoriten, Verlauf und Anmeldungen bleiben auf diesem PC. Vexor bekommt nichts davon. Downloads sind auf dem Handy abgeschaltet."
         )
      );
      this.optionHeight = r.y();
      ui.endScroll();
      if (ui.header(Tx.t("Settings", "Einstellungen"), true)) {
         this.nav.pop();
      }
   }

   private void forget() {
      Phone.os.ask(
         Modal.ask(
               Tx.t("Delete website data?", "Daten der Webseiten löschen?"),
               Tx.t(
                  "This signs you out of YouTube, TikTok, Snapchat and every other site on the phone. It can't be undone.",
                  "Du wirst bei YouTube, TikTok, Snapchat und allen anderen Seiten auf dem Handy abgemeldet. Das lässt sich nicht rückgängig machen."
               )
            )
            .add(Tx.t("Cancel", "Abbrechen"), null)
            .add(Tx.t("Delete", "Löschen"), null, true, () -> {
               if (Pane.works()) {
                  Pane.forget(() -> Phone.os.ui.toast(Tx.t("Website data deleted", "Daten der Webseiten gelöscht")));
               }
            })
      );
   }
}
