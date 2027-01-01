package com.vexor.phone.games;

import com.vexor.phone.Phone;
import com.vexor.phone.audio.Music;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Mesh;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * HIGHWAY HEN: Ein Huhn will ueber die Landstrasse, ueber Gleise und Fluesse, vom Abendrot durch die Nacht in den Morgen. Ein Fuchs
 * ist hinter ihm her, und wer einem Auto nur knapp entkommt, bekommt Punkte dazu.
 *
 * Gerechnet wird in Spalten und Reihen; eine Zelle ist {@link #C} breit, Reihe r liegt bei z = -r * C.
 */
public final class HighwayHenApp extends Arcade {
   private static final int COLUMNS = 7;
   private static final float C = 1.6F;
   /** So weit reicht das Land links und rechts. */
   private static final float WIDE = 19.2F;
   private static final int TREE = 1;
   private static final int ROCK = 2;
   private static final int HAY = 3;
   private static final int BUSH = 4;
   private static final int GRASS = Blocks.of("grass_block_top");
   private static final int SOIL = Blocks.of("dirt");
   private static final int ASPHALT = Blocks.of("gray_concrete_powder");
   private static final int GRAVEL = Blocks.of("gravel");
   private static final int WATER = Blocks.of("water_still");
   private static final int OAK = Blocks.of("oak_log");
   private static final int LOG = Blocks.of("stripped_spruce_log");
   private static final int LOG_END = Blocks.of("stripped_spruce_log_top");
   private static final int OAK_LEAF = Blocks.of("oak_leaves");
   private static final int SPRUCE = Blocks.of("spruce_log");
   private static final int SPRUCE_LEAF = Blocks.of("spruce_leaves");
   private static final int STONE = Blocks.of("mossy_cobblestone");
   private static final int HAY_SIDE = Blocks.of("hay_block_side");
   private static final int HAY_TOP = Blocks.of("hay_block_top");
   private static final int[] PAINT = {0xFF2C3038, 0xFFC9CDD4, 0xFF7E1F1F, 0xFF1E3350, 0xFF8C929C, 0xFF3E4A3A, 0xFFE4E2DC, 0xFF6A4A2A};
   /** Ein Lebensraum dauert so viele Reihen; dann wechselt das Licht. */
   private static final float HOUR = 42.0F;

   private enum Kind {
      GRASS, ROAD, RAIL, RIVER
   }

   private static final class Lane {
      Kind kind = Kind.GRASS;
      int row;
      float speed;
      float gap;
      float offset;
      float length;
      /** 0 Limousine, 1 Kleinbus, 2 Lastwagen, 3 Bus. */
      int type;
      final int[] things = new int[COLUMNS];
      int corn = -1;
      boolean told;
   }

   private final Random random = new Random();
   private final List<Lane> lanes = new ArrayList<>();
   private final Stage stage = new Stage("highway-hen");
   private float clock;
   private float x;
   private int row;
   private float fromX;
   private float fromRow;
   private float hop = 1.0F;
   private int queued = -1;
   private int facing;
   private float turn;
   private float camera;
   private float side;
   private float fox;
   private float foxX;
   private int near;
   private float nearAt;
   private float slow;
   private int farthest;
   private int gathered;
   private boolean dead;
   private int how;
   private float deadAt;
   private float bump;
   private float grow;
   private float shake;
   private Kind group = Kind.GRASS;
   private int left;
   private int way;
   private int wayOf = -99;

   public HighwayHenApp() {
      super("nightpost", Music.NIGHT, 0xFFFFA95C);
   }

   @Override
   public String name() {
      return "Highway Hen";
   }

   @Override
   public String category() {
      return Tx.t("Game · Skill", "Spiel · Geschick");
   }

   @Override
   public String about() {
      return Tx.t(
         "Get the hen across the highway, over railway tracks and rivers, from sunset through the night into the morning. A fox is on your trail, so keep moving. Slip past a car with only a feather to spare and you score extra.",
         "Bring das Huhn über die Landstraße, über Gleise und Flüsse, vom Abendrot durch die Nacht in den Morgen. Ein Fuchs ist dir auf der Spur, also bleib in Bewegung. Entkommst du einem Auto nur um eine Federbreite, gibt es Extrapunkte."
      );
   }

   @Override
   String logo() {
      return "HIGHWAY HEN";
   }

   @Override
   String hint() {
      return Tx.t("W A S D or arrows, or tap and swipe. Do not stop for long: the fox is coming.", "W A S D oder Pfeile, oder tippen und wischen. Bleib nicht lange stehen: Der Fuchs kommt.");
   }

   @Override
   String unit() {
      return Tx.t("POINTS", "PUNKTE");
   }

   @Override
   String detail() {
      return Tx.t(this.farthest + " lanes, " + this.near + " close calls", this.farthest + " Spuren, " + this.near + "-mal knapp");
   }

   @Override
   long score() {
      return this.farthest + this.near * 3L;
   }

   @Override
   long gathered() {
      return this.gathered;
   }

   @Override
   boolean over() {
      return this.dead;
   }

   // ------------------------------------------------------------ Welt

   @Override
   void reset() {
      this.lanes.clear();
      this.stage.clearSparks();
      this.clock = 0.0F;
      this.x = 3.0F;
      this.row = 0;
      this.fromX = 3.0F;
      this.fromRow = 0.0F;
      this.hop = 1.0F;
      this.queued = -1;
      this.facing = 0;
      this.turn = 0.0F;
      this.camera = 0.0F;
      this.side = 0.0F;
      this.fox = 11.0F;
      this.foxX = 3.0F;
      this.near = 0;
      this.nearAt = -9.0F;
      this.slow = 0.0F;
      this.farthest = 0;
      this.gathered = 0;
      this.dead = false;
      this.group = Kind.GRASS;
      this.left = 0;
      this.wayOf = -99;
      for (int r = -7; r < 30; r++) {
         this.lane(r);
      }
   }

   private Lane at(int r) {
      int i = r - this.lanes.get(0).row;
      return i >= 0 && i < this.lanes.size() ? this.lanes.get(i) : null;
   }

   private void next(int r, float hard) {
      if (this.group != Kind.GRASS) {
         this.group = Kind.GRASS;
         this.left = 1 + this.random.nextInt(hard < 0.5F ? 3 : 2);
         return;
      }

      float dice = this.random.nextFloat();
      this.group = r < 9 || dice < 0.58F ? Kind.ROAD : dice < 0.80F ? Kind.RIVER : Kind.RAIL;
      this.left = switch (this.group) {
         case ROAD -> 2 + this.random.nextInt(2 + (int)(hard * 2.5F));
         case RIVER -> 1 + this.random.nextInt(2 + (int)(hard * 1.5F));
         default -> 1;
      };
   }

   private void lane(int r) {
      Lane l = new Lane();
      l.row = r;
      float hard = Math.max(0.0F, Math.min(1.0F, r / 150.0F));
      if (r >= 2) {
         if (this.left <= 0) {
            this.next(r, hard);
         }

         if (r == 2) {
            this.group = Kind.ROAD;
            this.left = 2;
         }

         this.left--;
         l.kind = this.group;
      }

      float turned = this.random.nextBoolean() ? 1.0F : -1.0F;
      l.offset = this.random.nextFloat() * 100.0F;
      switch (l.kind) {
         case ROAD -> {
            Lane before = this.lanes.isEmpty() ? null : this.lanes.get(this.lanes.size() - 1);
            if (before != null && before.kind == Kind.ROAD && this.random.nextFloat() < 0.7F) {
               turned = -Math.signum(before.speed);
            }

            float dice = this.random.nextFloat();
            l.type = r < 5 || dice < 0.52F ? 0 : dice < 0.74F ? 1 : dice < 0.91F ? 2 : 3;
            l.length = l.type == 0 ? 2.1F : l.type == 1 ? 2.3F : l.type == 2 ? 4.1F : 3.9F;
            l.speed = turned * ((l.type >= 2 ? 1.5F : 2.0F) + this.random.nextFloat() * 1.3F + hard * 2.0F);
            l.gap = l.length + 3.0F + this.random.nextFloat() * 2.8F + Math.max(0.0F, 1.4F - r * 0.05F) - hard * 0.8F;
         }
         case RIVER -> {
            l.speed = turned * (0.8F + this.random.nextFloat() * 0.8F + hard * 0.8F);
            l.length = 2.0F + this.random.nextInt(2);
            l.gap = l.length + 1.4F + this.random.nextFloat() * 0.8F + hard * 0.5F;
         }
         case RAIL -> {
            l.speed = turned * 17.0F;
            l.length = 18.0F;
            l.gap = 78.0F + this.random.nextFloat() * 30.0F;
         }
         default -> {
            // Nebeneinanderliegende Wiesen behalten dieselbe freie Spalte, so gibt es immer einen Weg.
            if (this.wayOf != r - 1) {
               this.way = this.random.nextInt(COLUMNS);
            }

            this.wayOf = r;
            for (int i = 0; i < COLUMNS; i++) {
               if (r != 0 && i != this.way && (Math.abs(i - 3) > 1 || r > 3) && this.random.nextFloat() < (r < 0 ? 0.42F : 0.24F)) {
                  float d = this.random.nextFloat();
                  l.things[i] = d < 0.45F ? TREE : d < 0.65F ? ROCK : d < 0.8F ? HAY : BUSH;
               }
            }

            if (r > 3 && this.random.nextFloat() < 0.42F) {
               int i = this.random.nextInt(COLUMNS);
               l.corn = l.things[i] == 0 ? i : this.way;
            }
         }
      }

      this.lanes.add(l);
   }

   /** Linke Kante des i-ten Fahrzeugs, in Spalten. */
   private float mover(Lane l, int i) {
      float span = this.span(l);
      float p = (l.offset + this.clock * l.speed + i * l.gap) % span;
      return (p < 0.0F ? p + span : p) - l.length - 7.0F;
   }

   private int movers(Lane l) {
      return Math.max(1, (int)Math.ceil((COLUMNS + l.length + 14.0F) / l.gap));
   }

   private float span(Lane l) {
      return this.movers(l) * l.gap;
   }

   private boolean free(int column, int r) {
      Lane l = this.at(r);
      return l != null && column >= 0 && column < COLUMNS && (l.kind != Kind.GRASS || l.things[column] == 0);
   }

   // ------------------------------------------------------------ Regeln

   private void go(int way) {
      if (!this.playing()) {
         return;
      }

      if (this.hop < 1.0F) {
         this.queued = way;
         return;
      }

      this.facing = way;
      int column = Math.max(0, Math.min(COLUMNS - 1, Math.round(this.x)));
      int c2 = column + (way == 1 ? 1 : way == 3 ? -1 : 0);
      int r2 = this.row + (way == 0 ? 1 : way == 2 ? -1 : 0);
      if (r2 < this.lanes.get(0).row + 1 || r2 < this.farthest - 5 || !this.free(c2, r2)) {
         Sounds.effect(Sounds.TICK, 0.4F, 0.7F);
         return;
      }

      this.fromX = this.x;
      this.fromRow = this.row;
      Lane to = this.at(r2);
      // Auf einem Stamm bleibt man, wo man steht; sonst rastet der Sprung auf die Spalte ein.
      this.x = to.kind == Kind.RIVER ? this.x + (c2 - column) : this.at(this.row).kind == Kind.RIVER && way % 2 == 0 ? Math.round(this.x) : c2;
      this.x = Math.max(0.0F, Math.min(COLUMNS - 1, this.x));
      if (to.kind == Kind.GRASS && to.things[Math.round(this.x)] != 0) {
         this.x = c2;
      }

      this.row = r2;
      this.hop = 0.0F;
      Sounds.effect(Sounds.HOP, 0.42F, 0.94F + this.random.nextFloat() * 0.14F);
      if (this.row > this.farthest) {
         this.farthest = this.row;
         this.fox = Math.min(11.0F, this.fox + 1.25F);
      }
   }

   /** 0 = Auto oder Zug, 1 = Wasser, 2 = Fuchs. */
   private void die(int how) {
      this.dead = true;
      this.how = how;
      this.deadAt = this.clock;
      this.slow = 0.0F;
      Phone.rumble(1.0F);
      Sounds.effect(how == 1 ? Sounds.SLIDE : Sounds.CRASH, 0.8F, how == 1 ? 1.5F : how == 2 ? 0.7F : 1.1F);
      this.shake = how == 1 ? 0.3F : 1.0F;
      float wx = this.wx(this.x);
      float wz = -this.row * C;
      if (how == 1) {
         this.stage.burst(wx, 0.0F, wz, 46, 4.6F, 0.9F, 0.10F, 11.0F, 0xFFBFE4FF, 0xFF6FB4E8);
      } else {
         this.flash(how == 0 ? 0xFFFFFFFF : 0xFFB01818, 0.6F);
         this.stage.burst(wx, 0.7F, wz, 52, 4.2F, 1.5F, 0.11F, 3.2F, 0xFFF6F3EC, 0xFFD9D4C8);
      }
   }

   @Override
   void step(float real) {
      this.slow = Math.max(0.0F, this.slow - real);
      float dt = this.slow > 0.0F ? real * 0.38F : real;
      this.clock += dt;
      if (this.dead) {
         return;
      }

      float hard = Math.min(1.0F, this.farthest / 160.0F);
      if (this.farthest > 0) {
         this.fox -= dt * (1.0F + 0.9F * hard);
         if (this.fox <= 0.0F) {
            this.die(2);
            return;
         }
      }

      Lane l = this.at(this.row);
      if (this.hop < 1.0F) {
         this.hop = Math.min(1.0F, this.hop + real / 0.14F);
         if (this.hop >= 1.0F) {
            if (l.kind == Kind.GRASS && l.corn == Math.round(this.x)) {
               l.corn = -1;
               this.gathered++;
               this.grow = 1.0F;
               Sounds.effect(Sounds.SHARD, 0.45F, 1.0F);
               this.stage.burst(this.wx(this.x), 0.8F, -this.row * C, 14, 2.4F, 0.5F, 0.06F, 4.0F, 0xFFFFD25A, 0xFFFFF2B8);
            }

            if (this.queued >= 0) {
               int q = this.queued;
               this.queued = -1;
               this.check(l);
               this.go(q);
               return;
            }
         }
      }

      if (this.hop >= 1.0F && l.kind == Kind.RIVER) {
         this.x += l.speed * dt;
         if (this.x < -0.75F || this.x > COLUMNS - 0.25F) {
            this.die(1);
            return;
         }
      }

      if (this.hop > 0.6F) {
         this.check(l);
      }

      for (Lane e : this.lanes) {
         if (e.kind == Kind.RAIL) {
            boolean soon = this.untilTrain(e) < 1.7F;
            if (soon && !e.told && Math.abs(e.row - this.row) < 9) {
               Sounds.effect(Sounds.BEEP, 0.3F, 1.3F);
            }

            e.told = soon;
         }
      }

      while (this.lanes.get(this.lanes.size() - 1).row < this.row + 29) {
         this.lane(this.lanes.get(this.lanes.size() - 1).row + 1);
      }

      while (this.lanes.get(0).row < this.farthest - 14) {
         this.lanes.remove(0);
      }
   }

   private float untilTrain(Lane l) {
      float at = this.mover(l, 0);
      float way = l.speed > 0.0F ? -l.length - at : at - COLUMNS;
      if (way < 0.0F) {
         way += this.span(l);
      }

      return way / Math.abs(l.speed);
   }

   private void check(Lane l) {
      if (this.dead) {
         return;
      }

      if (l.kind == Kind.ROAD || l.kind == Kind.RAIL) {
         float best = 9.0F;
         for (int i = 0; i < this.movers(l); i++) {
            float at = this.mover(l, i);
            float a = at + 0.05F - (this.x + 0.76F);
            float b = this.x + 0.24F - (at + l.length - 0.05F);
            float apart = Math.max(a, b);
            if (apart < 0.0F) {
               this.die(0);
               return;
            }

            // Nur was noch auf das Huhn zukommt, zaehlt als knapp.
            if (l.speed > 0.0F ? b > 0.0F : a > 0.0F) {
               best = Math.min(best, apart);
            }
         }

         if (best < 0.55F && this.clock - this.nearAt > 1.0F) {
            this.nearAt = this.clock;
            this.near++;
            this.bump = 1.0F;
            this.slow = 0.34F;
            this.cheer(Tx.t("CLOSE CALL +3", "KNAPP! +3"), 0xFFFF8A3D);
            Sounds.effect(Sounds.LANE, 0.7F, 0.7F);
            this.stage.burst(this.wx(this.x), 0.9F, -this.row * C, 8, 1.8F, 0.9F, 0.08F, 2.0F, 0xFFF6F3EC, 0xFFD9D4C8);
         }
      } else if (l.kind == Kind.RIVER && this.hop >= 1.0F) {
         float middle = this.x + 0.5F;
         for (int i = 0; i < this.movers(l); i++) {
            float at = this.mover(l, i);
            if (middle > at - 0.14F && middle < at + l.length + 0.14F) {
               return;
            }
         }

         this.die(1);
      }
   }

   @Override
   boolean steer(int scancode, boolean down) {
      int way = switch (scancode) {
         case 26, 82, 44 -> 0;
         case 7, 79 -> 1;
         case 22, 81 -> 2;
         case 4, 80 -> 3;
         default -> -1;
      };
      if (way < 0) {
         return false;
      }

      if (down) {
         this.go(way);
      }

      return true;
   }

   private void finger(Ui ui) {
      int id = Ui.id("hen-finger");
      ui.drag(id, 0.0F, 110.0F, Canvas.W, 700.0F);
      if (ui.dropped(id) && this.playing()) {
         float dx = ui.dragX();
         float dy = ui.dragY();
         if (Math.hypot(dx, dy) < 22.0) {
            this.go(0);
         } else if (Math.abs(dx) > Math.abs(dy)) {
            this.go(dx > 0.0F ? 1 : 3);
         } else {
            this.go(dy < 0.0F ? 0 : 2);
         }
      }
   }

   // ------------------------------------------------------------ Bild

   private float wx(float column) {
      return (column - 3.0F) * C;
   }

   @Override
   void scene(Ui ui, float dt) {
      Canvas c = ui.c;
      boolean home = this.page == Page.HOME;
      if (home) {
         this.clock += dt;
      }

      this.bump = Math.max(0.0F, this.bump - ui.dt * 4.0F);
      this.grow = Math.max(0.0F, this.grow - ui.dt * 5.0F);
      this.shake = Math.max(0.0F, this.shake - ui.dt * 2.2F);
      float k = this.hop;
      float px = this.wx(k >= 1.0F ? this.x : this.fromX + (this.x - this.fromX) * k);
      float pr = k >= 1.0F ? this.row : this.fromRow + (this.row - this.fromRow) * k;
      float soft = 1.0F - (float)Math.exp(-ui.dt * 7.0F);
      this.camera += (Math.max(pr, this.farthest - 2.0F) - this.camera) * soft;
      this.side += (px * 0.55F - this.side) * soft;
      float hour = Math.max(0.0F, this.camera) / HOUR;
      World[] day = World.HIGHWAY;
      int z = (int)hour;
      float mix = Ui.ease((hour - z - 0.72F) / 0.28F);
      World a = day[z % day.length];
      World b = day[(z + 1) % day.length];
      float night = Stage.mix(z % day.length == 1 ? 1.0F : z % day.length == 3 ? 0.0F : 0.55F, (z + 1) % day.length == 1 ? 1.0F : (z + 1) % day.length == 3 ? 0.0F : 0.55F, mix);

      Stage s = this.stage;
      float wobble = this.shake * this.shake * 0.35F;
      float ox = (float)Math.sin(ui.time * 71.0F) * wobble;
      float oy = (float)Math.cos(ui.time * 57.0F) * wobble;
      float cz = -this.camera * C;
      if (home) {
         float swing = (float)Math.sin(ui.time * 0.22F);
         s.fov = 50.0F;
         s.eye.set(1.9F + swing * 0.7F, 1.65F, 5.3F);
         s.target.set(-0.8F, 1.0F, -3.2F);
      } else {
         s.fov = 58.0F;
         s.eye.set(this.side + ox, 12.6F + oy, cz + 10.4F);
         s.target.set(this.side * 0.9F + ox, 0.0F, cz - 5.6F);
      }

      this.sky(c, a, b, mix, night, s, ui.time);
      if (Blocks.texture() == null) {
         ui.spinner(195.0F, 420.0F, 16.0F, Look.WHITE);
         return;
      }

      if (!home) {
         this.finger(ui);
      }

      s.begin();
      for (Lane l : this.lanes) {
         if (home || l.row < this.camera + 24.0F && l.row > this.camera - 7.0F) {
            this.ground(s, l, night, ui.time);
         }
      }

      if (!this.dead || this.how != 1) {
         this.hen(s, px, pr, k, ui);
      }

      if (!home) {
         this.fox(s, px, pr, ui);
      }

      s.sparks(ui.dt, 0.0F, 0.0F);
      Tex picture = s.end(a, b, mix, home ? 14.0F : 24.0F, home ? 44.0F : 46.0F, Canvas.W, Canvas.H);
      c.layer(picture, 0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, -1);
      if (night > 0.8F && !home) {
         this.rain(c, ui.time, (night - 0.8F) * 5.0F);
      }

      if (!home && this.fox < 4.5F && !this.dead) {
         float danger = (1.0F - this.fox / 4.5F) * (0.75F + 0.25F * (float)Math.sin(ui.time * 9.0F));
         c.vertical(0.0F, 560.0F, Canvas.W, 284.0F, 0.0F, 0x00B01818, Look.alpha(0xFFB01818, danger * 0.55F));
      }
   }

   private void sky(Canvas c, World a, World b, float k, float night, Stage s, float time) {
      float horizon = s.horizon();
      int top = Canvas.mix(a.top, b.top, k);
      int mid = Canvas.mix(a.mid, b.mid, k);
      int low = Canvas.mix(a.low, b.low, k);
      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, low);
      if (horizon > 0.0F) {
         c.vertical(0.0F, 0.0F, Canvas.W, horizon * 0.6F + 1.0F, 0.0F, top, mid);
         c.vertical(0.0F, horizon * 0.6F, Canvas.W, horizon * 0.4F + 1.0F, 0.0F, mid, low);
         if (night < 0.9F) {
            c.shadow(96.0F, horizon - 34.0F, 40.0F, 40.0F, 20.0F, 110.0F, Look.alpha(0xFFFFE2B0, 0.9F - night * 0.4F));
            c.circle(116.0F, horizon - 14.0F, 21.0F, 0xFFFFF3DC);
         }

         for (int i = 0; night > 0.4F && i < 46; i++) {
            int h = Stage.hash(i * 31 + 7);
            float shine = 0.4F + 0.6F * Math.abs((float)Math.sin(time * 0.7F + i));
            c.circle(h % 390, (h >> 9) % 1000 / 1000.0F * horizon * 0.8F, 0.6F + (h >> 5 & 3) * 0.25F, Look.alpha(0xFFFFFFFF, shine * (night - 0.4F)));
         }
      }
   }

   private void rain(Canvas c, float time, float a) {
      for (int i = 0; i < 54; i++) {
         int h = Stage.hash(i * 53 + 3);
         float speed = 1150.0F + (h & 255) * 2.0F;
         float y = (time * speed + (h >> 8) % 1000) % 980.0F - 70.0F;
         float x = (h >> 4) % 430 - y * 0.06F;
         c.rect(x, y, 1.0F, 26.0F + (h & 15), 0.5F, Look.alpha(0xFFC9DBF2, 0.20F * a));
      }
   }

   // ------------------------------------------------------------ Strasse, Gleise, Fluss, Wiese

   private void ground(Stage s, Lane l, float night, float time) {
      float z = -l.row * C;
      float z0 = z + C * 0.5F;
      float z1 = z - C * 0.5F;
      Lane before = this.at(l.row - 1);
      Lane after = this.at(l.row + 1);
      Mesh m = s.solid;
      switch (l.kind) {
         case GRASS -> {
            int tint = (l.row & 1) == 0 ? 0xFF7FA356 : 0xFF789B50;
            s.top(-WIDE, z0, WIDE, z1, 0.14F, GRASS, tint);
            if (before != null && before.kind != Kind.GRASS) {
               s.across(-WIDE, WIDE, -0.6F, 0.14F, z0, true, SOIL, 0xFF8F8F8F, 1.0F);
            }

            for (int i = 0; i < COLUMNS; i++) {
               if (l.things[i] != 0) {
                  this.thing(s, l.things[i], this.wx(i), z, Stage.hash(l.row * 131 + i));
               }
            }

            for (int i = 0; i < 9; i++) {
               int h = Stage.hash(l.row * 977 + i * 37);
               if ((h & 7) < 5) {
                  float away = 6.6F + i * 1.5F + Stage.part(h, 1) * 0.6F;
                  this.thing(s, (h >> 4 & 15) < 12 ? TREE : BUSH, (i & 1) == 0 ? away : -away, z + (Stage.part(h, 2) - 0.5F) * 0.7F, h);
               }
            }

            for (int i = 0; i < 14; i++) {
               int h = Stage.hash(l.row * 613 + i * 29);
               float tx = (Stage.part(h, 3) - 0.5F) * 17.0F;
               float tz = z + (Stage.part(h, 4) - 0.5F) * 1.4F;
               float th = 0.10F + Stage.part(h, 6) * 0.14F;
               boolean bloom = (h & 15) < 3;
               s.plain(tx - 0.03F, 0.14F, tz + 0.03F, tx + 0.03F, 0.14F + th, tz - 0.03F, 0xFF6C8F45);
               s.plain(tx + 0.05F, 0.14F, tz + 0.01F, tx + 0.10F, 0.14F + th * 0.7F, tz - 0.05F, 0xFF5B7D3A);
               if (bloom) {
                  s.plain(tx - 0.06F, 0.14F + th, tz + 0.06F, tx + 0.06F, 0.24F + th, tz - 0.06F, (h & 16) == 0 ? 0xFFEDE6D2 : 0xFFD9B04A);
               }
            }

            if (l.corn >= 0) {
               this.corn(s, this.wx(l.corn), z, time);
            }

            boolean road = after != null && after.kind == Kind.ROAD || before != null && before.kind == Kind.ROAD;
            if (road && Math.floorMod(l.row, 3) != 1) {
               this.lamp(s, (l.row & 1) == 0 ? -5.9F : 5.9F, z, after != null && after.kind == Kind.ROAD, night);
            }
         }
         case ROAD -> {
            s.top(-WIDE, z0, WIDE, z1, 0.0F, ASPHALT, 0xFF7C7F88);
            boolean low = before == null || before.kind != Kind.ROAD;
            boolean high = after == null || after.kind != Kind.ROAD;
            if (low) {
               s.flat(-WIDE, z0 - 0.10F, WIDE, z0 - 0.18F, 0.02F, 0xFFC9C5B6, Mesh.COLOR);
            }

            if (high) {
               s.flat(-WIDE, z1 + 0.18F, WIDE, z1 + 0.10F, 0.02F, 0xFFC9C5B6, Mesh.COLOR);
            } else {
               for (float x = -WIDE; x < WIDE; x += 2.4F) {
                  s.flat(x, z1 + 0.05F, x + 1.1F, z1 - 0.05F, 0.02F, 0xFFC9C5B6, Mesh.COLOR);
               }
            }

            for (int i = 0; i < this.movers(l); i++) {
               float at = this.mover(l, i);
               if (at > -7.5F - l.length && at < COLUMNS + 7.5F) {
                  this.car(s, l, this.wx(at + l.length * 0.5F - 0.5F), z, Stage.hash(l.row * 71 + i * 13), night);
               }
            }
         }
         case RAIL -> {
            s.top(-WIDE, z0, WIDE, z1, 0.0F, GRAVEL, 0xFF8D8880);
            for (float x = -12.0F; x < 12.0F; x += 0.9F) {
               s.plain(x, 0.0F, z + 0.62F, x + 0.34F, 0.09F, z - 0.62F, 0xFF4A3A2C);
            }

            for (float side : new float[]{0.42F, -0.36F}) {
               s.plain(-WIDE, 0.09F, z + side, WIDE, 0.20F, z + side - 0.08F, 0xFFA7ADB8);
            }

            this.signal(s, l, z);
            this.train(s, l, z, night);
         }
         default -> {
            s.top(-WIDE, z0, WIDE, z1, -0.42F, WATER, 0xFF3B6EA8);
            for (int i = 0; i < 9; i++) {
               int h = Stage.hash(l.row * 389 + i * 17);
               float x = ((Stage.part(h, 1) * 26.0F + time * l.speed * C * 0.8F) % 26.0F + 26.0F) % 26.0F - 13.0F;
               float zz = z + (Stage.part(h, 2) - 0.5F) * 1.2F;
               float shine = 0.25F + 0.25F * (float)Math.sin(time * 2.4F + i * 1.7F);
               s.pool(x, -0.40F, zz, 0.9F, 0.05F, Look.alpha(0xFFDDF0FF, shine), false);
            }

            for (int i = 0; i < this.movers(l); i++) {
               float at = this.mover(l, i);
               if (at > -7.5F - l.length && at < COLUMNS + 7.5F) {
                  float x0 = this.wx(at - 0.5F) + 0.06F;
                  float x1 = this.wx(at + l.length - 0.5F) - 0.06F;
                  float y = this.bob(l, i);
                  s.pool((x0 + x1) * 0.5F, -0.39F, z + 0.1F, (x1 - x0) * 0.62F, 0.95F, 0x8C04101C, true);
                  s.box(x0, y - 0.5F, z + 0.52F, x1, y, z - 0.52F, LOG, LOG, 0xFFB9AFA4, 0.55F);
               }
            }
         }
      }
   }

   /** Hoehe der Oberseite eines Stamms; er schaukelt ein wenig. */
   private float bob(Lane l, int i) {
      return 0.02F + 0.04F * (float)Math.sin(this.clock * 1.8F + i * 1.3F + l.row);
   }

   private void thing(Stage s, int kind, float x, float z, int h) {
      float a = Stage.part(h, 5);
      switch (kind) {
         case TREE -> {
            boolean spruce = (h >> 7 & 1) == 0;
            float high = 1.0F + a * 0.5F;
            s.pool(x + 0.35F, 0.16F, z + 0.1F, 1.35F, 0.95F, 0x80060A06, true);
            s.box(x - 0.2F, 0.14F, z + 0.2F, x + 0.2F, 0.14F + high, z - 0.2F, spruce ? SPRUCE : OAK, OAK, -1, 0.5F);
            if (spruce) {
               for (int i = 0; i < 3; i++) {
                  float r = 0.78F - i * 0.22F;
                  float y = high * 0.72F + i * 0.66F;
                  s.box(x - r, y, z + r, x + r, y + 0.56F, z - r, SPRUCE_LEAF, SPRUCE_LEAF, 0xFF4E7350, 0.55F);
               }
            } else {
               int tint = a > 0.5F ? 0xFF6E9A42 : 0xFF628C3C;
               s.box(x - 0.76F, high, z + 0.76F, x + 0.76F, high + 0.9F, z - 0.76F, OAK_LEAF, OAK_LEAF, tint, 0.55F);
               s.box(x - 0.48F, high + 0.9F, z + 0.48F, x + 0.48F, high + 1.4F, z - 0.48F, OAK_LEAF, OAK_LEAF, tint, 0.8F);
            }
         }
         case ROCK -> {
            s.pool(x + 0.2F, 0.16F, z, 1.0F, 0.75F, 0x80060A06, true);
            s.box(x - 0.55F, 0.14F, z + 0.5F, x + 0.5F, 0.66F + a * 0.3F, z - 0.45F, STONE, STONE, -1, 0.6F);
            s.box(x - 0.15F, 0.14F, z + 0.62F, x + 0.66F, 0.46F, z + 0.1F, STONE, STONE, 0xFFE0E0E0, 0.6F);
         }
         case HAY -> {
            s.pool(x + 0.2F, 0.16F, z, 1.05F, 0.8F, 0x80060A06, true);
            s.box(x - 0.6F, 0.14F, z + 0.55F, x + 0.6F, 1.05F, z - 0.55F, HAY_SIDE, HAY_TOP, 0xFFE6DAC0, 0.6F);
         }
         default -> {
            s.pool(x + 0.15F, 0.16F, z, 0.9F, 0.7F, 0x73060A06, true);
            s.box(x - 0.52F, 0.14F, z + 0.46F, x + 0.52F, 0.72F, z - 0.46F, OAK_LEAF, OAK_LEAF, 0xFF5E8A3C, 0.55F);
         }
      }
   }

   private void corn(Stage s, float x, float z, float time) {
      float y = 0.75F + 0.10F * (float)Math.sin(time * 3.0F + z);
      Mesh m = s.solid;
      s.pool(x, 0.16F, z, 0.6F, 0.45F, 0x66060A06, true);
      s.halo(x, y, z, 0.95F, 0x59FFC24A);
      m.push();
      m.pose.translate(x, y, z).rotateY(time * 1.8F).rotateZ(0.35F);
      m.box(-0.13F, -0.34F, -0.13F, 0.13F, 0.34F, 0.13F, 0xFFF2BE3A, Mesh.COLOR, 0.35F);
      m.box(-0.17F, -0.40F, -0.05F, 0.17F, 0.02F, 0.05F, 0xFF6E9A42, Mesh.COLOR, 0.1F);
      m.box(-0.05F, -0.40F, -0.17F, 0.05F, 0.02F, 0.17F, 0xFF628C3C, Mesh.COLOR, 0.1F);
      m.pop();
   }

   private void lamp(Stage s, float x, float z, boolean ahead, float night) {
      float dir = ahead ? -1.0F : 1.0F;
      s.plain(x - 0.07F, 0.14F, z + 0.07F, x + 0.07F, 4.0F, z - 0.07F, 0xFF3A3E47);
      float end = z + dir * 1.5F;
      s.plain(x - 0.05F, 3.92F, Math.max(z, end), x + 0.05F, 4.0F, Math.min(z, end), 0xFF3A3E47);
      s.plain(x - 0.14F, 3.84F, end + 0.28F, x + 0.14F, 3.93F, end - 0.28F, 0xFF2B2E35);
      if (night > 0.1F) {
         s.lamp(x - 0.11F, 3.80F, end + 0.24F, x + 0.11F, 3.84F, end - 0.24F, 0xFFFFE9BE);
         s.halo(x, 3.78F, end, 1.5F, Look.alpha(0xFFFFC97A, 0.62F * night));
         s.pool(x, 0.03F, end, 3.0F, 1.9F, Look.alpha(0xFFFFB45A, 0.42F * night), false);
      }
   }

   // ------------------------------------------------------------ Fahrzeuge; gebaut wird nach +x

   private void car(Stage s, Lane l, float x, float z, int h, float night) {
      Mesh m = s.solid;
      float dir = Math.signum(l.speed);
      float half = l.length * C * 0.5F - 0.08F;
      int paint = PAINT[(h >> 3 & 1023) % PAINT.length];
      s.pool(x + 0.12F, 0.025F, z + 0.06F, half * 1.28F, 1.05F, 0xB3000000, true);
      m.push();
      m.pose.translate(x, 0.0F, z).rotateY(dir > 0.0F ? 0.0F : (float)Math.PI);
      int glass = 0xFF232A34;
      int dark = 0xFF14161A;
      switch (l.type) {
         case 0 -> {
            m.box(-half, 0.24F, -0.62F, half, 0.64F, 0.62F, paint, Mesh.METAL, 0.45F);
            m.box(-half + 0.06F, 0.64F, -0.58F, half - 0.10F, 0.70F, 0.58F, paint, Mesh.METAL, 0.35F);
            m.box(-half * 0.66F, 0.70F, -0.54F, half * 0.36F, 1.08F, 0.54F, glass, Mesh.GLASS, 0.25F);
            m.box(-half * 0.58F, 1.07F, -0.52F, half * 0.24F, 1.14F, 0.52F, paint, Mesh.METAL, 0.35F);
            m.box(-half * 0.18F, 0.70F, -0.56F, -half * 0.13F, 1.08F, 0.56F, paint, Mesh.METAL, 0.45F);
            m.box(half * 0.20F, 0.78F, -0.72F, half * 0.28F, 0.88F, 0.72F, dark, Mesh.COLOR, 0.0F);
            m.box(-half - 0.03F, 0.22F, -0.58F, half + 0.03F, 0.34F, 0.58F, dark, Mesh.COLOR, 0.0F);
            this.wheels(m, half * 0.62F, 0.24F);
            this.wheels(m, -half * 0.62F, 0.24F);
         }
         case 1 -> {
            m.box(-half, 0.26F, -0.64F, half, 0.86F, 0.64F, paint, Mesh.METAL, 0.45F);
            m.box(-half, 0.86F, -0.62F, half * 0.55F, 1.34F, 0.62F, glass, Mesh.GLASS, 0.25F);
            m.box(-half, 1.33F, -0.62F, half * 0.48F, 1.46F, 0.62F, paint, Mesh.METAL, 0.45F);
            m.box(-half, 0.86F, -0.64F, -half * 0.40F, 1.34F, 0.64F, paint, Mesh.METAL, 0.45F);
            m.box(half * 0.02F, 0.86F, -0.64F, half * 0.08F, 1.34F, 0.64F, paint, Mesh.METAL, 0.45F);
            m.box(-half * 0.8F, 1.46F, -0.5F, half * 0.2F, 1.52F, -0.42F, dark, Mesh.COLOR, 0.0F);
            m.box(-half * 0.8F, 1.46F, 0.42F, half * 0.2F, 1.52F, 0.5F, dark, Mesh.COLOR, 0.0F);
            m.box(-half - 0.03F, 0.22F, -0.58F, half + 0.03F, 0.38F, 0.58F, dark, Mesh.COLOR, 0.0F);
            this.wheels(m, half * 0.62F, 0.26F);
            this.wheels(m, -half * 0.62F, 0.26F);
         }
         case 2 -> {
            int box = (h >> 9 & 1) == 0 ? 0xFFB9BCC2 : 0xFF4B5A6B;
            m.box(-half, 0.30F, -0.5F, half - 0.3F, 0.44F, 0.5F, dark, Mesh.COLOR, 0.0F);
            m.box(-half, 0.44F, -0.68F, half - 1.75F, 2.0F, 0.68F, box, Mesh.COLOR, 0.0F);
            for (float p = -half + 0.35F; p < half - 1.9F; p += 0.45F) {
               m.box(p, 0.46F, -0.71F, p + 0.06F, 1.98F, 0.71F, Stage.dim(box, 0.8F), Mesh.COLOR, 0.0F);
            }

            m.box(half - 1.55F, 0.30F, -0.64F, half, 1.02F, 0.64F, paint, Mesh.METAL, 0.45F);
            m.box(half - 1.50F, 1.02F, -0.62F, half - 0.12F, 1.52F, 0.62F, glass, Mesh.GLASS, 0.25F);
            m.box(half - 1.55F, 1.02F, -0.64F, half - 1.02F, 1.66F, 0.64F, paint, Mesh.METAL, 0.45F);
            m.box(half - 1.55F, 1.50F, -0.64F, half - 0.18F, 1.66F, 0.64F, paint, Mesh.METAL, 0.45F);
            this.wheels(m, half - 0.62F, 0.30F);
            this.wheels(m, -half + 0.55F, 0.30F);
            this.wheels(m, -half + 1.20F, 0.30F);
         }
         default -> {
            m.box(-half, 0.26F, -0.68F, half, 0.95F, 0.68F, paint, Mesh.METAL, 0.45F);
            m.box(-half + 0.04F, 0.95F, -0.66F, half - 0.03F, 1.60F, 0.66F, glass, night > 0.3F ? Mesh.COLOR : Mesh.GLASS, 0.25F);
            m.box(-half, 1.58F, -0.68F, half, 1.78F, 0.68F, paint, Mesh.METAL, 0.45F);
            for (float p = -half + 0.12F; p < half - 0.7F; p += 0.92F) {
               if (night > 0.3F) {
                  m.box(p + 0.1F, 1.04F, -0.67F, p + 0.82F, 1.52F, 0.67F, 0xFFF0CF94, Mesh.GLOW, 0.0F);
               }

               m.box(p - 0.05F, 0.95F, -0.69F, p + 0.05F, 1.6F, 0.69F, paint, Mesh.METAL, 0.45F);
            }

            this.wheels(m, half * 0.68F, 0.28F);
            this.wheels(m, -half * 0.60F, 0.28F);
         }
      }

      float ly = l.type >= 2 ? 0.58F : 0.50F;
      boolean on = night > 0.1F;
      for (float side : new float[]{-0.44F, 0.44F}) {
         m.box(half - 0.02F, ly - 0.08F, side - 0.14F, half + 0.03F, ly + 0.08F, side + 0.14F, on ? 0xFFFFF6DC : 0xFFE6E8EA, on ? Mesh.GLOW : Mesh.COLOR, 0.2F);
         m.box(-half - 0.03F, ly - 0.07F, side - 0.14F, -half + 0.02F, ly + 0.07F, side + 0.14F, on ? 0xFFFF3A2A : 0xFF9A1C16, on ? Mesh.GLOW : Mesh.COLOR, 0.2F);
      }

      m.pop();
      if (on) {
         float front = x + dir * half;
         s.halo(front + dir * 0.1F, ly, z, 0.95F, Look.alpha(0xFFFFE7B4, 0.62F * night));
         s.pool(front + dir * 2.5F, 0.035F, z, 2.9F, 0.95F, Look.alpha(0xFFFFE0A0, 0.50F * night), false);
         s.pool(front + dir * 1.1F, 0.04F, z, 1.2F, 0.6F, Look.alpha(0xFFFFF0CC, 0.40F * night), false);
         s.halo(x - dir * (half + 0.05F), ly, z, 0.62F, Look.alpha(0xFFFF3A20, 0.45F * night));
      }
   }

   private void wheels(Mesh m, float x, float r) {
      m.box(x - r, 0.0F, -0.66F, x + r, r * 2.0F, 0.66F, 0xFF101114, Mesh.COLOR, 0.0F);
      m.box(x - r * 0.5F, r * 0.5F, -0.68F, x + r * 0.5F, r * 1.5F, 0.68F, 0xFF9AA0A9, Mesh.METAL, 0.4F);
   }

   private void signal(Stage s, Lane l, float z) {
      boolean soon = this.untilTrain(l) < 1.7F;
      for (float x : new float[]{-5.9F, 5.9F}) {
         s.plain(x - 0.06F, 0.0F, z + 0.96F, x + 0.06F, 2.1F, z + 0.84F, 0xFF4A4E58);
         s.plain(x - 0.42F, 1.75F, z + 0.98F, x + 0.42F, 2.05F, z + 0.88F, 0xFF17191E);
         for (int i = 0; i < 2; i++) {
            boolean on = soon && ((int)(this.clock * 5.0F) & 1) == i;
            float lx = x - 0.22F + i * 0.44F;
            s.lamp(lx - 0.10F, 1.80F, z + 1.0F, lx + 0.10F, 2.0F, z + 0.97F, on ? 0xFFFF4A34 : 0xFF4A1410);
            if (on) {
               s.halo(lx, 1.9F, z + 1.02F, 1.1F, 0xCCFF3A20);
            }
         }
      }
   }

   private void train(Stage s, Lane l, float z, float night) {
      float at = this.mover(l, 0);
      float x0 = this.wx(at - 0.5F);
      float x1 = this.wx(at + l.length - 0.5F);
      if (x1 < -22.0F || x0 > 22.0F) {
         return;
      }

      float dir = Math.signum(l.speed);
      int wagons = 4;
      float w = (x1 - x0) / wagons;
      s.pool((x0 + x1) * 0.5F, 0.21F, z, (x1 - x0) * 0.6F, 1.2F, 0xB3000000, true);
      Mesh m = s.solid;
      for (int i = 0; i < wagons; i++) {
         float a = x0 + i * w + 0.10F;
         float b = a + w - 0.20F;
         if (b < -22.0F || a > 22.0F) {
            continue;
         }

         m.box(a, 0.36F, z - 0.72F, b, 1.15F, z + 0.72F, 0xFF8E949E, Mesh.METAL, 0.4F);
         m.box(a, 0.78F, z - 0.73F, b, 0.92F, z + 0.73F, 0xFF9C2A26, Mesh.COLOR, 0.1F);
         m.box(a + 0.05F, 1.15F, z - 0.71F, b - 0.05F, 1.72F, z + 0.71F, 0xFF1D222A, Mesh.COLOR, 0.0F);
         m.box(a, 1.70F, z - 0.72F, b, 1.98F, z + 0.72F, 0xFF787E88, Mesh.METAL, 0.4F);
         for (float p = a + 0.35F; p < b - 0.9F; p += 1.12F) {
            m.box(p, 1.20F, z - 0.73F, p + 0.86F, 1.64F, z + 0.73F, night > 0.25F ? 0xFFF4D9A0 : 0xFF465260, night > 0.25F ? Mesh.GLOW : Mesh.COLOR, 0.0F);
         }

         m.box(a + 0.5F, 0.10F, z - 0.55F, a + 1.5F, 0.40F, z + 0.55F, 0xFF121317, Mesh.COLOR, 0.0F);
         m.box(b - 1.5F, 0.10F, z - 0.55F, b - 0.5F, 0.40F, z + 0.55F, 0xFF121317, Mesh.COLOR, 0.0F);
      }

      float front = dir > 0.0F ? x1 : x0;
      s.halo(front, 0.8F, z, 2.2F, 0xE6FFF0C8);
      s.pool(front + dir * 4.0F, 0.22F, z, 5.0F, 1.5F, 0x8CFFE6B0, false);
      if (!this.dead && this.page == Page.PLAY && Math.abs(-this.row * C - z) < 6.0F) {
         this.shake = Math.max(this.shake, 0.45F);
      }
   }

   // ------------------------------------------------------------ Tiere; gebaut wird nach +z

   private float level(float r) {
      Lane l = this.at(Math.round(r));
      return l == null ? 0.0F : l.kind == Kind.GRASS ? 0.14F : l.kind == Kind.RIVER ? 0.04F : l.kind == Kind.RAIL ? 0.10F : 0.0F;
   }

   private void hen(Stage s, float x, float pr, float k, Ui ui) {
      boolean home = this.page == Page.HOME;
      float time = ui.time;
      float want = home ? 0.55F + 0.35F * (float)Math.sin(time * 0.5F) : this.facing == 0 ? (float)Math.PI : this.facing == 1 ? (float)Math.PI * 0.5F : this.facing == 2 ? 0.0F : (float)Math.PI * 1.5F;
      float d = want - this.turn;
      while (d > Math.PI) {
         d -= (float)Math.PI * 2.0F;
      }

      while (d < -Math.PI) {
         d += (float)Math.PI * 2.0F;
      }

      this.turn += d * (1.0F - (float)Math.exp(-ui.dt * 22.0F));
      float up = k < 1.0F ? (float)Math.sin(k * Math.PI) * 0.72F : 0.0F;
      float y = Stage.mix(this.level(this.fromRow), this.level(this.row), Math.min(1.0F, k));
      float z = -pr * C;
      float squash = k < 1.0F ? 1.0F + 0.10F * (float)Math.sin(k * Math.PI) : 1.0F - 0.03F * (float)Math.sin(time * 3.2F);
      if (this.dead) {
         float t = this.clock - this.deadAt;
         if (this.how == 2 && t > 0.1F) {
            return;
         }

         squash = this.how == 0 ? 0.14F : 1.0F;
      }

      s.pool(x + 0.08F, y + 0.03F, z, 0.72F - up * 0.25F, 0.60F - up * 0.2F, Look.alpha(0xFF000000, 0.62F - up * 0.3F), true);
      Mesh m = s.solid;
      float p = 0.082F;
      m.push();
      m.pose.translate(x, y + up, z).rotateY(this.turn).scale(p * (2.0F - squash), p * squash, p * (2.0F - squash));
      int white = 0xFFF1EEE6;
      int shade = 0xFFDAD5C9;
      int horn = 0xFFD9982E;
      float step = k < 1.0F ? 0.9F : 0.0F;
      for (int side = -1; side <= 1; side += 2) {
         m.push();
         m.pose.translate(side * 1.6F, 3.6F, 0.3F).rotateX(step * (side < 0 ? 0.8F : -0.5F));
         m.box(-0.45F, -3.6F, -0.45F, 0.45F, 0.4F, 0.45F, horn, Mesh.COLOR, 0.0F);
         m.box(-1.0F, -3.6F, -0.4F, 1.0F, -3.1F, 1.9F, horn, Mesh.COLOR, 0.0F);
         m.pop();
      }

      m.box(-3.0F, 3.0F, -4.0F, 3.0F, 8.6F, 3.4F, white, Mesh.COLOR, 0.06F);
      m.box(-2.4F, 2.5F, -3.0F, 2.4F, 3.0F, 2.4F, shade, Mesh.COLOR, 0.0F);
      m.box(-2.2F, 8.6F, -3.2F, 2.2F, 9.2F, 1.8F, white, Mesh.COLOR, 0.06F);
      m.push();
      m.pose.translate(0.0F, 7.4F, -3.9F).rotateX(0.55F);
      m.box(-1.9F, -1.0F, -2.2F, 1.9F, 2.4F, 0.4F, white, Mesh.COLOR, 0.04F);
      m.box(-1.5F, 1.4F, -3.2F, 1.5F, 4.0F, -0.8F, shade, Mesh.COLOR, 0.0F);
      m.pop();
      float flap = k < 1.0F ? 1.15F * (float)Math.sin(k * Math.PI) + 0.25F * (float)Math.sin(k * 22.0F) : this.slow > 0.0F ? 0.5F : 0.03F;
      for (int side = -1; side <= 1; side += 2) {
         m.push();
         m.pose.translate(side * 3.0F, 8.2F, 0.0F).rotateZ(side * flap);
         float a = side < 0 ? -0.9F : 0.0F;
         m.box(a, -4.2F, -3.0F, a + 0.9F, 0.0F, 2.6F, shade, Mesh.COLOR, 0.04F);
         m.box(a + 0.1F, -4.9F, -3.8F, a + 0.8F, -2.4F, 0.6F, 0xFFC9C3B5, Mesh.COLOR, 0.0F);
         m.pop();
      }

      float nod = home ? 0.12F * (float)Math.sin(time * 2.1F) : k < 1.0F ? -0.18F : 0.05F * (float)Math.sin(time * 4.0F);
      float look = home ? 0.35F * (float)Math.sin(time * 0.9F) : this.fox < 4.5F && k >= 1.0F ? 0.7F * (float)Math.sin(time * 6.0F) : 0.0F;
      m.push();
      m.pose.translate(0.0F, 8.0F, 3.0F).rotateY(look).rotateX(nod);
      m.box(-2.0F, -1.2F, -1.2F, 2.0F, 5.4F, 1.9F, white, Mesh.COLOR, 0.08F);
      m.box(-1.0F, 1.5F, 1.9F, 1.0F, 2.9F, 4.0F, horn, Mesh.COLOR, 0.05F);
      m.box(-0.8F, 0.2F, 1.9F, 0.8F, 1.5F, 2.8F, 0xFFB3241E, Mesh.COLOR, 0.05F);
      m.box(-0.45F, 5.4F, -1.0F, 0.45F, 6.9F, 1.5F, 0xFFB3241E, Mesh.COLOR, 0.05F);
      m.box(-0.45F, 6.9F, -0.3F, 0.45F, 7.5F, 0.6F, 0xFFB3241E, Mesh.COLOR, 0.05F);
      m.box(-2.06F, 2.9F, 0.4F, 2.06F, 3.9F, 1.3F, 0xFF17181C, Mesh.COLOR, 0.0F);
      m.pop();
      m.pop();
   }

   private void fox(Stage s, float px, float pr, Ui ui) {
      boolean caught = this.dead && this.how == 2;
      if (this.fox > 9.0F && !caught) {
         this.foxX = px;
         return;
      }

      this.foxX += (px - this.foxX) * (1.0F - (float)Math.exp(-ui.dt * 2.6F));
      float away = caught ? 0.0F : 0.75F + this.fox * 0.62F;
      float r = pr - away;
      float x = this.foxX;
      float z = -r * C;
      float run = this.clock * 13.0F;
      float y = this.level(r) + Math.abs((float)Math.sin(run)) * 0.12F;
      s.pool(x + 0.06F, this.level(r) + 0.03F, z, 0.62F, 1.15F, 0x99000000, true);
      Mesh m = s.solid;
      float p = 0.095F;
      int red = 0xFFB85A22;
      int pale = 0xFFE9DFD2;
      int dark = 0xFF2A1C18;
      m.push();
      m.pose.translate(x, y, z).rotateY((float)Math.PI).scale(p);
      for (int i = 0; i < 4; i++) {
         float sx = (i & 1) == 0 ? -1.9F : 1.9F;
         float sz = i < 2 ? 4.0F : -4.4F;
         m.push();
         m.pose.translate(sx, 4.4F, sz).rotateX((float)Math.sin(run + (i == 0 || i == 3 ? 0.0F : 2.6F)) * 0.85F);
         m.box(-0.9F, -4.4F, -0.9F, 0.9F, 0.6F, 0.9F, dark, Mesh.COLOR, 0.0F);
         m.pop();
      }

      m.box(-2.8F, 4.0F, -5.4F, 2.8F, 8.4F, 5.0F, red, Mesh.COLOR, 0.03F);
      m.box(-2.0F, 3.6F, -4.6F, 2.0F, 4.2F, 5.1F, pale, Mesh.COLOR, 0.0F);
      m.push();
      m.pose.translate(0.0F, 6.8F, -5.2F).rotateX(0.25F).rotateY(0.3F * (float)Math.sin(run * 0.5F));
      m.box(-1.6F, -1.6F, -6.4F, 1.6F, 1.6F, 0.0F, red, Mesh.COLOR, 0.03F);
      m.box(-1.3F, -1.3F, -8.8F, 1.3F, 1.3F, -6.4F, pale, Mesh.COLOR, 0.03F);
      m.pop();
      m.push();
      m.pose.translate(0.0F, 7.4F, 5.0F);
      m.box(-2.9F, -1.6F, 0.0F, 2.9F, 3.4F, 4.4F, red, Mesh.COLOR, 0.04F);
      m.box(-1.4F, -1.6F, 4.4F, 1.4F, 0.5F, 7.4F, pale, Mesh.COLOR, 0.02F);
      m.box(-0.6F, 0.0F, 7.3F, 0.6F, 0.8F, 7.8F, dark, Mesh.COLOR, 0.0F);
      m.box(-2.7F, 3.4F, 0.6F, -1.1F, 5.4F, 1.5F, dark, Mesh.COLOR, 0.0F);
      m.box(1.1F, 3.4F, 0.6F, 2.7F, 5.4F, 1.5F, dark, Mesh.COLOR, 0.0F);
      m.pop();
      m.pop();
   }

   @Override
   void hud(Ui ui) {
      Canvas c = ui.c;
      c.vertical(0.0F, 0.0F, Canvas.W, 160.0F, 0.0F, 0x8005070F, 0x0005070F);
      points(c, Tx.number(this.score()), this.bump);
      purse(c, this.gathered, 374.0F, 62.0F, this.grow);
      if (this.near > 0) {
         c.centered(Face.TEXT, 13.0F, Tx.t(this.near + (this.near == 1 ? " close call" : " close calls"), this.near + "-mal knapp"), 195.0F, 122.0F, 0xCCFFFFFF);
      }
   }
}
