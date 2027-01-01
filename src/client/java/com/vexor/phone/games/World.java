package com.vexor.phone.games;

import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;

/** Aussehen einer Welt: Himmel, Licht und die Bloecke, aus denen Weg, Landschaft, Zuege und Hindernisse bestehen. */
final class World {
   private static final int STARS = 0;
   private static final int EMBERS = 1;
   private static final int AURORA = 2;
   private static final int CLOUDS = 3;
   private static final int RAYS = 4;
   private static final int SUN = 5;
   /** Was neben den Gleisen steht. */
   static final int MEADOW = 0;
   static final int CHERRY = 1;
   static final int NETHER = 2;
   static final int SNOW = 3;
   static final int REEF = 4;
   private static final World VALLEY = new World("SUN VALLEY", "SONNENTAL", SUN)
         .sky(0xFF2B79D8, 0xFF7FC2F5, 0xFFE4F4FB, 0xFF7FB661)
         .light(1.16F, 1.08F, 0.92F, 0.60F, 0.64F, 0.74F)
         .glow(0xFFFFD75A, 0xFF62E0FF)
         .ball(0xFFFFFDE8, 0xFFFFE380)
         .blocks("stone_bricks", "chiseled_stone_bricks", "cobblestone", "oak_planks", "oak_planks", "stone_bricks", "chiseled_stone_bricks", "iron_block", "smooth_stone", "stone", "gravel")
         .rails(MEADOW, 0xFF8FBFA6, 0xFF3FA7E8, 0xFFE8503A)
         .land("gravel", "spruce_planks", "grass_block_top", 0xFF93C95A, "grass_block_side", "dirt", "stone")
         .plants("oak_log", "oak_leaves", 0xFF7DBB45)
         .house("white_concrete", "bricks", "barrel_side", "barrel_top")
         .paint(0xFFE25A4C, 0xFF3F86D9, 0xFFF2B63F, 0xFF52B06E);
   private static final World VOID = new World("VOID", "LEERE", STARS)
         .sky(0xFF05030F, 0xFF1C0C42, 0xFF5B35A6, 0xFF0A0518)
         .light(1.02F, 0.94F, 1.12F, 0.50F, 0.42F, 0.72F)
         .glow(0xFFC792FF, 0xFF74E4FF)
         .ball(0xFFB79BFF, 0xFF3A1D7A)
         .blocks("deepslate_tiles", "chiseled_deepslate", "purpur_block", "amethyst_block", "purpur_block", "crying_obsidian", "obsidian", "purpur_block", "purpur_pillar_top", "end_stone", "end_stone_bricks");
   private static final World EMBER = new World("EMBER", "GLUT", EMBERS)
         .sky(0xFF150309, 0xFF5A1220, 0xFFE8673A, 0xFF1C0508)
         .light(1.18F, 0.90F, 0.72F, 0.62F, 0.40F, 0.38F)
         .glow(0xFFFFB04A, 0xFFFF6B5E)
         .ball(0xFFFFE2A0, 0xFFFF7A3C)
         .blocks("polished_blackstone_bricks", "chiseled_polished_blackstone", "nether_bricks", "magma", "red_nether_bricks", "gilded_blackstone", "blackstone", "red_nether_bricks", "crimson_planks", "netherrack", "shroomlight")
         .rails(NETHER, 0xFF8A2F28, 0xFFFF8A24, 0xFFFFB04A)
         .land("blackstone", "crimson_planks", "crimson_nylium", 0xFFFFFFFF, "crimson_nylium_side", "netherrack", "basalt_side")
         .plants("crimson_stem", "nether_wart_block", 0xFFFFFFFF)
         .house("polished_blackstone_bricks", "red_nether_bricks", "nether_bricks", "polished_blackstone_bricks")
         .paint(0xFF9C4A44, 0xFF6C6F7E, 0xFFD98A48);
   private static final World FROST = new World("FROST", "FROST", AURORA)
         .sky(0xFF04101F, 0xFF0F3B5C, 0xFF9ADDF2, 0xFF07182A)
         .light(0.98F, 1.04F, 1.12F, 0.52F, 0.62F, 0.78F)
         .glow(0xFF7DF0FF, 0xFFB5A6FF)
         .ball(0xFFF2FBFF, 0xFF8FB9D8)
         .blocks("packed_ice", "blue_ice", "snow", "blue_ice", "quartz_bricks", "quartz_bricks", "calcite", "spruce_planks", "stripped_spruce_log", "snow", "packed_ice")
         .rails(SNOW, 0xFF86B7D1, 0xFF8FDDF5, 0xFFE0566A)
         .land("andesite", "spruce_planks", "snow", 0xFFFFFFFF, "grass_block_snow", "dirt", "packed_ice")
         .plants("spruce_log", "spruce_leaves", 0xFF7FB08A)
         .house("spruce_planks", "snow", "barrel_side", "barrel_top")
         .paint(0xFFEFF6FB, 0xFF5F94D2, 0xFFD25560);
   private static final World GROVE = new World("GROVE", "HAIN", CLOUDS)
         .sky(0xFF123A66, 0xFF5B7FC0, 0xFFFFC7A3, 0xFF3B2B4D)
         .light(1.16F, 1.02F, 0.88F, 0.58F, 0.56F, 0.62F)
         .glow(0xFFFF9FC9, 0xFFFFE08A)
         .ball(0xFFFFF6D8, 0xFFFFD08A)
         .blocks("mossy_stone_bricks", "chiseled_stone_bricks", "stripped_cherry_log", "moss_block", "cherry_leaves", "cherry_log", "stripped_cherry_log", "cherry_planks", "cherry_planks", "moss_block", "cherry_leaves")
         .rails(CHERRY, 0xFFBE93B4, 0xFF63A9DC, 0xFFE4668F)
         .land("coarse_dirt", "cherry_planks", "moss_block", 0xFFFFFFFF, "dirt", "dirt", "mossy_stone_bricks")
         .plants("cherry_log", "cherry_leaves", 0xFFFFFFFF)
         .house("white_concrete", "stripped_cherry_log", "hay_block_side", "hay_block_top")
         .paint(0xFFF6EBDD, 0xFFF09CBC, 0xFF7CC4B6);
   private static final World TIDE = new World("TIDE", "TIEFSEE", RAYS)
         .sky(0xFF010F1C, 0xFF063F52, 0xFF35C2B4, 0xFF011019)
         .light(0.92F, 1.08F, 1.04F, 0.42F, 0.62F, 0.66F)
         .glow(0xFF6CFFD8, 0xFF5AB4FF)
         .ball(0xFFE4FFF6, 0xFF57D9C4)
         .blocks("dark_prismarine", "prismarine_bricks", "prismarine_bricks", "sea_lantern", "prismarine", "dark_prismarine", "sculk", "warped_planks", "oxidized_cut_copper", "prismarine", "warped_wart_block")
         .rails(REEF, 0xFF1C7D84, 0xFF4CF2D6, 0xFFFFC35A)
         .land("prismarine", "warped_planks", "sand", 0xFFBFE6E0, "sand", "sandstone", "dark_prismarine")
         .plants("tube_coral_block", "brain_coral_block", 0xFFFFFFFF)
         .house("prismarine_bricks", "dark_prismarine", "barrel_side", "barrel_top")
         .paint(0xFF3FA39C, 0xFF3E74BC, 0xFFDDAA4C);
   /** Reihenfolge im Laufspiel: auf Schienen durch fuenf Laender, am Ende hinaus ins Leere. */
   static final World[] ALL = {VALLEY, GROVE, EMBER, FROST, TIDE, VOID};
   private static final World[] SKIES = {VOID, EMBER, FROST, GROVE, TIDE};
   /** Weitere Korallen; angemeldet, damit sie im gemeinsamen Bild liegen. */
   static final int[] CORALS = {Blocks.of("tube_coral_block"), Blocks.of("brain_coral_block"), Blocks.of("bubble_coral_block"), Blocks.of("fire_coral_block"), Blocks.of("horn_coral_block")};
   /** Abendrot, Nacht, Morgen, Tag ueber der Landstrasse. */
   static final World[] HIGHWAY = {
      mood(0xFF1E2A4E, 0xFF8E5470, 0xFFE8A070, 1.14F, 0.86F, 0.66F, 0.48F, 0.45F, 0.56F),
      mood(0xFF04060E, 0xFF0B1324, 0xFF17233A, 0.40F, 0.47F, 0.70F, 0.27F, 0.31F, 0.45F),
      mood(0xFF33507F, 0xFFB48CA0, 0xFFF2CBA2, 1.06F, 0.92F, 0.80F, 0.49F, 0.50F, 0.58F),
      mood(0xFF2E70BE, 0xFF7BB0E0, 0xFFCFE2EE, 1.12F, 1.06F, 0.96F, 0.56F, 0.60F, 0.68F),
   };

   /** Nur Himmel und Licht, ohne eigene Bloecke. */
   static World mood(int top, int mid, int low, float r, float g, float b, float ar, float ag, float ab) {
      return new World("", "", CLOUDS).sky(top, mid, low, low).light(r, g, b, ar, ag, ab);
   }

   private final String en;
   private final String de;
   private final int air;
   int top;
   int mid;
   /** Farbe am Horizont; in ihr verschwindet die Ferne. */
   int low;
   int deep;
   final float[] sun = new float[3];
   final float[] ambient = new float[3];
   int accent;
   int accent2;
   private int ballLight;
   private int ballDark;
   int floor;
   int floorMark;
   int curb;
   int hurdle;
   int gate;
   int tower;
   int towerTop;
   int sled;
   int sledTop;
   int isle;
   int isleTop;
   /** Gleise und Landschaft statt der schwebenden Strasse. */
   boolean rails;
   int scene;
   /** Huegel am Horizont. */
   private int hills;
   /** Was in einem Graben fliesst. */
   int water;
   /** Farbe der Schranken. */
   int warn;
   int bed;
   int sleeper;
   int bank;
   int grass;
   int bankEdge;
   int bankSide;
   int rock;
   int trunk;
   int leaf;
   int leafTint;
   int wall;
   int roof;
   int crate;
   int crateTop;
   int body;
   int[] paints = {};

   private World(String en, String de, int air) {
      this.en = en;
      this.de = de;
      this.air = air;
   }

   String name() {
      return Tx.t(this.en, this.de);
   }

   private World sky(int top, int mid, int low, int deep) {
      this.top = top;
      this.mid = mid;
      this.low = low;
      this.deep = deep;
      return this;
   }

   private World light(float r, float g, float b, float ar, float ag, float ab) {
      this.sun[0] = r;
      this.sun[1] = g;
      this.sun[2] = b;
      this.ambient[0] = ar;
      this.ambient[1] = ag;
      this.ambient[2] = ab;
      return this;
   }

   private World glow(int one, int two) {
      this.accent = one;
      this.accent2 = two;
      return this;
   }

   private World ball(int light, int dark) {
      this.ballLight = light;
      this.ballDark = dark;
      return this;
   }

   private World blocks(String... n) {
      this.floor = Blocks.of(n[0]);
      this.floorMark = Blocks.of(n[1]);
      this.curb = Blocks.of(n[2]);
      this.hurdle = Blocks.of(n[3]);
      this.gate = Blocks.of(n[4]);
      this.tower = Blocks.of(n[5]);
      this.towerTop = Blocks.of(n[6]);
      this.sled = Blocks.of(n[7]);
      this.sledTop = Blocks.of(n[8]);
      this.isle = Blocks.of(n[9]);
      this.isleTop = Blocks.of(n[10]);
      return this;
   }

   private World rails(int scene, int hills, int water, int warn) {
      this.rails = true;
      this.scene = scene;
      this.hills = hills;
      this.water = water;
      this.warn = warn;
      this.body = Blocks.of("iron_block");
      return this;
   }

   private World land(String bed, String sleeper, String bank, int grass, String edge, String soil, String rock) {
      this.bed = Blocks.of(bed);
      this.sleeper = Blocks.of(sleeper);
      this.bank = Blocks.of(bank);
      this.grass = grass;
      this.bankEdge = Blocks.of(edge);
      this.bankSide = Blocks.of(soil);
      this.rock = Blocks.of(rock);
      return this;
   }

   private World plants(String trunk, String leaf, int tint) {
      this.trunk = Blocks.of(trunk);
      this.leaf = Blocks.of(leaf);
      this.leafTint = tint;
      return this;
   }

   private World house(String wall, String roof, String crate, String crateTop) {
      this.wall = Blocks.of(wall);
      this.roof = Blocks.of(roof);
      this.crate = Blocks.of(crate);
      this.crateTop = Blocks.of(crateTop);
      return this;
   }

   private World paint(int... colors) {
      this.paints = colors;
      return this;
   }

   /** Holt die Bloecke aller Welten; erst hier sind ihre Namen sicher angemeldet. */
   static void load() {
      Blocks.refresh();
   }

   static World at(int index) {
      return ALL[Math.floorMod(index, ALL.length)];
   }

   /** Reihenfolge im Flugspiel. */
   static World sky(int index) {
      return SKIES[Math.floorMod(index, SKIES.length)];
   }

   private static float noise(int n) {
      n = n * 0x2545F491 ^ n >>> 13;
      n = n * 0x5BD1E995 ^ n >>> 15;
      return (n & 0xFFFF) / 65535.0F;
   }

   /**
    * Der Himmel hinter der gerechneten Welt.
    *
    * @param horizon Hoehe des Horizonts auf dem Bildschirm
    * @param drift seitliche Verschiebung, wenn die Kamera mitgeht
    * @param land unten ist Land: Huegel am Horizont
    */
   void draw(Canvas c, float time, float horizon, float drift, boolean land) {
      float w = Canvas.W;
      c.vertical(0.0F, 0.0F, w, horizon * 0.62F + 1.0F, 0.0F, this.top, this.mid);
      c.vertical(0.0F, horizon * 0.62F, w, horizon * 0.38F + 1.0F, 0.0F, this.mid, this.low);
      c.vertical(0.0F, horizon, w, 150.0F, 0.0F, this.low, Canvas.mix(this.low, this.deep, 0.72F));
      c.vertical(0.0F, horizon + 149.0F, w, Canvas.H - horizon - 149.0F, 0.0F, Canvas.mix(this.low, this.deep, 0.72F), this.deep);
      if (this.air != CLOUDS && this.air != SUN) {
         this.stars(c, time, horizon, drift, this.air == STARS ? 74 : 34);
      }

      if (this.air == AURORA) {
         this.aurora(c, time, horizon);
      } else if (this.air == RAYS) {
         this.rays(c, time, horizon);
      }

      this.ball(c, horizon, drift);
      if (this.air == CLOUDS || this.air == SUN) {
         this.clouds(c, time, horizon, drift);
      }

      if (land && this.rails) {
         this.hills(c, horizon, drift);
      }

      if (this.air == EMBERS) {
         this.embers(c, time, horizon);
      }
   }

   /** Zwei Reihen eckiger Huegel, die sich im Dunst verlieren. */
   private void hills(Canvas c, float horizon, float drift) {
      for (int row = 0; row < 2; row++) {
         float wide = row == 0 ? 34.0F : 26.0F;
         int color = Canvas.mix(this.low, this.hills, row == 0 ? 0.42F : 0.78F);
         int n = (int)(Canvas.W / wide) + 5;

         for (int i = 0; i < n; i++) {
            float wave = 0.5F + 0.5F * (float)Math.sin(i * (row == 0 ? 0.62F : 0.83F) + row * 2.4F);
            float high = (row == 0 ? 26.0F + wave * 40.0F : 8.0F + wave * 24.0F) + Math.round(noise(i * 11 + row * 197) * 3.0F) * 5.0F;
            float x = i * wide - 2.0F * wide + drift * (row == 0 ? 0.3F : 0.55F);
            c.vertical(x, horizon - high, wide + 0.4F, high + 6.0F, 0.0F, color, Canvas.mix(color, this.low, 0.7F));
         }
      }
   }

   private void stars(Canvas c, float time, float horizon, float drift, int n) {
      for (int i = 0; i < n; i++) {
         float x = noise(i * 7 + 1) * (Canvas.W + 60.0F) - 30.0F + drift * 0.15F;
         float y = noise(i * 7 + 2) * horizon * 0.92F;
         float size = 0.6F + noise(i * 7 + 3) * 1.1F;
         float shine = 0.35F + 0.65F * Math.abs((float)Math.sin(time * (0.4F + noise(i * 7 + 4)) + i));
         c.circle(x, y, size, Look.alpha(i % 5 == 0 ? this.accent2 : 0xFFFFFFFF, shine * (1.0F - y / horizon * 0.75F)));
      }
   }

   private void ball(Canvas c, float horizon, float drift) {
      switch (this.air) {
         case STARS -> {
            float x = 292.0F + drift * 0.5F;
            float y = horizon - 118.0F;
            c.shadow(x - 40.0F, y - 40.0F, 80.0F, 80.0F, 40.0F, 60.0F, Look.alpha(this.accent, 0.42F));
            this.ring(c, x, y, 0.5F, 1.0F);
            c.diagonal(x - 40.0F, y - 40.0F, 80.0F, 80.0F, 40.0F, this.ballLight, this.ballDark);
            c.clip(0.0F, y, Canvas.W, 80.0F);
            this.ring(c, x, y, 0.0F, 0.5F);
            c.unclip();
         }
         case EMBERS -> {
            float x = 195.0F + drift * 0.5F;
            float y = horizon - 20.0F;
            c.shadow(x - 92.0F, y - 92.0F, 184.0F, 184.0F, 92.0F, 110.0F, Look.alpha(this.ballDark, 0.75F));
            c.vertical(x - 88.0F, y - 88.0F, 176.0F, 176.0F, 88.0F, this.ballLight, this.ballDark);
         }
         case AURORA -> {
            float x = 88.0F + drift * 0.5F;
            float y = horizon - 150.0F;
            c.shadow(x - 24.0F, y - 24.0F, 48.0F, 48.0F, 24.0F, 40.0F, Look.alpha(this.ballLight, 0.5F));
            c.diagonal(x - 24.0F, y - 24.0F, 48.0F, 48.0F, 24.0F, this.ballLight, this.ballDark);
         }
         case SUN -> {
            float x = 286.0F + drift * 0.5F;
            float y = horizon - 176.0F;
            c.shadow(x - 34.0F, y - 34.0F, 68.0F, 68.0F, 10.0F, 110.0F, Look.alpha(this.ballDark, 0.9F));
            c.rect(x - 32.0F, y - 32.0F, 64.0F, 64.0F, 0.0F, this.ballDark);
            c.rect(x - 24.0F, y - 24.0F, 48.0F, 48.0F, 0.0F, this.ballLight);
         }
         case CLOUDS -> {
            float x = 118.0F + drift * 0.5F;
            float y = horizon - 62.0F;
            c.shadow(x - 40.0F, y - 40.0F, 80.0F, 80.0F, 40.0F, 95.0F, Look.alpha(this.ballDark, 0.95F));
            c.vertical(x - 36.0F, y - 36.0F, 72.0F, 72.0F, 36.0F, this.ballLight, this.ballDark);
         }
         default -> {
            float x = 268.0F + drift * 0.5F;
            float y = horizon - 150.0F;
            c.shadow(x - 34.0F, y - 34.0F, 68.0F, 68.0F, 34.0F, 80.0F, Look.alpha(this.ballLight, 0.45F));
            c.vertical(x - 30.0F, y - 30.0F, 60.0F, 60.0F, 30.0F, this.ballLight, this.ballDark);
         }
      }
   }

   private void ring(Canvas c, float x, float y, float from, float to) {
      c.push();
      c.rotate(-18.0F, x, y);
      c.scale(1.0F, 0.26F, x, y);
      c.ring(x, y, 66.0F, 9.0F, 0.0F, 1.0F, Look.alpha(this.accent2, 0.5F));
      c.ring(x, y, 54.0F, 5.0F, 0.0F, 1.0F, Look.alpha(this.accent, 0.55F));
      c.pop();
   }

   private void embers(Canvas c, float time, float horizon) {
      for (int i = 0; i < 26; i++) {
         float speed = 16.0F + noise(i * 5) * 34.0F;
         float y = horizon * 1.1F - (time * speed + noise(i * 5 + 1) * 400.0F) % (horizon * 1.1F);
         float x = noise(i * 5 + 2) * Canvas.W + (float)Math.sin(time * 0.9F + i) * 14.0F;
         float s = 1.2F + noise(i * 5 + 3) * 1.8F;
         c.rect(x, y, s, s, 0.4F, Look.alpha(i % 3 == 0 ? 0xFFFFE08A : this.accent2, 0.75F * Math.min(1.0F, y / 60.0F)));
      }
   }

   private void aurora(Canvas c, float time, float horizon) {
      for (int i = 0; i < 26; i++) {
         float k = i / 25.0F;
         float x = k * (Canvas.W + 80.0F) - 40.0F;
         float wave = (float)Math.sin(time * 0.35F + k * 6.0F) * 26.0F + (float)Math.sin(time * 0.21F + k * 13.0F) * 12.0F;
         float height = 96.0F + 46.0F * (float)Math.sin(time * 0.5F + k * 9.0F);
         float y = horizon * 0.44F + wave;
         float a = 0.10F + 0.10F * (0.5F + 0.5F * (float)Math.sin(time * 0.8F + k * 17.0F));
         int color = Canvas.mix(0xFF5CFFC4, this.accent2, k);
         c.vertical(x - 12.0F, y - height, 25.0F, height, 0.0F, Look.alpha(color, 0.0F), Look.alpha(color, a * 1.6F));
         c.vertical(x - 12.0F, y, 25.0F, 26.0F, 0.0F, Look.alpha(color, a * 1.6F), Look.alpha(color, 0.0F));
      }
   }

   private void rays(Canvas c, float time, float horizon) {
      for (int i = 0; i < 6; i++) {
         float a = 0.05F + 0.05F * (float)Math.sin(time * 0.5F + i * 1.9F);
         c.push();
         c.rotate(-34.0F + i * 13.0F + (float)Math.sin(time * 0.17F + i) * 3.0F, 268.0F, horizon - 150.0F);
         c.vertical(268.0F - 13.0F, horizon - 150.0F, 26.0F, 420.0F, 0.0F, Look.alpha(this.ballLight, Math.max(0.0F, a) * 2.2F), Look.alpha(this.ballLight, 0.0F));
         c.pop();
      }
   }

   private void clouds(Canvas c, float time, float horizon, float drift) {
      for (int i = 0; i < 6; i++) {
         float speed = 3.0F + noise(i * 9) * 4.0F;
         float w = 60.0F + noise(i * 9 + 1) * 80.0F;
         float span = Canvas.W + 220.0F;
         float x = (noise(i * 9 + 2) * span + time * speed) % span - 160.0F + drift * 0.4F;
         float y = 40.0F + noise(i * 9 + 3) * horizon * 0.62F;
         int color = Look.alpha(0xFFFFFFFF, (this.air == SUN ? 0.62F : 0.34F) + 0.3F * noise(i * 9 + 4));
         // Eckige Wolken, wie sie zu Minecraft gehoeren
         c.rect(x, y, w, 13.0F, 0.0F, color);
         c.rect(x + w * 0.16F, y - 11.0F, w * 0.5F, 11.0F, 0.0F, color);
         c.rect(x + w * 0.3F, y + 13.0F, w * 0.55F, 8.0F, 0.0F, color);
      }
   }
}
