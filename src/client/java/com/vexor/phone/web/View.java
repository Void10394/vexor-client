package com.vexor.phone.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.sun.jna.Memory;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.vexor.phone.win.Com;
import com.vexor.phone.win.Film;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Eine Webseite im unsichtbaren Browser. Alle oeffentlichen Methoden duerfen vom Spielfaden kommen und kehren sofort
 * zurueck; die Meldungen an {@link Host} kommen auf dem Browser-Faden.
 */
public final class View {
   private static final String COMPOSITION_DONE = "02fab84b-1428-4fb7-ad45-1b2e64736184";
   private static final String COMPOSITION = "3df9b733-b9ae-4a15-86b4-eb9ee9826469";
   private static final String CONTROLLER = "4d00c0d1-9434-4eb6-8078-8697a560334f";
   private static final String CONTROLLER_3 = "f9614724-5d2b-41dc-aef7-73d62b51543b";
   private static final String PAGE_18 = "7a626017-28be-49b2-b865-3ba2b3522d90";
   private static final String VISUAL = "117e202d-a859-4c89-873b-c2aa566788e3";
   private static final String SETTINGS_4 = "cb56846c-4168-4d53-b04f-03b6d6796ff2";
   private static final String CDP_DONE = "5c4889f0-5ef6-4c5a-952c-d8f1b92d0574";
   private static final String SCRIPT_DONE = "49511172-cc67-4bca-9923-137112f4c4cc";
   private static final String CDP_EVENT = "e2fda4be-5456-406c-a261-3d452138362c";
   private static final String PROFILE_2 = "fa740d4b-5eae-4344-a8ad-74be31925397";
   private static final String CLEARED = "e9710a06-1d1d-49b2-8234-226f35846ae5";
   private static final String LOADED_2 = "fdf8b738-ee1e-4db2-a329-8d7d7b74d792";
   private static final String PERMISSION_3 = "e61670bc-3dce-4177-86d2-c629ae3cb6ac";
   /** Einmalige Rueckmeldungen; Windows laesst sie los, sobald sie erledigt sind. */
   private static final Set<Com.Handler> ONCE = ConcurrentHashMap.newKeySet();
   private final List<Com.Handler> handlers = new ArrayList<>();
   /** Was verlangt wurde, bevor die Seite fertig gebaut war. */
   private final List<Runnable> early = new ArrayList<>();
   private final Host host;
   private final boolean phone;
   private Pointer composition;
   private Pointer controller;
   private Pointer web;
   private Pointer page18;
   private Pointer root;
   private Pointer inner;
   private Film film;
   private long awake;
   private boolean shown = true;
   private boolean closed;
   private boolean building;
   private boolean muted;
   private boolean plain;
   private float loud = 1.0F;
   private float width;
   private float height;
   private float scale;
   private float wantW;
   private float wantH;
   private float wantScale;
   private int rate;
   private long trip;
   /** Bekommt die fertige Seite, wenn sie als Fenster einer anderen entstanden ist; null, wenn nichts daraus wurde. */
   private Consumer<Pointer> born;
   private volatile Pixels pixels;
   public volatile String url;
   public volatile String title = "";
   public volatile String trouble;
   public volatile boolean loading = true;
   public volatile boolean canBack;
   public volatile boolean canForward;
   public volatile boolean fullscreen;
   /** Ist das Video im Vollbild breiter als hoch? null, solange es niemand weiss. */
   public volatile Boolean wide;
   /** Gerade ist auf der Seite ein Textfeld offen, die Tastatur gehoert also ihr. */
   public volatile boolean writing;
   /** Die erste richtige Seite steht; vorher ist nur weisse Flaeche da. */
   public volatile boolean begun;
   /** Nummer des letzten Kamerabildes, das die Seite schon gezeigt hat. */
   volatile int taken;
   /** Nummer des letzten Ladefehlers, 0 = keiner. */
   public volatile int error;
   public static final int UNKNOWN = 100;

   /** Was die Seite vom Handy will. */
   public interface Host {
      /** Die Seite hat ein neues Fenster geoeffnet. */
      void popup(View from, View child);

      /** Die Seite hat sich selbst geschlossen. */
      void over(View v);

      void ask(View v, Question q);

      /** Die Seite will Dateien haben. */
      void files(View v, boolean many, Consumer<List<Path>> answer);

      /** Etwas wurde abgelehnt, das es im Handy nicht gibt. */
      void refused(View v, String what);

      /** Die Seite will die Kamera des Handys, braucht sie anders oder ist fertig mit ihr. */
      void camera(View v, JsonObject what);

      /** Die eigene Player-Seite meldet, was sie gerade tut. */
      void heard(View v, JsonObject what);
   }

   /** Eine Frage der Seite, die der Spieler beantworten muss. */
   public record Question(Kind kind, String from, String text, String more, Answer answer) {
      public enum Kind {
         TELL,
         CONFIRM,
         TYPE,
         MICROPHONE,
         CAMERA
      }

      public interface Answer {
         void give(boolean yes, String text);
      }
   }

   /** Eine Seite mit der Groesse in Punkten; gezeichnet wird mit scale Bildpunkten je Punkt. */
   public View(Host host, String url, boolean phone, float width, float height, float scale, int rate) {
      this.host = host;
      this.phone = phone;
      this.url = url;
      this.width = this.wantW = width;
      this.height = this.wantH = height;
      this.scale = this.wantScale = scale;
      this.rate = rate;
      this.pixels = new Pixels(this.px(width), this.px(height));
      Engine.run(() -> Engine.open(this));
   }

   private int px(float points) {
      return Math.max(16, Math.round(points * this.scale));
   }

   // ------------------------------------------------------------ Vom Spielfaden

   public void go(String address) {
      this.later(() -> {
         this.loading = true;
         this.error = 0;
         this.url = address;
         Com.call(this.web, 5, new WString(address));
      });
   }

   public void back() {
      this.later(() -> Com.call(this.web, 40));
   }

   public void forward() {
      this.later(() -> Com.call(this.web, 41));
   }

   public void reload() {
      this.later(() -> {
         this.loading = true;
         this.error = 0;
         Com.call(this.web, 31);
      });
   }

   public void stop() {
      this.later(() -> Com.call(this.web, 43));
   }

   /** Fuehrt ein kleines Programm auf der Seite aus; das Ergebnis kommt als JSON-Text auf dem Browser-Faden zurueck. */
   public void script(String js, Consumer<String> result) {
      this.later(() -> Com.call(this.web, 29, new WString(js), result == null ? null : once(SCRIPT_DONE, result)));
   }

   /** Wie {@link #script}, aber die Seite darf danach Ton abspielen: nur aufrufen, wenn der Spieler wirklich etwas angetippt hat. */
   public void touched(String js) {
      this.tell("Runtime.evaluate", "{\"userGesture\":true,\"expression\":" + json(js) + "}");
   }

   /** Schickt der Seite eine Nachricht; nur das mitgegebene kleine Programm hoert darauf. */
   void post(String json) {
      this.later(() -> Com.call(this.web, 32, new WString(json)));
   }

   public void tell(String method, String json) {
      this.later(() -> this.cdp(method, json, null));
   }

   public void ask(String method, String json, Consumer<String> result) {
      this.later(() -> this.cdp(method, json, result));
   }

   /** Finger auf der Seite, in Punkten: 0 = aufsetzen, 1 = bewegen, 2 = loslassen, 3 = abbrechen. */
   public void touch(int kind, float x, float y) {
      String type = kind == 0 ? "touchStart" : kind == 1 ? "touchMove" : kind == 2 ? "touchEnd" : "touchCancel";
      String at = kind > 1 ? "" : String.format(Locale.ROOT, "{\"x\":%.1f,\"y\":%.1f,\"radiusX\":7,\"radiusY\":7,\"force\":1}", x, y);
      this.tell("Input.dispatchTouchEvent", "{\"type\":\"" + type + "\",\"touchPoints\":[" + at + "]}");
   }

   /** Mausrad an dieser Stelle; ein Schritt sind 120. */
   public void wheel(float x, float y, float steps) {
      this.tell(
         "Input.dispatchMouseEvent",
         String.format(Locale.ROOT, "{\"type\":\"mouseWheel\",\"x\":%.1f,\"y\":%.1f,\"deltaX\":0,\"deltaY\":%.1f}", x, y, -steps * 100.0F)
      );
   }

   /** Ein getipptes Zeichen. */
   public void type(int codepoint) {
      String s = Character.toString(codepoint);
      int up = Character.toUpperCase(codepoint);
      int code = up >= 'A' && up <= 'Z' || up >= '0' && up <= '9' || up == ' ' ? up : 0;
      String name = code >= 'A' && code <= 'Z' ? "Key" + (char)code : code >= '0' && code <= '9' ? "Digit" + (char)code : code == ' ' ? "Space" : "";
      String same = "\"key\":" + json(s) + ",\"code\":\"" + name + "\",\"windowsVirtualKeyCode\":" + code + ",\"nativeVirtualKeyCode\":" + code;
      this.tell("Input.dispatchKeyEvent", "{\"type\":\"keyDown\",\"text\":" + json(s) + ",\"unmodifiedText\":" + json(s) + "," + same + "}");
      this.tell("Input.dispatchKeyEvent", "{\"type\":\"keyUp\"," + same + "}");
   }

   /** Eine Taste ohne Zeichen: Name und Nummer wie im Netz ueblich, dazu Alt 1, Strg 2, Umschalt 8. */
   public void key(String name, int code, int mods, boolean down, String text, String command) {
      this.key(name, code, mods, down, false, text, command);
   }

   public void key(String name, int code, int mods, boolean down, boolean again, String text, String command) {
      StringBuilder b = new StringBuilder("{\"type\":\"").append(down ? text != null ? "keyDown" : "rawKeyDown" : "keyUp").append('"');
      String key = name.startsWith("Key") ? name.substring(3).toLowerCase(Locale.ROOT) : name.startsWith("Digit") ? name.substring(5) : name.equals("Space") ? " " : name;
      b.append(",\"key\":").append(json(key));
      b.append(",\"code\":\"").append(name).append("\",\"modifiers\":").append(mods);
      b.append(",\"windowsVirtualKeyCode\":").append(code).append(",\"nativeVirtualKeyCode\":").append(code);
      if (down && text != null) {
         b.append(",\"text\":").append(json(text));
      }

      if (down && command != null) {
         b.append(",\"commands\":[\"").append(command).append("\"]");
      }

      if (again) {
         b.append(",\"autoRepeat\":true");
      }

      this.tell("Input.dispatchKeyEvent", b.append('}').toString());
   }

   public void insert(String text) {
      this.tell("Input.insertText", "{\"text\":" + json(text) + "}");
   }

   /** Neue Groesse in Punkten, zum Beispiel beim Drehen, und neue Schaerfe. */
   public void size(float w, float h, float scale) {
      if (this.wantW == w && this.wantH == h && this.wantScale == scale) {
         return;
      }

      this.wantW = w;
      this.wantH = h;
      this.wantScale = scale;
      Engine.run(() -> {
         if (this.closed || this.width == w && this.height == h && this.scale == scale) {
            return;
         }

         this.width = w;
         this.height = h;
         boolean finer = this.scale != scale;
         this.scale = scale;
         if (this.web != null) {
            this.stopFilm();
            this.pixels = new Pixels(this.px(w), this.px(h));
            if (finer) {
               Pointer c3 = Com.cast(this.controller, Com.guid(CONTROLLER_3));
               if (c3 != null) {
                  Com.call(c3, 29, (double)scale);
                  Com.release(c3);
               }
            }

            this.fit();
            this.metrics();
            if (this.shown) {
               this.film();
            }
         } else {
            this.pixels = new Pixels(this.px(w), this.px(h));
         }
      });
   }

   /** Schaut jemand hin? Sonst wird nichts gezeichnet, nichts gespielt und die Seite schlaeft. */
   public void show(boolean on) {
      Engine.run(() -> {
         if (this.shown == on || this.closed) {
            return;
         }

         this.shown = on;
         if (this.web != null) {
            this.wake();
         }
      });
   }

   /** Lautstaerke 0..1. */
   public void loud(float volume) {
      Engine.run(() -> {
         if (Math.abs(this.loud - volume) > 0.004F) {
            this.loud = volume;
            if (this.web != null) {
               this.sound();
            }
         }
      });
   }


   public Pixels pixels() {
      return this.pixels;
   }

   public void close() {
      Engine.run(this::end);
   }

   public boolean gone() {
      return this.closed;
   }

   /** Helle oder dunkle Seiten, wo es beides gibt. */
   public void dark(boolean on) {
      this.later(() -> {
         Engine.dark = on;
         this.scheme();
      });
   }

   /** Loescht Cookies, Anmeldungen und Zwischenspeicher aller Seiten; danach kommt die Meldung auf dem Browser-Faden. */
   public void forget(Runnable done) {
      this.later(() -> {
         Pointer profile = Com.get("profile", this.page18, 105);
         Pointer p2 = Com.cast(profile, Com.guid(PROFILE_2));
         Com.release(profile);
         Com.Handler h = new Com.Handler(CLEARED, (self, code, nothing) -> {
            done.run();
            return 0;
         });
         ONCE.add(h);
         Com.must("clear", p2, 12, h.pointer());
         Com.release(p2);
      });
   }

   private void later(Runnable r) {
      Engine.run(() -> {
         if (this.closed) {
            return;
         }

         if (this.web == null) {
            this.early.add(r);
         } else {
            this.awake = System.nanoTime();
            r.run();
         }
      });
   }

   static String json(String s) {
      return new JsonPrimitive(s).toString();
   }

   // ------------------------------------------------------------ Auf dem Browser-Faden

   private void cdp(String method, String json, Consumer<String> result) {
      Com.call(this.web, 36, new WString(method), new WString(json), result == null ? null : once(CDP_DONE, result));
   }

   private static Pointer once(String iid, Consumer<String> result) {
      Com.Handler h = new Com.Handler(iid, (me, code, text) -> {
         String s = (int)Pointer.nativeValue(code) < 0 || text == null ? null : text.getWideString(0L);

         try {
            result.accept(s);
         } catch (RuntimeException e) {
            Engine.complain(e);
         }

         return 0;
      });
      ONCE.add(h);
      return h.pointer();
   }

   void build() {
      if (this.building || this.closed) {
         return;
      }

      this.building = true;
      Com.Handler done = new Com.Handler(COMPOSITION_DONE, (self, code, result) -> {
         try {
            Com.check((int)Pointer.nativeValue(code), "controller");
            this.composition = Com.cast(result, Com.guid(COMPOSITION));
            this.controller = Com.cast(result, Com.guid(CONTROLLER));
            if (this.closed) {
               this.end();
            } else {
               this.dress();
            }
         } catch (RuntimeException e) {
            Engine.complain(e);
            this.fail(e.getMessage());
         }

         return 0;
      });
      this.handlers.add(done);
      Com.must("create page", Engine.environment, 9, Engine.window, done.pointer());
   }

   private void dress() {
      Pointer c3 = Com.cast(this.controller, Com.guid(CONTROLLER_3));
      if (c3 != null) {
         Com.call(c3, 31, 0);
         Com.call(c3, 35, 0);
         Com.call(c3, 29, (double)this.scale);
         Com.call(c3, 27, 0xFFFFFFFF);
         Com.release(c3);
      }

      this.root = Com.get("visual", Engine.compositor, 9);
      this.inner = Com.get("visual", Engine.compositor, 9);
      Pointer children = Com.get("children", this.root, 6);
      Pointer v = Com.cast(this.inner, Com.guid(VISUAL));
      Com.must("insert", children, 9, v);
      Com.release(v);
      Com.release(children);
      Com.must("target", this.composition, 4, this.inner);
      this.fit();
      Com.must("visible", this.controller, 4, this.shown ? 1 : 0);
      this.web = Com.get("page", this.controller, 25);
      this.page18 = Com.cast(this.web, Com.guid(PAGE_18));
      this.settings();
      this.listen();
      this.metrics();
      this.scheme();
      this.manner(this.plainFor(this.url));
      this.cdp("Emulation.setFocusEmulationEnabled", "{\"enabled\":true}", null);
      this.cdp("Emulation.setScrollbarsHidden", "{\"hidden\":true}", null);
      this.cdp("Page.enable", "{}", null);
      this.cdp("Page.setInterceptFileChooserDialog", "{\"enabled\":true}", null);
      Com.call(this.web, 27, new WString(Engine.manners(this.loud)), null);
      this.sound();
      if (this.shown) {
         this.film();
         this.focus();
      }

      this.awake = System.nanoTime();
      if (this.born != null) {
         Consumer<Pointer> b = this.born;
         this.born = null;
         b.accept(this.web);
      } else {
         Com.must("navigate", this.web, 5, new WString(this.url));
      }

      this.early.forEach(Runnable::run);
      this.early.clear();
   }

   private void scheme() {
      if (this.page18 != null) {
         Pointer profile = Com.get("profile", this.page18, 105);
         Com.call(profile, 9, Engine.dark ? 2 : 1);
         Com.release(profile);
      }
   }

   private void fit() {
      int w = this.px(this.width);
      int h = this.px(this.height);

      for (Pointer container : new Pointer[]{this.root, this.inner}) {
         Pointer v = Com.cast(container, Com.guid(VISUAL));
         Com.must("size", v, 36, (long)Float.floatToRawIntBits(h) << 32 | Float.floatToRawIntBits(w) & 0xFFFFFFFFL);
         Com.release(v);
      }

      Memory r = new Memory(16L);
      r.write(0L, new int[]{0, 0, w, h}, 0, 4);
      Com.must("bounds", this.controller, 6, r);
   }

   /** Handy-Ansicht: die Seite legt sich so an wie auf einem echten Handy. */
   private void metrics() {
      if (this.phone) {
         int w = Math.round(this.width);
         int h = Math.round(this.height);
         this.cdp(
            "Emulation.setDeviceMetricsOverride",
            "{\"width\":" + w + ",\"height\":" + h + ",\"deviceScaleFactor\":" + this.scale + ",\"mobile\":true,\"screenWidth\":" + w + ",\"screenHeight\":" + h + "}",
            null
         );
         this.cdp("Emulation.setTouchEmulationEnabled", "{\"enabled\":true,\"maxTouchPoints\":5}", null);
      }
   }

   /** Anmeldeseiten sehen den Browser immer unveraendert, damit sie selbst entscheiden koennen, ob sie ihm trauen. */
   private boolean plainFor(String address) {
      String host = host(address);
      return !this.phone || host.equals("accounts.google.com") || host.equals("appleid.apple.com") || host.equals("login.live.com") || host.equals("accounts.snapchat.com");
   }

   private void manner(boolean plain) {
      this.plain = plain;
      this.cdp("Emulation.setUserAgentOverride", plain ? "{\"userAgent\":\"\"}" : Engine.phoneName(), null);
   }

   private void film() {
      Pointer v = Com.cast(this.root, Com.guid(VISUAL));

      try {
         this.film = new Film(v, this.px(this.width), this.px(this.height), this.rate);
      } finally {
         Com.release(v);
      }
   }

   /** Nur innerhalb des versteckten Fensters: ohne das verweigert der Browser Vollbild. Die Tastatur bleibt beim Spiel. */
   private void focus() {
      Com.call(this.controller, 12, 0);
   }

   private void stopFilm() {
      if (this.film != null) {
         this.film.close();
         this.film = null;
      }
   }

   private void wake() {
      if (this.shown) {
         if (this.page18 != null) {
            Com.call(this.page18, 69);
         }

         Com.call(this.controller, 4, 1);
         Com.call(this.web, 29, new WString("window.postMessage({vexorWake:1},'*')"), null);
         this.sound();
         this.focus();
         if (this.film == null) {
            this.film();
         }

         this.awake = System.nanoTime();
      } else {
         this.stopFilm();
         Com.call(this.web, 29, new WString("window.dispatchEvent(new MessageEvent('message',{data:{vexorRest:1}}))"), null);
         this.sound();
         Com.call(this.controller, 4, 0);
         if (this.page18 != null) {
            Com.Handler h = new Com.Handler("00f206a7-9d17-4605-91f6-4e8e4de192e3", (self, code, fine) -> 0);
            ONCE.add(h);
            Com.call(this.page18, 68, h.pointer());
         }
      }
   }

   private void sound() {
      boolean quiet = !this.shown || this.loud <= 0.004F;
      if (quiet != this.muted && this.page18 != null) {
         this.muted = quiet;
         Com.call(this.page18, 84, quiet ? 1 : 0);
      }

      if (!quiet) {
         Com.call(this.web, 29, new WString("window.postMessage({vexorLoud:" + this.loud + "},'*')"), null);
      }
   }

   private void settings() {
      Pointer s = Com.get("settings", this.web, 3);
      Com.call(s, 8, 0);
      Com.call(s, 10, 0);
      Com.call(s, 12, 0);
      Com.call(s, 14, 0);
      Com.call(s, 16, 0);
      Pointer s4 = Com.cast(s, Com.guid(SETTINGS_4));
      if (s4 != null) {
         Com.call(s4, 24, 0);
         Com.call(s4, 26, 0);
         Com.call(s4, 28, 0);
         Com.release(s4);
      }

      Com.release(s);
   }

   private void on(Pointer self, int slot, String iid, Com.Body run) {
      if (self == null) {
         return;
      }

      Com.Handler h = new Com.Handler(iid, (me, sender, args) -> {
         try {
            return this.closed ? 0 : run.call(me, sender, args);
         } catch (RuntimeException e) {
            Engine.complain(e);
            return 0;
         }
      });
      this.handlers.add(h);
      Com.must("event " + slot, self, slot, h.pointer(), new Memory(8L));
   }

   private void listen() {
      Pointer w = this.web;
      this.on(w, 7, "9adbe429-f36d-432b-9ddc-f8881fbd76e3", (self, s, a) -> this.starting(a));
      this.on(w, 15, "d33a35bf-1c49-4f98-93ab-006e0533fe1c", (self, s, a) -> {
         boolean fine = Com.number(a, 3) != 0;
         int why = Com.number(a, 4);
         // Eine aeltere Seite, die durch die naechste abgeloest wurde, zaehlt nicht mehr.
         if (Com.wide(a, 5) != this.trip) {
            return 0;
         }

         // 14 = vom Spieler angehalten. Hat der Server geantwortet, zeigt die Seite ihren Fehler selbst.
         this.error = fine || why == 14 || answered(a) ? 0 : why == 0 ? UNKNOWN : why;
         this.loading = false;
         this.begun = true;
         return 0;
      });
      this.on(w, 11, "3c067f9f-5388-4772-8b48-79f7ef1ab37c", (self, s, a) -> {
         this.url = Com.text(this.web, 4);
         return 0;
      });
      this.on(w, 13, "c79a420c-efd9-4058-9295-3e8b4bcab645", (self, s, a) -> {
         this.canBack = Com.number(this.web, 38) != 0;
         this.canForward = Com.number(this.web, 39) != 0;
         return 0;
      });
      this.on(w, 46, "f5f2b923-953e-4042-9f95-f3a118e1afd4", (self, s, a) -> {
         this.title = Com.text(this.web, 48);
         return 0;
      });
      this.on(w, 52, "e45d98b1-afef-45be-8baf-6c7728867f73", (self, s, a) -> {
         this.wide = null;
         this.fullscreen = Com.number(this.web, 54) != 0;
         return 0;
      });
      this.on(this.page18, 64, "4bac7e9c-199e-49ed-87ed-249303acf019", (self, s, a) -> {
         this.begun = true;
         return 0;
      });
      this.on(w, 44, "d4c185fe-c81c-4989-97af-2d3fa7ab5651", (self, s, a) -> this.newWindow(a));
      this.on(w, 59, "5c19e9e0-092f-486b-affa-ca8231913039", (self, s, a) -> {
         this.host.over(this);
         return 0;
      });
      this.on(w, 23, "15e1c6a3-c72a-4df3-91d7-d097fbec6bfd", (self, s, a) -> this.permission(a));
      this.on(w, 21, "ef381bf9-afa8-4e37-91c4-8ac48524bdfb", (self, s, a) -> this.dialog(a));
      this.on(w, 25, "79e0aea4-990b-42d9-aa1d-0fcc2e5bc7f1", (self, s, a) -> {
         // 0 = der ganze Browser, 1 = nur diese Seite.
         int kind = Com.number(a, 3);
         if (kind == 0) {
            Engine.run(Engine::crashed);
         } else if (kind == 1) {
            this.fail("page stopped");
         }

         return 0;
      });
      this.on(w, 34, "57213f19-00e6-49fa-8e07-898ea01ecbd2", (self, s, a) -> {
         this.message(Com.text(a, 4));
         return 0;
      });
      this.on(this.page18, 75, "efedc989-c396-41ca-83f7-07f845a55724", (self, s, a) -> {
         Com.call(a, 5, 1);
         Com.call(a, 9, 1);
         this.host.refused(this, "download");
         return 0;
      });
      this.on(this.page18, 77, "d7175ba2-bcc3-11eb-8529-0242ac130003", (self, s, a) -> {
         Com.call(a, 11, 1);
         return 0;
      });
      this.on(this.page18, 97, "58b4d6c2-18d4-497e-b39b-9a96533fa278", (self, s, a) -> {
         Com.call(a, 7, 1);
         return 0;
      });
      this.on(this.page18, 117, "74f712e0-8165-43a9-a13f-0cce597e75df", (self, s, a) -> {
         Com.call(a, 7, 1);
         this.host.refused(this, "program");
         return 0;
      });
      Pointer files = Com.get("events", w, 42, new WString("Page.fileChooserOpened"));
      this.on(files, 3, CDP_EVENT, (self, s, a) -> {
         this.chooser(Com.text(a, 3));
         return 0;
      });
      Com.release(files);
   }

   private int starting(Pointer a) {
      String to = Com.text(a, 3);
      if (!to.startsWith("https://") && !to.startsWith("http://") && !to.startsWith("about:") && !to.startsWith("data:") && !to.startsWith("blob:")) {
         Com.call(a, 8, 1);
         return 0;
      }

      boolean want = this.plainFor(to);
      if (want != this.plain && !to.startsWith("about:")) {
         // Der Name des Browsers gilt erst ab der naechsten Anfrage, deshalb faengt die Seite noch einmal an.
         Com.call(a, 8, 1);
         this.manner(want);
         Com.call(this.web, 5, new WString(to));
         return 0;
      }

      this.trip = Com.wide(a, 9);
      this.loading = true;
      this.writing = false;
      this.error = 0;
      return 0;
   }

   private int newWindow(Pointer a) {
      Com.call(a, 6, 1);
      if (Com.number(a, 8) == 0) {
         // Von allein aufgehende Fenster sind Werbung.
         return 0;
      }

      Pointer wait = Com.get("deferral", a, 9);
      Com.call(a, 1);
      View child = new View(this.host, Com.text(a, 3), this.phone, this.width, this.height, this.scale, this.rate);
      child.born = page -> {
         try {
            if (page != null) {
               Com.call(a, 4, page);
            }
         } finally {
            Com.call(wait, 3);
            Com.release(wait);
            Com.release(a);
         }
      };
      this.host.popup(this, child);
      return 0;
   }

   /** Kam eine Antwort vom Server, auch wenn sie "nicht gefunden" heisst? */
   private static boolean answered(Pointer done) {
      Pointer more = Com.cast(done, Com.guid(LOADED_2));
      if (more == null) {
         return false;
      }

      int status = Com.number(more, 6);
      Com.release(more);
      return status >= 100;
   }

   private int permission(Pointer a) {
      int kind = Com.number(a, 4);
      Pointer more = Com.cast(a, Com.guid(PERMISSION_3));
      if (more != null) {
         // Keine Antwort merken: Wer einmal Nein sagt, wird beim naechsten Mal wieder gefragt.
         Com.call(more, 12, 0);
         Com.release(more);
      }

      if (kind != 1) {
         // Standort, Meldungen, Zwischenablage und Aehnliches bekommt keine Seite, auch keine echte Kamera (siehe Eye). Nur das Abspielen darf jede.
         Com.call(a, 7, kind == 9 ? 1 : 2);
         return 0;
      }

      Pointer wait = Com.get("deferral", a, 8);
      Com.call(a, 1);
      this.host.ask(
         this,
         new Question(Question.Kind.MICROPHONE, host(Com.text(a, 3)), "", "", (yes, text) -> Engine.run(() -> {
            Com.call(a, 7, yes ? 1 : 2);
            Com.call(wait, 3);
            Com.release(wait);
            Com.release(a);
         }))
      );
      return 0;
   }

   private int dialog(Pointer a) {
      int kind = Com.number(a, 4);
      if (kind == 3) {
         Com.call(a, 6);
         return 0;
      }

      Pointer wait = Com.get("deferral", a, 10);
      Com.call(a, 1);
      Question.Kind k = kind == 0 ? Question.Kind.TELL : kind == 1 ? Question.Kind.CONFIRM : Question.Kind.TYPE;
      this.host.ask(this, new Question(k, host(Com.text(a, 3)), Com.text(a, 5), Com.text(a, 7), (yes, text) -> Engine.run(() -> {
         if (yes) {
            if (text != null) {
               Com.call(a, 9, new WString(text));
            }

            Com.call(a, 6);
         }

         Com.call(wait, 3);
         Com.release(wait);
         Com.release(a);
      })));
      return 0;
   }

   /** Eigene Meldungen aus dem mitgegebenen kleinen Programm. Die Seite koennte sie faelschen, deshalb darf damit nichts Wichtiges gehen. */
   private void message(String json) {
      try {
         JsonElement e = JsonParser.parseString(json);
         if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("vexorWriting")) {
               this.writing = o.get("vexorWriting").getAsBoolean();
            } else if (o.has("vexorWide")) {
               this.wide = o.get("vexorWide").getAsBoolean();
            } else if (o.has("vexorCamera") && o.get("vexorCamera").isJsonObject()) {
               JsonObject c = o.getAsJsonObject("vexorCamera");
               if (c.has("got")) {
                  this.taken = c.get("got").getAsInt();
               } else {
                  this.host.camera(this, c);
               }
            } else if (o.has("vexorPlayer") && o.get("vexorPlayer").isJsonObject()) {
               this.host.heard(this, o.getAsJsonObject("vexorPlayer"));
            }
         }
      } catch (RuntimeException e) {
         // Etwas anderes, das uns nichts angeht.
      }
   }

   private void chooser(String json) {
      JsonObject o = JsonParser.parseString(json).getAsJsonObject();
      if (!o.has("backendNodeId")) {
         return;
      }

      long node = o.get("backendNodeId").getAsLong();
      this.host.files(this, "selectMultiple".equals(o.get("mode").getAsString()), files -> {
         if (files != null && !files.isEmpty()) {
            StringBuilder b = new StringBuilder("{\"files\":[");

            for (Path p : files) {
               b.append(b.charAt(b.length() - 1) == '[' ? "" : ",").append(json(p.toString()));
            }

            this.tell("DOM.setFileInputFiles", b.append("],\"backendNodeId\":").append(node).append('}').toString());
         }
      });
   }

   /** So viele Millisekunden darf der Faden hoechstens schlafen. */
   int pace() {
      if (this.film == null) {
         return this.building && this.web == null ? 20 : 200;
      }

      return System.nanoTime() - this.awake < 1_500_000_000L ? 5 : 25;
   }

   void step() {
      if (this.film != null) {
         this.film.next((data, pitch, w, h) -> {
            if (this.pixels.take(data, pitch)) {
               this.awake = System.nanoTime();
            }
         });
      }
   }

   static void sweep() {
      if (!ONCE.isEmpty()) {
         ONCE.removeIf(h -> !h.held());
      }
   }

   void leave() {
      this.end();
   }

   void fail(String why) {
      this.trouble = why == null ? "?" : why;
      this.end();
   }

   private void end() {
      if (this.closed && this.controller == null) {
         return;
      }

      this.closed = true;
      this.early.clear();
      this.stopFilm();
      if (this.born != null) {
         Consumer<Pointer> b = this.born;
         this.born = null;
         b.accept(null);
      }

      if (this.controller != null) {
         Com.call(this.controller, 24);
      }

      Com.release(this.page18);
      Com.release(this.web);
      Com.release(this.controller);
      Com.release(this.composition);
      Com.release(this.inner);
      Com.release(this.root);
      this.page18 = null;
      this.web = null;
      this.controller = null;
      this.composition = null;
      this.inner = null;
      this.root = null;
      Engine.gone(this, this.handlers);
   }

   /** Der Name des Rechners aus einer Adresse, klein geschrieben; leer, wenn es keiner ist. */
   public static String host(String address) {
      int from = address.indexOf("://");
      if (from < 0) {
         return "";
      }

      int to = from + 3;

      while (to < address.length() && "/?#".indexOf(address.charAt(to)) < 0) {
         to++;
      }

      String h = address.substring(from + 3, to);
      h = h.substring(h.lastIndexOf('@') + 1);
      int port = h.lastIndexOf(':');
      return (port > 0 && h.indexOf(']') < port ? h.substring(0, port) : h).toLowerCase(Locale.ROOT);
   }
}
