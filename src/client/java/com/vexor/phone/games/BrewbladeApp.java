package com.vexor.phone.games;

import com.vexor.phone.Phone;
import com.vexor.phone.audio.Music;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Mesh;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * BLOCK SLICER: Aus der Esse fliegen Bloecke. Oben steht, was der Auftrag gerade braucht. Wer die richtigen in einem Zug schneidet,
 * sammelt Punkte; TNT nicht beruehren.
 */
public final class BrewbladeApp extends Arcade {
   private static final int KINDS = 8;
   private static final int FLASK = 24;
   /** Farbe im Inneren. */
   private static final int[] JUICE = {0xFFE0473E, 0xFFF0A94A, 0xFFE0BE5A, 0xFFC9A46A, 0xFFEADFCB, 0xFFA9D8FF, 0xFFF0982A, 0xFFB98CF0};
   private static final int[] SIDE = {
      Blocks.of("melon_side"), Blocks.of("pumpkin_side"), Blocks.of("hay_block_side"), Blocks.of("oak_log"), Blocks.of("red_mushroom_block"), Blocks.of("blue_ice"), Blocks.of("honeycomb_block"), Blocks.of("amethyst_block")
   };
   private static final int[] TOP = {
      Blocks.of("melon_top"), Blocks.of("pumpkin_top"), Blocks.of("hay_block_top"), Blocks.of("oak_log_top"), SIDE[4], SIDE[5], SIDE[6], SIDE[7]
   };
   private static final int TNT = Blocks.of("tnt_side");
   private static final int TNT_TOP = Blocks.of("tnt_top");
   private static final int WALL = Blocks.of("deepslate_tiles");
   private static final int PILLAR = Blocks.of("polished_blackstone_bricks");
   private static final int LAMP = Blocks.of("shroomlight");
   private static final int MELT = Blocks.of("lava_still");
   /** Halbe Kante eines Blocks. */
   private static final float HALF = 0.78F;
   private static final World FORGE = World.mood(0, 0, 0xFF08070A, 1.02F, 0.94F, 0.88F, 0.40F, 0.38F, 0.44F);

   private static final class Item {
      int kind;
      float x;
      float y;
      float vx;
      float vy;
      float angle;
      float spin;
      /** 0 ganz, 1 obere Haelfte, 2 untere Haelfte. */
      int part;
      float size = 1.0F;
      /** Zeit seit dem Schnitt. */
      float age;
      boolean gone;
   }

   private record Drop(float x, float y, float vx, float vy, float born, float life, float size, int color) {
   }

   /** Kurzer heller Strich quer durch den Block. */
   private record Flash(float x, float y, float angle, float born) {
   }

   private record Dot(float x, float y, float at) {
   }

   private final Random random = new Random();
   private final List<Item> items = new ArrayList<>();
   private final List<Item> coming = new ArrayList<>();
   private final List<Drop> drops = new ArrayList<>();
   private final List<Flash> cuts = new ArrayList<>();
   private final Front stage = new Front("block-slicer", Canvas.W, Canvas.H);
   private final List<Dot> blade = new ArrayList<>();
   private final int[] need = new int[3];
   private final int[] have = new int[3];
   private final int[] want = new int[3];
   private float clock;
   private float nextWave;
   private int waves;
   private int hearts;
   private int points;
   private int brews;
   private int gathered;
   private int inStroke;
   private float strokeAt;
   private float bump;
   private float shake;
   private float hurt;
   private float mercy;
   private float filled;
   private float slow;

   public BrewbladeApp() {
      super("brewblade", Music.BREW, 0xFFFF8A4A);
   }

   @Override
   public String name() {
      return "Block Slicer";
   }

   @Override
   public String category() {
      return Tx.t("Game · Reaction", "Spiel · Reaktion");
   }

   @Override
   public String about() {
      return Tx.t(
         "Blocks shoot out of the forge. Slice what the order asks for with one clean sweep and finish order after order. Several blocks in one stroke count extra. Keep your blade away from the TNT.",
         "Aus der Esse schießen Blöcke. Schneide mit einem sauberen Zug, was der Auftrag verlangt, und erledige Auftrag um Auftrag. Mehrere Blöcke in einem Zug zählen extra. Lass die Klinge weg vom TNT."
      );
   }

   @Override
   String logo() {
      return "BLOCK SLICER";
   }

   @Override
   String hint() {
      return Tx.t("Hold the mouse button and slice what the order asks for. Never the TNT.", "Halt die Maustaste und schneide, was im Auftrag steht. Nie das TNT.");
   }

   @Override
   String unit() {
      return Tx.t("POINTS", "PUNKTE");
   }

   @Override
   String detail() {
      return this.brews == 1 ? Tx.t("1 order completed", "1 Auftrag erledigt") : Tx.t(this.brews + " orders completed", this.brews + " Aufträge erledigt");
   }

   @Override
   long score() {
      return this.points;
   }

   @Override
   long gathered() {
      return this.gathered;
   }

   @Override
   boolean over() {
      return this.hearts <= 0;
   }

   // ------------------------------------------------------------ Regeln

   @Override
   void reset() {
      this.items.clear();
      this.coming.clear();
      this.drops.clear();
      this.cuts.clear();
      this.stage.clearSparks();
      this.slow = 0.0F;
      this.blade.clear();
      this.clock = 0.0F;
      this.nextWave = 0.7F;
      this.waves = 0;
      this.hearts = 3;
      this.points = 0;
      this.brews = 0;
      this.gathered = 0;
      this.inStroke = 0;
      this.hurt = 0.0F;
      this.mercy = 0.0F;
      this.recipe();
   }

   private void recipe() {
      int a = this.random.nextInt(KINDS);
      int b = (a + 1 + this.random.nextInt(KINDS - 1)) % KINDS;
      int d = a;
      while (d == a || d == b) {
         d = this.random.nextInt(KINDS);
      }

      this.need[0] = a;
      this.need[1] = b;
      this.need[2] = d;
      for (int i = 0; i < 3; i++) {
         this.have[i] = 0;
         this.want[i] = 1 + this.random.nextInt(2 + Math.min(2, this.brews / 3));
      }
   }

   private int slot(int kind) {
      for (int i = 0; i < 3; i++) {
         if (this.need[i] == kind && this.have[i] < this.want[i]) {
            return i;
         }
      }

      return -1;
   }

   private void wave() {
      this.waves++;
      float hard = Math.min(1.0F, this.waves / 40.0F);
      int n = 2 + this.random.nextInt(2) + (int)(hard * 2.4F);
      for (int i = 0; i < n; i++) {
         Item t = new Item();
         // Jede Welle bringt mindestens eine Zutat, die noch fehlt.
         int open = this.random.nextInt(3);
         t.kind = i == 0 || this.random.nextFloat() < 0.45F ? this.need[open] : this.random.nextInt(KINDS);
         if (i > 0 && this.waves > 2 && this.random.nextFloat() < 0.12F + 0.2F * hard) {
            t.kind = FLASK;
         }

         t.x = 195.0F + (this.random.nextFloat() - 0.5F) * 70.0F;
         t.y = 850.0F + i * (16.0F + 34.0F * (1.0F - hard));
         float to = 60.0F + this.random.nextFloat() * 270.0F;
         float up = 1130.0F + this.random.nextFloat() * 210.0F;
         t.vy = -up;
         t.vx = (to - t.x) / (up / 900.0F);
         t.spin = (this.random.nextFloat() - 0.5F) * 300.0F;
         t.angle = this.random.nextFloat() * 360.0F;
         this.items.add(t);
      }

      Sounds.effect(Sounds.FLAP, 0.5F, 0.7F);
      this.shake = 1.0F;
      this.nextWave = 2.15F - 0.85F * hard + this.random.nextFloat() * 0.4F;
   }

   @Override
   void step(float real) {
      this.slow = Math.max(0.0F, this.slow - real);
      float dt = this.slow > 0.0F ? real * 0.35F : real;
      this.clock += dt;
      if (this.over()) {
         this.move(dt);
         return;
      }

      this.mercy -= dt;
      this.nextWave -= dt;
      if (this.nextWave <= 0.0F) {
         this.wave();
      }

      this.move(dt);
   }

   private void move(float dt) {
      for (Item t : this.items) {
         t.age += dt;
         t.vy += 900.0F * dt;
         t.x += t.vx * dt;
         t.y += t.vy * dt;
         t.angle += t.spin * dt;
         if (t.part == 0 && t.kind != FLASK && (t.x < 26.0F && t.vx < 0.0F || t.x > 364.0F && t.vx > 0.0F)) {
            t.vx = -t.vx * 0.7F;
         }

         if (t.y > 900.0F && t.vy > 0.0F) {
            t.gone = true;
            if (t.part == 0 && t.kind != FLASK && !this.over() && this.slot(t.kind) >= 0) {
               // Eine gebrauchte Zutat ist verloren
               this.lose();
            }
         }
      }

      this.items.removeIf(t -> t.gone);
   }

   /** Faellt eine ganze Handvoll daneben, kostet das zusammen ein Herz, nicht jedes Stueck eines. */
   private void lose() {
      if (this.mercy > 0.0F) {
         return;
      }

      this.mercy = 1.6F;
      this.hearts--;
      this.hurt = 1.0F;
      Sounds.effect(Sounds.THUD, 0.7F, 0.9F);
      this.flash(0xFFFF3B4E, 0.35F);
      Phone.rumble(0.5F);
   }

   private void stroke(float x0, float y0, float x1, float y1) {
      float dx = x1 - x0;
      float dy = y1 - y0;
      float len = (float)Math.hypot(dx, dy);
      if (len < 3.0F) {
         return;
      }

      List<Item> parts = new ArrayList<>();
      for (Item t : this.items) {
         if (t.part != 0 || t.gone || t.y > 846.0F) {
            continue;
         }

         float k = Math.max(0.0F, Math.min(1.0F, ((t.x - x0) * dx + (t.y - y0) * dy) / (len * len)));
         if (Math.hypot(t.x - x0 - dx * k, t.y - y0 - dy * k) < (t.kind == FLASK ? 25.0F : 35.0F)) {
            this.hit(t, (float)Math.toDegrees(Math.atan2(dy, dx)), dx / len, dy / len, parts);
            if (this.over()) {
               break;
            }
         }
      }

      this.items.addAll(parts);
   }

   private void hit(Item t, float angle, float dx, float dy, List<Item> parts) {
      t.gone = true;
      if (t.kind == FLASK) {
         Sounds.effect(Sounds.CRASH, 0.8F, 1.25F);
         Sounds.effect(Sounds.GLASS, 0.6F, 0.9F);
         this.flash(0xFFFFE9C0, 0.95F);
         this.shake = 2.0F;
         this.stage.burst(this.stage.x(t.x), this.stage.y(t.y), 0.5F, 70, 11.0F, 0.9F, 0.16F, 9.0F, 0xFFFFC24A, 0xFFFF6A1E);
         this.hearts--;
         this.hurt = 1.0F;
         for (int i = 0; i < 3; i++) {
            this.have[i] = 0;
         }

         Phone.rumble(1.0F);
         if (this.hearts > 0) {
            this.cheer(Tx.t("ORDER LOST", "AUFTRAG VERLOREN"), 0xFFFF5A3C);
         }

         return;
      }

      Sounds.effect(Sounds.SQUISH, 0.5F, 0.85F + this.random.nextFloat() * 0.35F);
      for (int i = 1; i <= 2; i++) {
         float side = i == 1 ? 1.0F : -1.0F;
         Item h = new Item();
         h.kind = t.kind;
         h.part = i;
         h.x = t.x + dy * side * 7.0F;
         h.y = t.y - dx * side * 7.0F;
         h.vx = t.vx * 0.6F + dy * side * 130.0F;
         h.vy = Math.min(t.vy, 0.0F) * 0.5F - dx * side * 130.0F - 60.0F;
         h.angle = angle;
         h.spin = side * (90.0F + this.random.nextFloat() * 160.0F);
         parts.add(h);
      }

      this.splash(t.x, t.y, JUICE[t.kind], 9, 260.0F);
      this.stage.burst(this.stage.x(t.x), this.stage.y(t.y), 0.4F, 20, 6.5F, 0.8F, 0.11F, 14.0F, JUICE[t.kind], Canvas.mix(JUICE[t.kind], 0xFFFFFFFF, 0.35F));
      this.cuts.add(new Flash(t.x, t.y, angle, this.clock));
      if (this.clock - this.strokeAt > 0.35F) {
         this.inStroke = 0;
      }

      this.strokeAt = this.clock;
      this.inStroke++;
      this.bump = 1.0F;
      int slot = this.slot(t.kind);
      this.points += (slot >= 0 ? 3 : 1) * Math.min(5, this.inStroke);
      if (this.inStroke >= 3) {
         this.cheer(Tx.t(this.inStroke + " IN ONE STROKE", this.inStroke + " IN EINEM ZUG"), 0xFFFF8A4A);
         this.slow = 0.30F;
         Sounds.effect(Sounds.POINT, 0.5F, (float)Math.pow(2.0, Math.min(12, this.inStroke) / 12.0));
         this.gathered++;
      }

      if (slot >= 0) {
         this.have[slot]++;
         if (this.have[0] >= this.want[0] && this.have[1] >= this.want[1] && this.have[2] >= this.want[2]) {
            this.brews++;
            this.points += 10 + this.brews * 2;
            this.gathered += 3;
            this.filled = 1.0F;
            this.cheer(Tx.t("ORDER COMPLETE", "AUFTRAG ERLEDIGT"), 0xFFFFD66B);
            Sounds.effect(Sounds.POWER, 0.7F, 1.0F);
            if (this.brews % 4 == 0 && this.hearts < 3) {
               this.hearts++;
            }

            this.recipe();
         }
      }
   }

   private void splash(float x, float y, int color, int n, float speed) {
      for (int i = 0; i < n; i++) {
         double a = this.random.nextDouble() * Math.PI * 2.0;
         float f = speed * (0.25F + this.random.nextFloat());
         this.drops.add(new Drop(x, y, (float)Math.cos(a) * f, (float)Math.sin(a) * f - 60.0F, this.clock, 0.4F + this.random.nextFloat() * 0.4F, 3.0F + this.random.nextFloat() * 7.0F, color));
      }
   }

   // ------------------------------------------------------------ Bild

   private void finger(Ui ui) {
      int id = Ui.id("brewblade-finger");
      boolean down = ui.drag(id, 0.0F, 100.0F, Canvas.W, 710.0F);
      float now = ui.time;
      this.blade.removeIf(d -> now - d.at > 0.16F || now < d.at);
      if (!down || !this.playing()) {
         return;
      }

      float x = ui.pointerX();
      float y = ui.pointerY();
      if (!this.blade.isEmpty()) {
         Dot last = this.blade.get(this.blade.size() - 1);
         float way = (float)Math.hypot(x - last.x, y - last.y);
         if (way > 70.0F && this.blade.size() < 4) {
            Sounds.effect(Sounds.CUT, 0.4F, 0.9F + this.random.nextFloat() * 0.3F);
         }

         this.stroke(last.x, last.y, x, y);
      }

      this.blade.add(new Dot(x, y, now));
   }

   @Override
   void scene(Ui ui, float dt) {
      Canvas c = ui.c;
      if (this.page == Page.HOME) {
         this.clock += dt;
      }

      this.bump = Math.max(0.0F, this.bump - ui.dt * 5.0F);
      this.shake = Math.max(0.0F, this.shake - ui.dt * 2.6F);
      this.hurt = Math.max(0.0F, this.hurt - ui.dt * 1.6F);
      this.filled = Math.max(0.0F, this.filled - ui.dt * 0.9F);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, FORGE.low);
      if (Blocks.texture() == null) {
         ui.spinner(195.0F, 420.0F, 16.0F, Look.WHITE);
         return;
      }

      Front s = this.stage;
      float jolt = this.shake * this.shake * 0.10F;
      s.look(38.0F, 0.9F * (float)Math.sin(ui.time * 0.23F) + jolt * (float)Math.sin(ui.time * 71.0F), 1.0F + jolt * (float)Math.cos(ui.time * 63.0F));
      this.forge(s, ui.time);
      if (this.page == Page.HOME) {
         for (int i = 0; i < KINDS; i++) {
            float a = this.clock * 0.4F + i * (float)Math.PI * 2.0F / KINDS;
            this.cube(s, i, 195.0F + (float)Math.cos(a) * 112.0F, 440.0F + (float)Math.sin(a) * 112.0F, 0.9F, this.clock * 40.0F + i * 40.0F, false);
         }
      }

      for (Item t : this.items) {
         if (t.part == 0) {
            this.cube(s, t.kind, t.x, t.y, 1.0F, t.angle, t.kind != FLASK && this.slot(t.kind) >= 0);
         } else {
            this.half(s, t);
         }
      }

      s.sparks(ui.dt * (this.slow > 0.0F ? 0.35F : 1.0F), 0.0F, 0.0F);
      c.layer(s.end(FORGE, 4.0F, 34.0F), 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, -1);
      this.drops.removeIf(d -> this.clock - d.born > d.life);
      for (Drop d : this.drops) {
         float t = this.clock - d.born;
         float k = 1.0F - t / d.life;
         c.circle(d.x + d.vx * t, d.y + d.vy * t + 450.0F * t * t, d.size * k, d.color);
      }

      this.cuts.removeIf(f -> this.clock - f.born > 0.22F || f.born > this.clock);
      for (Flash f : this.cuts) {
         float k = 1.0F - (this.clock - f.born) / 0.22F;
         float dx = (float)Math.cos(Math.toRadians(f.angle)) * (70.0F + 60.0F * (1.0F - k));
         float dy = (float)Math.sin(Math.toRadians(f.angle)) * (70.0F + 60.0F * (1.0F - k));
         c.line(f.x - dx, f.y - dy, f.x + dx, f.y + dy, 9.0F * k, Look.alpha(0xFFBFE0FF, 0.35F * k));
         c.line(f.x - dx, f.y - dy, f.x + dx, f.y + dy, 3.0F * k, Look.alpha(Look.WHITE, k));
      }

      c.vertical(0.0F, 640.0F, Canvas.W, 204.0F, 0.0F, 0x00FF6A1A, Look.alpha(0xFFFF6A1A, 0.20F + 0.12F * Math.min(1.0F, this.shake) + 0.2F * this.filled));
      this.finger(ui);
      for (int i = 1; i < this.blade.size(); i++) {
         Dot a = this.blade.get(i - 1);
         Dot b = this.blade.get(i);
         float k = i / (float)this.blade.size();
         c.line(a.x, a.y, b.x, b.y, 14.0F * k, Look.alpha(0xFF9CC8F0, 0.30F * k));
         c.line(a.x, a.y, b.x, b.y, 5.5F * k, Look.alpha(Look.WHITE, k));
      }
   }

   @Override
   void hud(Ui ui) {
      Canvas c = ui.c;
      c.vertical(0.0F, 0.0F, Canvas.W, 210.0F, 0.0F, 0x8005030F, 0x0005030F);
      points(c, Tx.number(this.points), this.bump);
      for (int i = 0; i < 3; i++) {
         c.icon(i < this.hearts ? Icon.HEART : Icon.HEART_LINE, 372.0F - i * 25.0F, 78.0F, 22.0F + (i == this.hearts ? this.hurt * 8.0F : 0.0F), i < this.hearts ? 0xFFFF5D7A : 0x66FFFFFF);
      }

      // Auftrag
      c.rect(66.0F, 118.0F, 258.0F, 54.0F, 18.0F, 0xB30E1014);
      c.stroke(66.0F, 118.0F, 258.0F, 54.0F, 18.0F, 1.0F, 0x26FFFFFF);
      Tex tex = Blocks.texture();
      for (int i = 0; i < 3; i++) {
         float x = 78.0F + i * 82.0F;
         boolean full = this.have[i] >= this.want[i];
         if (tex != null) {
            block(c, tex, SIDE[this.need[i]], x + 5.0F, 130.0F, 30.0F, 7.0F, full ? 0x59FFFFFF : -1);
         }

         if (full) {
            c.icon(Icon.CHECK, x + 57.0F, 145.0F, 21.0F, 0xFF5BD37A);
         } else {
            String s = this.have[i] + "/" + this.want[i];
            c.bold(16.0F, s, x + 57.0F - Type.width(Face.BOLD, 16.0F, s) * 0.5F, 150.8F, Look.WHITE);
         }
      }
   }

   // ------------------------------------------------------------ Werkstatt und Bloecke

   private void forge(Front s, float time) {
      float back = -5.5F;
      s.sheet(-9.6F, 16.0F, back, 1.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, 19.2F, 32.0F, 0.0F, 0.0F, 1.0F, 1.6F, WALL, 0xFF8C8890);
      for (int side = -1; side <= 1; side += 2) {
         float x = side * 6.3F;
         s.box(x - 0.8F, -16.0F, -2.6F, x + 0.8F, 16.0F, back, PILLAR, PILLAR, 0xFFA8A4AC, 1.0F);
         for (int i = 0; i < 2; i++) {
            float y = 4.6F - i * 8.6F;
            float lx = side * 4.6F;
            float glow = 0.92F + 0.08F * (float)Math.sin(time * 8.0F + i * 3.0F + side);
            s.plain(lx - 0.03F, y + 0.35F, back + 0.75F, lx + 0.03F, y + 1.5F, back + 0.69F, 0xFF1C1D22);
            s.plain(lx - 0.42F, y + 1.48F, back + 1.1F, lx + 0.42F, y + 1.6F, back, 0xFF1C1D22);
            s.box(lx - 0.35F, y - 0.35F, back + 1.07F, lx + 0.35F, y + 0.35F, back + 0.37F, LAMP, LAMP, -1, 1.0F);
            s.halo(lx, y, back + 1.2F, 4.6F, Look.alpha(0xFFFF9440, 0.36F * glow));
            s.halo(lx, y, back + 1.2F, 1.4F, Look.alpha(0xFFFFE0A8, 0.80F * glow));
         }
      }

      // Die Esse: Glut hinter einem Rand aus Stein
      float y = s.y(800.0F);
      float heave = 0.10F * (float)Math.sin(time * 2.1F) + Math.min(1.0F, this.shake) * 0.35F;
      s.sheet(-6.4F, y + heave, -4.4F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 12.8F, 5.4F, 0.0F, 1.0F, 0.0F, 0.9F, MELT, -1);
      for (int i = -1; i <= 1; i++) {
         s.halo(i * 3.4F, y + 0.5F, -1.6F, 4.2F + Math.min(1.0F, this.shake) * 1.6F, 0x66FF7A22);
         s.halo(i * 4.0F, y - 0.4F, back + 0.4F, 7.0F, 0x4DFF6A1A);
      }

      s.box(-7.0F, y - 4.0F, 1.9F, 7.0F, y - 0.15F, 1.1F, PILLAR, PILLAR, 0xFF9A969E, 1.0F);
      if (this.random.nextFloat() < 0.25F) {
         s.spark((this.random.nextFloat() - 0.5F) * 9.0F, y, -1.0F, (this.random.nextFloat() - 0.5F) * 1.2F, 2.0F + this.random.nextFloat() * 3.0F, 0.0F, 1.6F, 0.045F, 0.6F, 0xFFFFB04A);
      }
   }

   private void cube(Front s, int kind, float px, float py, float size, float angle, boolean wanted) {
      Mesh m = s.solid;
      float x = s.x(px);
      float y = s.y(py);
      boolean bomb = kind == FLASK;
      m.push();
      m.pose.translate(x, y, 0.0F).rotateZ((float)Math.toRadians(-angle)).rotateX((float)Math.toRadians(angle * 0.63F) + 0.5F).rotateY((float)Math.toRadians(angle * 0.81F) + 0.7F).scale(size);
      float h = bomb ? HALF * 0.86F : HALF;
      s.brick(h, h, h, h * 2.0F, bomb ? TNT : SIDE[kind], bomb ? TNT : SIDE[kind], bomb ? TNT_TOP : TOP[kind], -1);
      if (bomb) {
         m.box(-0.06F, h, -0.06F, 0.06F, h + 0.34F, 0.06F, 0xFF3B332B, Mesh.COLOR, 0.0F);
      }

      m.pop();
      if (bomb) {
         float flicker = 0.7F + 0.3F * (float)Math.sin(this.clock * 31.0F);
         s.halo(x, y, 1.0F, 2.1F, Look.alpha(0xFFFF4A22, 0.45F * flicker));
         s.spark(x, y + 0.2F, 0.9F, (this.random.nextFloat() - 0.5F) * 3.0F, 1.0F + this.random.nextFloat() * 2.5F, 0.0F, 0.35F, 0.05F, 5.0F, 0xFFFFD36A);
      } else if (wanted) {
         s.halo(x, y, -1.2F, 2.1F, Look.alpha(0xFFFFE2B0, 0.42F));
      }
   }

   /** Ein halber Block; die Schnittflaeche dreht sich nach vorn. */
   private void half(Front s, Item t) {
      Mesh m = s.solid;
      float up = t.part == 1 ? 1.0F : -1.0F;
      m.push();
      m.pose.translate(s.x(t.x), s.y(t.y), 0.0F).rotateZ((float)Math.toRadians(-t.angle)).rotateX(-up * (0.30F + Math.min(1.15F, t.age * 2.6F))).rotateY(0.25F * up + t.age * 0.8F);
      m.push();
      m.pose.translate(0.0F, up * HALF * 0.5F, 0.0F);
      s.brick(HALF, HALF * 0.5F, HALF, HALF * 2.0F, SIDE[t.kind], SIDE[t.kind], TOP[t.kind], -1);
      m.pop();
      int inner = JUICE[t.kind];
      int rim = Canvas.mix(inner, 0xFFFFFFFF, 0.55F);
      this.slice(m, -up * 0.006F, HALF, rim, up);
      this.slice(m, -up * 0.012F, HALF * 0.86F, inner, up);
      if (t.kind == 0) {
         for (int i = 0; i < 9; i++) {
            float a = i * 2.4F;
            float r = HALF * (0.28F + i % 3 * 0.20F);
            float sx = (float)Math.cos(a) * r;
            float sz = (float)Math.sin(a) * r;
            float y = -up * 0.02F;
            m.face(0.0F, -up, 0.0F, 0xFF241210, Mesh.COLOR, 0.0F);
            m.corner(sx - 0.05F, y, sz - 0.07F);
            m.corner(sx - 0.05F, y, sz + 0.07F);
            m.corner(sx + 0.05F, y, sz + 0.07F);
            m.corner(sx + 0.05F, y, sz - 0.07F);
         }
      } else {
         this.slice(m, -up * 0.018F, HALF * 0.58F, Canvas.mix(inner, 0xFF2A1808, 0.14F), up);
         this.slice(m, -up * 0.024F, HALF * 0.46F, inner, up);
      }

      m.pop();
   }

   private void slice(Mesh m, float y, float r, int color, float up) {
      m.face(0.0F, -up, 0.0F, color, Mesh.COLOR, 0.34F);
      m.corner(-r, y, -r);
      m.corner(-r, y, r);
      m.corner(r, y, r);
      m.corner(r, y, -r);
   }
}
