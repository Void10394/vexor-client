package com.vexor.phone.games;

import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.audio.Music;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;

/** Was die Spiele gemeinsam haben: Spielstand, ein Beutel Splitter fuer alle, Musik, Schrift und Knoepfe. */
abstract class GameApp extends App {
   private static final String PURSE = "games";
   private static final int INK = 0xFF15161A;
   private final int song;
   private long owner;
   private boolean sounding;
   private float flash;
   private int flashColor;

   GameApp(String id, int song) {
      super(id);
      this.song = song;
   }

   @Override
   public final boolean fullscreen() {
      return true;
   }

   /** Schlichte helle Knoepfe statt des bunten Verlaufs von Voidway. */
   boolean plain() {
      return !this.id.equals("voidway");
   }

   // ------------------------------------------------------------ Spielstand

   final JsonObject save() {
      return Data.section(Data.mine, this.id);
   }

   final long stored(String key) {
      return Data.number(this.save(), key, 0L);
   }

   final void store(String key, Object value) {
      Data.put(this.id, key, value);
   }

   static long shards() {
      return Data.number(Data.section(Data.mine, PURSE), "shards", 0L);
   }

   static void earn(long more) {
      if (more > 0L) {
         Data.put(PURSE, "shards", shards() + more);
      }
   }

   static boolean pay(long price) {
      long has = shards();
      if (has < price) {
         return false;
      }

      Data.put(PURSE, "shards", has - price);
      return true;
   }

   /** Leuchtspur und Farbe der Fluegel; gilt in allen Spielen. */
   static Trail trail() {
      int i = (int)Data.number(Data.section(Data.mine, PURSE), "trail", 0L);
      return i >= 0 && i < Trail.values().length ? Trail.values()[i] : Trail.WORLD;
   }

   static void trail(Trail t) {
      Data.put(PURSE, "trail", t.ordinal());
   }

   static boolean owns(Trail t) {
      return t.price == 0 || (Data.number(Data.section(Data.mine, PURSE), "trails", 0L) >> t.ordinal() & 1L) != 0L;
   }

   static void unlock(Trail t) {
      Data.put(PURSE, "trails", Data.number(Data.section(Data.mine, PURSE), "trails", 0L) | 1L << t.ordinal());
   }

   // ------------------------------------------------------------ Ablauf

   abstract void pause();

   /** Legt weg, was gerade laeuft, ohne etwas davon zu speichern. */
   abstract void forget();

   /** Lautstaerke der Musik fuer das, was gerade zu sehen ist. */
   abstract float loud();

   /** Abgemeldet oder ein anderes Konto: was hier noch laeuft, zaehlt nicht fuer den neuen Spielstand. */
   private void check() {
      long now = Data.owner();
      if (now != this.owner) {
         if (this.owner != 0L) {
            this.forget();
         }

         this.owner = now;
      }
   }

   @Override
   public void opened() {
      this.check();
      World.load();
      Music.prepare(this.song);
   }

   @Override
   public void closed() {
      this.check();
      this.pause();
      this.quiet();
   }

   @Override
   public void tick() {
      this.check();
      if (!Phone.open() || !Phone.os.showing(this.id)) {
         this.pause();
         if (this.sounding) {
            this.quiet();
         }
      }
   }

   private void quiet() {
      this.sounding = false;
      Music.stop();
   }

   final void music() {
      this.sounding = true;
      if (Data.flag(this.save(), "music", true)) {
         Music.play(this.song, this.loud());
      } else {
         Music.stop();
      }
   }

   final void flash(int color, float a) {
      this.flashColor = color;
      this.flash = a;
   }

   final void drawFlash(Ui ui) {
      if (this.flash > 0.0F) {
         this.flash = Math.max(0.0F, this.flash - ui.dt * 2.4F);
         ui.c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.alpha(this.flashColor, this.flash * this.flash));
      }
   }

   // ------------------------------------------------------------ Bausteine der Seiten

   static void title(Canvas c, String s, float size, float gap, float cy, int color, int glow) {
      float w = -gap;

      for (int i = 0; i < s.length(); i++) {
         w += Type.width(Face.BOLD, size, s.substring(i, i + 1)) + gap;
      }

      float x = (Canvas.W - w) * 0.5F;
      c.shadow(x, cy - size * 0.30F, w, size * 0.6F, size * 0.3F, size * 0.9F, Look.alpha(glow, 0.55F));

      for (int i = 0; i < s.length(); i++) {
         String one = s.substring(i, i + 1);
         c.bold(size, one, x, cy + size * 0.355F, color);
         x += Type.width(Face.BOLD, size, one) + gap;
      }
   }

   static void purse(Canvas c, long amount, float right, float y, float grow) {
      String s = Tx.number(amount);
      float w = Type.width(Face.BOLD, 15.0F, s) + 42.0F;
      c.push();
      c.scale(1.0F + grow * 0.1F, right - w * 0.5F, y + 16.0F);
      c.rect(right - w, y, w, 32.0F, 16.0F, 0x66060410);
      c.icon(Icon.CRYSTAL, right - w + 18.0F, y + 16.0F, 18.0F, 0xFF8FF0FF);
      c.bold(15.0F, s, right - w + 31.0F, y + 21.4F, Look.WHITE);
      c.pop();
   }

   final void musicButton(Ui ui) {
      boolean on = Data.flag(this.save(), "music", true);
      if (ui.iconButton(Ui.id(this.id + "-music"), on ? Icon.VOLUME : Icon.MUTE, 34.0F, 78.0F, 36.0F, Look.WHITE, 0x66060410)) {
         this.store("music", !on);
      }
   }

   /** Der grosse Knopf der Startseite. */
   final boolean startButton(Ui ui, String label, int glow) {
      Canvas c = ui.c;
      float pulse = 0.5F + 0.5F * (float)Math.sin(ui.time * 2.6F);
      boolean plain = this.plain();
      if (!plain) {
         c.shadow(40.0F, 668.0F, 310.0F, 60.0F, 30.0F, 22.0F + pulse * 10.0F, Look.alpha(glow, 0.5F));
      }

      int id = Ui.id(this.id + "-start");
      boolean go = ui.tap(id, 40.0F, 664.0F, 310.0F, 62.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.04F, 195.0F, 695.0F);
      if (plain) {
         c.rect(40.0F, 664.0F, 310.0F, 62.0F, 31.0F, 0xFFF4F4F6);
      } else {
         c.horizontal(40.0F, 664.0F, 310.0F, 62.0F, 31.0F, 0xFF9A63FF, 0xFF5BC8FF);
      }

      int ink = plain ? INK : Look.WHITE;
      float w = Type.width(Face.BOLD, 20.0F, label) + 30.0F;
      c.icon(Icon.PLAY, 195.0F - w * 0.5F + 9.0F, 695.0F, 22.0F, ink);
      c.bold(20.0F, label, 195.0F - w * 0.5F + 30.0F, 702.0F, ink);
      c.pop();
      return go;
   }

   final boolean small(Ui ui, String key, Icon icon, String label, float x, float w) {
      Canvas c = ui.c;
      int id = Ui.id(this.id + key);
      boolean hit = ui.tap(id, x, 740.0F, w, 48.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.04F, x + w * 0.5F, 764.0F);
      c.rect(x, 740.0F, w, 48.0F, 24.0F, 0x33FFFFFF);
      boolean slim = w < 130.0F;
      float size = slim ? 13.5F : 15.0F;
      float gap = slim ? 21.0F : 25.0F;
      float tw = Type.width(Face.BOLD, size, label) + gap;
      c.icon(icon, x + (w - tw) * 0.5F + 8.5F, 764.0F, slim ? 17.0F : 19.0F, 0xFFD9C6FF);
      c.bold(size, label, x + (w - tw) * 0.5F + gap, 764.0F + size * 0.36F, Look.WHITE);
      c.pop();
      return hit;
   }

   final boolean wide(Ui ui, String key, Icon icon, String label, float y, boolean strong) {
      Canvas c = ui.c;
      int id = Ui.id(this.id + key);
      boolean hit = ui.tap(id, 60.0F, y, 270.0F, 56.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.04F, 195.0F, y + 28.0F);
      boolean plain = strong && this.plain();
      if (plain) {
         c.rect(60.0F, y, 270.0F, 56.0F, 28.0F, 0xFFF4F4F6);
      } else if (strong) {
         c.horizontal(60.0F, y, 270.0F, 56.0F, 28.0F, 0xFF9A63FF, 0xFF5BC8FF);
      } else {
         c.rect(60.0F, y, 270.0F, 56.0F, 28.0F, 0x33FFFFFF);
      }

      float w = Type.width(Face.BOLD, 17.0F, label) + 29.0F;
      int ink = plain ? INK : Look.WHITE;
      c.icon(icon, 195.0F - w * 0.5F + 10.0F, y + 28.0F, 21.0F, ink);
      c.bold(17.0F, label, 195.0F - w * 0.5F + 29.0F, y + 34.0F, ink);
      c.pop();
      return hit;
   }

   static void best(Canvas c, String s, float y) {
      float tw = Type.width(Face.BOLD, 15.0F, s) + 25.0F;
      c.icon(Icon.TROPHY, (Canvas.W - tw) * 0.5F + 9.0F, y, 18.0F, 0xFFFFD66B);
      c.bold(15.0F, s, (Canvas.W - tw) * 0.5F + 25.0F, y + 5.4F, 0xE6FFFFFF);
   }

   /** Beschriftung ueber dem bewegten Bild, immer gut zu lesen. */
   static void caption(Canvas c, String s, float size, float y, int color) {
      float w = Type.width(Face.BOLD, size, s);
      c.shadow(195.0F - w * 0.5F, y - size * 0.3F, w, size * 0.6F, size * 0.3F, size * 1.3F, 0xB3060410);
      c.centered(Face.BOLD, size, s, 195.0F, y, color);
   }
}