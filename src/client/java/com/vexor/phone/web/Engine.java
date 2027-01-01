package com.vexor.phone.web;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;
import com.sun.jna.win32.StdCallLibrary;
import com.vexor.phone.win.Com;
import com.vexor.phone.win.Film;
import com.vexor.phone.win.Rt;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

/**
 * Der Browser-Baustein von Windows (WebView2), unsichtbar in einem eigenen Faden neben dem Spiel. Er laeuft nur, solange
 * eine Seite offen ist, und haengt das Spiel nie auf: alles geht ueber eine Warteschlange.
 */
public final class Engine {
   private static final String CLIENT = "Microsoft\\EdgeUpdate\\Clients\\{F3017226-FE2A-4295-8BDF-00C3A9A7E4C5}";
   private static final String OPTIONS = "2fde08a8-1e9a-4766-8c05-95a9ceb9d1c5";
   private static final String ENVIRONMENT_DONE = "4e8a3389-c9d8-4bd2-b6b5-124fee6cc14d";
   private static final String ENVIRONMENT_3 = "80a22ae3-be7c-4ce2-afe1-5a50056cdeeb";
   /** Nichts darf ausserhalb des Handys aufgehen, und Medientasten gehoeren weiter der Musik des Spielers. */
   private static final String ARGUMENTS = "--disable-features=CalculateNativeWinOcclusion,HardwareMediaKeyHandling,msWebOOUI,msPdfOOUI";
   private static final long REST = 20_000L;
   /** So weit neben jedem Bildschirm liegt das versteckte Fenster: was der Browser doch einmal aufklappt, sieht und trifft niemand. */
   private static final int AWAY = -16_000;
   private static final ConcurrentLinkedQueue<Runnable> TODO = new ConcurrentLinkedQueue<>();
   private static final List<View> VIEWS = new ArrayList<>();
   private static final List<Com.Handler> KEPT = new ArrayList<>();
   /** Rueckrufe geschlossener Seiten; sie bleiben noch einen Moment, falls Windows gerade in einem davon steckt. */
   private static final List<Grave> GRAVES = new ArrayList<>();
   private static volatile Thread thread;
   private static volatile Pointer alarm;
   private static volatile String trouble;
   private static Path library;
   private static boolean searched;
   static Pointer environment;
   static Pointer window;
   static Pointer compositor;
   private static boolean asked;
   private static boolean leaving;

   private Engine() {
   }

   private record Grave(List<Com.Handler> handlers, long at) {
   }

   interface Kernel extends StdCallLibrary {
      Kernel I = Native.load("kernel32", Kernel.class);

      Pointer CreateEventW(Pointer security, boolean manual, boolean state, Pointer name);

      boolean SetEvent(Pointer event);

      boolean CloseHandle(Pointer handle);

      Pointer GetModuleHandleW(Pointer name);
   }

   interface User extends StdCallLibrary {
      User I = Native.load("user32", User.class);

      Pointer CreateWindowExW(
         int more, WString kind, WString title, int style, int x, int y, int w, int h, Pointer parent, Pointer menu, Pointer module, Pointer extra
      );

      boolean DestroyWindow(Pointer window);

      int MsgWaitForMultipleObjectsEx(int count, Pointer handles, int wait, int mask, int flags);

      boolean PeekMessageW(Pointer message, Pointer window, int from, int to, int remove);

      boolean TranslateMessage(Pointer message);

      Pointer DispatchMessageW(Pointer message);
   }

   interface Client extends StdCallLibrary {
      int CreateWebViewEnvironmentWithOptionsInternal(boolean running, int kind, WString folder, Pointer options, Pointer done);
   }

   /** Hat dieses Windows den Baustein? */
   public static synchronized boolean here() {
      if (!searched) {
         searched = true;
         if (Com.WINDOWS) {
            library = find(WinReg.HKEY_LOCAL_MACHINE, "SOFTWARE\\WOW6432Node\\" + CLIENT);
            if (library == null) {
               library = find(WinReg.HKEY_LOCAL_MACHINE, "SOFTWARE\\" + CLIENT);
            }

            if (library == null) {
               library = find(WinReg.HKEY_CURRENT_USER, "Software\\" + CLIENT);
            }
         }
      }

      return library != null;
   }

   private static Path find(WinReg.HKEY root, String key) {
      try {
         if (!Advapi32Util.registryValueExists(root, key, "pv") || !Advapi32Util.registryValueExists(root, key, "location")) {
            return null;
         }

         Path p = Path.of(Advapi32Util.registryGetStringValue(root, key, "location"), Advapi32Util.registryGetStringValue(root, key, "pv"))
            .resolve("EBWebView")
            .resolve("x64")
            .resolve("EmbeddedBrowserWebView.dll");
         return Files.isRegularFile(p) ? p : null;
      } catch (RuntimeException e) {
         return null;
      }
   }

   /** Warum es nicht geht; null, solange alles gut ist. */
   public static String trouble() {
      return trouble;
   }

   public static boolean running() {
      return thread != null;
   }

   /** Erledigt etwas auf dem Faden des Browsers. */
   static void run(Runnable r) {
      TODO.add(r);
      start();
      Pointer a = alarm;
      if (a != null) {
         Kernel.I.SetEvent(a);
      }
   }

   private static synchronized void start() {
      if (thread == null) {
         trouble = null;
         Thread t = new Thread(Engine::live, "Vexor Phone Web");
         t.setDaemon(true);
         thread = t;
         t.start();
      }
   }

   static void open(View v) {
      VIEWS.add(v);
      if (environment != null) {
         v.build();
      } else if (!asked) {
         asked = true;
         environment();
      }
   }

   static void gone(View v, List<Com.Handler> handlers) {
      VIEWS.remove(v);
      GRAVES.add(new Grave(new ArrayList<>(handlers), System.nanoTime()));
      handlers.clear();
   }

   /** Der Browser selbst ist abgestuerzt; die naechste Seite startet ihn neu. */
   static void crashed() {
      for (View v : new ArrayList<>(VIEWS)) {
         v.fail("browser stopped");
      }

      Com.release(environment);
      environment = null;
      asked = false;
   }

   /** Wartet kurz, bis alles geschlossen ist; danach sind auch die Anmeldungen sicher gespeichert. */
   public static void shut() {
      Thread t = thread;
      if (t == null) {
         return;
      }

      run(() -> {
         for (View v : new ArrayList<>(VIEWS)) {
            v.leave();
         }

         leaving = true;
      });

      try {
         t.join(1500L);
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      }
   }

   private static void live() {
      Memory message = new Memory(64L);
      Memory handles = new Memory(Native.POINTER_SIZE);
      Pointer queue = null;
      boolean entered = false;

      try {
         alarm = Kernel.I.CreateEventW(null, false, false, null);
         handles.setPointer(0L, alarm);
         entered = Rt.enter();
         queue = Rt.queue();
         compositor = Rt.make("Windows.UI.Composition.Compositor", "b403ca50-7f8c-4e83-985f-cc45060036d8");
         window = User.I
            .CreateWindowExW(0x08000080, new WString("STATIC"), new WString("Vexor Phone"), 0x80000000, AWAY, AWAY, 844, 844, null, null, Kernel.I.GetModuleHandleW(null), null);
         long idle = System.currentTimeMillis();

         while (true) {
            int wait = 200;

            for (View v : VIEWS) {
               wait = Math.min(wait, v.pace());
            }

            User.I.MsgWaitForMultipleObjectsEx(1, handles, wait, 0x04FF, 4);

            while (User.I.PeekMessageW(message, null, 0, 0, 1)) {
               User.I.TranslateMessage(message);
               User.I.DispatchMessageW(message);
            }

            Runnable r;
            while ((r = TODO.poll()) != null) {
               try {
                  r.run();
               } catch (RuntimeException | LinkageError e) {
                  complain(e);
               }
            }

            for (View v : new ArrayList<>(VIEWS)) {
               try {
                  v.step();
               } catch (RuntimeException e) {
                  complain(e);
                  v.fail(e.getMessage());
               }
            }

            View.sweep();
            GRAVES.removeIf(g -> System.nanoTime() - g.at > 5_000_000_000L);
            if (leaving) {
               break;
            }

            long now = System.currentTimeMillis();
            if (!VIEWS.isEmpty()) {
               idle = now;
            } else if (now - idle > REST) {
               break;
            }
         }
      } catch (RuntimeException | LinkageError e) {
         complain(e);
         trouble = String.valueOf(e.getMessage());

         for (View v : new ArrayList<>(VIEWS)) {
            v.fail(trouble);
         }
      } finally {
         VIEWS.clear();
         Com.release(environment);
         environment = null;
         asked = false;
         Film.done();
         Com.release(compositor);
         compositor = null;
         Com.release(queue);
         if (window != null) {
            User.I.DestroyWindow(window);
            window = null;
         }

         KEPT.clear();
         GRAVES.clear();
         leaving = false;
         if (entered) {
            Rt.leave();
         }

         synchronized (Engine.class) {
            Pointer a = alarm;
            alarm = null;
            thread = null;
            if (a != null) {
               Kernel.I.CloseHandle(a);
            }

            if (!TODO.isEmpty() && trouble == null) {
               start();
            }
         }
      }
   }

   private static void environment() {
      if (!here()) {
         throw new IllegalStateException("WebView2 is not installed");
      }

      Path folder = folder();

      try {
         Files.createDirectories(folder);
      } catch (java.io.IOException e) {
         throw new IllegalStateException("folder: " + e.getMessage());
      }

      Client client = Native.load(library.toString(), Client.class);
      Com.Handler options = Com.Handler.settings(OPTIONS, ARGUMENTS, language, "110.0.1587.40", 0);
      Com.Handler done = new Com.Handler(ENVIRONMENT_DONE, (self, code, result) -> {
         try {
            Com.check((int)Pointer.nativeValue(code), "environment");
            environment = Com.cast(result, Com.guid(ENVIRONMENT_3));

            for (View v : new ArrayList<>(VIEWS)) {
               v.build();
            }
         } catch (RuntimeException e) {
            complain(e);

            for (View v : new ArrayList<>(VIEWS)) {
               v.fail(e.getMessage());
            }
         }

         return 0;
      });
      KEPT.add(options);
      KEPT.add(done);
      Com.check(client.CreateWebViewEnvironmentWithOptionsInternal(true, 0, new WString(folder.toString()), options.pointer(), done.pointer()), "browser");
   }

   /** Sprache der Seiten, zum Beispiel "de" oder "en-US". Gilt ab dem naechsten Start des Browsers. */
   public static volatile String language = "en-US";
   /** Dunkle Seiten, wo es sie gibt. */
   static volatile boolean dark;
   /** Wohin Fehler gemeldet werden. */
   public static volatile Consumer<Throwable> log = e -> System.err.println("[Vexor] phone web: " + e);

   /** Eigener Ordner dieses Windows-Benutzers: die Anmeldungen gelten in jedem Minecraft-Profil und verlassen diesen PC nie. */
   private static Path folder() {
      String own = System.getProperty("vexor.phone.web");
      if (own != null) {
         return Path.of(own);
      }

      String local = System.getenv("LOCALAPPDATA");
      return Path.of(local != null ? local : System.getProperty("user.home"), "Vexor Phone", "Browser");
   }

   /** So nennt sich die Handy-Ansicht: ein ganz normales Handy mit derselben Browser-Ausgabe wie dieser PC. */
   static String phoneName() {
      String v = library == null ? "150" : library.getName(library.getNameCount() - 4).toString();
      int dot = v.indexOf('.');
      String major = dot < 0 ? v : v.substring(0, dot);
      return "{\"userAgent\":\"Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/"
         + major
         + ".0.0.0 Mobile Safari/537.36\",\"userAgentMetadata\":{\"brands\":[{\"brand\":\"Chromium\",\"version\":\""
         + major
         + "\"},{\"brand\":\"Microsoft Edge WebView2\",\"version\":\""
         + major
         + "\"}],\"platform\":\"Android\",\"platformVersion\":\"10\",\"architecture\":\"\",\"model\":\"K\",\"mobile\":true}}";
   }

   /** Kleines Programm, das jede Seite mitbekommt, damit sie sich im Handy benimmt. */
   static String manners(float loud) {
      return MANNERS.replace("LOUD", Float.toString(loud)) + Eye.PAGE;
   }

   private static final String MANNERS = """
      (() => {
        const say = m => { try { chrome.webview.postMessage(m); } catch (e) {} };
        const put = (o, n, v) => { try { Object.defineProperty(o, n, {value: v, configurable: true, writable: true}); } catch (e) {} };
        const no = () => Promise.reject(new DOMException('Not available on this phone', 'NotAllowedError'));

        // Nichts darf ausserhalb des Handys aufgehen.
        put(window, 'print', () => {});
        for (const n of ['showOpenFilePicker', 'showSaveFilePicker', 'showDirectoryPicker', 'documentPictureInPicture']) {
          try { delete window[n]; } catch (e) {}
        }
        if (window.HTMLVideoElement) {
          put(HTMLVideoElement.prototype, 'requestPictureInPicture', no);
          try { Object.defineProperty(Document.prototype, 'pictureInPictureEnabled', {get: () => false, configurable: true}); } catch (e) {}
        }
        if (window.HTMLInputElement) {
          put(HTMLInputElement.prototype, 'showPicker', () => {});
          addEventListener('focusin', e => {
            const t = e.composedPath()[0];
            if (t && t.tagName === 'INPUT') t.removeAttribute('list');
          }, true);
          addEventListener('click', e => {
            const t = e.composedPath()[0];
            if (t && t.tagName === 'INPUT' && /^(date|time|month|week|datetime-local|color)$/.test(t.type)) e.preventDefault();
          }, true);
        }
        // Auswahllisten klappen auf der Seite auf statt in einem eigenen Fenster.
        try {
          const s = new CSSStyleSheet();
          s.replaceSync('select,::picker(select){appearance:base-select}');
          document.adoptedStyleSheets = [...document.adoptedStyleSheets, s];
        } catch (e) {}

        // Gehoert die Tastatur gerade der Seite?
        if (window === top) {
          const edit = t => !!t && (t.isContentEditable || t.tagName === 'TEXTAREA' || t.tagName === 'IFRAME'
            || t.tagName === 'INPUT' && !/^(button|checkbox|radio|submit|reset|file|image|range|color|hidden)$/.test(t.type));
          let was = false;
          const look = () => setTimeout(() => {
            let a = document.activeElement;
            while (a && a.shadowRoot && a.shadowRoot.activeElement) a = a.shadowRoot.activeElement;
            const now = edit(a);
            if (now !== was) { was = now; say({vexorWriting: now}); }
          }, 0);
          for (const n of ['focusin', 'focusout', 'focus', 'blur']) addEventListener(n, look, true);
          addEventListener('message', e => {
            if (e.data && typeof e.data.vexorWide === 'boolean') say({vexorWide: e.data.vexorWide});
          });
        }

        // Ein breites Video im Vollbild dreht das Handy, ein hohes nicht.
        addEventListener('fullscreenchange', () => {
          const f = document.fullscreenElement;
          const v = f && (f.tagName === 'VIDEO' ? f : f.querySelector('video'));
          if (v) top.postMessage({vexorWide: v.videoWidth > v.videoHeight}, '*');
        }, true);

        // Lautstaerke des Handys.
        if (window.HTMLMediaElement) {
          let loud = LOUD;
          const own = new WeakMap();
          const p = HTMLMediaElement.prototype;
          const d = Object.getOwnPropertyDescriptor(p, 'volume');
          const set = m => d.set.call(m, (own.has(m) ? own.get(m) : 1) * loud);
          Object.defineProperty(p, 'volume', {
            configurable: true, enumerable: true,
            get() { return own.has(this) ? own.get(this) : d.get.call(this) && 1; },
            set(v) {
              v = Number(v);
              if (v >= 0 && v <= 1) { own.set(this, v); set(this); } else { d.set.call(this, v); }
            }
          });
          addEventListener('play', e => { if (e.target instanceof HTMLMediaElement) set(e.target); }, true);
          // Was lief, als das Handy weggelegt wurde, laeuft danach weiter; was der Spieler selbst angehalten hat, bleibt stehen.
          let halted = [];
          addEventListener('message', e => {
            if (e.data && e.data.vexorRest === 1) {
              for (const m of document.querySelectorAll('video,audio')) {
                if (!m.paused && !m.ended) { halted.push(m); m.pause(); }
              }
              for (let i = 0; i < frames.length; i++) frames[i].postMessage({vexorRest: 1}, '*');
              return;
            }
            if (e.data && e.data.vexorWake === 1) {
              const l = halted;
              halted = [];
              setTimeout(() => l.forEach(m => { if (m.isConnected && m.paused) m.play().catch(() => {}); }), 150);
              for (let i = 0; i < frames.length; i++) frames[i].postMessage({vexorWake: 1}, '*');
              return;
            }
            const v = e.data && e.data.vexorLoud;
            if (typeof v !== 'number' || !(v >= 0 && v <= 1)) return;
            loud = v;
            document.querySelectorAll('video,audio').forEach(set);
            for (let i = 0; i < frames.length; i++) frames[i].postMessage({vexorLoud: v}, '*');
          });
        }
      })();
      """;

   static void complain(Throwable e) {
      log.accept(e);
   }
}
