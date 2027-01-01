package com.vexor.phone.web;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.vexor.phone.Data;
import com.vexor.phone.cam.Lens;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.net.Call;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Das Auge einer Webseite: Will sie eine Kamera, bekommt sie die des Handys. Sie zeigt die Minecraft-Welt oder die eigene Figur, nie
 * das echte Zimmer; die Kameras des PCs bekommt keine Seite.
 *
 * Die Bilder gehen gepackt an ein kleines Programm auf der Seite, das daraus einen Film macht. Es bestaetigt jedes Bild, und mehr als
 * zwei sind nie unterwegs: Ist die Seite langsam, kommen weniger Bilder, und nichts staut sich.
 */
final class Eye {
   private static final Canvas LAB = new Canvas("page camera");
   private static final float QUALITY = 0.87F;
   private static final ThreadPoolExecutor PACKER = new ThreadPoolExecutor(1, 1, 5L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
      Thread t = new Thread(r, "Vexor-Phone-Seitenkamera");
      t.setDaemon(true);
      t.setPriority(Thread.NORM_PRIORITY - 1);
      return t;
   });
   /** Geschlossene, von denen noch ein Bild unterwegs ist. */
   private static final List<Eye> DONE = new ArrayList<>();
   private final View view;
   private final AtomicBoolean packing = new AtomicBoolean();
   private Tex small;
   private GpuBuffer copy;
   private int[] rows;
   private BufferedImage image;
   private int width;
   private int height;
   private long shot = Lens.frames();
   private volatile int sent;
   private volatile long sentAt;

   static {
      PACKER.allowCoreThreadTimeOut(true);
   }

   Eye(View view) {
      this.view = view;
      this.sent = view.taken;
   }

   /** So viele Bilder hat die Seite schon bekommen. */
   int sent() {
      return this.sent;
   }

   /** In jedem Bild, bevor das Spiel die Welt zeichnet. */
   void look(int w, int h, boolean rear, float zoom) {
      if (!Call.busy() || !Call.now().camera()) {
         Lens.page(w, h, !rear, zoom);
      }

      Tex t = Lens.picture();
      if (t == null || t.closed() || Lens.frames() == this.shot || !this.ready() || !this.packing.compareAndSet(false, true)) {
         return;
      }

      this.shot = Lens.frames();
      this.room(w, h);
      Tex from = t;
      if (t.width != w || t.height != h) {
         // Im Videoanruf gehoert das Objektiv dem Anruf: die Seite bekommt dann den mittleren Teil von dessen Bild.
         if (this.small == null) {
            this.small = Tex.target("page camera", w, h, false);
         }

         float have = t.width / (float)t.height;
         float want = w / (float)h;
         float u = Math.min(1.0F, want / have) * 0.5F;
         float v = Math.min(1.0F, have / want) * 0.5F;
         LAB.begin(this.small.view(), w, h, 1.0F);
         LAB.opaque(t, 0.0F, 0.0F, w, h, 0.0F, 0.5F - u, 0.5F - v, 0.5F + u, 0.5F + v, -1);
         LAB.end(null);
         from = this.small;
      }

      GpuBuffer to = this.copy;
      int[] into = this.rows;
      RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(from.texture(), to, 0L, () -> {
         try (var map = to.map(true, false)) {
            map.data().order(ByteOrder.nativeOrder()).asIntBuffer().get(into);
         }

         PACKER.execute(() -> this.pack(into, w, h, rear));
      }, 0);
   }

   private boolean ready() {
      return this.sent - this.view.taken < 2 || System.nanoTime() - this.sentAt > 1_500_000_000L;
   }

   private void room(int w, int h) {
      if (this.width == w && this.height == h) {
         return;
      }

      this.free();
      this.width = w;
      this.height = h;
      this.rows = new int[w * h];
      this.image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
      this.copy = RenderSystem.getDevice().createBuffer(() -> "Vexor Phone page camera", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, w * h * 4L);
   }

   private void pack(int[] in, int w, int h, boolean rear) {
      try {
         int[] out = ((DataBufferInt)this.image.getRaster().getDataBuffer()).getData();

         for (int y = 0; y < h; y++) {
            int from = (h - 1 - y) * w;
            int to = y * w;

            for (int x = 0; x < w; x++) {
               int p = in[from + x];
               out[to + x] = (p & 255) << 16 | p & 0xFF00 | p >> 16 & 255;
            }
         }

         String jpeg = Base64.getEncoder().encodeToString(Pictures.jpeg(this.image, QUALITY));
         int n = this.sent + 1;
         this.sent = n;
         this.sentAt = System.nanoTime();
         this.view.post("{\"vexorCamera\":{\"n\":" + n + ",\"back\":" + rear + ",\"jpeg\":\"" + jpeg + "\"}}");
      } catch (Throwable e) {
         Data.LOG.warn("[Vexor] Handy: Bild fuer die Seite laesst sich nicht packen: {}", e.toString());
      } finally {
         this.packing.set(false);
      }
   }

   void close() {
      DONE.add(this);
   }

   private void free() {
      if (this.small != null) {
         this.small.close();
         this.small = null;
      }

      if (this.copy != null) {
         this.copy.close();
         this.copy = null;
      }
   }

   /** Raeumt auf, sobald kein Bild mehr unterwegs ist. */
   static void sweep() {
      if (!DONE.isEmpty()) {
         DONE.removeIf(e -> {
            if (e.packing.get()) {
               return false;
            }

            e.free();
            return true;
         });
      }
   }

   /**
    * Der Teil auf der Seite, in jedem Fenster und jedem Rahmen darin. Er steht dort, wo sonst der Browser nach Kameras sucht, und nennt die
    * des Handys beim Namen. Das Mikrofon bleibt das echte und fragt wie immer.
    */
   static final String PAGE = """
      (() => {
        const media = navigator.mediaDevices, kind = window.MediaDevices;
        if (!media || !kind || !window.HTMLCanvasElement || !window.MediaStreamTrack) return;
        const root = window === top;
        const say = o => { try { root ? chrome.webview.postMessage({vexorCamera: o}) : top.postMessage({vexorCameraAsk: o}, '*'); } catch (e) {} };
        const put = (o, n, v) => { try { Object.defineProperty(o, n, {value: v, configurable: true, writable: true}); } catch (e) {} };
        const get = (o, n, f) => { try { Object.defineProperty(o, n, {get: f, configurable: true}); } catch (e) {} };
        const own = MediaStreamTrack.prototype, bitmap = window.createImageBitmap.bind(window), Pack = window.Blob, open64 = window.atob.bind(window);
        const real = kind.prototype.getUserMedia, list = kind.prototype.enumerateDevices;
        const ids = ['vexor-phone-front', 'vexor-phone-back'], names = ['Vexor Phone front camera', 'Vexor Phone back camera'];
        const wait = new Map(), mine = new WeakSet(), states = [];
        let live = [], sheet = null, pen = null, feed = null, free = false, back = 0, timer = 0, guest = null, hush = null;

        const alive = () => (live = live.filter(r => { const t = r.deref(); return t && t.readyState === 'live'; })).length > 0;
        const rest = () => {
          if (alive() || wait.size) return;
          clearInterval(timer);
          timer = 0;
          if (feed) feed.stop();
          if (hush) hush.close().catch(() => {});
          feed = sheet = pen = hush = null;
          if (!guest) say({off: 1});
        };

        // Was die Seite von der Kamera will: Groesse und vorne oder hinten.
        const num = v => typeof v === 'number' ? v : v ? v.exact || v.ideal || v.min || v.max || 0 : 0;
        const word = v => typeof v === 'string' ? v : Array.isArray(v) ? word(v[0]) : v ? word(v.exact || v.ideal) : '';
        const wish = c => {
          const o = {w: num(c.width), h: num(c.height), fixed: !!(c.width && c.width.exact && c.height && c.height.exact)};
          const one = word(c.deviceId), face = word(c.facingMode);
          if (one === ids[1] || face === 'environment') o.back = true;
          else if (one === ids[0] || face === 'user') o.back = false;
          return o;
        };

        const dress = (t, c) => {
          mine.add(t);
          live.push(new WeakRef(t));
          get(t, 'label', () => names[back]);
          put(t, 'getSettings', () => Object.assign(own.getSettings.call(t), {deviceId: ids[back], groupId: 'vexor-phone', facingMode: back ? 'environment' : 'user'},
            sheet ? {width: sheet.width, height: sheet.height, aspectRatio: sheet.width / sheet.height, frameRate: 24} : {}));
          put(t, 'getCapabilities', () => able(back));
          put(t, 'getConstraints', () => c);
          put(t, 'applyConstraints', n => { c = n || {}; say(wish(c)); return Promise.resolve(); });
          put(t, 'clone', () => dress(own.clone.call(t), c));
          return t;
        };
        const able = i => ({deviceId: ids[i], groupId: 'vexor-phone', facingMode: [i ? 'environment' : 'user'], width: {min: 1, max: 1920}, height: {min: 1, max: 1920},
          aspectRatio: {min: 0.4, max: 2.5}, frameRate: {min: 1, max: 30}, resizeMode: ['none', 'crop-and-scale']});
        const track = c => {
          if (!feed || feed.readyState !== 'live') feed = sheet.captureStream(30).getVideoTracks()[0];
          if (!timer) timer = setInterval(rest, 400);
          return dress(own.clone.call(feed), c);
        };

        // Antworten und Bilder vom Handy.
        const take = async d => {
          if (d.yes || d.no) {
            const p = wait.get(d.yes || d.no);
            if (!p) return;
            if (d.no) {
              wait.delete(d.no);
              p.no(new DOMException('Permission denied', 'NotAllowedError'));
              return;
            }
            p.sure = true;
            if (!free) {
              free = true;
              for (const s of states) s.dispatchEvent(new Event('change'));
              media.dispatchEvent(new Event('devicechange'));
            }
            return;
          }
          if (!d.jpeg) return;
          if (!alive() && !wait.size) { rest(); return; }
          try {
            let b;
            if (Uint8Array.fromBase64) b = Uint8Array.fromBase64(d.jpeg);
            else {
              const s = open64(d.jpeg);
              b = new Uint8Array(s.length);
              for (let i = 0; i < s.length; i++) b[i] = s.charCodeAt(i);
            }
            const pic = await bitmap(new Pack([b], {type: 'image/jpeg'}));
            if (!sheet) {
              sheet = document.createElement('canvas');
              pen = null;
            }
            if (sheet.width !== pic.width || sheet.height !== pic.height) {
              sheet.width = pic.width;
              sheet.height = pic.height;
            }
            pen = pen || sheet.getContext('2d', {alpha: false});
            pen.drawImage(pic, 0, 0);
            pic.close();
            back = d.back ? 1 : 0;
            for (const [id, p] of [...wait]) {
              if (p.sure) {
                wait.delete(id);
                p.yes(track(p.c));
              }
            }
          } catch (e) {}
          say({got: d.n});
        };

        if (root) {
          say({off: 1});
          try {
            chrome.webview.addEventListener('message', e => {
              const d = e.data && e.data.vexorCamera;
              if (!d) return;
              if (guest && guest.closed) guest = null;
              if (guest) guest.postMessage({vexorCameraTell: d}, '*');
              if (!guest || !d.jpeg || alive() || wait.size) take(d);
            });
          } catch (e) {}
          addEventListener('message', e => {
            const o = e.data && e.data.vexorCameraAsk;
            if (!o || typeof o !== 'object' || !e.source || e.source === window) return;
            if (o.off) {
              if (guest === e.source) guest = null;
              rest();
              return;
            }
            if (o.ask) guest = e.source;
            say(Object.assign({}, o, {from: e.origin}));
          });
        } else {
          addEventListener('message', e => {
            const d = e.source === top && e.data && e.data.vexorCameraTell;
            if (d) take(d);
          });
        }

        const ask = c => new Promise((yes, no) => {
          const id = 1 + Math.floor(Math.random() * 1e9);
          wait.set(id, {yes, no, c, sure: false});
          say(Object.assign(wish(c), {ask: id}));
        });
        // Wer sein Mikrofon nicht hergibt oder keins hat, behaelt die Kamera: Die Seite hoert dann nur Stille.
        const quiet = () => {
          hush = hush || new AudioContext();
          hush.resume().catch(() => {});
          return hush.createMediaStreamDestination().stream.getAudioTracks();
        };
        put(kind.prototype, 'getUserMedia', function getUserMedia(want) {
          if (this !== media || !want || !want.video) return real.apply(this, arguments);
          return ask(typeof want.video === 'object' ? want.video : {}).then(t => !want.audio ? new MediaStream([t])
            : real.call(media, {audio: want.audio}).then(s => s.getAudioTracks(), quiet).then(a => new MediaStream([...a, t])));
        });
        for (const n of ['getUserMedia', 'webkitGetUserMedia']) {
          if (n in navigator) put(navigator, n, (c, yes, no) => { media.getUserMedia(c).then(yes, no); });
        }
        // Den Bildschirm des PCs bekommt keine Seite: Das Auswahlfenster ginge ausserhalb des Handys auf.
        put(kind.prototype, 'getDisplayMedia', () => Promise.reject(new DOMException('Permission denied', 'NotAllowedError')));

        const device = i => {
          const o = Object.create((window.InputDeviceInfo || MediaDeviceInfo).prototype);
          const v = {deviceId: free ? ids[i] : '', groupId: free ? 'vexor-phone' : '', kind: 'videoinput', label: free ? names[i] : ''};
          for (const n in v) Object.defineProperty(o, n, {value: v[n], enumerable: true, configurable: true});
          put(o, 'toJSON', () => v);
          put(o, 'getCapabilities', () => free ? able(i) : {});
          return o;
        };
        const cameras = () => free ? [device(0), device(1)] : [device(0)];
        put(kind.prototype, 'enumerateDevices', function enumerateDevices() {
          return list.call(this).then(l => [...l.filter(d => d.kind !== 'videoinput'), ...cameras()], cameras);
        });

        if (window.Permissions) {
          const query = Permissions.prototype.query;
          put(Permissions.prototype, 'query', function (d) {
            const p = query.apply(this, arguments);
            return !d || d.name !== 'camera' ? p : p.then(s => {
              get(s, 'state', () => free ? 'granted' : 'prompt');
              states.push(s);
              return s;
            });
          });
        }

        const twin = MediaStream.prototype.clone;
        put(MediaStream.prototype, 'clone', function () {
          return this.getTracks().some(t => mine.has(t)) ? new MediaStream(this.getTracks().map(t => t.clone())) : twin.call(this);
        });
        if (window.ImageCapture) {
          const photo = ImageCapture.prototype.takePhoto;
          put(ImageCapture.prototype, 'takePhoto', function () {
            return mine.has(this.track) && sheet ? new Promise(yes => sheet.toBlob(yes, 'image/jpeg', 0.95)) : photo.apply(this, arguments);
          });
        }
      })();
      """;
}
