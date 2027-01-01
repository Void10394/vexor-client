package com.vexor.phone.games;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.vexor.phone.Phone;
import com.vexor.phone.audio.Music;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.games.Rubble.Body;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Mesh;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** SIEGE SHOT, quer gespielt: Ein Katapult schleudert Kugeln auf Befestigungen und zerstoert die Leuchtfeuer darin. Regeln in {@link Toss}. */
public final class GolemTossApp extends GameApp {
   private enum Page {
      LEVELS, PLAY, END
   }

   private static final float W = Canvas.H;
   private static final float H = Canvas.W;
   /** Drehpunkt des Wurfarms. */
   private static final float PIVOT_X = 92.0F;
   private static final float PIVOT_Y = Toss.FLOOR - 42.0F;
   /** Abendrot, Winter, Glut. */
   private static final World[] LANDS = {
      World.mood(0xFF1F2E58, 0xFF93617A, 0xFFEBAA78, 1.16F, 0.90F, 0.70F, 0.50F, 0.48F, 0.58F),
      World.mood(0xFF2C5C98, 0xFF8FBBDD, 0xFFDDEAF2, 1.06F, 1.06F, 1.06F, 0.56F, 0.62F, 0.72F),
      World.mood(0xFF140A18, 0xFF5A1E22, 0xFFD2653A, 1.10F, 0.76F, 0.58F, 0.46F, 0.36F, 0.40F),
   };
   private static final int[] FIELD = {Blocks.of("grass_block_top"), Blocks.of("snow"), Blocks.of("crimson_nylium")};
   private static final int[] UNDER = {Blocks.of("dirt"), Blocks.of("dirt"), Blocks.of("netherrack")};
   private static final int[] TRUNK = {Blocks.of("oak_log"), Blocks.of("spruce_log"), Blocks.of("crimson_stem")};
   private static final int[] CROWN = {Blocks.of("oak_leaves"), Blocks.of("spruce_leaves"), Blocks.of("nether_wart_block")};
   private static final int[] LEAF = {0xFF7C9A44, 0xFF5E8068, 0xFFFFFFFF};
   private static final int BRICK = Blocks.of("stone_bricks");
   private static final int OLD = Blocks.of("mossy_stone_bricks");
   private static final int PLANK = Blocks.of("spruce_planks");
   private static final int BEAM = Blocks.of("oak_planks");
   private static final int LOG = Blocks.of("stripped_spruce_log");
   private static final int ICE = Blocks.of("blue_ice");

   private record Bit(float x, float y, float vx, float vy, float born, float life, float size, int color) {
   }

   private static final class Glim {
      float x;
      float y;
      float born;
      float way;
   }

   private final Random random = new Random();
   private final List<Bit> bits = new ArrayList<>();
   private final List<Glim> glims = new ArrayList<>();
   private final List<float[]> trail = new ArrayList<>();
   private final Front stage = new Front("siege-shot", W, H);
   private Page page = Page.LEVELS;
   private int index;
   private Toss toss = new Toss(0);
   private float clock;
   private float palmX = Toss.HAND_X;
   private float palmY = Toss.HAND_Y;
   private boolean aiming;
   private float flick;
   private float shake;
   private float endFor;
   private float waiting;
   private boolean won;
   private int stars;
   private int earned;
   private boolean stopped;
   private float blast;
   private float blastX;
   private float blastY;

   public GolemTossApp() {
      super("golemtoss", Music.TOSS);
   }

   @Override
   public String name() {
      return "Siege Shot";
   }

   @Override
   public String category() {
      return Tx.t("Game · Physics", "Spiel · Physik");
   }

   @Override
   public String about() {
      return Tx.t(
         "Pull back the catapult, bring the fortress down and destroy every beacon inside. Iron drops like a hammer, powder blows everything apart, the magnet pulls the rubble together. Fifteen levels with real physics, up to three stars each.",
         "Spann das Katapult, bring die Festung zum Einsturz und zerstör jedes Leuchtfeuer darin. Eisen fällt wie ein Hammer, Pulver sprengt alles auseinander, der Magnet zieht die Trümmer zusammen. Fünfzehn Level mit echter Physik, je bis zu drei Sterne."
      );
   }

   @Override
   public boolean landscape() {
      return true;
   }

   @Override
   float loud() {
      return this.page == Page.PLAY ? 0.32F : 0.26F;
   }

   @Override
   void pause() {
      this.aiming = false;
   }

   @Override
   void forget() {
      this.page = Page.LEVELS;
   }

   // ------------------------------------------------------------ Sterne

   private int stars(int level) {
      JsonElement e = this.save().get("stars");
      return e != null && e.isJsonArray() && level < e.getAsJsonArray().size() ? e.getAsJsonArray().get(level).getAsInt() : 0;
   }

   private void stars(int level, int stars) {
      JsonArray a = new JsonArray();
      int sum = 0;
      for (int i = 0; i < Toss.LEVELS.length; i++) {
         int n = i == level ? Math.max(stars, this.stars(i)) : this.stars(i);
         sum += n;
         a.add(n);
      }

      this.store("stars", a);
      this.store("best", sum);
   }

   private boolean open(int level) {
      return level == 0 || this.stars(level - 1) > 0;
   }

   // ------------------------------------------------------------ Ablauf

   private void start(int level) {
      this.index = level;
      this.toss = new Toss(level);
      this.page = Page.PLAY;
      this.bits.clear();
      this.stage.clearSparks();
      this.glims.clear();
      this.trail.clear();
      this.palmX = Toss.HAND_X;
      this.palmY = Toss.HAND_Y;
      this.aiming = false;
      this.waiting = 0.0F;
      this.endFor = 0.0F;
      this.stopped = false;
      Sounds.effect(Sounds.START, 0.4F, 1.2F);
   }

   private void end(boolean won) {
      this.page = Page.END;
      this.won = won;
      this.endFor = 0.0F;
      this.earned = 0;
      if (won) {
         this.stars = this.toss.stars();
         int before = this.stars(this.index);
         this.earned = Math.max(0, this.stars - before) * 4 + 1;
         earn(this.earned);
         this.stars(this.index, this.stars);
         Sounds.effect(Sounds.RECORD_BEST, 0.6F, 1.0F);
      } else {
         Sounds.effect(Sounds.CLOSE, 0.8F, 0.7F);
      }
   }

   @Override
   public boolean back() {
      if (this.page == Page.LEVELS) {
         return false;
      }

      this.page = Page.LEVELS;
      return true;
   }

   @Override
   public boolean key(int scancode, boolean down) {
      if (scancode == 44 && this.page == Page.PLAY) {
         if (down) {
            this.toss.power();
         }

         return true;
      }

      if (scancode == 21 && this.page != Page.LEVELS) {
         if (down) {
            this.start(this.index);
         }

         return true;
      }

      return false;
   }

   private void finger(Ui ui) {
      int id = Ui.id("golemtoss-finger");
      boolean down = ui.drag(id, 0.0F, 50.0F, W, H - 70.0F);
      if (down && this.toss.golem != null) {
         if (!this.stopped) {
            this.stopped = true;
            this.toss.power();
         }

         return;
      }

      if (!down) {
         this.stopped = false;
      }

      if (down && this.toss.ready() && !this.stopped && (this.aiming || Math.hypot(ui.startX() - Toss.HAND_X, ui.startY() - Toss.HAND_Y) < 110.0)) {
         if (!this.aiming) {
            this.aiming = true;
            Sounds.effect(Sounds.TICK, 0.6F, 0.8F);
         }

         float dx = ui.dragX();
         float dy = ui.dragY();
         float d = (float)Math.hypot(dx, dy);
         float k = d > Toss.PULL ? Toss.PULL / d : 1.0F;
         this.palmX = Toss.HAND_X + dx * k;
         this.palmY = Math.min(Toss.FLOOR - 16.0F, Toss.HAND_Y + dy * k);
      } else if (this.aiming) {
         this.aiming = false;
         float dx = Toss.HAND_X - this.palmX;
         float dy = Toss.HAND_Y - this.palmY;
         if (Math.hypot(dx, dy) > 14.0 && dx > -20.0F) {
            this.toss.launch(dx * Toss.FORCE, dy * Toss.FORCE);
            this.trail.clear();
            this.flick = 1.0F;
            Sounds.effect(Sounds.SPRING, 0.6F, 0.75F);
            Sounds.effect(Sounds.LANE, 0.6F, 0.8F);
         }
      }

      if (!this.aiming) {
         float k = 1.0F - (float)Math.exp(-ui.dt * 18.0F);
         this.palmX += (Toss.HAND_X - this.palmX) * k;
         this.palmY += (Toss.HAND_Y - this.palmY) * k;
      }
   }

   private void events() {
      float loud = 0.0F;
      int sound = 0;
      for (Toss.Event e : this.toss.events) {
         switch (e.what()) {
            case Toss.KNOCK -> {
               if (e.power() > loud) {
                  loud = e.power();
                  sound = e.kind() == Toss.ICE ? Sounds.GLASS : Sounds.THUD;
               }

               if (e.power() >= 3.0F) {
                  this.shake = 1.0F;
                  this.spray(e.x(), e.y(), 20, 0xFFC98F5A, 230.0F);
               }
            }
            case Toss.BROKE -> {
               int color = e.kind() == Toss.ICE ? 0xFFBFEFFF : e.kind() == Toss.STONE ? 0xFF9AA0AE : e.kind() == Toss.WOOD ? 0xFFC58A4E : 0xFFE0C29A;
               this.stage.burst(this.stage.x(e.x()), this.stage.y(e.y()), 0.2F, 20, 4.6F, 0.9F, 0.15F, 15.0F, color, Stage.dim(color, 0.7F));
               Sounds.effect(e.kind() == Toss.ICE ? Sounds.GLASS : Sounds.THUD, 0.5F, 1.3F);
            }
            case Toss.FREED -> {
               Glim g = new Glim();
               g.x = e.x();
               g.y = e.y();
               g.born = this.clock;
               g.way = this.random.nextFloat() * 6.0F;
               this.glims.add(g);
               this.stage.burst(this.stage.x(e.x()), this.stage.y(e.y()), 0.3F, 34, 6.0F, 1.0F, 0.12F, 7.0F, 0xFF9CEBFF, 0xFFE8FBFF);
               Sounds.effect(Sounds.GLASS, 0.6F, 1.1F);
               Sounds.effect(Sounds.POWER, 0.5F, 1.0F + 0.12F * this.toss.freed);
            }
            default -> {
               this.shake = 0.8F;
               int color = e.kind() == Toss.STORM ? 0xFFFFA23C : e.kind() == Toss.LODE ? 0xFFE0485A : 0xFFD8D2C8;
               if (e.kind() == Toss.STORM) {
                  this.shake = 1.6F;
                  this.blast = 1.0F;
                  this.blastX = e.x();
                  this.blastY = e.y();
                  this.stage.burst(this.stage.x(e.x()), this.stage.y(e.y()), 0.3F, 60, 9.0F, 0.9F, 0.20F, 6.0F, 0xFFFFC24A, 0xFFFF6A1E);
                  this.stage.burst(this.stage.x(e.x()), this.stage.y(e.y()), 0.3F, 26, 4.0F, 1.6F, 0.34F, -0.6F, 0xFF55504E, 0xFF3A3638);
               }

               this.spray(e.x(), e.y(), 26, color, e.kind() == Toss.STORM ? 420.0F : 160.0F);
               Sounds.effect(e.kind() == Toss.STORM ? Sounds.CRASH : e.kind() == Toss.LODE ? Sounds.POWER : Sounds.SLIDE, 0.55F, e.kind() == Toss.LODE ? 0.5F : 1.4F);
               Phone.rumble(0.4F);
            }
         }
      }

      if (loud > 0.12F) {
         Sounds.effect(sound, Math.min(0.55F, 0.12F + loud * 0.3F), 0.85F + this.random.nextFloat() * 0.35F);
      }

      this.toss.events.clear();
   }

   private void spray(float x, float y, int n, int color, float speed) {
      for (int i = 0; i < n; i++) {
         double a = this.random.nextDouble() * Math.PI * 2.0;
         float f = speed * (0.2F + this.random.nextFloat() * 0.9F);
         this.bits.add(new Bit(x, y, (float)Math.cos(a) * f, (float)Math.sin(a) * f - 40.0F, this.clock, 0.4F + this.random.nextFloat() * 0.5F, 3.0F + this.random.nextFloat() * 5.0F, color));
      }
   }

   // ------------------------------------------------------------ Bild

   @Override
   public void draw(Ui ui) {
      this.music();
      float dt = Math.min(0.05F, ui.dt);
      this.clock += dt;
      this.shake = Math.max(0.0F, this.shake - dt * 3.0F);
      this.flick = Math.max(0.0F, this.flick - dt * 3.2F);
      this.blast = Math.max(0.0F, this.blast - dt * 2.4F);
      Canvas c = ui.c;
      if (Blocks.texture() == null) {
         c.rect(0.0F, 0.0F, W, H, 0.0F, 0xFF1B2040);
         ui.spinner(W * 0.5F, H * 0.5F, 16.0F, Look.WHITE);
         return;
      }

      if (this.page == Page.LEVELS) {
         this.levels(ui);
         return;
      }

      if (Phone.open()) {
         if (this.page == Page.PLAY) {
            this.finger(ui);
         }

         this.toss.step(dt);
         this.events();
      }

      this.world(ui, dt);
      if (this.page == Page.PLAY) {
         this.hud(ui);
         if (this.toss.won() || this.toss.lost()) {
            this.waiting += dt;
            if (this.waiting > 1.3F || this.toss.lost() && this.waiting > 0.6F && !this.toss.moving()) {
               this.end(this.toss.won());
            }
         } else {
            this.waiting = 0.0F;
         }
      } else {
         this.endPage(ui);
      }
   }

   private void sky(Canvas c, int scene) {
      World l = LANDS[scene];
      c.vertical(0.0F, 0.0F, W, 190.0F, 0.0F, l.top, l.mid);
      c.vertical(0.0F, 189.0F, W, 150.0F, 0.0F, l.mid, l.low);
      c.rect(0.0F, 338.0F, W, H - 338.0F, 0.0F, l.low);
      float x = 636.0F;
      float y = scene == 1 ? 74.0F : 168.0F;
      c.shadow(x - 24.0F, y - 24.0F, 48.0F, 48.0F, 24.0F, 130.0F, Look.alpha(scene == 2 ? 0xFFFF8A4A : 0xFFFFE6BC, 0.85F));
      c.circle(x, y, 23.0F, scene == 2 ? 0xFFFFD0A0 : 0xFFFFF6E4);
      for (int i = 0; i < 6; i++) {
         float cx = (i * 173 + this.clock * (3 + i % 3)) % 980.0F - 80.0F;
         c.shadow(cx, 46.0F + i * 37 % 96, 96.0F + i * 17 % 50, 9.0F, 4.5F, 20.0F, Look.alpha(Canvas.mix(l.low, 0xFFFFFFFF, 0.35F), 0.34F));
      }
   }

   /** Alles, was Koerper hat: Land, Katapult, Festung, Kugeln. */
   private void world(Ui ui, float dt) {
      Canvas c = ui.c;
      int scene = this.index / 5;
      this.sky(c, scene);
      Front s = this.stage;
      float jolt = this.shake * this.shake * 0.09F;
      float ex = (this.palmX - Toss.HAND_X) * 0.006F + (this.toss.golem != null ? (this.toss.golem.x - W * 0.5F) * 0.0016F : 0.0F);
      s.look(27.0F, ex + jolt * (float)Math.sin(this.clock * 70.0F), 2.5F + jolt * (float)Math.cos(this.clock * 57.0F));
      this.land(s, scene);
      this.catapult(s);
      for (Body b : this.toss.world.bodies) {
         if (b.kind != Toss.GROUND && !b.gone) {
            this.body(s, b);
         }
      }

      for (int i = this.toss.next + (this.toss.golem == null ? 1 : 0); i < this.toss.golems(); i++) {
         int n = i - this.toss.next - (this.toss.golem == null ? 1 : 0);
         int kind = this.toss.kind(i);
         this.shot(s, kind, 46.0F - n * 30.0F, Toss.FLOOR - Toss.size(kind), 0.9F, 0.0F, 1.0F);
      }

      s.sparks(dt, 0.0F, 0.0F);
      c.layer(s.end(LANDS[scene], 6.0F, 40.0F), 0.0F, 0.0F, W, H, 0.0F, -1);
      if (this.toss.golem != null && this.page == Page.PLAY) {
         float[] last = this.trail.isEmpty() ? null : this.trail.get(this.trail.size() - 1);
         if (last == null || Math.hypot(last[0] - this.toss.golem.x, last[1] - this.toss.golem.y) > 17.0) {
            this.trail.add(new float[]{this.toss.golem.x, this.toss.golem.y});
         }
      }

      for (int i = 0; i < this.trail.size() - 1; i++) {
         float[] q = this.trail.get(i);
         c.circle(q[0], q[1], 1.7F, 0x66FFFFFF);
      }

      if (this.aiming) {
         float vx = (Toss.HAND_X - this.palmX) * Toss.FORCE;
         float vy = (Toss.HAND_Y - this.palmY) * Toss.FORCE;
         for (int i = 1; i < 12; i++) {
            float t = i * 0.07F;
            c.circle(Toss.HAND_X + vx * t, Toss.HAND_Y + vy * t + 0.5F * Rubble.GRAVITY * t * t, 3.2F - i * 0.16F, Look.alpha(Look.WHITE, 0.95F - i * 0.07F));
         }
      }

      if (this.toss.pulling > 0.0F && this.toss.golem != null) {
         Body g = this.toss.golem;
         for (int i = 0; i < 3; i++) {
            float k = (this.clock * 2.4F + i / 3.0F) % 1.0F;
            c.ring(g.x, g.y, 150.0F * (1.0F - k) + 12.0F, 2.0F, 0.0F, 1.0F, Look.alpha(0xFFFF6A7F, k * 0.7F));
         }
      }

      if (this.blast > 0.0F) {
         float k = 1.0F - this.blast;
         c.ring(this.blastX, this.blastY, 20.0F + 150.0F * Ui.ease(k), 10.0F * this.blast + 1.0F, 0.0F, 1.0F, Look.alpha(0xFFFFE2B0, this.blast * 0.8F));
         c.shadow(this.blastX - 30.0F, this.blastY - 30.0F, 60.0F, 60.0F, 30.0F, 90.0F, Look.alpha(0xFFFFB04A, this.blast * this.blast));
      }

      this.glims.removeIf(g -> this.clock - g.born > 1.1F);
      for (Glim g : this.glims) {
         // Ein zerstoertes Feuer schiesst als Lichtsaeule in den Himmel
         float t = (this.clock - g.born) / 1.1F;
         float w = 16.0F * (1.0F - t) + 1.0F;
         int color = Look.alpha(0xFFBDF2FF, 1.0F - t);
         c.vertical(g.x - w * 0.5F, 0.0F, w, g.y, 0.0F, Look.alpha(0xFFBDF2FF, 0.0F), color);
         c.shadow(g.x - 12.0F, g.y - 12.0F, 24.0F, 24.0F, 12.0F, 40.0F, color);
      }

      this.bits.removeIf(b -> this.clock - b.born > b.life);
      for (Bit b : this.bits) {
         float t = this.clock - b.born;
         float k = 1.0F - t / b.life;
         float z = b.size * k + 0.6F;
         c.rect(b.x + b.vx * t - z * 0.5F, b.y + b.vy * t + 280.0F * t * t - z * 0.5F, z, z, 0.0F, Look.alpha(b.color, k));
      }
   }

   private void land(Front s, int scene) {
      float y = s.y(Toss.FLOOR);
      int grass = scene == 0 ? 0xFF86A656 : -1;
      s.top(-24.0F, 8.0F, 24.0F, -34.4F, y, FIELD[scene], grass);
      // Weiter hinten steigt das Land in Stufen an, darauf stehen Baeume und Ruinen.
      for (int row = 0; row < 3; row++) {
         float z = -9.0F - row * 8.0F;
         for (int i = 0; i < 15; i++) {
            int h = Stage.hash(i * 37 + row * 211 + scene * 71);
            float w = 3.2F + (h & 3) * 0.8F;
            float x = (i - 7) * 3.4F * (1.0F + row * 0.22F) + Stage.part(h, 1) * 1.4F;
            float high = 0.8F + row * 1.3F + Stage.part(h, 2) * (1.0F + row * 1.5F);
            s.box(x - w * 0.5F, y, z, x + w * 0.5F, y + high, z - 4.0F, UNDER[scene], FIELD[scene], grass, 0.8F);
            if ((h >> 5 & 3) != 0) {
               float tx = x + (Stage.part(h, 3) - 0.5F) * w * 0.5F;
               float tall = 1.0F + Stage.part(h, 4);
               s.box(tx - 0.16F, y + high, z - 1.0F, tx + 0.16F, y + high + tall, z - 1.32F, TRUNK[scene], TRUNK[scene], -1, 0.7F);
               for (int k = 0; k < (scene == 1 ? 3 : 2); k++) {
                  float r = 0.95F - k * 0.3F;
                  s.box(tx - r, y + high + tall * 0.7F + k * 0.7F, z - 1.16F + r, tx + r, y + high + tall * 0.7F + (k + 1) * 0.7F, z - 1.16F - r, CROWN[scene], CROWN[scene], LEAF[scene], 0.7F);
               }
            } else if (row > 0) {
               for (int k = 0; k < 3; k++) {
                  float rx = x - 1.0F + k * 0.8F;
                  s.box(rx, y + high, z - 1.0F, rx + 0.8F, y + high + 0.8F + (h >> k + 8 & 3) * 0.8F, z - 1.8F, OLD, OLD, -1, 0.8F);
               }
            }
         }
      }

      for (int i = 0; i < 44; i++) {
         int h = Stage.hash(i * 59 + 11);
         float x = (Stage.part(h, 1) - 0.5F) * 28.0F;
         float z = 3.4F - Stage.part(h, 2) * 10.0F;
         float high = 0.12F + Stage.part(h, 3) * 0.2F;
         if (Math.abs(z) > 0.9F) {
            s.plain(x, y, z, x + 0.06F, y + high, z - 0.06F, scene == 0 ? 0xFF6F8E45 : scene == 1 ? 0xFFEAF2F6 : 0xFF8A2F30);
         }
      }
   }

   private void catapult(Front s) {
      Mesh m = s.solid;
      float y = s.y(Toss.FLOOR);
      float px = s.x(PIVOT_X);
      float py = s.y(PIVOT_Y);
      s.pool(px + 0.2F, y + 0.02F, 0.0F, 2.5F, 1.5F, 0x99000000, true);
      for (int side = -1; side <= 1; side += 2) {
         float z = side * 0.72F;
         m.push();
         m.pose.translate(px + 0.1F, y + 0.50F, z);
         s.brick(1.75F, 0.15F, 0.13F, 0.8F, LOG, LOG, LOG, -1);
         m.pop();
         for (int leg = -1; leg <= 1; leg += 2) {
            m.push();
            m.pose.translate(px + leg * 0.42F, (y + py) * 0.5F + 0.22F, z).rotateZ(leg * 0.52F);
            s.brick(0.11F, 0.78F, 0.11F, 0.8F, LOG, LOG, LOG, 0xFFE6DCD0);
            m.pop();
            m.push();
            m.pose.translate(px + 0.1F + leg * 1.3F, y + 0.42F, z + side * 0.20F).rotateX((float)Math.PI * 0.5F);
            Front.turned(m, 14, 0xFF5A4230, Mesh.COLOR, 0.0F, new float[][]{{0.0F, 0.09F}, {0.42F, 0.09F}, {0.42F, 0.09F}, {0.42F, -0.09F}, {0.42F, -0.09F}, {0.0F, -0.09F}});
            Front.turned(m, 10, 0xFF9AA0A9, Mesh.METAL, 0.4F, new float[][]{{0.0F, 0.13F}, {0.13F, 0.13F}, {0.13F, 0.13F}, {0.13F, -0.13F}, {0.13F, -0.13F}, {0.0F, -0.13F}});
            m.pop();
         }
      }

      for (float x : new float[]{-1.35F, 1.55F}) {
         m.push();
         m.pose.translate(px + x, y + 0.50F, 0.0F);
         s.brick(0.13F, 0.13F, 0.85F, 0.8F, LOG, LOG, LOG, 0xFFD8CEC2);
         m.pop();
      }

      m.push();
      m.pose.translate(px, py, 0.0F);
      s.brick(0.13F, 0.13F, 0.95F, 0.8F, LOG, LOG, LOG, 0xFFB8AEA2);
      m.pop();
      // Der Arm zeigt dorthin, wo die Kugel liegt; nach dem Wurf schlaegt er nach vorn durch.
      float tx = s.x(this.palmX) - px;
      float ty = s.y(this.palmY + 12.0F) - py;
      float len = (float)Math.hypot(tx, ty);
      float angle = (float)Math.atan2(ty, tx) - this.flick * 0.9F;
      m.push();
      m.pose.translate(px, py, 0.0F).rotateZ(angle);
      m.push();
      m.pose.translate(len * 0.5F - 0.35F, 0.0F, 0.0F);
      s.brick(len * 0.5F + 0.35F, 0.10F, 0.14F, 0.8F, BEAM, BEAM, BEAM, -1);
      m.pop();
      m.box(-0.95F, -0.34F, -0.34F, -0.45F, 0.34F, 0.34F, 0xFF4A4E58, Mesh.METAL, 0.5F);
      m.box(len - 0.46F, 0.08F, -0.42F, len + 0.34F, 0.17F, 0.42F, 0xFF5A4230, Mesh.COLOR, 0.0F);
      m.box(len - 0.50F, 0.08F, -0.42F, len - 0.42F, 0.36F, 0.42F, 0xFF4A3526, Mesh.COLOR, 0.0F);
      m.box(len + 0.30F, 0.08F, -0.42F, len + 0.38F, 0.36F, 0.42F, 0xFF4A3526, Mesh.COLOR, 0.0F);
      m.pop();
      if (this.toss.ready() && this.page != Page.END) {
         int kind = this.toss.kind(this.toss.next);
         this.shot(s, kind, this.palmX, this.palmY, 1.0F, 0.0F, 0.0F);
      }
   }

   /** Eine Kugel: Eisen, Pulver mit Lunte oder Magnet. */
   private void shot(Front s, int kind, float px, float py, float size, float turn, float ground) {
      Mesh m = s.solid;
      float r = Front.units(Toss.size(kind)) * size;
      float x = s.x(px);
      float y = s.y(py);
      if (ground > 0.0F) {
         s.pool(x, s.y(Toss.FLOOR) + 0.02F, 0.0F, r * 1.5F, r * 1.1F, 0x8C000000, true);
      }

      m.push();
      m.pose.translate(x, y, 0.0F).rotateZ(-turn);
      switch (kind) {
         case Toss.STORM -> {
            s.ball(r, 0xFF4A4038, Mesh.METAL, 0.5F);
            m.pose.rotateX(0.3F);
            Front.turned(m, 18, 0xFFC8642A, Mesh.COLOR, 0.15F, new float[][]{{r * 1.01F, r * 0.20F}, {r * 1.04F, r * 0.12F}, {r * 1.04F, -r * 0.12F}, {r * 1.01F, -r * 0.20F}});
            m.box(-0.03F, r * 0.9F, -0.03F, 0.03F, r * 1.5F, 0.03F, 0xFFCDBD9A, Mesh.COLOR, 0.0F);
         }
         case Toss.LODE -> {
            s.ball(r, 0xFF8E949E, Mesh.METAL, 0.3F);
            m.pose.rotateZ(0.5F);
            Front.turned(m, 18, 0xFFB3222E, Mesh.METAL, 0.45F, new float[][]{{0.0F, r * 1.03F}, {r * 0.40F, r * 0.95F}, {r * 0.74F, r * 0.72F}, {r * 0.94F, r * 0.42F}, {r * 0.94F, r * 0.42F}, {r * 0.90F, r * 0.40F}});
            m.pose.rotateZ((float)Math.PI);
            Front.turned(m, 18, 0xFF24519E, Mesh.METAL, 0.45F, new float[][]{{0.0F, r * 1.03F}, {r * 0.40F, r * 0.95F}, {r * 0.74F, r * 0.72F}, {r * 0.94F, r * 0.42F}, {r * 0.94F, r * 0.42F}, {r * 0.90F, r * 0.40F}});
         }
         default -> {
            s.ball(r, 0xFF6A707A, Mesh.METAL, 0.35F);
            for (int i = 0; i < 2; i++) {
               m.pose.rotateX((float)Math.PI * 0.5F * i);
               Front.turned(m, 18, 0xFF3A3E47, Mesh.METAL, 0.5F, new float[][]{{r * 1.0F, r * 0.16F}, {r * 1.05F, r * 0.10F}, {r * 1.05F, -r * 0.10F}, {r * 1.0F, -r * 0.16F}});
            }
         }
      }

      m.pop();
      m.texture(Blocks.texture());
      if (kind == Toss.STORM) {
         float glow = 0.7F + 0.3F * (float)Math.sin(this.clock * 23.0F + px);
         s.halo(x + (float)Math.sin(turn) * r * 1.4F, y + (float)Math.cos(turn) * r * 1.4F, 0.3F, 0.5F, Look.alpha(0xFFFFB04A, glow));
      }
   }

   private void body(Front s, Body b) {
      if (b.kind >= Toss.CLAY) {
         this.shot(s, b.kind, b.x, b.y, 1.0F, b.a, 1.0F - Math.min(1.0F, (Toss.FLOOR - b.y) / 120.0F));
         return;
      }

      Mesh m = s.solid;
      float hw = Front.units(b.hw);
      float hh = Front.units(b.hh);
      float x = s.x(b.x);
      float y = s.y(b.y);
      float worn = 1.0F - b.hp / b.most;
      int tint = Canvas.mix(-1, 0xFF8C8078, Math.max(0.0F, Math.min(1.0F, worn)));
      float above = Toss.FLOOR - b.y - b.hh;
      if (above < 30.0F) {
         s.pool(x + 0.1F, s.y(Toss.FLOOR) + 0.02F, 0.0F, hw + 0.55F, 1.0F, Look.alpha(0xFF000000, 0.55F * (1.0F - above / 30.0F)), true);
      }

      m.push();
      m.pose.translate(x, y, 0.0F).rotateZ(-b.a);
      switch (b.kind) {
         case Toss.CAGE -> this.beacon(s, hw, b.id);
         case Toss.WOOD -> {
            int block = hw > hh ? PLANK : LOG;
            s.brick(hw, hh, hw > hh ? 0.62F : 0.26F, 0.8F, block, block, block, tint);
            if (hw <= hh) {
               // Pfosten stehen zu zweit, vorn und hinten
               m.push();
               m.pose.translate(0.0F, 0.0F, 0.0F);
               m.box(-hw * 1.12F, -hh * 0.9F, -0.29F, hw * 1.12F, -hh * 0.9F + 0.10F, 0.29F, 0xFF3A3E47, Mesh.METAL, 0.5F);
               m.box(-hw * 1.12F, hh * 0.9F - 0.10F, -0.29F, hw * 1.12F, hh * 0.9F, 0.29F, 0xFF3A3E47, Mesh.METAL, 0.5F);
               m.pop();
            }
         }
         case Toss.STONE -> s.brick(hw, hh, 0.62F, 0.8F, BRICK, BRICK, BRICK, tint);
         default -> s.brick(hw, hh, 0.50F, 0.8F, ICE, ICE, ICE, Canvas.mix(0xFFF0FAFF, 0xFFB8C8D8, worn));
      }

      if (b.kind != Toss.CAGE && worn > 0.25F) {
         float z = b.kind == Toss.ICE ? 0.51F : b.kind == Toss.STONE ? 0.63F : hw > hh ? 0.63F : 0.27F;
         int crack = b.kind == Toss.ICE ? 0xFFF8FDFF : 0xFF241A14;
         this.crack(m, -hw * 0.7F, hh * 0.5F, hw * 0.1F, -hh * 0.1F, z, crack);
         if (worn > 0.6F) {
            this.crack(m, hw * 0.1F, -hh * 0.1F, hw * 0.75F, hh * 0.55F, z, crack);
            this.crack(m, hw * 0.1F, -hh * 0.1F, -hw * 0.05F, -hh * 0.85F, z, crack);
         }
      }

      m.pop();
      if (b.kind == Toss.CAGE) {
         float glow = 0.8F + 0.2F * (float)Math.sin(this.clock * 3.4F + b.id);
         s.halo(x, y, 0.5F, 1.5F, Look.alpha(0xFF4FD0F0, 0.60F * glow));
      }
   }

   private void crack(Mesh m, float ax, float ay, float bx, float by, float z, int color) {
      float dx = by - ay;
      float dy = ax - bx;
      float k = 0.025F / Math.max(0.01F, (float)Math.hypot(dx, dy));
      m.face(0.0F, 0.0F, 1.0F, color, Mesh.COLOR, 0.0F);
      m.corner(ax - dx * k, ay - dy * k, z);
      m.corner(ax + dx * k, ay + dy * k, z);
      m.corner(bx + dx * k, by + dy * k, z);
      m.corner(bx - dx * k, by - dy * k, z);
   }

   /** Leuchtfeuer: glimmender Kern in einem eisernen Rahmen. */
   private void beacon(Front s, float h, int id) {
      Mesh m = s.solid;
      float e = h * 0.20F;
      float pulse = 1.0F + 0.05F * (float)Math.sin(this.clock * 3.4F + id);
      float k = h * 0.56F * pulse;
      m.box(-k, -k, -k, k, k, k, 0xFF8DE6FA, Mesh.GLOW, 0.0F);
      m.box(-k * 0.7F, -k * 0.7F, -k * 1.02F, k * 0.7F, k * 0.7F, k * 1.02F, 0xFFE2FAFF, Mesh.GLOW, 0.0F);
      int iron = 0xFF4C515C;
      for (int sx = -1; sx <= 1; sx += 2) {
         for (int sz = -1; sz <= 1; sz += 2) {
            float x0 = sx < 0 ? -h : h - e;
            float z0 = sz < 0 ? -h : h - e;
            m.box(x0, -h, z0, x0 + e, h, z0 + e, iron, Mesh.METAL, 0.45F);
         }
      }

      for (int sy = -1; sy <= 1; sy += 2) {
         float y0 = sy < 0 ? -h : h - e;
         m.box(-h, y0, -h, h, y0 + e, -h + e, iron, Mesh.METAL, 0.45F);
         m.box(-h, y0, h - e, h, y0 + e, h, iron, Mesh.METAL, 0.45F);
         m.box(-h, y0, -h, -h + e, y0 + e, h, iron, Mesh.METAL, 0.45F);
         m.box(h - e, y0, -h, h, y0 + e, h, iron, Mesh.METAL, 0.45F);
      }
   }

   private static String trick(int kind) {
      return switch (kind) {
         case Toss.STORM -> Tx.t("Powder: tap in flight to set it off", "Pulver: im Flug tippen und zünden");
         case Toss.LODE -> Tx.t("Magnet: tap in flight to pull everything in", "Magnet: im Flug tippen, zieht alles an");
         default -> Tx.t("Iron: tap in flight to drop it", "Eisen: im Flug tippen und fallen lassen");
      };
   }

   private void hud(Ui ui) {
      Canvas c = ui.c;
      if (ui.iconButton(Ui.id("golemtoss-back"), Icon.BACK, 74.0F, 34.0F, 34.0F, Look.WHITE, 0x66060410)) {
         this.page = Page.LEVELS;
         return;
      }

      if (ui.iconButton(Ui.id("golemtoss-again"), Icon.REPEAT, 118.0F, 34.0F, 34.0F, Look.WHITE, 0x66060410)) {
         this.start(this.index);
         return;
      }

      Toss.Level l = this.toss.level;
      c.bold(17.0F, this.index + 1 + " · " + Tx.t(l.en(), l.de()), 148.0F, 40.0F, Look.WHITE);
      for (int i = 0; i < this.toss.cages; i++) {
         c.icon(i < this.toss.freed ? Icon.CHECK : Icon.FLAME, 780.0F - i * 24.0F, 34.0F, 19.0F, i < this.toss.freed ? 0xFF5BD37A : 0xFF8FE4FF);
      }

      if (this.toss.ready()) {
         String s = this.index == 0 && this.toss.next == 0 && !this.aiming ? Tx.t("Pull the catapult back and let go", "Zieh das Katapult zurück und lass los") : trick(this.toss.kind(this.toss.next));
         float w = Type.width(Face.TEXT, 13.5F, s);
         c.rect(W * 0.5F - w * 0.5F - 14.0F, 352.0F, w + 28.0F, 24.0F, 12.0F, 0x80060410);
         c.centered(Face.TEXT, 13.5F, s, W * 0.5F, 364.0F, Look.WHITE);
      }
   }

   private void levels(Ui ui) {
      Canvas c = ui.c;
      this.world(ui, 0.0F);
      c.rect(0.0F, 0.0F, W, H, 0.0F, 0x8C06080E);
      c.centered(Face.BOLD, 36.0F, "SIEGE SHOT", W * 0.5F, 46.0F, Look.WHITE);
      boolean on = com.vexor.phone.Data.flag(this.save(), "music", true);
      if (ui.iconButton(Ui.id("golemtoss-music"), on ? Icon.VOLUME : Icon.MUTE, 74.0F, 44.0F, 36.0F, Look.WHITE, 0x66060410)) {
         this.store("music", !on);
      }

      purse(c, shards(), 784.0F, 28.0F, 0.0F);
      for (int i = 0; i < Toss.LEVELS.length; i++) {
         float x = 122.0F + i % 5 * 122.0F;
         float y = 88.0F + i / 5 * 86.0F;
         boolean open = this.open(i);
         int id = Ui.id("golemtoss-level", i);
         boolean hit = ui.tap(id, x, y, 112.0F, 76.0F);
         c.push();
         c.scale(1.0F - ui.press(id) * 0.05F, x + 56.0F, y + 38.0F);
         c.rect(x, y, 112.0F, 76.0F, 18.0F, open ? 0xB3181B22 : 0x66181B22);
         c.stroke(x, y, 112.0F, 76.0F, 18.0F, 1.0F, open ? 0x40FFFFFF : 0x1AFFFFFF);
         if (open) {
            c.rect(x + 40.0F, y + 74.0F, 32.0F, 2.0F, 1.0F, LANDS[i / 5].low);
         }

         if (open) {
            c.centered(Face.BOLD, 26.0F, Integer.toString(i + 1), x + 56.0F, y + 28.0F, Look.WHITE);
            for (int k = 0; k < 3; k++) {
               c.icon(Icon.STAR, x + 36.0F + k * 20.0F, y + 56.0F, 15.0F, k < this.stars(i) ? 0xFFE9C25A : 0x33FFFFFF);
            }
         } else {
            c.icon(Icon.LOCK, x + 56.0F, y + 38.0F, 26.0F, 0x99FFFFFF);
         }

         c.pop();
         if (hit) {
            if (open) {
               this.start(i);
            } else {
               ui.toast(Tx.t("Finish the level before it first", "Schaff zuerst das Level davor"));
            }
         }
      }
   }

   private void endPage(Ui ui) {
      Canvas c = ui.c;
      this.endFor += ui.dt;
      float in = Ui.ease(this.endFor / 0.35F);
      ui.block(Ui.id("golemtoss-veil"), 0.0F, 0.0F, W, H - 22.0F);
      c.rect(0.0F, 0.0F, W, H, 0.0F, Look.alpha(0xFF05030F, 0.6F * in));
      c.push();
      c.alpha(in);
      c.translate(0.0F, (1.0F - in) * 50.0F);
      float m = W * 0.5F;
      c.rect(m - 190.0F, 62.0F, 380.0F, 262.0F, 30.0F, 0xE614161C);
      c.stroke(m - 190.0F, 62.0F, 380.0F, 262.0F, 30.0F, 1.0F, 0x33FFFFFF);
      c.centered(Face.BOLD, 26.0F, this.won ? Tx.t("Fortress destroyed", "Festung zerstört") : Tx.t("Some beacons still burn", "Ein paar Feuer brennen noch"), m, 98.0F, Look.WHITE);
      if (this.won) {
         for (int i = 0; i < 3; i++) {
            float k = Ui.ease((this.endFor - 0.25F - i * 0.22F) / 0.25F);
            boolean got = i < this.stars;
            c.icon(Icon.STAR, m + (i - 1) * 70.0F, 158.0F - (i == 1 ? 8.0F : 0.0F), got ? 58.0F * (1.4F - 0.4F * k) : 50.0F, got ? Look.alpha(0xFFFFD84A, k) : 0x33FFFFFF);
         }

         c.icon(Icon.CRYSTAL, m - 18.0F, 212.0F, 17.0F, 0xFF8FF0FF);
         c.bold(15.0F, "+" + this.earned, m - 5.0F, 217.4F, Look.WHITE);
      } else {
         c.centered(Face.TEXT, 16.0F, this.toss.freed + " / " + this.toss.cages, m, 150.0F, 0xCCFFFFFF);
         c.icon(Icon.FLAME, m, 192.0F, 34.0F, 0xFF8FE4FF);
      }

      boolean next = this.won && this.index + 1 < Toss.LEVELS.length;
      if (ui.button(Ui.id("golemtoss-list"), Tx.t("Levels", "Level"), Icon.GRID, m - 172.0F, 248.0F, 108.0F, 50.0F, Ui.SECONDARY, true)) {
         this.page = Page.LEVELS;
      } else if (ui.button(Ui.id("golemtoss-retry"), Tx.t("Again", "Nochmal"), Icon.REPEAT, m - 56.0F, 248.0F, 112.0F, 50.0F, next ? Ui.SECONDARY : Ui.PRIMARY, true)) {
         this.start(this.index);
      } else if (next && ui.button(Ui.id("golemtoss-next"), Tx.t("Next", "Weiter"), Icon.PLAY, m + 64.0F, 248.0F, 108.0F, 50.0F, Ui.PRIMARY, true)) {
         this.start(this.index + 1);
      }

      c.pop();
   }

   @Override
   public float toastBottom() {
      return 340.0F;
   }

}
