package com.vexor.phone.maps;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Karte der eigenen Welt. Ort antippen oder Koordinaten eingeben, dann liegt der Weg dorthin auf dem Boden. */
public final class MapsApp extends App {
   private static final Pattern NUMBER = Pattern.compile("-?\\d{1,9}(?:\\.\\d+)?");
   private static final int EDGE = 29_999_000;
   private static final int MOST = 60;
   private static final float NEAR = 10.0F;
   private static final float FAR = 0.5F;
   private static final float CX = Canvas.W * 0.5F;
   private static final float CY = 400.0F;
   private static final int BLUE = 0xFF2F7BFF;
   private static final int GLASS = 0xF51E1E21;
   private final Field search = new Field("", 48);
   private final Field name = new Field("", 24);
   private final Scroll list = new Scroll();
   private double camX;
   private double camZ;
   private float zoom = 2.2F;
   private float want = 2.2F;
   private boolean follow = true;
   private boolean panning;
   private double grabX;
   private double grabZ;
   private float slideX;
   private float slideZ;
   private Spot pin;
   private boolean places;
   private String world = "";

   public MapsApp() {
      super("maps");
      this.search.onEnter(this::find);
   }

   @Override
   public String name() {
      return Tx.t("Maps", "Karten");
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
         "A map of your world that draws itself while you explore. Tap a place or type in coordinates, and a blue line on the ground shows you the way.",
         "Eine Karte deiner Welt, die sich beim Entdecken selbst zeichnet. Tippe auf einen Ort oder gib Koordinaten ein, und eine blaue Linie am Boden zeigt dir den Weg."
      );
   }

   @Override
   public boolean fullscreen() {
      return true;
   }

   // ------------------------------------------------------------ Takt

   @Override
   public void tick() {
      Minecraft mc = Minecraft.getInstance();
      boolean watching = Phone.mode() != Phone.Mode.AWAY && Phone.os.showing(this.id);
      // Wer die Karte nie geoeffnet hat, bezahlt auch nichts dafuer.
      if (watching || Data.flag(Data.section(Data.here, "maps"), "used", false)) {
         Atlas.tick(mc, watching);
         Route.tick(mc);
      }
   }

   @Override
   public void opened() {
      Data.putHere("maps", "used", true);
      Atlas.tick(Minecraft.getInstance(), true);
      this.follow = true;
      this.places = false;
      this.jump();
   }

   private void jump() {
      LocalPlayer p = Minecraft.getInstance().player;
      if (p != null) {
         this.camX = p.getX();
         this.camZ = p.getZ();
      }
   }

   @Override
   public boolean back() {
      if (this.places) {
         this.places = false;
         return true;
      }

      if (this.pin != null) {
         this.pin = null;
         return true;
      }

      return false;
   }

   @Override
   public boolean wheel(float steps) {
      if (this.places) {
         return false;
      }

      this.zoom(steps > 0.0F ? 1.35F : 1.0F / 1.35F);
      return true;
   }

   /** Bild auf und ab: vergroessern und verkleinern, auch waehrend man geht. */
   @Override
   public boolean page(int by, boolean again) {
      if (this.places) {
         return false;
      }

      this.zoom(by < 0 ? 1.6F : 1.0F / 1.6F);
      return true;
   }

   private void zoom(float by) {
      this.want = Math.max(FAR, Math.min(NEAR, this.want * by));
   }

   // ------------------------------------------------------------ Orte

   private static JsonArray saved() {
      JsonElement e = Data.section(Data.here, "maps").get("places");
      return e != null && e.isJsonArray() ? e.getAsJsonArray() : new JsonArray();
   }

   private static List<Spot> spots() {
      List<Spot> out = new ArrayList<>();
      for (JsonElement e : saved()) {
         if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            Spot s = new Spot((int)Data.number(o, "x", 0L), (int)Data.number(o, "z", 0L), Data.text(o, "name", ""), Data.text(o, "world", ""));
            if (s.here()) {
               out.add(s);
            }
         }
      }

      return out;
   }

   private static boolean same(JsonElement e, Spot s) {
      return e.isJsonObject()
         && Data.number(e.getAsJsonObject(), "x", 0L) == s.x
         && Data.number(e.getAsJsonObject(), "z", 0L) == s.z
         && Data.text(e.getAsJsonObject(), "world", "").equals(s.world);
   }

   /** Merkt sich einen Ort oder vergisst ihn. Orte bleiben auf diesem PC, sie gehen nicht auf den Server. */
   private static void keep(Spot s, boolean on) {
      JsonArray out = new JsonArray();
      if (on) {
         JsonObject o = new JsonObject();
         o.addProperty("x", s.x);
         o.addProperty("z", s.z);
         o.addProperty("name", s.name);
         o.addProperty("world", s.world);
         out.add(o);
      }

      for (JsonElement e : saved()) {
         if (!same(e, s) && out.size() < MOST * 4) {
            out.add(e);
         }
      }

      Data.putHere("maps", "places", out);
   }

   private static boolean kept(Spot s) {
      for (JsonElement e : saved()) {
         if (same(e, s)) {
            return true;
         }
      }

      return false;
   }

   private void find() {
      String s = this.search.text().strip();
      Phone.os.ui.focus(null);
      if (s.isEmpty() || this.world.isEmpty()) {
         return;
      }

      for (Spot p : spots()) {
         if (!p.name.isBlank() && p.name.toLowerCase(Locale.ROOT).startsWith(s.toLowerCase(Locale.ROOT))) {
            this.show(p);
            return;
         }
      }

      List<Double> n = new ArrayList<>();
      Matcher m = NUMBER.matcher(s.replace('−', '-'));
      while (m.find()) {
         n.add(Double.parseDouble(m.group()));
      }

      if (n.size() < 2 || n.size() > 3) {
         Phone.os.ui.toast(Tx.t("Type two numbers: X and Z, for example 120 -340", "Gib zwei Zahlen ein: X und Z, zum Beispiel 120 -340"));
         return;
      }

      double x = n.get(0);
      double z = n.get(n.size() - 1);
      if (Math.abs(x) > EDGE || Math.abs(z) > EDGE) {
         Phone.os.ui.toast(Tx.t("That is outside the world", "Das liegt außerhalb der Welt"));
         return;
      }

      this.show(new Spot((int)Math.floor(x), (int)Math.floor(z), "", this.world));
   }

   private void show(Spot s) {
      this.pin = s;
      this.places = false;
      this.follow = false;
      this.camX = s.x + 0.5;
      this.camZ = s.z + 0.5;
      this.slideX = 0.0F;
      this.slideZ = 0.0F;
      this.search.set("");
   }

   // ------------------------------------------------------------ Bild

   @Override
   public void draw(Ui ui) {
      Canvas c = ui.c;
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, 0xFF20242F);
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer p = mc.player;
      if (p == null || mc.level == null) {
         ui.empty(Icon.FLAG, Tx.t("No map", "Keine Karte"), Tx.t("You are not in a world right now.", "Du bist gerade in keiner Welt."), 420.0F);
         return;
      }

      if (!this.world.equals(Atlas.world())) {
         this.world = Atlas.world();
         this.pin = null;
         this.follow = true;
         this.jump();
      }

      float part = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
      double px = p.xo + (p.getX() - p.xo) * part;
      double pz = p.zo + (p.getZ() - p.zo) * part;
      this.zoom += (this.want - this.zoom) * (1.0F - (float)Math.exp(-ui.dt * 14.0F));
      this.move(ui, px, pz);
      this.tiles(c);
      this.way(c, px, pz);
      List<Spot> spots = spots();
      for (Spot s : spots) {
         if (this.pin == null || s.x != this.pin.x || s.z != this.pin.z) {
            this.mark(ui, s);
         }
      }

      this.me(c, px, pz, p.getViewYRot(part), ui.time);
      Spot goal = Route.target();
      if (goal != null && goal.here()) {
         this.needle(c, goal, Look.RED);
      }

      if (this.pin != null && (goal == null || goal.x != this.pin.x || goal.z != this.pin.z)) {
         this.needle(c, this.pin, Look.RED);
      }

      if (Atlas.blind()) {
         c.paragraph(
            Face.TEXT, 14.5F,
            Tx.t("Under a ceiling there is no map from above. Coordinates and the way still work.", "Unter einer Decke gibt es keine Karte von oben. Koordinaten und Weg gehen trotzdem."),
            50.0F, 250.0F, Canvas.W - 100.0F, 20.0F, 0xCCFFFFFF, true
         );
      }

      this.top(ui);
      this.buttons(ui, p);
      if (this.places) {
         this.list(ui, spots, px, pz);
      } else if (this.pin != null) {
         this.place(ui, this.pin, px, pz);
      } else if (goal != null) {
         this.guide(ui, p, goal, p.getViewYRot(part));
      } else {
         this.idle(ui, p);
      }
   }

   private float sx(double x) {
      return CX + (float)((x - this.camX) * this.zoom);
   }

   private float sy(double z) {
      return CY + (float)((z - this.camZ) * this.zoom);
   }

   private void move(Ui ui, double px, double pz) {
      int id = Ui.id("maps-pan");
      boolean down = ui.drag(id, 0.0F, 0.0F, Canvas.W, Canvas.H);
      if (down) {
         if (!this.panning) {
            this.panning = true;
            this.grabX = this.camX;
            this.grabZ = this.camZ;
            this.slideX = 0.0F;
            this.slideZ = 0.0F;
         }

         if (ui.dragging()) {
            this.follow = false;
            this.camX = this.grabX - ui.dragX() / this.zoom;
            this.camZ = this.grabZ - ui.dragY() / this.zoom;
         }
      } else {
         this.panning = false;
         if (ui.dropped(id) && !ui.tappedOn(id)) {
            this.slideX = -ui.dropSpeedX();
            this.slideZ = -ui.dropSpeedY();
         }

         this.camX += this.slideX * ui.dt / this.zoom;
         this.camZ += this.slideZ * ui.dt / this.zoom;
         float brake = (float)Math.exp(-ui.dt * 5.0F);
         this.slideX *= brake;
         this.slideZ *= brake;
      }

      if (ui.tappedOn(id)) {
         if (ui.focus() != null) {
            ui.focus(null);
         } else if (this.places) {
            this.places = false;
         } else {
            double x = this.camX + (ui.pointerX() - CX) / this.zoom;
            double z = this.camZ + (ui.pointerY() - CY) / this.zoom;
            this.pin = new Spot((int)Math.floor(x), (int)Math.floor(z), "", this.world);
            Sounds.play(Sounds.TICK);
         }
      }

      if (this.follow) {
         double k = 1.0 - Math.exp(-ui.dt * 9.0);
         this.camX += (px - this.camX) * k;
         this.camZ += (pz - this.camZ) * k;
      }

      this.camX = Math.max(-EDGE, Math.min(EDGE, this.camX));
      this.camZ = Math.max(-EDGE, Math.min(EDGE, this.camZ));
   }

   private void tiles(Canvas c) {
      float size = Atlas.SIDE * this.zoom;
      int x0 = (int)Math.floor((this.camX - CX / this.zoom) / Atlas.SIDE);
      int x1 = (int)Math.floor((this.camX + (Canvas.W - CX) / this.zoom) / Atlas.SIDE);
      int z0 = (int)Math.floor((this.camZ - CY / this.zoom) / Atlas.SIDE);
      int z1 = (int)Math.floor((this.camZ + (Canvas.H - CY) / this.zoom) / Atlas.SIDE);
      int[] budget = {10};
      for (int z = z0; z <= z1; z++) {
         for (int x = x0; x <= x1; x++) {
            float at = this.sx((double)x * Atlas.SIDE);
            float down = this.sy((double)z * Atlas.SIDE);
            if (!Atlas.blind()) {
               Atlas.Tile t = Atlas.get(x, z);
               Tex tex = t == null ? null : Atlas.texture(t, budget);
               if (tex != null) {
                  c.image(tex, at, down, size, size, 0.0F);
               }
            }

            // Ein feines Raster dort, wo noch nichts entdeckt ist und darueber kaum sichtbar.
            c.rect(at, down, size, 0.5F, 0.0F, 0x14FFFFFF);
            c.rect(at, down, 0.5F, size, 0.0F, 0x14FFFFFF);
         }
      }
   }

   private void way(Canvas c, double px, double pz) {
      Spot goal = Route.target();
      if (goal == null || !goal.here()) {
         return;
      }

      Way w = Route.way();
      double fx = px;
      double fz = pz;
      boolean rest = true;
      if (w != null) {
         int step = Math.max(1, Math.round(5.0F / (this.zoom * (float)Way.STEP)));
         for (int layer = 0; layer < 2; layer++) {
            float ox = this.sx(px);
            float oy = this.sy(pz);
            for (int i = Route.at(); i < w.count; i += step) {
               int k = i + step >= w.count ? w.count - 1 : i;
               float x = this.sx(w.x[k]);
               float y = this.sy(w.z[k]);
               if (on(ox, oy) || on(x, y)) {
                  c.line(ox, oy, x, y, layer == 0 ? 8.5F : 5.5F, layer == 0 ? Look.WHITE : BLUE);
               }

               ox = x;
               oy = y;
            }
         }

         fx = w.x[w.count - 1];
         fz = w.z[w.count - 1];
         rest = !w.whole;
      }

      if (rest) {
         // Was noch nicht geladen ist, steht als gepunktete Luftlinie da.
         float ax = this.sx(fx);
         float ay = this.sy(fz);
         float bx = this.sx(goal.x + 0.5);
         float by = this.sy(goal.z + 0.5);
         float len = (float)Math.hypot(bx - ax, by - ay);
         int n = (int)(len / 12.0F);
         int shown = 0;
         for (int i = 1; i <= n && shown < 160; i++) {
            float t = i / (float)(n + 1);
            float x = ax + (bx - ax) * t;
            float y = ay + (by - ay) * t;
            if (on(x, y)) {
               c.circle(x, y, 3.4F, Look.WHITE);
               c.circle(x, y, 2.4F, BLUE);
               shown++;
            } else if (n > 4000) {
               i += 40;
            }
         }
      }
   }

   private static boolean on(float x, float y) {
      return x > -20.0F && y > -20.0F && x < Canvas.W + 20.0F && y < Canvas.H + 20.0F;
   }

   private void me(Canvas c, double px, double pz, float yaw, float time) {
      float x = this.sx(px);
      float y = this.sy(pz);
      if (!on(x, y)) {
         return;
      }

      c.push();
      c.rotate(yaw + 180.0F, x, y);
      for (int i = 0; i < 9; i++) {
         float a = (float)Math.toRadians(-28.0 + 7.0 * i);
         c.line(x, y, x + (float)Math.sin(a) * 34.0F, y - (float)Math.cos(a) * 34.0F, 5.0F, Look.alpha(BLUE, 0.10F));
      }

      c.pop();
      float pulse = time * 0.55F % 1.0F;
      c.circle(x, y, 10.0F + 17.0F * pulse, Look.alpha(BLUE, 0.28F * (1.0F - pulse)));
      c.shadow(x - 10.0F, y - 8.0F, 20.0F, 20.0F, 10.0F, 6.0F, 0x66000000);
      c.circle(x, y, 10.0F, Look.WHITE);
      c.circle(x, y, 7.2F, BLUE);
   }

   private void needle(Canvas c, Spot s, int color) {
      float x = this.sx(s.x + 0.5);
      float y = this.sy(s.z + 0.5);
      if (!on(x, y - 20.0F) && !on(x, y)) {
         return;
      }

      c.circle(x, y, 4.0F, 0x55000000);
      c.shadow(x - 13.0F, y - 38.0F, 26.0F, 26.0F, 13.0F, 8.0F, 0x66000000);
      for (int i = 0; i <= 8; i++) {
         float t = i / 8.0F;
         c.circle(x, y - 26.0F * t, 1.2F + 13.8F * (float)Math.pow(t, 1.25), color);
      }

      c.circle(x, y - 26.0F, 5.4F, Look.WHITE);
   }

   private void mark(Ui ui, Spot s) {
      float x = this.sx(s.x + 0.5);
      float y = this.sy(s.z + 0.5);
      if (!on(x, y)) {
         return;
      }

      Canvas c = ui.c;
      if (ui.tap(Ui.id("maps-mark-" + s.x + "/" + s.z), x - 18.0F, y - 18.0F, 36.0F, 36.0F)) {
         this.pin = s;
      }

      c.circle(x, y, 12.5F, Look.WHITE);
      c.circle(x, y, 10.5F, 0xFFFFB020);
      c.icon(Icon.STAR, x, y, 13.0F, Look.WHITE);
      if (this.zoom > 0.9F && !s.name.isBlank()) {
         float w = Type.width(Face.BOLD, 12.5F, s.name);
         c.rect(x - w * 0.5F - 7.0F, y + 15.0F, w + 14.0F, 20.0F, 10.0F, 0xB3101319);
         c.centered(Face.BOLD, 12.5F, s.name, x, y + 25.0F, Look.WHITE);
      }
   }

   // ------------------------------------------------------------ Bedienung

   private void top(Ui ui) {
      Canvas c = ui.c;
      c.vertical(0.0F, 0.0F, Canvas.W, 64.0F, 0.0F, 0xB3101319, 0x00101319);
      c.shadow(16.0F, 60.0F, Canvas.W - 32.0F, 48.0F, 14.0F, 14.0F, 0x73000000);
      this.search.hint = Tx.t("Coordinates, e.g. 120 -340", "Koordinaten, z. B. 120 -340");
      ui.field(this.search, Ui.id("maps-search"), 16.0F, 56.0F, Canvas.W - 32.0F, 48.0F, Icon.SEARCH);
      if (!this.search.text().isEmpty() && ui.iconButton(Ui.id("maps-go"), Icon.FORWARD, Canvas.W - 40.0F, 80.0F, 32.0F, Look.WHITE, BLUE)) {
         this.find();
      }
   }

   private void buttons(Ui ui, LocalPlayer p) {
      if (ui.keyboard > 1.0F) {
         return;
      }

      float x = Canvas.W - 38.0F;
      Canvas c = ui.c;
      c.shadow(x - 21.0F, 126.0F, 42.0F, 42.0F, 21.0F, 10.0F, 0x66000000);
      if (ui.iconButton(Ui.id("maps-places"), Icon.BOOKMARK, x, 144.0F, 42.0F, this.places ? BLUE : Look.WHITE, GLASS)) {
         this.places = !this.places;
      }

      c.shadow(x - 21.0F, 180.0F, 42.0F, 86.0F, 21.0F, 10.0F, 0x66000000);
      c.rect(x - 21.0F, 177.0F, 42.0F, 88.0F, 21.0F, GLASS);
      if (ui.iconButton(Ui.id("maps-in"), Icon.PLUS, x, 199.0F, 21.0F, Look.WHITE, 0)) {
         this.zoom(1.7F);
      }

      c.rect(x - 13.0F, 220.7F, 26.0F, 0.75F, 0.0F, 0x33FFFFFF);
      if (ui.iconButton(Ui.id("maps-out"), Icon.MINUS, x, 243.0F, 21.0F, Look.WHITE, 0)) {
         this.zoom(1.0F / 1.7F);
      }

      c.shadow(x - 21.0F, 280.0F, 42.0F, 42.0F, 21.0F, 10.0F, 0x66000000);
      boolean hit = ui.tap(Ui.id("maps-me"), x - 24.0F, 274.0F, 48.0F, 48.0F);
      c.circle(x, 298.0F, 21.0F, GLASS);
      int color = this.follow ? BLUE : Look.WHITE;
      c.ring(x, 298.0F, 7.5F, 2.2F, 0.0F, 1.0F, color);
      c.circle(x, 298.0F, 3.4F, color);
      for (int i = 0; i < 4; i++) {
         float dx = i == 0 ? 1.0F : i == 1 ? -1.0F : 0.0F;
         float dy = i == 2 ? 1.0F : i == 3 ? -1.0F : 0.0F;
         c.line(x + dx * 8.0F, 298.0F + dy * 8.0F, x + dx * 11.5F, 298.0F + dy * 11.5F, 2.2F, color);
      }

      if (hit) {
         this.follow = true;
         this.slideX = 0.0F;
         this.slideZ = 0.0F;
      }
   }

   /** Karte am unteren Rand; liefert ihre Oberkante. */
   private static float sheet(Ui ui, float h) {
      Canvas c = ui.c;
      float y = Canvas.H - h - 24.0F;
      ui.block(Ui.id("maps-sheet"), 12.0F, y, Canvas.W - 24.0F, h);
      c.shadow(12.0F, y + 6.0F, Canvas.W - 24.0F, h, 26.0F, 22.0F, 0x80000000);
      c.rect(12.0F, y, Canvas.W - 24.0F, h, 26.0F, GLASS);
      c.stroke(12.0F, y, Canvas.W - 24.0F, h, 26.0F, 1.0F, 0x1FFFFFFF);
      return y;
   }

   private static String meters(double m) {
      return m < 1000.0 ? Math.round(m) + " m" : String.format(Tx.locale(), m < 10000.0 ? "%.1f km" : "%,.0f km", m / 1000.0);
   }

   /** Gehzeit mit Sprinten, 5,6 Bloecke je Sekunde. */
   private static String walk(double m) {
      long s = Math.max(1L, Math.round(m / 5.6));
      return s < 60L ? s + Tx.t(" sec", " Sek.") : s < 3600L ? Math.round(s / 60.0) + Tx.t(" min", " Min.") : s / 3600L + Tx.t(" h ", " Std. ") + s / 60L % 60L + Tx.t(" min", " Min.");
   }

   private void idle(Ui ui, LocalPlayer p) {
      Canvas c = ui.c;
      if (ui.keyboard > 1.0F) {
         return;
      }

      float y = sheet(ui, 84.0F);
      c.text(13.0F, Tx.t("You are here", "Du bist hier"), 34.0F, y + 31.0F, 0xB3FFFFFF);
      c.bold(18.0F, (int)Math.floor(p.getX()) + " / " + (int)Math.floor(p.getY()) + " / " + (int)Math.floor(p.getZ()), 34.0F, y + 56.0F, Look.WHITE);
      if (ui.button(Ui.id("maps-save-here"), Tx.t("Save", "Merken"), Icon.STAR, Canvas.W - 140.0F, y + 20.0F, 108.0F, 44.0F, Ui.SECONDARY, true)) {
         this.save(new Spot((int)Math.floor(p.getX()), (int)Math.floor(p.getZ()), "", this.world));
      }
   }

   private void save(Spot s) {
      this.name.hint = Tx.t("Name, e.g. Home", "Name, z. B. Zuhause");
      this.name.set("");
      Runnable run = () -> {
         String n = this.name.text().strip();
         Spot k = new Spot(s.x, s.z, n.isEmpty() ? s.place() : n, s.world);
         keep(k, true);
         if (this.pin != null && this.pin.x == s.x && this.pin.z == s.z) {
            this.pin = k;
         }

         Phone.os.ui.toast(Tx.t("Saved", "Gemerkt"));
      };
      this.name.onEnter(() -> {
         run.run();
         Phone.os.back();
      });
      Phone.os.ask(
         Modal.ask(Tx.t("Save this place", "Diesen Ort merken"), s.place())
            .field(this.name)
            .add(Tx.t("Cancel", "Abbrechen"), null)
            .add(Tx.t("Save", "Merken"), run)
      );
   }

   private void place(Ui ui, Spot s, double px, double pz) {
      if (ui.keyboard > 1.0F) {
         return;
      }

      Canvas c = ui.c;
      float y = sheet(ui, 148.0F);
      double m = Math.hypot(s.x + 0.5 - px, s.z + 0.5 - pz);
      boolean on = kept(s);
      c.bold(21.0F, Type.fit(Face.BOLD, 21.0F, s.title(), 240.0F), 32.0F, y + 38.0F, Look.WHITE);
      c.text(14.0F, (s.name.isBlank() || s.name.equals(s.place()) ? "" : s.place() + "  ·  ") + meters(m) + Tx.t(" away", " entfernt"), 32.0F, y + 61.0F, 0xB3FFFFFF);
      if (ui.iconButton(Ui.id("maps-close"), Icon.CLOSE, Canvas.W - 42.0F, y + 32.0F, 32.0F, 0xCCFFFFFF, 0x24FFFFFF)) {
         this.pin = null;
      }

      if (ui.button(Ui.id("maps-route"), Tx.t("Show me the way", "Weg zeigen"), Icon.SEND, 28.0F, y + 82.0F, Canvas.W - 56.0F - 60.0F, 48.0F, Ui.PRIMARY, true)) {
         Route.start(s);
         this.pin = null;
         this.follow = true;
         Sounds.play(Sounds.START);
      }

      if (ui.iconButton(Ui.id("maps-star"), on ? Icon.TRASH : Icon.STAR, Canvas.W - 52.0F, y + 106.0F, 48.0F, on ? Look.RED : Look.WHITE, Look.raised())) {
         if (on) {
            keep(s, false);
            this.pin = new Spot(s.x, s.z, "", s.world);
         } else {
            this.save(s);
         }
      }
   }

   private void guide(Ui ui, LocalPlayer p, Spot goal, float yaw) {
      if (ui.keyboard > 1.0F) {
         return;
      }

      Canvas c = ui.c;
      Route.State state = Route.state();
      float y = sheet(ui, 148.0F);
      float ax = 62.0F;
      float ay = y + 44.0F;
      boolean guiding = state == Route.State.GUIDING;
      c.circle(ax, ay, 29.0F, guiding ? BLUE : 0x24FFFFFF);
      if (state == Route.State.SEARCHING) {
         ui.spinner(ax, ay, 14.0F, Look.WHITE);
      } else if (state != Route.State.ELSEWHERE) {
         float turn = ui.anim(Ui.id("maps-turn"), Math.abs(Route.turn(p, yaw)) < 6.0F ? 0.0F : Route.turn(p, yaw), 14.0F);
         c.push();
         c.rotate(turn, ax, ay);
         c.line(ax, ay + 13.0F, ax, ay - 11.0F, 4.6F, Look.WHITE);
         c.line(ax, ay - 13.0F, ax - 9.5F, ay - 3.5F, 4.6F, Look.WHITE);
         c.line(ax, ay - 13.0F, ax + 9.5F, ay - 3.5F, 4.6F, Look.WHITE);
         c.pop();
      } else {
         c.icon(Icon.GLOBE, ax, ay, 28.0F, Look.WHITE);
      }

      double left = state == Route.State.ELSEWHERE ? 0.0 : Route.left(p);
      String big = switch (state) {
         case ELSEWHERE -> Tx.t("Another world", "Andere Welt");
         case BURIED -> Tx.t("Go up first", "Erst nach oben");
         case SEARCHING -> Tx.t("Finding the way", "Suche den Weg");
         default -> meters(left);
      };
      String small = switch (state) {
         case ELSEWHERE -> Tx.t("Your destination is not in this one.", "Dein Ziel liegt nicht in dieser.");
         case BURIED -> Tx.t("The way starts at the surface.", "Der Weg beginnt an der Oberfläche.");
         case STUCK -> Tx.t("No footpath. Follow the arrow.", "Kein Fußweg. Folge dem Pfeil.");
         case SEARCHING -> goal.title();
         default -> walk(left) + "  ·  " + goal.title();
      };
      c.bold(23.0F, big, 106.0F, y + 42.0F, Look.WHITE);
      c.text(14.0F, Type.fit(Face.TEXT, 14.0F, small, 246.0F), 106.0F, y + 64.0F, 0xB3FFFFFF);
      if (ui.button(Ui.id("maps-end"), Tx.t("End", "Beenden"), null, 28.0F, y + 88.0F, 112.0F, 44.0F, Ui.DANGER, true)) {
         Route.stop();
      }

      if (Phone.mode() == Phone.Mode.OPEN) {
         if (ui.button(Ui.id("maps-walk"), Tx.t("Start walking", "Losgehen"), Icon.FORWARD, 150.0F, y + 88.0F, Canvas.W - 178.0F, 44.0F, Ui.SECONDARY, true)) {
            this.follow = true;
            Phone.hold();
         }
      } else {
         c.text(13.0F, Phone.keyName(true) + Tx.t(": put away", ": weglegen"), 154.0F, y + 115.0F, 0xB3FFFFFF);
      }
   }

   private void list(Ui ui, List<Spot> spots, double px, double pz) {
      Canvas c = ui.c;
      float h = Math.min(400.0F, 88.0F + Math.max(1, spots.size()) * 62.0F);
      float y = sheet(ui, h);
      c.bold(19.0F, Tx.t("Saved places", "Gemerkte Orte"), 32.0F, y + 38.0F, Look.WHITE);
      if (ui.iconButton(Ui.id("maps-list-close"), Icon.CLOSE, Canvas.W - 42.0F, y + 32.0F, 32.0F, 0xCCFFFFFF, 0x24FFFFFF)) {
         this.places = false;
      }

      if (spots.isEmpty()) {
         c.paragraph(Face.TEXT, 14.0F, Tx.t("Nothing saved in this world yet. Tap the map, then the star.", "In dieser Welt noch nichts gemerkt. Tippe auf die Karte, dann auf den Stern."), 32.0F, y + 78.0F, Canvas.W - 64.0F, 20.0F, 0xB3FFFFFF, false);
         return;
      }

      ui.beginScroll(this.list, 12.0F, y + 58.0F, Canvas.W - 24.0F, h - 70.0F, spots.size() * 62.0F + 8.0F);
      float at = 0.0F;
      for (Spot s : spots) {
         int id = Ui.id("maps-row-" + s.x + "/" + s.z);
         boolean hit = ui.tap(id, 20.0F, at, Canvas.W - 40.0F, 60.0F);
         c.rect(20.0F, at, Canvas.W - 40.0F, 58.0F, 16.0F, Look.alpha(0xFFFFFFFF, 0.05F + 0.08F * ui.press(id)));
         c.circle(48.0F, at + 29.0F, 16.0F, 0xFFFFB020);
         c.icon(Icon.STAR, 48.0F, at + 29.0F, 17.0F, Look.WHITE);
         c.bold(16.0F, Type.fit(Face.BOLD, 16.0F, s.title(), 190.0F), 76.0F, at + 26.0F, Look.WHITE);
         c.text(13.0F, s.place(), 76.0F, at + 45.0F, 0xB3FFFFFF);
         c.right(Face.TEXT, 13.5F, meters(Math.hypot(s.x + 0.5 - px, s.z + 0.5 - pz)), Canvas.W - 34.0F, at + 34.0F, 0xB3FFFFFF);
         if (hit) {
            this.show(s);
         }

         at += 62.0F;
      }

      ui.endScroll();
   }
}
