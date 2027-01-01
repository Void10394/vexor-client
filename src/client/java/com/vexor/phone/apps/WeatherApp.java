package com.vexor.phone.apps;

import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.apps.Weather.Kind;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Os;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;

/** Wetter der Minecraft-Welt: Landschaft, Grad, Himmel, Sonne und Mond. Zeigt sich auch auf Startseite und Sperrbildschirm. */
public final class WeatherApp extends App implements Os.Outlook {
   private static final int CARD = 0x3D0A1530;
   private static final int EDGE = 0x1FFFFFFF;
   private static final int SOFT = 0xBFFFFFFF;
   private static final float LEFT = 16.0F;
   private static final float WIDE = Canvas.W - 32.0F;
   private final Scroll scroll = new Scroll();
   private float content = 900.0F;
   private int next;

   public WeatherApp() {
      super("weather");
   }

   @Override
   public String name() {
      return Tx.t("Weather", "Wetter");
   }

   @Override
   public boolean fixed() {
      return true;
   }

   @Override
   public String category() {
      return Tx.t("Useful", "Nützlich");
   }

   @Override
   public String about() {
      return Tx.t(
         "The weather of your Minecraft world: temperature, rain and snow, sunrise and sunset, the moon. In your own world it even tells you when the rain starts.",
         "Das Wetter deiner Minecraft-Welt: Temperatur, Regen und Schnee, Sonnenaufgang und Sonnenuntergang, der Mond. In deiner eigenen Welt sagt es dir sogar, wann es anfängt zu regnen."
      );
   }

   @Override
   public boolean fullscreen() {
      return true;
   }

   @Override
   public void tick() {
      if (Phone.mode() == Phone.Mode.AWAY) {
         this.next = 0;
      } else if (--this.next <= 0) {
         this.next = 10;
         Weather.read();
      }
   }

   // ------------------------------------------------------------ Einheit

   private static boolean fahrenheit() {
      return Data.flag(Data.section(Data.mine, "weather"), "fahrenheit", false);
   }

   private static String number(float degrees) {
      return Integer.toString(Math.round(fahrenheit() ? degrees * 1.8F + 32.0F : degrees));
   }

   /** Grosse Zahl mit einem Ring als Gradzeichen; die Zahl selbst sitzt mittig. */
   private static void big(Canvas c, Weather w, float cx, float cy, float size) {
      String s = big(w);
      c.centered(Face.CLOCK, size, s, cx, cy, Look.WHITE);
      ring(c, cx + Type.width(Face.CLOCK, size, s) * 0.5F, cy, size);
   }

   private static String big(Weather w) {
      return w.kind == Kind.NETHER ? ">" + number(100.0F) : number(w.degrees);
   }

   private static void ring(Canvas c, float x, float cy, float size) {
      c.ring(x + size * 0.12F, cy - size * 0.28F, size * 0.075F, size * 0.048F, 0.0F, 1.0F, Look.WHITE);
   }

   private static String span(Weather w) {
      return Tx.t("H: ", "H: ") + number(w.high) + Tx.t("°   L: ", "°   T: ") + number(w.low) + "°";
   }

   // ------------------------------------------------------------ Startseite und Sperrbildschirm

   @Override
   public void card(Ui ui, float x, float y, float w, float h) {
      Canvas c = ui.c;
      Weather now = Weather.now();
      if (now == null) {
         return;
      }

      c.shadow(x, y + 6.0F, w, h, 26.0F, 16.0F, 0x59000000);
      WeatherArt.sky(ui, now, x, y, w, h, 26.0F, false);
      c.stroke(x, y, w, h, 26.0F, 1.0F, 0x2EFFFFFF);
      c.bold(16.0F, Type.fit(Face.BOLD, 16.0F, now.place, w - 96.0F), x + 18.0F, y + 31.0F, Look.WHITE);
      String s = big(now);
      float size = 50.0F;
      float dw = Type.width(Face.CLOCK, size, s);
      c.centered(Face.CLOCK, size, s, x + 17.0F + dw * 0.5F, y + 70.0F, Look.WHITE);
      ring(c, x + 17.0F + dw, y + 70.0F, size);
      WeatherArt.symbol(c, now.kind, now.night(), x + w - 37.0F, y + 34.0F, 36.0F);
      c.right(Face.BOLD, 15.0F, now.condition(), x + w - 18.0F, y + 78.0F, Look.WHITE);
      c.right(Face.TEXT, 13.5F, now.sky ? span(now) : Tx.t("No sky here", "Hier gibt es keinen Himmel"), x + w - 18.0F, y + 98.0F, 0xD9FFFFFF);
   }

   @Override
   public void line(Ui ui, float cx, float cy) {
      Canvas c = ui.c;
      Weather now = Weather.now();
      if (now == null) {
         return;
      }

      String s = (now.kind == Kind.NETHER ? big(now) : number(now.degrees)) + "°  " + now.condition();
      float w = Type.width(Face.BOLD, 16.5F, s);
      WeatherArt.symbol(c, now.kind, now.night(), cx - w * 0.5F - 4.0F, cy, 22.0F);
      c.bold(16.5F, s, cx - w * 0.5F + 15.0F, cy + 6.0F, 0xF2FFFFFF);
   }

   // ------------------------------------------------------------ Seite

   @Override
   public void draw(Ui ui) {
      Canvas c = ui.c;
      Weather w = Weather.now();
      if (w == null) {
         c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
         ui.empty(Icon.CLOUD, Tx.t("No weather", "Kein Wetter"), Tx.t("You are not in a world right now.", "Du bist gerade in keiner Welt."), 420.0F);
         return;
      }

      WeatherArt.sky(ui, w, 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, true);
      ui.beginScroll(this.scroll, 0.0F, 0.0F, Canvas.W, Canvas.H, this.content);
      this.head(c, w);
      float y = 312.0F;
      if (w.sky) {
         y = this.hours(c, w, y) + 12.0F;
         y = this.sun(c, w, y) + 12.0F;
         this.moon(c, w, y);
         this.snow(c, w, y);
         y += PAIR + 12.0F;
      } else {
         y = this.elsewhere(c, w, y) + 12.0F;
      }

      this.content = this.about(ui, y) + 44.0F;
      ui.endScroll();
   }

   private void head(Canvas c, Weather w) {
      float gone = Math.max(0.0F, this.scroll.pos / 200.0F);
      if (gone >= 1.0F) {
         return;
      }

      float cx = Canvas.W * 0.5F;
      c.push();
      c.alpha(1.0F - gone);
      c.translate(0.0F, Math.max(0.0F, this.scroll.pos) * 0.4F);
      c.centered(Face.TEXT, 28.0F, Type.fit(Face.TEXT, 28.0F, w.place, 216.0F), cx, 96.0F, Look.WHITE);
      big(c, w, cx, 168.0F, 106.0F);
      c.centered(Face.BOLD, 19.0F, w.condition(), cx, 236.0F, Look.WHITE);
      if (w.sky) {
         c.centered(Face.TEXT, 16.0F, span(w), cx, 263.0F, 0xE6FFFFFF);
      }

      c.pop();
   }

   private static void box(Canvas c, float x, float y, float w, float h) {
      c.rect(x, y, w, h, 20.0F, CARD);
      c.stroke(x, y, w, h, 20.0F, 1.0F, EDGE);
   }

   private static void label(Canvas c, Icon icon, String text, float x, float y) {
      c.icon(icon, x + 24.0F, y + 24.0F, 15.0F, SOFT);
      c.bold(12.5F, text, x + 37.0F, y + 28.4F, SOFT);
   }

   /** Wie es weitergeht: ein Satz, darunter die naechsten zwoelf Stunden der Welt. */
   private float hours(Canvas c, Weather w, float y) {
      String s = w.outlook();
      float top = 22.0F + Type.wrap(Face.TEXT, 15.0F, s, WIDE - 32.0F).size() * 20.0F;
      boolean runs = w.pace > 0.0F;
      float h = runs ? top + 146.0F : top + 2.0F;
      box(c, LEFT, y, WIDE, h);
      c.paragraph(Face.TEXT, 15.0F, s, LEFT + 16.0F, y + 28.0F, WIDE - 32.0F, 20.0F, Look.WHITE, false);
      if (!runs) {
         return y + h;
      }

      c.rect(LEFT + 16.0F, y + top, WIDE - 32.0F, 0.75F, 0.0F, 0x33FFFFFF);
      int n = 7;
      float step = (WIDE - 12.0F) / n;
      int first = Math.floorDiv(w.tick, 1000);
      float[] degrees = new float[n];
      int[] ticks = new int[n];
      Kind[] kinds = new Kind[n];
      float min = 1000.0F;
      float max = -1000.0F;
      for (int i = 0; i < n; i++) {
         ticks[i] = i == 0 ? w.tick : (first + 2 * i) * 1000;
         kinds[i] = w.ahead(ticks[i] - w.tick);
         Kind k = kinds[i] == null ? Kind.CLEAR : kinds[i];
         degrees[i] = w.degreesAt(ticks[i], i == 0 ? w.wet > 0.2F : k != Kind.CLEAR);
         min = Math.min(min, degrees[i]);
         max = Math.max(max, degrees[i]);
      }

      float range = Math.max(4.0F, max - min);
      float base = y + top + 126.0F;
      float left = LEFT + 6.0F + step * 0.5F;
      float ox = 0.0F;
      float oy = 0.0F;
      for (int i = 0; i <= (n - 1) * 8; i++) {
         float at = i / 8.0F;
         int k = Math.min(n - 2, (int)at);
         float t = Ui.ease(at - k);
         float d = degrees[k] + (degrees[k + 1] - degrees[k]) * t;
         float px = left + step * at;
         float py = base - 28.0F * (d - min) / range;
         if (i > 0) {
            c.line(ox, oy, px, py, 2.4F, WeatherArt.warmth(d));
         }

         ox = px;
         oy = py;
      }

      for (int i = 0; i < n; i++) {
         float cx = left + step * i;
         float py = base - 28.0F * (degrees[i] - min) / range;
         String when = i == 0 ? Tx.t("Now", "Jetzt") : Tx.german ? Math.floorMod(first + 2 * i + 6, 24) + " Uhr" : Weather.clock(ticks[i]);
         c.centered(i == 0 ? Face.BOLD : Face.TEXT, 12.5F, when, cx, y + top + 19.0F, i == 0 ? Look.WHITE : SOFT);
         WeatherArt.symbol(c, kinds[i] == null ? Kind.CLEAR : kinds[i], Weather.nightAt(ticks[i]), cx, y + top + 48.0F, 25.0F);
         c.circle(cx, py, i == 0 ? 4.4F : 3.0F, Look.WHITE);
         c.centered(Face.BOLD, 14.0F, number(degrees[i]) + "°", cx + 2.0F, py - 15.0F, Look.WHITE);
      }

      return y + h;
   }

   private float sun(Canvas c, Weather w, float y) {
      float h = 188.0F;
      float x = LEFT + 16.0F;
      float wide = WIDE - 32.0F;
      box(c, LEFT, y, WIDE, h);
      label(c, Icon.SUN, Tx.t("SUN", "SONNE"), LEFT, y);
      c.right(Face.TEXT, 13.0F, Tx.t("Now ", "Jetzt ") + Weather.clock(w.tick) + Tx.t("", " Uhr"), LEFT + WIDE - 16.0F, y + 28.4F, SOFT);
      boolean night = w.night();
      int goal = night ? Weather.SUNRISE : Weather.SUNSET;
      String what = night ? Tx.t("Sunrise", "Sonnenaufgang") : Tx.t("Sunset", "Sonnenuntergang");
      if (w.pace > 0.0F) {
         c.bold(22.0F, what + " " + Weather.clock(goal), x, y + 62.0F, Look.WHITE);
         c.text(14.5F, "in " + Weather.span(w.until(goal)), x, y + 83.0F, 0xE6FFFFFF);
      } else {
         c.bold(22.0F, Tx.t("Time stands still", "Die Zeit steht still"), x, y + 62.0F, Look.WHITE);
         c.text(14.5F, Tx.t("In this world the sun does not move.", "In dieser Welt bewegt sich die Sonne nicht."), x, y + 83.0F, 0xE6FFFFFF);
      }

      // Die Bahn der Sonne von Mitternacht bis Mitternacht; unter der Linie ist Nacht.
      float middle = y + 134.0F;
      float horizon = middle - 32.0F * high(Weather.SUNSET);
      c.rect(x, horizon, wide, 1.0F, 0.0F, 0x4DFFFFFF);
      int n = 64;
      for (int i = 0; i < n; i++) {
         int from = -6000 + Weather.DAY * i / n;
         int to = -6000 + Weather.DAY * (i + 1) / n;
         boolean below = Weather.nightAt((from + to) / 2);
         c.line(x + wide * i / n, middle - 32.0F * high(from), x + wide * (i + 1) / n, middle - 32.0F * high(to), 2.6F, below ? 0xFF5C6A94 : 0xFFFFD75A);
      }

      float sx = x + wide * Math.floorMod(w.tick + 6000, Weather.DAY) / Weather.DAY;
      float sy = middle - 32.0F * high(w.tick);
      c.shadow(sx - 8.0F, sy - 8.0F, 16.0F, 16.0F, 8.0F, 9.0F, night ? 0x80AFC2FF : 0xB3FFE27A);
      c.circle(sx, sy, 7.5F, Look.WHITE);
      c.circle(sx, sy, 5.8F, night ? 0xFF8FA6E8 : 0xFFFFC93B);
      return y + h;
   }

   /** Hoehe der Sonne, 1 = Mittag, -1 = Mitternacht. */
   private static float high(int tick) {
      return (float)Math.cos((tick - 6000) * Math.PI * 2.0 / Weather.DAY);
   }

   private static final float PAIR = 176.0F;
   private static final float HALF = (WIDE - 12.0F) * 0.5F;

   private void moon(Canvas c, Weather w, float y) {
      box(c, LEFT, y, HALF, PAIR);
      label(c, Icon.MOON, Tx.t("MOON", "MOND"), LEFT, y);
      WeatherArt.moon(c, w.moon(), LEFT + 40.0F, y + 72.0F, 23.0F);
      String name = w.moonName();
      int lines = Type.wrap(Face.BOLD, 15.0F, name, HALF - 28.0F).size();
      c.paragraph(Face.BOLD, 15.0F, name, LEFT + 16.0F, y + (lines > 1 ? 119.0F : 130.0F), HALF - 28.0F, 18.0F, Look.WHITE, false);
      int left = Math.floorMod(-w.moon(), 8);
      String full = left == 0
         ? Tx.t("Tonight", "Heute Nacht")
         : left == 1 ? Tx.t("Full moon tomorrow night", "Morgen ist Vollmond") : Tx.t("Full moon in " + left + " nights", "Vollmond in " + left + " Nächten");
      c.text(13.0F, Type.fit(Face.TEXT, 13.0F, full, HALF - 28.0F), LEFT + 16.0F, y + 158.0F, 0xD9FFFFFF);
   }

   private void snow(Canvas c, Weather w, float y) {
      float x = LEFT + HALF + 12.0F;
      box(c, x, y, HALF, PAIR);
      label(c, Icon.PEAK, Tx.t("SNOW", "SCHNEE"), x, y);
      String big;
      String text;
      if (w.dry) {
         big = Tx.t("Never", "Nie");
         text = Tx.t("It never rains or snows in this biome.", "In dieser Landschaft fällt nie Regen oder Schnee.");
      } else if (w.snowFrom == Weather.EVERYWHERE) {
         big = Tx.t("Everywhere", "Überall");
         text = Tx.t("It is always cold enough here.", "Hier ist es immer kalt genug.");
      } else if (w.snowFrom == Weather.NEVER) {
         big = Tx.t("Too warm", "Zu warm");
         text = Tx.t("Only rain falls here, even high up.", "Hier fällt nur Regen, auch ganz oben.");
      } else {
         big = Tx.t("Above ", "Ab ") + w.snowFrom;
         text = Tx.t("Higher up it snows instead of raining. You are at " + w.height + ".", "Weiter oben schneit es statt zu regnen. Du bist auf Höhe " + w.height + ".");
      }

      c.bold(24.0F, big, x + 16.0F, y + 76.0F, Look.WHITE);
      c.paragraph(Face.TEXT, 13.0F, text, x + 16.0F, y + 102.0F, HALF - 28.0F, 18.0F, 0xD9FFFFFF, false);
   }

   private float elsewhere(Canvas c, Weather w, float y) {
      String s = w.kind == Kind.NETHER
         ? Tx.t("The Nether has no sky and no weather. It is so hot that water evaporates at once.", "Im Nether gibt es keinen Himmel und kein Wetter. Es ist so heiß, dass Wasser sofort verdampft.")
         : Tx.t("There is no sun here, no rain and no snow.", "Hier gibt es keine Sonne, keinen Regen und keinen Schnee.");
      float h = 26.0F + Type.wrap(Face.TEXT, 15.0F, s, WIDE - 32.0F).size() * 20.0F;
      box(c, LEFT, y, WIDE, h);
      c.paragraph(Face.TEXT, 15.0F, s, LEFT + 16.0F, y + 28.0F, WIDE - 32.0F, 20.0F, Look.WHITE, false);
      return y + h;
   }

   private float about(Ui ui, float y) {
      Canvas c = ui.c;
      String s = Tx.t(
         "Minecraft has no degrees. Vexor works them out from the biome, your height and the time of day. From freezing point down it snows.",
         "Minecraft kennt keine Grad. Vexor rechnet sie aus Landschaft, Höhe und Tageszeit aus. Ab dem Gefrierpunkt schneit es."
      );
      float text = Type.wrap(Face.TEXT, 13.5F, s, WIDE - 32.0F).size() * 19.0F;
      float h = 24.0F + text + 52.0F;
      box(c, LEFT, y, WIDE, h);
      c.paragraph(Face.TEXT, 13.5F, s, LEFT + 16.0F, y + 27.0F, WIDE - 32.0F, 19.0F, 0xD9FFFFFF, false);
      int unit = fahrenheit() ? 1 : 0;
      int want = ui.segments(Ui.id("weather-unit"), UNITS, unit, LEFT + 14.0F, y + 24.0F + text, WIDE - 28.0F);
      if (want != unit) {
         Data.put("weather", "fahrenheit", want == 1);
      }

      return y + h;
   }

   private static final String[] UNITS = {"°C", "°F"};
}
