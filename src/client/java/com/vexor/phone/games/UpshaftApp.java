package com.vexor.phone.games;

import com.vexor.phone.Phone;
import com.vexor.phone.audio.Music;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * UPSHAFT: Der eigene Skin springt aus einem tiefen Schacht nach oben, von der Tiefe bis zu den Sternen. Unten steigt Lava. Man darf
 * zurueckfallen, solange noch ein Vorsprung ueber der Lava liegt, und einmal je Sprung stoesst man sich an der Wand ab.
 */
public final class UpshaftApp extends Arcade {
   private static final float WALL = 26.0F;
   private static final float SIZE = 26.0F;
   private static final float TALL = 58.0F;
   private static final float GRAVITY = 1500.0F;
   private static final float LEAP = 735.0F;
   private static final int METER = 24;
   private static final int LAVA = Blocks.of("lava_still");
   private static final int SLIME = Blocks.of("slime_block");
   private static final int SAND = Blocks.of("sand");
   private static final int PLANKS = Blocks.of("spruce_planks");
   private static final int DRIP = Blocks.of("dripstone_block");
   private static final int LANTERN = Blocks.of("shroomlight");
   /** Wie tief der Schacht nach hinten geht. */
   private static final float DEEP = 7.2F;
   private static final World[] LIGHT = {
      World.mood(0, 0, 0xFF0C0A12, 0.72F, 0.66F, 0.74F, 0.34F, 0.32F, 0.42F),
      World.mood(0, 0, 0xFF10131A, 0.80F, 0.76F, 0.74F, 0.38F, 0.38F, 0.44F),
      World.mood(0, 0, 0xFF0E1813, 0.78F, 0.86F, 0.70F, 0.36F, 0.44F, 0.40F),
      World.mood(0, 0, 0xFF8FC0DC, 1.10F, 1.04F, 0.92F, 0.54F, 0.58F, 0.62F),
      World.mood(0, 0, 0xFFC7E0F4, 1.12F, 1.08F, 1.02F, 0.60F, 0.63F, 0.70F),
      World.mood(0, 0, 0xFF1A1240, 0.86F, 0.80F, 1.02F, 0.42F, 0.38F, 0.60F),
   };

   private record Zone(int from, String en, String de, int wall, int ledge, int top, int bottom) {
   }

   private static final Zone[] ZONES = {
      new Zone(0, "The deep", "Die Tiefe", Blocks.of("deepslate"), Blocks.of("cobbled_deepslate"), 0xFF2A2440, 0xFF120D1C),
      new Zone(120, "Old mine", "Alte Mine", Blocks.of("stone"), Blocks.of("cobblestone"), 0xFF3B4658, 0xFF1D2230),
      new Zone(260, "Root cave", "Wurzelhöhle", Blocks.of("rooted_dirt"), Blocks.of("moss_block"), 0xFF2F5B45, 0xFF182B26),
      new Zone(420, "Treetops", "Baumkronen", Blocks.of("oak_log"), Blocks.of("oak_planks"), 0xFF7CC6F2, 0xFF3F8F6C),
      new Zone(600, "Above the clouds", "Über den Wolken", Blocks.of("white_wool"), Blocks.of("quartz_block_side"), 0xFF6FB4FF, 0xFFC7E6FF),
      new Zone(820, "Among the stars", "Zwischen den Sternen", Blocks.of("end_stone"), Blocks.of("purpur_block"), 0xFF120C33, 0xFF43267A),
   };

   private enum Kind {
      FIRM, MOVING, SANDY, SLIMY
   }

   private static final class Ledge {
      Kind kind = Kind.FIRM;
      float x;
      float y;
      int blocks;
      float home;
      float phase;
      float gone = -1.0F;
      float dip;
      boolean shard;
      /** Tropfstein an einem Ende, 0 = keiner. */
      int spike;

      float width() {
         return this.blocks * SIZE;
      }
   }

   private record Bit(float x, float y, float vx, float vy, float born, float life, float size, int color) {
   }

   private final Random random = new Random();
   private final List<Ledge> ledges = new ArrayList<>();
   private final List<Bit> bits = new ArrayList<>();
   private float x;
   private float y;
   private float vx;
   private float vy;
   private float camera;
   private float lava;
   private float highest;
   private float made;
   private float clock;
   private float aim;
   private float lastPointer;
   private float dizzy;
   private float squash;
   private float push;
   private boolean kicked;
   private boolean left;
   private boolean right;
   private boolean byKeys;
   private boolean dead;
   private int gathered;
   private int zone;
   private float grow;
   private final Front stage = new Front("upshaft", Canvas.W, Canvas.H);
   private float eyeX;

   public UpshaftApp() {
      super("upshaft", Music.UPSHAFT, 0xFFFF8A3D);
   }

   @Override
   public String name() {
      return "Upshaft";
   }

   @Override
   public String category() {
      return Tx.t("Game · Skill", "Spiel · Geschick");
   }

   @Override
   public String about() {
      return Tx.t(
         "Jump out of a deep mine with your own skin, from the dark all the way up to the stars. The lava below keeps rising. Push yourself off the walls, use slime for big jumps and watch out for sand that gives way.",
         "Spring mit deinem eigenen Skin aus einer tiefen Mine, vom Dunkeln bis hinauf zu den Sternen. Unter dir steigt die Lava. Stoß dich an den Wänden ab, nutz Schleim für große Sprünge und pass auf Sand auf, der nachgibt."
      );
   }

   @Override
   String logo() {
      return "UPSHAFT";
   }

   @Override
   String hint() {
      return Tx.t("Move the mouse or use A and D. You jump by yourself.", "Beweg die Maus oder nimm A und D. Springen tust du von selbst.");
   }

   @Override
   String unit() {
      return Tx.t("METERS CLIMBED", "METER GESCHAFFT");
   }

   @Override
   String detail() {
      return ZONES[this.zone()].en == null ? "" : Tx.t(ZONES[this.zone()].en, ZONES[this.zone()].de);
   }

   @Override
   long score() {
      return (long)(this.highest / METER);
   }

   @Override
   long gathered() {
      return this.gathered;
   }

   @Override
   boolean over() {
      return this.dead;
   }

   private int zone() {
      int z = 0;
      for (int i = 0; i < ZONES.length; i++) {
         if (this.highest / METER >= ZONES[i].from) {
            z = i;
         }
      }

      return z;
   }

   // ------------------------------------------------------------ Regeln; y zaehlt nach oben

   @Override
   void reset() {
      this.ledges.clear();
      this.bits.clear();
      this.stage.clearSparks();
      this.x = 195.0F;
      this.y = 0.0F;
      this.vx = 0.0F;
      this.vy = 0.0F;
      this.camera = 0.0F;
      this.lava = -330.0F;
      this.highest = 0.0F;
      this.aim = 195.0F;
      this.dizzy = 0.0F;
      this.push = 0.0F;
      this.dead = false;
      this.byKeys = false;
      this.left = false;
      this.right = false;
      this.gathered = 0;
      this.zone = 0;
      this.made = 0.0F;
      Ledge floor = new Ledge();
      floor.blocks = 13;
      floor.x = WALL;
      this.ledges.add(floor);
      this.make();
   }

   private void make() {
      while (this.made < this.camera + 1100.0F) {
         float hard = Math.min(1.0F, this.made / METER / 700.0F);
         Ledge l = new Ledge();
         this.made += 66.0F + this.random.nextFloat() * (34.0F + 52.0F * hard);
         l.y = this.made;
         l.blocks = Math.max(2, 4 - (this.random.nextFloat() < 0.35F + 0.5F * hard ? 1 : 0) - (this.random.nextFloat() < 0.55F * hard ? 1 : 0));
         float room = Canvas.W - 2.0F * WALL - l.width();
         l.x = WALL + this.random.nextFloat() * room;
         l.home = l.x;
         l.phase = this.random.nextFloat() * 6.0F;
         float dice = this.random.nextFloat();
         if (this.made > 500.0F) {
            if (dice < 0.10F + 0.16F * hard) {
               l.kind = Kind.MOVING;
            } else if (dice < 0.24F + 0.26F * hard) {
               l.kind = Kind.SANDY;
            } else if (dice < 0.31F + 0.26F * hard) {
               l.kind = Kind.SLIMY;
               l.blocks = 2;
            }
         }

         if (l.kind == Kind.FIRM && l.blocks > 2 && this.made > 1600.0F && this.random.nextFloat() < 0.14F + 0.22F * hard) {
            l.spike = this.random.nextBoolean() ? 1 : 2;
         } else {
            l.shard = this.random.nextFloat() < 0.27F;
         }

         this.ledges.add(l);
      }
   }

   private float spike(Ledge l) {
      return l.spike == 1 ? l.x + SIZE * 0.5F : l.x + l.width() - SIZE * 0.5F;
   }

   @Override
   boolean steer(int scancode, boolean down) {
      boolean l = scancode == 4 || scancode == 80;
      boolean r = scancode == 7 || scancode == 79;
      if (l) {
         this.left = down;
      } else if (r) {
         this.right = down;
      } else {
         return false;
      }

      this.byKeys = true;
      return true;
   }

   @Override
   void step(float dt) {
      this.clock += dt;
      if (this.dead) {
         return;
      }

      this.dizzy = Math.max(0.0F, this.dizzy - dt);
      float want;
      if (this.byKeys) {
         want = (this.right ? 330.0F : 0.0F) - (this.left ? 330.0F : 0.0F);
      } else {
         want = Math.max(-560.0F, Math.min(560.0F, (this.aim - this.x) * 11.0F));
      }

      if (this.dizzy > 0.0F) {
         want *= 0.15F;
      }

      this.vx += (want - this.vx) * (1.0F - (float)Math.exp(-dt * 16.0F));
      this.push *= (float)Math.exp(-dt * 6.0F);
      this.x += (this.vx + this.push) * dt;
      float low = WALL + 11.0F;
      float high = Canvas.W - WALL - 11.0F;
      boolean wall = this.x <= low || this.x >= high;
      if (wall) {
         boolean atLeft = this.x <= low;
         this.x = Math.max(low, Math.min(high, this.x));
         if (this.vy < -60.0F && !this.kicked && this.dizzy <= 0.0F) {
            this.kicked = true;
            this.vy = 560.0F;
            this.push = atLeft ? 420.0F : -420.0F;
            Sounds.effect(Sounds.LANE, 0.6F, 1.3F);
            this.puff(this.x + (atLeft ? -11.0F : 11.0F), this.y + 20.0F, 7, 0xFFD8D2C8);
         }
      }

      float before = this.y;
      this.vy = Math.max(-900.0F, this.vy - GRAVITY * dt);
      this.y += this.vy * dt;

      for (Ledge l : this.ledges) {
         l.dip = Math.max(0.0F, l.dip - dt * 5.0F);
         if (l.kind == Kind.MOVING) {
            float room = Math.min(90.0F, (Canvas.W - 2.0F * WALL - l.width()) * 0.5F);
            float middle = Math.max(WALL + room, Math.min(Canvas.W - WALL - l.width() - room, l.home));
            l.x = middle + (float)Math.sin(this.clock * 1.5F + l.phase) * room;
         }

         if (l.gone >= 0.0F) {
            l.gone += dt;
            if (l.gone > 0.18F) {
               l.y -= 520.0F * dt * Math.min(1.0F, l.gone);
            }

            continue;
         }

         if (l.shard && Math.abs(this.x - l.x - l.width() * 0.5F) < 24.0F && this.y + 40.0F > l.y + 14.0F && this.y < l.y + 46.0F) {
            l.shard = false;
            this.gathered++;
            this.grow = 1.0F;
            Sounds.effect(Sounds.SHARD, 0.4F, 1.0F);
            this.puff(l.x + l.width() * 0.5F, l.y + 30.0F, 9, 0xFF8FF0FF);
         }

         if (l.spike != 0 && this.dizzy <= 0.0F && Math.abs(this.x - this.spike(l)) < 15.0F && this.y > l.y - 4.0F && this.y < l.y + 24.0F && this.vy < 0.0F) {
            this.dizzy = 0.75F;
            this.vy = -120.0F;
            this.y = l.y - 6.0F;
            Sounds.effect(Sounds.CRASH, 0.4F, 1.7F);
            this.flash(0xFFFF5040, 0.45F);
            Phone.rumble(0.5F);
            continue;
         }

         if (this.vy < 0.0F && this.dizzy <= 0.0F && before >= l.y - 2.0F && this.y <= l.y && this.x > l.x - 8.0F && this.x < l.x + l.width() + 8.0F) {
            this.land(l);
         }
      }

      this.ledges.removeIf(l -> l.y < this.lava - 60.0F);
      if (this.y > this.highest) {
         this.highest = this.y;
      }

      int z = this.zone();
      if (z != this.zone) {
         this.zone = z;
         this.cheer(Tx.t(ZONES[z].en, ZONES[z].de).toUpperCase(Tx.locale()), this.glow);
         Sounds.effect(Sounds.POWER, 0.6F, 0.8F);
      }

      float meters = this.highest / METER;
      this.lava += Math.min(128.0F, 34.0F + meters * 0.13F) * dt * Math.min(1.0F, 0.3F + this.clock);
      // Wer weit voraus ist, bekommt nur kurz Ruhe.
      this.lava = Math.max(this.lava, this.y - 760.0F);
      this.make();
      if (this.y < this.lava - 6.0F) {
         this.dead = true;
         Sounds.effect(Sounds.CRASH, 0.8F, 0.75F);
         this.flash(0xFFFF7A1E, 0.9F);
         Phone.rumble(1.0F);
         for (int i = 0; i < 26; i++) {
            this.bits.add(new Bit(this.x, this.lava, (this.random.nextFloat() - 0.5F) * 300.0F, 160.0F + this.random.nextFloat() * 360.0F, this.clock, 1.0F, 7.0F, i % 3 == 0 ? 0xFFFFE27A : 0xFFFF7A1E));
         }
      }
   }

   private void land(Ledge l) {
      this.y = l.y;
      this.kicked = false;
      this.squash = 1.0F;
      l.dip = 1.0F;
      this.vy = LEAP;
      if (l.kind == Kind.SLIMY) {
         this.vy = LEAP * 1.55F;
         Sounds.effect(Sounds.SPRING, 0.6F, 1.0F);
         this.puff(this.x, this.y, 10, 0xFF7BE36B);
      } else {
         Sounds.effect(Sounds.JUMP, 0.34F, 0.95F + this.random.nextFloat() * 0.12F);
         this.puff(this.x, this.y, 4, 0xFFCFC8BE);
      }

      if (l.kind == Kind.SANDY) {
         l.gone = 0.0F;
         Sounds.effect(Sounds.SLIDE, 0.3F, 1.4F);
         for (int i = 0; i < 10; i++) {
            this.bits.add(new Bit(l.x + this.random.nextFloat() * l.width(), l.y - 6.0F, (this.random.nextFloat() - 0.5F) * 60.0F, -40.0F, this.clock, 0.7F, 5.0F, 0xFFE4D39A));
         }
      }
   }

   private void puff(float px, float py, int n, int color) {
      for (int i = 0; i < n; i++) {
         this.bits.add(new Bit(px, py, (this.random.nextFloat() - 0.5F) * 190.0F, this.random.nextFloat() * 150.0F, this.clock, 0.35F + this.random.nextFloat() * 0.25F, 5.0F, color));
      }
   }

   // ------------------------------------------------------------ Bild

   private float down(float up) {
      return 560.0F - (up - this.camera);
   }

   @Override
   void scene(Ui ui, float dt) {
      Canvas c = ui.c;
      if (this.page == Page.PLAY && Math.abs(ui.pointerX() - this.lastPointer) > 0.5F) {
         this.byKeys = false;
         this.aim = ui.pointerX();
      }

      this.lastPointer = ui.pointerX();
      if (this.page == Page.HOME) {
         this.clock += dt;
         this.y = 26.0F * Math.abs((float)Math.sin(this.clock * 3.2F));
      }

      this.squash = Math.max(0.0F, this.squash - ui.dt * 6.0F);
      this.grow = Math.max(0.0F, this.grow - ui.dt * 5.0F);
      float to = Math.max(this.lava + 235.0F, this.y);
      if (this.page != Page.HOME) {
         this.camera += (to - this.camera) * (1.0F - (float)Math.exp(-ui.dt * (to > this.camera ? 5.0F : 3.0F)));
      } else {
         this.camera = 0.0F;
      }

      this.sky(c);
      if (Blocks.texture() == null) {
         ui.spinner(195.0F, 420.0F, 16.0F, Look.WHITE);
         return;
      }

      Front s = this.stage;
      this.eyeX += ((this.x - 195.0F) / Front.S * 0.35F - this.eyeX) * (1.0F - (float)Math.exp(-ui.dt * 4.0F));
      s.look(46.0F, this.eyeX, 1.3F);
      int z = this.zoneAt(this.camera / METER);
      this.walls(s, z, ui.time);
      for (Ledge l : this.ledges) {
         this.ledge(s, l, ui.time);
      }

      if (!this.dead) {
         float py = this.down(this.y);
         float q = this.squash * this.squash;
         float fall = Math.min(1.0F, Math.max(0.0F, -this.vy / 700.0F));
         float rise = Math.min(1.0F, Math.max(0.0F, this.vy / 735.0F));
         var f = s.rest();
         f.rightArm = 20.0F + 130.0F * rise;
         f.leftArm = 20.0F + 130.0F * rise;
         f.rightArmOut = 14.0F + 62.0F * fall;
         f.leftArmOut = 14.0F + 62.0F * fall;
         f.rightLeg = 38.0F * rise - 14.0F * fall;
         f.leftLeg = -26.0F * rise + 22.0F * fall;
         f.headPitch = 24.0F * fall - 18.0F * rise;
         f.glow = 0.14F;
         float turn = Math.max(-62.0F, Math.min(62.0F, this.vx * 0.15F));
         float lean = Math.max(-14.0F, Math.min(14.0F, this.vx * 0.03F)) + (this.dizzy > 0.0F ? this.dizzy * 480.0F : 0.0F);
         f.tint = this.dizzy > 0.0F ? 0xFFFFB0A0 : -1;
         s.player(this.x, py, 0.0F, TALL, turn, lean, 1.0F + q * 0.14F, 1.0F - q * 0.18F);
      }

      this.lava(s, ui.time);
      World light = LIGHT[z];
      c.layer(s.end(light, 5.0F, 17.0F), 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, -1);
      this.bits.removeIf(b -> this.clock - b.born > b.life);
      for (Bit b : this.bits) {
         float t = this.clock - b.born;
         float k = 1.0F - t / b.life;
         float size = b.size * (0.4F + 0.6F * k);
         c.rect(b.x + b.vx * t - size * 0.5F, this.down(b.y + b.vy * t - 420.0F * t * t) - size * 0.5F, size, size, 0.0F, Look.alpha(b.color, k));
      }

      float hot = Math.max(0.0F, 1.0F - (this.down(this.lava) - 640.0F) / 260.0F);
      c.vertical(0.0F, 560.0F, Canvas.W, 284.0F, 0.0F, 0x00FF6A1A, Look.alpha(0xFFFF6A1A, 0.42F * Math.min(1.0F, hot)));
      for (int i = 0; hot > 0.0F && i < 22; i++) {
         int h = Stage.hash(i * 41 + 9);
         float t = (ui.time * (0.18F + (h & 63) / 300.0F) + i * 0.37F) % 1.0F;
         float ex = WALL + (h >> 6) % 338 + (float)Math.sin(ui.time * 1.7F + i) * 12.0F;
         c.circle(ex, Canvas.H - t * 420.0F, 1.6F * (1.0F - t) + 0.6F, Look.alpha(0xFFFFB45A, Math.min(1.0F, hot) * (1.0F - t)));
      }
   }

   private int zoneAt(float meters) {
      int z = 0;
      for (int i = 0; i < ZONES.length; i++) {
         if (meters >= ZONES[i].from) {
            z = i;
         }
      }

      return z;
   }

   private void sky(Canvas c) {
      float m = Math.max(0.0F, this.camera / METER);
      int z = this.zoneAt(m);
      Zone a = ZONES[z];
      Zone b = ZONES[Math.min(ZONES.length - 1, z + 1)];
      float k = a == b ? 0.0F : Ui.ease((m - (b.from - 45.0F)) / 45.0F);
      c.vertical(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Canvas.mix(a.top, b.top, k), Canvas.mix(a.bottom, b.bottom, k));
      for (int i = 0; m > 400.0F && i < 16; i++) {
         int n = i * 7919 + 13;
         float px = n % 390;
         float py = ((n / 7 % 900 + this.camera * (0.22F + i % 3 * 0.08F)) % 960.0F) - 60.0F;
         if (m < 800.0F) {
            c.shadow(px - 50.0F, py, 100.0F, 20.0F, 10.0F, 26.0F, 0x66FFFFFF);
         } else {
            c.circle(px, py, 1.0F + i % 3 * 0.6F, 0xCCFFFFFF);
            c.circle(389.0F - px, py * 0.7F, 0.9F, 0x99FFFFFF);
         }
      }
   }

   /** Seitenwaende, die in die Tiefe laufen, und in der Erde auch eine Rueckwand mit Laternen. */
   private void walls(Front s, int zone, float time) {
      float step = 1.6F;
      float points = step * Front.S;
      int from = (int)Math.floor((this.camera - 330.0F) / points);
      float left = s.x(WALL);
      float right = s.x(Canvas.W - WALL);
      for (int i = from; i < from + 20; i++) {
         float low = s.y(this.down(i * points));
         Zone z = ZONES[this.zoneAt(i * points / METER)];
         s.along(2.6F, -DEEP, low, low + step, left, true, z.wall, 0xFFC4C4C8, 1.0F);
         s.along(2.6F, -DEEP, low, low + step, right, false, z.wall, 0xFFC4C4C8, 1.0F);
         if (i * points / METER < 400.0F) {
            s.across(left, right, low, low + step, -DEEP, true, z.wall, 0xFF74747C, 1.0F);
            int h = Stage.hash(i * 31 + 5);
            if (Math.floorMod(i, 4) == 1) {
               float lx = (h & 1) == 0 ? left + 0.9F + Stage.part(h, 1) * 1.2F : right - 0.9F - Stage.part(h, 1) * 1.2F;
               s.plain(lx - 0.04F, low + 0.9F, -DEEP + 0.44F, lx + 0.04F, low + 1.6F, -DEEP + 0.36F, 0xFF23252C);
               s.box(lx - 0.28F, low + 0.34F, -DEEP + 0.68F, lx + 0.28F, low + 0.9F, -DEEP + 0.12F, LANTERN, LANTERN, 0xFFFFFFFF, 1.0F);
               float flicker = 0.9F + 0.1F * (float)Math.sin(time * 9.0F + i);
               s.halo(lx, low + 0.6F, -DEEP + 0.8F, 3.6F, Look.alpha(0xFFFF9A3C, 0.42F * flicker));
               s.halo(lx, low + 0.6F, -DEEP + 0.8F, 1.1F, Look.alpha(0xFFFFE0A0, 0.75F * flicker));
            }

            if (Math.floorMod(i, 5) == 3) {
               // Stuetzbalken der Mine
               s.box(left, low + 0.1F, -DEEP + 1.0F, right, low + 0.55F, -DEEP + 0.5F, PLANKS, PLANKS, 0xFF9A8C7C, 1.0F);
            }
         }
      }
   }

   private void ledge(Front s, Ledge l, float time) {
      float py = this.down(l.y) + l.dip * l.dip * 5.0F;
      if (py < -70.0F || py > Canvas.H + 70.0F) {
         return;
      }

      int block = switch (l.kind) {
         case SANDY -> SAND;
         case SLIMY -> SLIME;
         case MOVING -> PLANKS;
         default -> ZONES[this.zoneAt(l.y / METER)].ledge;
      };
      float shake = l.gone >= 0.0F && l.gone < 0.18F ? (float)Math.sin(l.gone * 90.0F) * 2.0F : 0.0F;
      float top = s.y(py);
      if (l.blocks >= 13) {
         s.box(s.x(WALL), top - 2.4F, 2.4F, s.x(Canvas.W - WALL), top, -DEEP, block, block, 0xFFE0E0E0, 0.5F);
         return;
      }

      float x0 = s.x(l.x + shake);
      float x1 = s.x(l.x + l.width() + shake);
      float low = top - 0.8F;
      s.box(x0, low, 0.8F, x1, top, -0.8F, block, block, -1, 0.72F);
      if (l.kind == Kind.MOVING) {
         s.plain(s.x(WALL), low - 0.10F, 0.06F, s.x(Canvas.W - WALL), low - 0.02F, -0.06F, 0xFF3A3E47);
         for (float w : new float[]{x0 + 0.28F, x1 - 0.28F}) {
            s.plain(w - 0.16F, low - 0.24F, 0.5F, w + 0.16F, low, -0.5F, 0xFF23252C);
         }
      } else if (l.kind == Kind.SLIMY) {
         s.halo((x0 + x1) * 0.5F, top, 0.9F, 1.3F, 0x5970E060);
      }

      if (l.spike != 0) {
         float sx = s.x(this.spike(l));
         for (int i = 0; i < 4; i++) {
            float w = 0.27F - i * 0.065F;
            s.box(sx - w, top + i * 0.2F, w, sx + w, top + (i + 1) * 0.2F, -w, DRIP, DRIP, 0xFFE8C0A8, 1.0F);
         }
      }

      if (l.shard) {
         float bob = (float)Math.sin(time * 3.0F + l.phase) * 0.08F;
         float mx = (x0 + x1) * 0.5F;
         s.crystal(mx, top + 0.82F + bob, 0.0F, 0.22F, 0.38F, time * 2.0F, 0xFF6FE0F0);
         s.halo(mx, top + 0.82F + bob, 0.0F, 0.95F, 0x7352CFE6);
      }
   }

   private void lava(Front s, float time) {
      float top = this.down(this.lava);
      if (top > Canvas.H + 90.0F) {
         return;
      }

      float y = s.y(top);
      float left = s.x(WALL);
      float right = s.x(Canvas.W - WALL);
      float step = (right - left) / 8.0F;
      for (int i = 0; i < 8; i++) {
         float wave = 0.10F * (float)Math.sin(time * 2.0F + i * 1.1F);
         float a = left + i * step;
         s.sheet(a, y + wave, 2.4F, 1.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, step, 14.0F, 0.0F, 1.0F, 0.0F, 0.8F, LAVA, 0xFFFFFFFF);
         s.sheet(a, y + wave, -DEEP, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, step, DEEP + 2.4F, 0.0F, 1.0F, 0.0F, 0.8F, LAVA, 0xFFFFFFFF);
      }

      for (int i = 0; i < 3; i++) {
         s.halo(left + (i + 0.5F) * (right - left) / 3.0F, y + 0.4F, -DEEP + 0.6F, 5.0F, 0x59FF6A1A);
         s.halo(left + (i + 0.5F) * (right - left) / 3.0F, y, 2.5F, 3.6F, 0x40FF7A20);
      }
   }

   @Override
   void hud(Ui ui) {
      ui.c.vertical(0.0F, 0.0F, Canvas.W, 130.0F, 0.0F, 0xD90A0714, 0x000A0714);
      Canvas c = ui.c;
      c.vertical(0.0F, 0.0F, Canvas.W, 160.0F, 0.0F, 0x7305030F, 0x0005030F);
      points(c, Tx.number(this.score()) + " m", 0.0F);
      purse(c, this.gathered, 374.0F, 62.0F, this.grow);
   }
}
