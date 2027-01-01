package com.vexor.phone.games;

import com.vexor.phone.games.Rift.Unit;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Mesh;
import com.vexor.phone.gfx.Tex;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;

/**
 * Das Schlachtfeld von RIFTKEEP: zwei Laender aus Minecraft-Bloecken, dazwischen ein leuchtender Abgrund, und alle Truppen als
 * Figuren aus Quadern. Gerechnet wird in {@link Rift} in Punkten; {@link #K} davon sind hier eine Einheit.
 */
final class RiftStage extends Table {
   static final float K = 20.0F;
   /** So viel groesser stehen die Figuren da, damit man sie auf dem kleinen Bildschirm gut erkennt. */
   static final float BIG = 1.38F;
   private static final int GRASS = Blocks.of("grass_block_top");
   private static final int PATH = Blocks.of("gravel");
   private static final int ASH = Blocks.of("blackstone");
   private static final int ROCK = Blocks.of("stone");
   private static final int BRICK = Blocks.of("stone_bricks");
   private static final int CARVED = Blocks.of("chiseled_stone_bricks");
   private static final int BLACK = Blocks.of("polished_blackstone_bricks");
   private static final int MAGMA = Blocks.of("magma");
   private static final int RED = Blocks.of("red_nether_bricks");
   private static final int PLANK = Blocks.of("dark_oak_planks");
   private static final int LOG = Blocks.of("stripped_dark_oak_log");
   private static final int TRUNK = Blocks.of("oak_log");
   private static final int LEAVES = Blocks.of("oak_leaves");
   private static final int MOSS = Blocks.of("mossy_stone_bricks");
   private static final int BASALT = Blocks.of("basalt_side");
   private static final int ICE = Blocks.of("packed_ice");
   private static final int OBSIDIAN = Blocks.of("crying_obsidian");
   private static final int STEEL = 0xFFB9C2CE;
   private static final int IRON = 0xFF7D8794;
   private static final int WOOD = 0xFF6E4A2C;
   private static final int SKIN = 0xFFC99570;
   private static final World DAY = World.mood(0xFF1A2230, 0xFF1A2230, 0xFF141A26, 1.16F, 1.06F, 0.90F, 0.47F, 0.50F, 0.60F);
   private final Map<Unit, float[]> ways = new IdentityHashMap<>();
   private final Vector3f at = new Vector3f();
   /** Wie rot die Figur gerade aufblitzt. */
   private float hurt;
   private int team;
   /** Die Landschaft liegt fertig auf der Grafikkarte; gebaut wird sie nur neu, wenn sich die Bloecke aendern. */
   private Mesh ground;
   private Mesh stains;
   private Tex blocks;
   private boolean whole;

   RiftStage(String label, float wide, float high) {
      super(label, wide, high);
   }

   static float wx(float x) {
      return (x - Rift.W * 0.5F) / K;
   }

   static float wz(float y) {
      return (y - Rift.H * 0.5F) / K;
   }

   static float rx(float x) {
      return x * K + Rift.W * 0.5F;
   }

   static float ry(float z) {
      return z * K + Rift.H * 0.5F;
   }

   Tex finish(float fogFrom, float fogTo) {
      float away = this.eye.distance(this.target);
      return this.end(DAY, DAY, 0.0F, away + fogFrom, away + fogTo, this.wide, this.high);
   }

   @Override
   void close() {
      super.close();
      if (this.ground != null) {
         this.ground.close();
         this.stains.close();
         this.ground = null;
      }
   }

   /** Beim Bauen der Landschaft alle Seiten, sonst nur die zur Kamera. */
   @Override
   void box(float x0, float y0, float z0, float x1, float y1, float z1, int side, int top, int color, float foot) {
      if (!this.whole) {
         super.box(x0, y0, z0, x1, y1, z1, side, top, color, foot);
         return;
      }

      this.across(x0, x1, y0, y1, z0, true, side, color, foot);
      this.across(x0, x1, y0, y1, z1, false, side, color, foot);
      this.along(z0, z1, y0, y1, x0, false, side, color, foot);
      this.along(z0, z1, y0, y1, x1, true, side, color, foot);
      this.top(x0, z0, x1, z1, y1, top, color);
   }

   // ------------------------------------------------------------ Gelaende

   void land(float time, int shrine, float pull, int ours) {
      if (this.ground == null || this.blocks != Blocks.texture()) {
         if (this.ground != null) {
            this.ground.close();
            this.stains.close();
         }

         Mesh solid = this.solid;
         Mesh light = this.light;
         float detail = this.detail;
         this.blocks = Blocks.texture();
         this.solid = new Mesh();
         this.solid.texture(this.blocks);
         this.light = new Mesh();
         this.detail = 0.0F;
         this.whole = true;
         this.build();
         this.whole = false;
         this.detail = detail;
         this.ground = this.solid.freeze("Riftkeep Land");
         this.stains = this.light.freeze("Riftkeep Schatten");
         this.solid = solid;
         this.light = light;
      }

      this.add(this.ground, this.view);
      this.stain(this.stains, this.view);
      this.rift(time);
      this.shrine(time, shrine, pull, ours);
   }

   private void build() {
      for (int side = 0; side < 2; side++) {
         float m = side == 0 ? 1.0F : -1.0F;
         boolean green = side == 0;
         int ground = green ? GRASS : ASH;
         int tone = green ? 0xFF8DB860 : 0xFFB6A6A4;
         float near = green ? 27.0F : -0.72F;
         float far = green ? 0.72F : -27.0F;
         this.top(-21.0F, near, 21.0F, far, 0.0F, ground, tone);
         // Wege: von den Uebergaengen zu den Tuermen und zur Burg
         int way = green ? 0xFFD8C7A6 : 0xFF8A7672;
         for (int i = 0; i < 3; i++) {
            float x = wx(Rift.CROSS[i]);
            float w = i == 1 ? 1.1F : 0.85F;
            this.strip(x - w, x + w, 0.9F * m, (i == 1 ? 11.2F : 7.0F) * m, 0.012F, way);
         }

         this.strip(wx(85.0F) - 0.85F, wx(305.0F) + 0.85F, 8.9F * m, 10.3F * m, 0.016F, way);
         for (int i = 0; i < 26; i++) {
            int h = hash(i * 71 + side * 977 + 5);
            float x = part(h, 1) * 19.0F - 9.5F;
            float z = (1.8F + part(h, 2) * 12.0F) * m;
            if (Math.abs(Math.abs(x) - 5.5F) < 1.7F || Math.abs(x) < 1.9F && Math.abs(z) < 11.0F) {
               continue;
            }

            if (green) {
               this.tuft(x, z, h);
            } else if (i % 3 == 0) {
               float s = 0.25F + part(h, 4) * 0.35F;
               this.top(x - s, z + s, x + s, z - s, 0.014F, MAGMA, 0xFFFFD0B0);
               this.pool(x, 0.03F, z, s * 3.0F, s * 3.0F, 0x66FF6A20, false);
            } else {
               float s = 0.18F + part(h, 4) * 0.22F;
               this.box(x - s, 0.0F, z + s, x + s, s * 1.3F, z - s, BASALT, BASALT, 0xFFC8BCBC, 0.6F);
            }
         }

         // Raender: Wald auf der einen, Basalt auf der anderen Seite
         for (int i = 0; i < 26; i++) {
            int h = hash(i * 131 + side * 313 + 11);
            float s = i % 2 == 0 ? -1.0F : 1.0F;
            float z = (1.9F + i / 2 * 1.9F + part(h, 1) * 0.8F) * m;
            float x = s * (11.0F + part(h, 2) * 3.4F);
            if (green) {
               this.tree(x, z, 1.0F + part(h, 3) * 0.5F, h);
            } else {
               float t = 1.2F + part(h, 3) * 3.2F;
               float w = 0.55F + part(h, 4) * 0.45F;
               this.box(x - w, 0.0F, z + w, x + w, t, z - w, BASALT, BASALT, 0xFFB9ACAE, 0.5F);
               this.box(x - w * 2.0F, 0.0F, z + w * 0.9F, x - w, t * 0.55F, z - w * 0.7F, BASALT, BASALT, 0xFFA89C9E, 0.5F);
            }
         }

         // Berge im Ruecken
         for (int i = 0; i < 12; i++) {
            int h = hash(i * 57 + side * 91 + 3);
            float x = -19.0F + i * 3.4F + part(h, 1);
            float z = (20.0F + part(h, 2) * 3.0F) * m;
            if (green) {
               this.tree(x, z, 1.5F + part(h, 3) * 0.9F, h);
               continue;
            }

            float t = 1.6F + part(h, 3) * 5.0F;
            this.box(x - 1.9F, 0.0F, z + 1.5F, x + 1.9F, t, z - 1.5F, ASH, ASH, 0xFF8F8386, 0.55F);
         }
      }

      // Waende des Abgrunds und die Uebergaenge
      float e = 0.72F;
      this.across(-21.0F, 21.0F, -3.2F, 0.0F, -e, true, OBSIDIAN, 0xFFC9B6E8, 1.0F);
      this.across(-21.0F, 21.0F, -3.2F, 0.0F, e, false, OBSIDIAN, 0xFFC9B6E8, 1.0F);
      this.flat(-21.0F, e, 21.0F, -e, -3.2F, 0xFF7C3CF2, Mesh.GLOW);
      for (int i = 0; i < 3; i++) {
         this.bridge(i);
      }
   }

   private void strip(float x0, float x1, float a, float b, float y, int color) {
      this.top(x0, Math.max(a, b), x1, Math.min(a, b), y, PATH, color);
   }

   private void tuft(float x, float z, int h) {
      int c = mixed(0xFF5F8F3C, 0xFF8FC257, part(h, 5));
      Mesh m = this.solid;
      for (int i = 0; i < 3; i++) {
         float dx = (part(h, 6 + i) - 0.5F) * 0.5F;
         m.box(x + dx - 0.035F, 0.0F, z - 0.035F + i * 0.1F, x + dx + 0.035F, 0.22F + part(h, 9 + i) * 0.2F, z + 0.035F + i * 0.1F, c, Mesh.COLOR, 0.0F);
      }
   }

   private void tree(float x, float z, float s, int h) {
      this.pool(x + 0.5F, 0.02F, z - 0.3F, 1.9F * s, 1.6F * s, 0x80000000, true);
      this.box(x - 0.22F, 0.0F, z + 0.22F, x + 0.22F, 1.3F * s, z - 0.22F, TRUNK, TRUNK, 0xFFE8DCD0, 0.6F);
      int leaf = mixed(0xFF5E9440, 0xFF7FB04C, part(h, 7));
      this.box(x - 1.05F * s, 1.1F * s, z + 1.05F * s, x + 1.05F * s, 2.0F * s, z - 1.05F * s, LEAVES, LEAVES, leaf, 0.7F);
      this.box(x - 0.62F * s, 2.0F * s, z + 0.62F * s, x + 0.62F * s, 2.7F * s, z - 0.62F * s, LEAVES, LEAVES, dim(leaf, 1.12F), 0.9F);
   }

   private void rift(float time) {
      for (int i = 0; i < 22; i++) {
         float x = -20.0F + i * 1.95F;
         float beat = 0.6F + 0.4F * (float)Math.sin(time * 1.7F + i * 1.3F);
         this.halo(x, -1.1F, 0.0F, 2.1F, Canvas.mix(0x00A060FF, 0x8CB070FF, beat));
      }

      for (int i = 0; i < 18; i++) {
         float k = (time * (0.16F + i % 5 * 0.03F) + i * 0.618F) % 1.0F;
         float x = part(hash(i * 19 + 7), 1) * 24.0F - 12.0F;
         boolean covered = false;
         for (int b = 0; b < 3; b++) {
            covered |= Math.abs(x - wx(Rift.CROSS[b])) < Rift.WIDE[b] / K + 0.2F;
         }

         if (!covered) {
            this.halo(x + (float)Math.sin(time + i) * 0.2F, -2.0F + k * 4.2F, 0.0F, 0.13F, Canvas.mix(0xFFE6CCFF, 0x00B080FF, k));
         }
      }
   }

   private void bridge(int i) {
      float x = wx(Rift.CROSS[i]);
      float w = Rift.WIDE[i] / K;
      boolean stone = i == 1;
      this.box(x - w, -0.34F, 1.25F, x + w, 0.05F, -1.25F, stone ? BRICK : PLANK, stone ? BRICK : PLANK, stone ? 0xFFE6E2F0 : 0xFFE2CDB8, 1.0F);
      for (int s = -1; s <= 1; s += 2) {
         for (int k = -1; k <= 1; k += 2) {
            float px = x + s * (w - 0.08F);
            float pz = k * 1.12F;
            this.box(px - 0.13F, 0.05F, pz + 0.13F, px + 0.13F, 0.8F, pz - 0.13F, stone ? CARVED : LOG, stone ? BRICK : LOG, stone ? 0xFFE6E2F0 : 0xFFE2CDB8, 0.8F);
         }

         float px = x + s * (w - 0.08F);
         this.box(px - 0.06F, 0.42F, 1.0F, px + 0.06F, 0.54F, -1.0F, stone ? BRICK : LOG, stone ? BRICK : LOG, stone ? 0xFFD2CEE0 : 0xFFCDB49C, 1.0F);
      }
   }

   private void shrine(float time, int owner, float pull, int ours) {
      int color = owner < 0 ? 0xFFE4DDF8 : owner == ours ? RiftkeepApp.OURS : RiftkeepApp.THEIRS;
      float beat = 0.5F + 0.5F * (float)Math.sin(time * 3.0F);
      this.disc(0.0F, 0.07F, 0.0F, 1.05F, 1.18F, 32, 0x80FFFFFF);
      if (Math.abs(pull) > 0.02F) {
         this.disc(0.0F, 0.075F, 0.0F, 0.0F, 1.05F * Math.abs(pull), 28, (pull > 0.0F == (ours == 0) ? RiftkeepApp.OURS : RiftkeepApp.THEIRS) & 0xFFFFFF | 0x66000000);
      }

      this.crystal(0.0F, 1.55F + beat * 0.1F, 0.0F, 0.34F, 0.62F, time * 0.9F, color);
      this.halo(0.0F, 1.55F, 0.0F, 1.7F + beat * 0.3F, color & 0xFFFFFF | 0x99000000);
      this.pool(0.0F, 0.08F, 0.0F, 2.0F, 2.0F, color & 0xFFFFFF | 0x73000000, false);
   }

   // ------------------------------------------------------------ Bauwerke

   private int team(int side, int ours) {
      return side == ours ? RiftkeepApp.OURS : RiftkeepApp.THEIRS;
   }

   void tower(float x, float z, int side, boolean keep, float struck, float hurt, float time, int ours) {
      int c = this.team(side, ours);
      int wall = side == 0 ? BRICK : BLACK;
      int trim = side == 0 ? CARVED : RED;
      int tone = Canvas.mix(side == 0 ? 0xFFF0EDE6 : 0xFFE2D6D8, 0xFFFF7A6A, hurt * 0.55F);
      float front = z > 0.0F ? -1.0F : 1.0F;
      if (!keep) {
         this.pool(x + 0.6F, 0.03F, z - 0.3F, 2.2F, 1.9F, 0x8C000000, true);
         this.box(x - 1.12F, 0.0F, z + 1.12F, x + 1.12F, 0.42F, z - 1.12F, wall, wall, dim(tone, 0.9F), 0.7F);
         this.box(x - 0.86F, 0.42F, z + 0.86F, x + 0.86F, 2.15F, z - 0.86F, wall, wall, tone, 0.85F);
         this.box(x - 1.06F, 2.15F, z + 1.06F, x + 1.06F, 2.5F, z - 1.06F, trim, wall, tone, 1.0F);
         this.crown(x, 2.5F, z, 1.06F, 0.34F, wall, tone);
         this.banner(x, 1.95F, z + 0.87F * front, 0.36F, 1.15F, front, c, time + x);
         this.crystal(x, 3.35F + 0.07F * (float)Math.sin(time * 2.0F + x), z, 0.3F, 0.55F, time * 1.2F, c);
         this.halo(x, 3.35F, z, 1.5F + struck * 0.9F, c & 0xFFFFFF | 0xA6000000);
         return;
      }

      this.pool(x + 0.8F, 0.03F, z - 0.4F, 3.3F, 2.8F, 0x99000000, true);
      this.box(x - 1.75F, 0.0F, z + 1.5F, x + 1.75F, 0.4F, z - 1.5F, wall, wall, dim(tone, 0.88F), 0.7F);
      this.box(x - 1.35F, 0.4F, z + 1.15F, x + 1.35F, 2.0F, z - 1.15F, wall, wall, tone, 0.85F);
      this.crown(x, 2.0F, z, 1.35F, 0.3F, wall, tone);
      for (int i = 0; i < 4; i++) {
         float tx = x + (i % 2 == 0 ? -1.4F : 1.4F);
         float tz = z + (i < 2 ? -1.15F : 1.15F);
         this.box(tx - 0.42F, 0.0F, tz + 0.42F, tx + 0.42F, 2.75F, tz - 0.42F, wall, wall, tone, 0.75F);
         this.crown(tx, 2.75F, tz, 0.5F, 0.26F, trim, tone);
         this.lamp(tx - 0.1F, 2.05F, tz + 0.44F, tx + 0.1F, 2.35F, tz - 0.44F, side == 0 ? 0xFFFFE0A0 : 0xFFFFA060);
      }

      this.box(x - 0.72F, 2.0F, z + 0.72F, x + 0.72F, 3.7F, z - 0.72F, wall, wall, tone, 0.9F);
      this.box(x - 0.88F, 3.7F, z + 0.88F, x + 0.88F, 3.98F, z - 0.88F, trim, wall, tone, 1.0F);
      this.crown(x, 3.98F, z, 0.88F, 0.28F, wall, tone);
      Mesh m = this.solid;
      float f = z + 1.17F * front;
      this.panel(x - 0.45F, 0.1F, x + 0.45F, 1.3F, f, front, 0xFF1A1210, Mesh.COLOR);
      this.banner(x - 0.95F, 1.85F, f, 0.26F, 1.1F, front, c, time);
      this.banner(x + 0.95F, 1.85F, f, 0.26F, 1.1F, front, c, time + 1.0F);
      this.crystal(x, 5.0F + 0.1F * (float)Math.sin(time * 1.8F), z, 0.46F, 0.85F, time, c);
      this.halo(x, 5.0F, z, 2.4F + struck * 1.2F, c & 0xFFFFFF | 0xB3000000);
      m.texture(Blocks.texture());
   }

   /** Zinnen ringsum. */
   private void crown(float x, float y, float z, float r, float h, int block, int tone) {
      float w = r * 0.28F;
      for (int i = -1; i <= 1; i++) {
         for (int k = -1; k <= 1; k++) {
            if (i != 0 || k != 0) {
               float cx = x + i * (r - w);
               float cz = z + k * (r - w);
               this.box(cx - w, y, cz + w, cx + w, y + h, cz - w, block, block, tone, 1.0F);
            }
         }
      }
   }

   private void banner(float x, float y, float z, float w, float h, float dir, int color, float time) {
      Mesh m = this.solid;
      m.face(0.0F, 0.0F, dir, dim(color, 0.86F), Mesh.COLOR, 0.15F);
      for (int i = 0; i < 4; i++) {
         float a = h * i / 4.0F;
         float b = h * (i + 1) / 4.0F;
         float za = z + dir * (0.03F + 0.05F * (i / 4.0F) * (1.0F + (float)Math.sin(time * 2.6F + i)));
         float zb = z + dir * (0.03F + 0.05F * ((i + 1) / 4.0F) * (1.0F + (float)Math.sin(time * 2.6F + i + 1)));
         float d = w * dir;
         m.corner(x - d, y - a, za);
         m.corner(x - d, y - b, zb);
         m.corner(x + d, y - b, zb);
         m.corner(x + d, y - a, za);
      }

      this.box(x - w - 0.06F, y, z + 0.06F, x + w + 0.06F, y + 0.09F, z - 0.06F, LOG, LOG, 0xFFFFFFFF, 1.0F);
   }

   /** Was von einem gefallenen Bauwerk bleibt. */
   void ruin(float x, float z, int side, boolean keep, float time) {
      int wall = side == 0 ? BRICK : BLACK;
      float s = keep ? 1.5F : 1.0F;
      this.pool(x, 0.03F, z, 2.0F * s, 1.8F * s, 0x8C000000, true);
      for (int i = 0; i < 9; i++) {
         int h = hash(i * 23 + side * 7 + (int)(x * 10.0F));
         float px = x + (part(h, 1) - 0.5F) * 2.2F * s;
         float pz = z + (part(h, 2) - 0.5F) * 2.0F * s;
         float r = 0.18F + part(h, 3) * 0.3F;
         this.box(px - r, 0.0F, pz + r, px + r, r * (0.7F + part(h, 4) * 1.6F), pz - r, wall, wall, 0xFFB9B0AC, 0.6F);
      }

      for (int i = 0; i < 4; i++) {
         float k = (time * 0.22F + i * 0.25F) % 1.0F;
         this.light.face(0.0F, 0.0F, 1.0F, 0, Mesh.HALO, 1.0F);
         this.smoke(x + (float)Math.sin(i * 2.4F + time * 0.3F) * 0.5F, 0.5F + k * 2.6F, z, 0.4F + k * 1.0F, Canvas.mix(0x99201A1C, 0x00201A1C, k));
      }
   }

   private void smoke(float x, float y, float z, float r, int color) {
      Mesh m = this.light;
      float ax = this.right.x * r;
      float ay = this.right.y * r;
      float az = this.right.z * r;
      float bx = this.up.x * r;
      float by = this.up.y * r;
      float bz = this.up.z * r;
      m.face(0.0F, 0.0F, 1.0F, color, Mesh.HALO, 1.0F);
      m.corner(x - ax + bx, y - ay + by, z - az + bz, -1.0F, 1.0F);
      m.corner(x - ax - bx, y - ay - by, z - az - bz, -1.0F, -1.0F);
      m.corner(x + ax - bx, y + ay - by, z + az - bz, 1.0F, -1.0F);
      m.corner(x + ax + bx, y + ay + by, z + az + bz, 1.0F, 1.0F);
   }

   // ------------------------------------------------------------ Truppen

   static float tall(int card) {
      return switch (card) {
         case Rift.MOSSBACK -> 3.1F;
         case Rift.THORNLINGS -> 1.55F;
         case Rift.RAMBEETLE -> 2.1F;
         case Rift.MOTHS -> 2.6F;
         case Rift.CINDERTOAD -> 2.9F;
         case Rift.STORMRAY -> 3.2F;
         case Rift.SPOREPOT -> 1.9F;
         case Rift.LANTERN -> 4.1F;
         case Rift.HEART -> 6.1F;
         default -> 2.35F;
      };
   }

   /** Eine Truppe an ihrem Platz; die Blickrichtung ergibt sich aus Weg und Ziel. */
   void unit(Unit u, float time, float dt, int ours) {
      float x = wx(u.x);
      float z = wz(u.y);
      float[] way = this.ways.computeIfAbsent(u, k -> new float[]{k.side == 0 ? 180.0F : 0.0F, k.x, k.y});
      float want = way[0];
      boolean strikes = u.target != null && Math.hypot(u.target.x - u.x, u.target.y - u.y) - u.what.size() - u.target.what.size() <= u.what.range() + 2.0F;
      float dx = strikes ? u.target.x - u.x : u.x - way[1];
      float dy = strikes ? u.target.y - u.y : u.y - way[2];
      if (Math.hypot(dx, dy) > (strikes ? 1.0 : 0.15)) {
         want = (float)Math.toDegrees(Math.atan2(dx, dy));
      }

      way[1] = u.x;
      way[2] = u.y;
      float turn = (want - way[0]) % 360.0F;
      turn = turn > 180.0F ? turn - 360.0F : turn < -180.0F ? turn + 360.0F : turn;
      way[0] += turn * (1.0F - (float)Math.exp(-dt * 11.0F));
      float rise = u.rise > 0.0F ? Math.max(0.0F, 1.0F - u.rise / 0.9F) : 1.0F;
      float s = u.what.size() / K;
      this.pool(x + (u.flies() ? 0.5F : 0.12F), 0.05F, z - (u.flies() ? 0.3F : 0.08F), s * 1.7F, s * 1.35F, u.flies() ? 0x66000000 : 0x99000000, true);
      if (!u.house()) {
         this.disc(x, 0.055F, z, s * 0.92F, s * 1.08F, 22, this.team(u.side, ours) & 0xFFFFFF | 0xBF000000);
      }

      float pop = rise >= 1.0F ? 1.0F : 0.2F + 0.8F * rise + 0.25F * (float)Math.sin(Math.PI * rise);
      float lift = u.flies() ? 1.55F + 0.14F * (float)Math.sin(time * 3.2F + u.id) : 0.0F;
      Mesh m = this.solid;
      m.push();
      m.pose.translate(x, lift + (1.0F - rise) * 2.2F * (u.house() ? 0.0F : 1.0F), z).rotateY((float)Math.toRadians(way[0])).scale(pop * (u.house() ? 1.1F : BIG));
      this.model(u.card, this.team(u.side, ours), u.stride / K, u.struck, u.hurt, time + u.id * 0.7F);
      m.pop();
      if (u.rooted > 0.0F) {
         this.roots(x, z, s * 1.3F, 1.0F);
      }
   }

   void tidy(List<Unit> alive) {
      if (this.ways.size() > alive.size() + 20) {
         this.ways.keySet().removeIf(u -> !alive.contains(u));
      }
   }

   private int paint(int c) {
      return this.hurt > 0.0F ? Canvas.mix(c, 0xFFFF5A48, this.hurt * 0.6F) : c;
   }

   private void b(float x0, float y0, float z0, float x1, float y1, float z1, int color) {
      this.solid.box(x0, y0, z0, x1, y1, z1, this.paint(color), Mesh.COLOR, 0.0F);
   }

   private void steel(float x0, float y0, float z0, float x1, float y1, float z1, int color, float rough) {
      this.solid.box(x0, y0, z0, x1, y1, z1, this.paint(color), Mesh.METAL, rough);
   }

   private void glow(float x0, float y0, float z0, float x1, float y1, float z1, int color) {
      this.solid.box(x0, y0, z0, x1, y1, z1, color, Mesh.GLOW, 0.0F);
   }

   private void rock(float cx, float cy, float cz, float hw, float hh, float hd, int block, int color) {
      Mesh m = this.solid;
      m.push();
      m.pose.translate(cx, cy, cz);
      this.brick(hw, hh, hd, 0.7F, block, block, block, this.paint(color));
      m.pop();
   }

   private Mesh joint(float x, float y, float z, float rx, float ry, float rz) {
      Mesh m = this.solid;
      m.push();
      m.pose.translate(x, y, z).rotateY(ry).rotateX(rx).rotateZ(rz);
      return m;
   }

   /** Lichthof an einer Stelle der Figur. */
   private void shineAt(float x, float y, float z, float r, int color) {
      this.solid.pose.transformPosition(x, y, z, this.at);
      this.halo(this.at.x, this.at.y, this.at.z, r, color);
   }

   /** Schaut nach +z. Auch fuer die Bilder auf den Karten. */
   void model(int card, int team, float stride, float strike, float hurt, float time) {
      this.hurt = hurt;
      this.team = team;
      float step = (float)Math.sin(stride * 5.2F);
      float hit = (float)Math.sin(Math.min(1.0F, strike) * Math.PI);
      switch (card) {
         case Rift.MOSSBACK -> this.golem(step, hit, time);
         case Rift.THORNLINGS -> this.runner(step, hit, time);
         case Rift.REEDSHOT -> this.archer(step, hit);
         case Rift.RAMBEETLE -> this.ram(stride, hit);
         case Rift.MOTHS -> this.bat(hit, time);
         case Rift.CINDERTOAD -> this.thrower(step, hit, time);
         case Rift.SHELLGUARD -> this.guard(step, hit);
         case Rift.STORMRAY -> this.drake(hit, time);
         case Rift.SPOREPOT -> this.turret(hit);
         case Rift.HAILFALL -> this.hail(time);
         case Rift.ROOTSNARE -> this.trap();
         case Rift.WELLKEEPER -> this.healer(step, hit, time);
         default -> {
         }
      }

      this.hurt = 0.0F;
      this.solid.texture(Blocks.texture());
   }

   private void legs(float step, float w, float top, int cloth, int boot) {
      for (int s = -1; s <= 1; s += 2) {
         Mesh m = this.joint(s * w, top, 0.0F, step * s * 0.75F, 0.0F, 0.0F);
         this.b(-w * 0.82F, -top * 0.62F, -0.1F, w * 0.82F, 0.02F, 0.1F, cloth);
         this.b(-w * 0.95F, -top, -0.11F, w * 0.95F, -top * 0.6F, 0.14F, boot);
         m.pop();
      }
   }

   private void runner(float step, float hit, float time) {
      int cloth = 0xFF2F3339;
      this.solid.push();
      this.solid.pose.scale(0.82F).rotateX(0.16F);
      this.legs(step, 0.11F, 0.44F, 0xFF3B4048, 0xFF1E2126);
      this.b(-0.24F, 0.42F, -0.14F, 0.24F, 0.9F, 0.14F, cloth);
      this.b(-0.26F, 0.5F, -0.155F, 0.26F, 0.58F, 0.155F, 0xFF6B4A2E);
      // Halstuch in der Farbe der Mannschaft, das im Lauf flattert
      this.b(-0.25F, 0.84F, -0.17F, 0.25F, 0.98F, 0.17F, this.team);
      Mesh m = this.joint(0.1F, 0.92F, -0.15F, 0.9F + 0.3F * (float)Math.sin(time * 9.0F), 0.0F, 0.0F);
      this.b(-0.07F, -0.5F, -0.025F, 0.07F, 0.0F, 0.025F, this.team);
      m.pop();
      this.b(-0.17F, 0.95F, -0.16F, 0.17F, 1.28F, 0.17F, cloth);
      this.b(-0.12F, 1.0F, 0.15F, 0.12F, 1.17F, 0.185F, 0xFF101215);
      for (int s = -1; s <= 1; s += 2) {
         m = this.joint(s * 0.31F, 0.86F, 0.0F, -0.5F - step * s * 0.7F - hit * 1.3F, 0.0F, 0.0F);
         this.b(-0.07F, -0.4F, -0.07F, 0.07F, 0.03F, 0.07F, 0xFF3B4048);
         this.steel(-0.022F, -0.44F, 0.03F, 0.022F, -0.38F, 0.5F, STEEL, 0.25F);
         m.pop();
      }

      this.solid.pop();
   }

   private void archer(float step, float hit) {
      this.legs(step, 0.12F, 0.56F, 0xFF4B3B2A, 0xFF2E2219);
      this.b(-0.25F, 0.54F, -0.15F, 0.25F, 1.12F, 0.15F, 0xFF3F5A3A);
      this.b(-0.27F, 0.5F, -0.165F, 0.27F, 0.76F, 0.165F, 0xFF354C31);
      this.b(-0.275F, 0.74F, -0.17F, 0.275F, 0.81F, 0.17F, 0xFF6B4A2E);
      this.b(-0.28F, 1.02F, -0.18F, 0.28F, 1.16F, 0.18F, this.team);
      // Kapuze
      this.b(-0.16F, 1.14F, -0.15F, 0.16F, 1.44F, 0.15F, SKIN);
      this.b(-0.2F, 1.2F, -0.2F, 0.2F, 1.52F, 0.05F, 0xFF3F5A3A);
      this.b(-0.2F, 1.42F, -0.2F, 0.2F, 1.54F, 0.19F, 0xFF3F5A3A);
      // Koecher
      Mesh m = this.joint(0.08F, 1.0F, -0.22F, 0.0F, 0.0F, 0.35F);
      this.b(-0.07F, -0.3F, -0.06F, 0.07F, 0.2F, 0.06F, 0xFF6B4A2E);
      this.b(-0.05F, 0.2F, -0.04F, 0.05F, 0.36F, 0.04F, 0xFFE8E2D0);
      m.pop();
      // Bogenarm nach vorn
      m = this.joint(-0.32F, 1.04F, 0.0F, -1.5F, 0.0F, 0.0F);
      this.b(-0.065F, -0.48F, -0.065F, 0.065F, 0.04F, 0.065F, 0xFF4B3B2A);
      m.pop();
      for (int i = -3; i <= 3; i++) {
         float y = 1.06F + i * 0.15F;
         float z = 0.56F - i * i * 0.026F;
         this.b(-0.345F, y - 0.085F, z - 0.03F, -0.295F, y + 0.085F, z + 0.03F, 0xFF8A5A32);
      }

      float pull = 1.0F - hit;
      this.b(-0.325F, 0.58F, 0.3F - pull * 0.16F, -0.315F, 1.54F, 0.31F - pull * 0.16F, 0xFFE9E4D6);
      this.b(-0.33F, 1.05F, 0.14F, -0.31F, 1.07F, 0.14F + 0.62F * pull, 0xFFCDB48A);
      m = this.joint(0.32F, 1.04F, 0.0F, -1.2F, -0.7F, 0.0F);
      this.b(-0.065F, -0.42F, -0.065F, 0.065F, 0.04F, 0.065F, 0xFF4B3B2A);
      m.pop();
   }

   private void guard(float step, float hit) {
      this.solid.push();
      this.solid.pose.scale(1.08F);
      this.legs(step * 0.8F, 0.14F, 0.52F, IRON, 0xFF555F6B);
      this.steel(-0.3F, 0.5F, -0.19F, 0.3F, 1.1F, 0.19F, IRON, 0.42F);
      this.b(-0.17F, 0.34F, 0.18F, 0.17F, 1.0F, 0.225F, this.team);
      this.b(-0.17F, 0.34F, -0.225F, 0.17F, 1.0F, -0.18F, this.team);
      this.steel(-0.44F, 0.94F, -0.19F, -0.27F, 1.16F, 0.19F, STEEL, 0.35F);
      this.steel(0.27F, 0.94F, -0.19F, 0.44F, 1.16F, 0.19F, STEEL, 0.35F);
      // Helm mit Sehschlitz und Kamm
      this.steel(-0.185F, 1.12F, -0.185F, 0.185F, 1.5F, 0.185F, STEEL, 0.35F);
      this.b(-0.14F, 1.29F, 0.175F, 0.14F, 1.335F, 0.2F, 0xFF0E1013);
      this.b(-0.02F, 1.14F, 0.175F, 0.02F, 1.3F, 0.2F, 0xFF0E1013);
      this.b(-0.035F, 1.48F, -0.2F, 0.035F, 1.64F, 0.14F, this.team);
      // Turmschild
      Mesh m = this.joint(-0.24F, 0.8F, 0.36F + hit * 0.1F, 0.0F, 0.18F, 0.0F);
      this.steel(-0.3F, -0.58F, -0.04F, 0.3F, 0.46F, 0.04F, STEEL, 0.4F);
      this.b(-0.24F, -0.52F, 0.035F, 0.24F, 0.4F, 0.055F, dim(this.team, 0.82F));
      this.steel(-0.035F, -0.52F, 0.05F, 0.035F, 0.4F, 0.085F, STEEL, 0.3F);
      this.steel(-0.24F, -0.03F, 0.05F, 0.24F, 0.05F, 0.085F, STEEL, 0.3F);
      m.pop();
      m = this.joint(0.4F, 1.02F, 0.0F, -0.7F - hit * 1.2F, 0.0F, 0.0F);
      this.steel(-0.08F, -0.46F, -0.08F, 0.08F, 0.04F, 0.08F, IRON, 0.42F);
      this.b(-0.03F, -0.48F, -0.1F, 0.03F, -0.42F, 0.18F, WOOD);
      this.steel(-0.04F, -0.485F, 0.18F, 0.04F, -0.415F, 0.86F, STEEL, 0.22F);
      m.pop();
      this.solid.pop();
   }

   private void healer(float step, float hit, float time) {
      int robe = 0xFFE9E4D8;
      float sway = step * 0.03F;
      this.b(-0.3F, 0.02F, -0.24F + sway, 0.3F, 0.4F, 0.24F + sway, dim(robe, 0.82F));
      this.b(-0.26F, 0.38F, -0.2F, 0.26F, 0.8F, 0.2F, dim(robe, 0.92F));
      this.b(-0.24F, 0.78F, -0.16F, 0.24F, 1.18F, 0.16F, robe);
      this.b(-0.1F, 0.06F, 0.2F, 0.1F, 1.1F, 0.255F, this.team);
      this.b(-0.285F, 1.06F, -0.19F, 0.285F, 1.2F, 0.19F, 0xFFD2A94E);
      this.b(-0.15F, 1.18F, -0.14F, 0.15F, 1.46F, 0.15F, SKIN);
      this.b(-0.19F, 1.24F, -0.2F, 0.19F, 1.54F, 0.02F, robe);
      this.b(-0.19F, 1.44F, -0.2F, 0.19F, 1.55F, 0.17F, robe);
      Mesh m = this.joint(0.31F, 1.1F, 0.0F, -0.9F - hit * 0.7F, 0.0F, 0.0F);
      this.b(-0.08F, -0.42F, -0.08F, 0.08F, 0.04F, 0.08F, robe);
      m.pop();
      m = this.joint(-0.31F, 1.1F, 0.0F, -0.35F + step * 0.3F, 0.0F, 0.0F);
      this.b(-0.08F, -0.42F, -0.08F, 0.08F, 0.04F, 0.08F, robe);
      m.pop();
      float y = hit * 0.15F;
      this.b(0.29F, 0.1F + y, 0.36F, 0.345F, 1.62F + y, 0.415F, WOOD);
      this.b(0.2F, 1.6F + y, 0.36F, 0.435F, 1.66F + y, 0.415F, 0xFFD2A94E);
      this.crystal(0.318F, 1.86F + y, 0.388F, 0.1F, 0.2F, time * 1.5F, 0xFF7DF0B0);
      this.shineAt(0.318F, 1.86F + y, 0.388F, 0.6F + hit * 0.5F, 0xA65CF0A0);
   }

   private void golem(float step, float hit, float time) {
      this.solid.push();
      this.solid.pose.scale(1.06F);
      for (int s = -1; s <= 1; s += 2) {
         Mesh m = this.joint(s * 0.34F, 0.72F, 0.0F, step * s * 0.45F, 0.0F, 0.0F);
         this.rock(0.0F, -0.36F, 0.0F, 0.22F, 0.36F, 0.24F, MOSS, 0xFFC9CCBE);
         m.pop();
      }

      this.rock(0.0F, 1.12F, 0.0F, 0.56F, 0.44F, 0.38F, MOSS, 0xFFF0F0E4);
      this.rock(0.0F, 1.62F, -0.06F, 0.74F, 0.26F, 0.44F, ROCK, 0xFFE8E8E0);
      this.rock(0.0F, 1.86F, 0.24F, 0.24F, 0.22F, 0.24F, ROCK, 0xFFD6D6CE);
      this.b(-0.16F, 1.86F, 0.475F, 0.16F, 1.92F, 0.495F, 0xFF12100E);
      this.glow(-0.13F, 1.875F, 0.49F, 0.13F, 1.905F, 0.505F, this.team);
      this.glow(-0.13F, 1.0F, 0.375F, 0.13F, 1.28F, 0.4F, this.team);
      this.shineAt(0.0F, 1.14F, 0.5F, 0.55F + 0.1F * (float)Math.sin(time * 3.0F), this.team & 0xFFFFFF | 0x99000000);
      for (int s = -1; s <= 1; s += 2) {
         Mesh m = this.joint(s * 0.86F, 1.66F, 0.0F, -step * s * 0.4F - hit * 1.5F, 0.0F, s * 0.1F);
         this.rock(0.0F, -0.36F, 0.0F, 0.2F, 0.42F, 0.22F, MOSS, 0xFFE0E2D4);
         this.rock(0.0F, -0.96F, 0.03F, 0.26F, 0.26F, 0.28F, ROCK, 0xFFF0F0E8);
         m.pop();
      }

      this.solid.pop();
   }

   private void ram(float stride, float hit) {
      for (int s = -1; s <= 1; s += 2) {
         for (int k = -1; k <= 1; k += 2) {
            Mesh m = this.joint(s * 0.5F, 0.27F, k * 0.5F, stride * 2.4F, 0.0F, 0.0F);
            this.b(-0.07F, -0.27F, -0.12F, 0.07F, 0.27F, 0.12F, 0xFF4B3220);
            this.b(-0.07F, -0.12F, -0.27F, 0.07F, 0.12F, 0.27F, 0xFF4B3220);
            this.b(-0.068F, -0.21F, -0.21F, 0.068F, 0.21F, 0.21F, 0xFF5E4029);
            this.steel(-0.09F, -0.06F, -0.06F, 0.09F, 0.06F, 0.06F, IRON, 0.4F);
            m.pop();
         }

         this.b(s * 0.42F - 0.05F, 0.3F, -0.72F, s * 0.42F + 0.05F, 0.42F, 0.72F, WOOD);
         for (int k = -1; k <= 1; k += 2) {
            this.b(s * 0.42F - 0.05F, 0.4F, k * 0.6F - 0.05F, s * 0.42F + 0.05F, 1.05F, k * 0.6F + 0.05F, WOOD);
         }

         // Dach mit Eisenplatten
         Mesh m = this.joint(s * 0.27F, 1.17F, 0.0F, 0.0F, 0.0F, -s * 0.62F);
         this.b(-0.36F, -0.04F, -0.8F, 0.36F, 0.04F, 0.8F, 0xFF3F2C1F);
         this.steel(-0.36F, 0.035F, -0.34F, 0.36F, 0.06F, -0.18F, IRON, 0.4F);
         this.steel(-0.36F, 0.035F, 0.42F, 0.36F, 0.06F, 0.58F, IRON, 0.4F);
         this.b(-0.36F, 0.035F, 0.0F, 0.36F, 0.055F, 0.24F, this.team);
         m.pop();
      }

      float go = hit * 0.55F - 0.1F;
      Mesh m = this.joint(0.0F, 0.68F, go, 0.0F, 0.0F, 0.0F);
      this.rock(0.0F, 0.0F, 0.0F, 0.15F, 0.15F, 0.85F, LOG, 0xFFFFFFFF);
      this.steel(-0.19F, -0.19F, 0.78F, 0.19F, 0.19F, 0.98F, IRON, 0.35F);
      this.steel(-0.1F, -0.1F, 0.96F, 0.1F, 0.1F, 1.2F, STEEL, 0.25F);
      m.pop();
   }

   private void bat(float hit, float time) {
      float flap = (float)Math.sin(time * 11.0F);
      int fur = 0xFF3A2F3D;
      this.solid.push();
      this.solid.pose.scale(0.95F).rotateX(0.28F + hit * 0.5F);
      this.b(-0.16F, 0.0F, -0.28F, 0.16F, 0.3F, 0.22F, fur);
      this.b(-0.13F, 0.08F, 0.2F, 0.13F, 0.34F, 0.46F, dim(fur, 1.25F));
      this.b(-0.12F, 0.32F, 0.26F, -0.05F, 0.5F, 0.33F, fur);
      this.b(0.05F, 0.32F, 0.26F, 0.12F, 0.5F, 0.33F, fur);
      this.glow(-0.1F, 0.22F, 0.455F, -0.045F, 0.255F, 0.47F, 0xFFFFD070);
      this.glow(0.045F, 0.22F, 0.455F, 0.1F, 0.255F, 0.47F, 0xFFFFD070);
      this.b(-0.17F, 0.1F, -0.1F, 0.17F, 0.32F, 0.0F, this.team);
      for (int s = -1; s <= 1; s += 2) {
         Mesh m = this.joint(s * 0.14F, 0.24F, 0.0F, 0.0F, 0.0F, s * flap * 0.65F);
         this.b(Math.min(0.0F, s * 0.5F), -0.02F, -0.24F, Math.max(0.0F, s * 0.5F), 0.02F, 0.18F, 0xFF57424F);
         this.b(Math.min(0.0F, s * 0.5F), -0.035F, 0.14F, Math.max(0.0F, s * 0.5F), 0.035F, 0.21F, fur);
         m.pose.translate(s * 0.5F, 0.0F, 0.0F).rotateZ(s * flap * 0.55F);
         this.b(Math.min(0.0F, s * 0.48F), -0.018F, -0.16F, Math.max(0.0F, s * 0.48F), 0.018F, 0.14F, 0xFF6A5060);
         this.b(Math.min(0.0F, s * 0.48F), -0.03F, 0.1F, Math.max(0.0F, s * 0.48F), 0.03F, 0.16F, fur);
         m.pop();
      }

      this.solid.pop();
   }

   private void thrower(float step, float hit, float time) {
      for (int s = -1; s <= 1; s += 2) {
         Mesh m = this.joint(s * 0.28F, 0.5F, 0.0F, step * s * 0.5F, 0.0F, 0.0F);
         this.rock(0.0F, -0.25F, 0.0F, 0.17F, 0.25F, 0.2F, ASH, 0xFFE8DCDC);
         m.pop();
      }

      this.rock(0.0F, 0.86F, 0.0F, 0.46F, 0.4F, 0.34F, ASH, 0xFFFFF2EE);
      this.rock(0.0F, 0.82F, 0.3F, 0.26F, 0.24F, 0.08F, MAGMA, 0xFFFFFFFF);
      this.shineAt(0.0F, 0.82F, 0.44F, 0.6F + 0.12F * (float)Math.sin(time * 4.0F), 0x99FF7A26);
      this.b(-0.49F, 1.18F, -0.37F, 0.49F, 1.26F, 0.37F, this.team);
      this.rock(0.0F, 1.38F, 0.14F, 0.2F, 0.15F, 0.2F, ASH, 0xFFE8DCDC);
      this.glow(-0.13F, 1.37F, 0.335F, 0.13F, 1.41F, 0.35F, 0xFFFFB04A);
      // Moerser auf dem Ruecken
      Mesh m = this.joint(0.0F, 1.3F, -0.24F, 0.55F - hit * 0.3F, 0.0F, 0.0F);
      this.steel(-0.2F, -0.06F, -0.2F, 0.2F, 0.62F, 0.2F, 0xFF4E545E, 0.42F);
      this.steel(-0.245F, 0.5F, -0.245F, 0.245F, 0.64F, 0.245F, IRON, 0.35F);
      this.glow(-0.15F, 0.63F, -0.15F, 0.15F, 0.65F, 0.15F, 0xFFFF8A2E);
      this.shineAt(0.0F, 0.75F, 0.0F, 0.5F + hit * 0.8F, 0xB3FF8A30);
      m.pop();
      for (int s = -1; s <= 1; s += 2) {
         m = this.joint(s * 0.6F, 1.12F, 0.0F, -0.25F - step * s * 0.4F, 0.0F, s * 0.12F);
         this.rock(0.0F, -0.3F, 0.0F, 0.15F, 0.34F, 0.17F, ASH, 0xFFF2E6E4);
         this.rock(0.0F, -0.68F, 0.02F, 0.19F, 0.14F, 0.2F, MAGMA, 0xFFFFE8D8);
         m.pop();
      }
   }

   private void drake(float hit, float time) {
      float flap = (float)Math.sin(time * 4.6F);
      int hide = 0xFF3C5170;
      int belly = 0xFF8FA8C4;
      int spark = 0xFF9FE0FF;
      this.solid.push();
      this.solid.pose.translate(0.0F, 0.1F * flap, 0.0F).scale(1.05F);
      this.b(-0.24F, 0.0F, -0.5F, 0.24F, 0.42F, 0.46F, hide);
      this.b(-0.18F, -0.04F, -0.46F, 0.18F, 0.02F, 0.42F, belly);
      this.b(-0.255F, 0.1F, -0.08F, 0.255F, 0.44F, 0.12F, this.team);
      float pz = -0.5F;
      float py = 0.24F;
      for (int i = 0; i < 5; i++) {
         float r = 0.16F - i * 0.026F;
         float bend = (float)Math.sin(time * 3.0F - i * 0.7F) * 0.1F * i;
         this.b(bend - r, py - r, pz - 0.27F, bend + r, py + r, pz + 0.02F, i % 2 == 0 ? hide : dim(hide, 1.15F));
         pz -= 0.25F;
      }

      Mesh m = this.joint(0.0F, 0.34F, 0.44F, -0.35F + hit * 0.5F, 0.0F, 0.0F);
      this.b(-0.13F, -0.1F, 0.0F, 0.13F, 0.14F, 0.38F, dim(hide, 1.1F));
      m.pose.translate(0.0F, 0.04F, 0.36F).rotateX(0.35F);
      this.b(-0.18F, -0.12F, 0.0F, 0.18F, 0.16F, 0.3F, hide);
      this.b(-0.12F, -0.1F, 0.28F, 0.12F, 0.06F, 0.52F, dim(hide, 1.2F));
      this.b(-0.17F, 0.12F, -0.24F, -0.1F, 0.18F, 0.06F, 0xFFD8D0BC);
      this.b(0.1F, 0.12F, -0.24F, 0.17F, 0.18F, 0.06F, 0xFFD8D0BC);
      this.glow(-0.185F, 0.05F, 0.14F, -0.17F, 0.09F, 0.24F, spark);
      this.glow(0.17F, 0.05F, 0.14F, 0.185F, 0.09F, 0.24F, spark);
      this.shineAt(0.0F, -0.02F, 0.56F, 0.25F + hit * 0.9F, 0xB39FE0FF);
      m.pop();
      for (int s = -1; s <= 1; s += 2) {
         m = this.joint(s * 0.22F, 0.34F, 0.05F, 0.0F, 0.0F, s * (flap * 0.5F + 0.12F));
         this.b(Math.min(0.0F, s * 0.72F), -0.03F, 0.18F, Math.max(0.0F, s * 0.72F), 0.05F, 0.29F, hide);
         this.b(Math.min(0.0F, s * 0.72F), -0.01F, -0.46F, Math.max(0.0F, s * 0.72F), 0.015F, 0.2F, 0xFF5C7698);
         this.glow(Math.min(s * 0.3F, s * 0.33F), 0.012F, -0.4F, Math.max(s * 0.3F, s * 0.33F), 0.022F, 0.18F, spark);
         m.pose.translate(s * 0.72F, 0.0F, 0.0F).rotateZ(s * (flap * 0.45F - 0.1F));
         this.b(Math.min(0.0F, s * 0.72F), -0.025F, 0.1F, Math.max(0.0F, s * 0.72F), 0.035F, 0.19F, hide);
         this.b(Math.min(0.0F, s * 0.72F), -0.008F, -0.3F, Math.max(0.0F, s * 0.72F), 0.012F, 0.12F, 0xFF6C88AC);
         this.glow(Math.min(s * 0.3F, s * 0.33F), 0.01F, -0.26F, Math.max(s * 0.3F, s * 0.33F), 0.018F, 0.1F, spark);
         m.pop();
      }

      this.solid.pop();
   }

   private void turret(float hit) {
      this.rock(0.0F, 0.2F, 0.0F, 0.66F, 0.2F, 0.66F, BRICK, 0xFFE8E4DC);
      this.rock(0.0F, 0.55F, 0.0F, 0.46F, 0.18F, 0.46F, BRICK, 0xFFF4F0E8);
      this.b(-0.48F, 0.5F, -0.48F, 0.48F, 0.58F, 0.48F, this.team);
      this.b(-0.09F, 0.7F, -0.09F, 0.09F, 1.0F, 0.09F, WOOD);
      Mesh m = this.joint(0.0F, 1.08F, 0.0F, -0.12F, 0.0F, 0.0F);
      this.b(-0.11F, -0.08F, -0.72F, 0.11F, 0.08F, 0.72F, 0xFF5E4029);
      this.steel(-0.13F, -0.1F, 0.5F, 0.13F, 0.1F, 0.66F, IRON, 0.35F);
      float draw = 1.0F - hit;
      for (int s = -1; s <= 1; s += 2) {
         Mesh n = this.joint(s * 0.1F, 0.03F, 0.58F, 0.0F, s * (0.32F + 0.25F * draw), 0.0F);
         this.b(Math.min(0.0F, s * 0.85F), -0.05F, -0.05F, Math.max(0.0F, s * 0.85F), 0.05F, 0.05F, 0xFF8A5A32);
         this.steel(Math.min(s * 0.75F, s * 0.88F), -0.07F, -0.07F, Math.max(s * 0.75F, s * 0.88F), 0.07F, 0.07F, IRON, 0.35F);
         n.pop();
      }

      if (draw > 0.35F) {
         this.b(-0.025F, 0.09F, -0.45F, 0.025F, 0.14F, 0.72F, 0xFFCDB48A);
         this.steel(-0.05F, 0.065F, 0.7F, 0.05F, 0.165F, 0.92F, STEEL, 0.25F);
      }

      m.pop();
   }

   private void hail(float time) {
      this.crystal(0.0F, 1.0F, 0.0F, 0.34F, 0.85F, 0.4F, 0xFFBFEBFF);
      this.crystal(-0.48F, 0.72F, 0.15F, 0.2F, 0.5F, 1.0F, 0xFF8FD4FF);
      this.crystal(0.5F, 0.78F, 0.1F, 0.22F, 0.55F, 2.0F, 0xFFA8E0FF);
      this.crystal(0.2F, 0.45F, 0.45F, 0.13F, 0.32F, 2.6F, 0xFFD8F4FF);
      this.crystal(-0.3F, 1.55F, -0.2F, 0.13F, 0.34F, 0.2F, 0xFFD8F4FF);
      this.shineAt(0.0F, 0.95F, 0.0F, 1.5F, 0x8C7FD0FF);
      this.rock(0.0F, 0.1F, 0.0F, 0.62F, 0.1F, 0.5F, ICE, 0xFFFFFFFF);
   }

   private void trap() {
      this.roots(0.0F, 0.0F, 0.78F, 1.0F);
   }

   /** Dornige Wurzeln, die aus dem Boden greifen; grow 0 bis 1. */
   void roots(float x, float z, float r, float grow) {
      Mesh m = this.solid;
      int n = 7;
      for (int i = 0; i < n; i++) {
         float a = (float)(Math.PI * 2.0 * i / n) + 0.3F;
         m.push();
         m.pose.translate(x + (float)Math.cos(a) * r, 0.0F, z + (float)Math.sin(a) * r).rotateY(-a + (float)Math.PI * 0.5F).scale(Math.max(0.05F, grow));
         float w = 0.085F;
         int c = i % 2 == 0 ? 0xFF4F6B2E : 0xFF5E4529;
         for (int k = 0; k < 4; k++) {
            float h = 0.3F - k * 0.03F;
            m.box(-w, 0.0F, -w, w, h, w, c, Mesh.COLOR, 0.0F);
            if (k > 0) {
               m.box(w, h * 0.3F, -0.02F, w + 0.11F, h * 0.45F, 0.02F, 0xFFD8CDAA, Mesh.COLOR, 0.0F);
            }

            m.pose.translate(0.0F, h - 0.02F, 0.0F).rotateX(-0.42F);
            w *= 0.8F;
         }

         m.pop();
      }
   }

   // ------------------------------------------------------------ Geschosse und Wirkung

   void shot(Rift.Shot s, float time, int ours) {
      float x = wx(s.x);
      float z = wz(s.y);
      float dx = s.toX - s.x;
      float dy = s.toY - s.y;
      float left = (float)Math.hypot(dx, dy) / K;
      float end = s.to.flies() ? 1.7F : s.to.tower() ? 1.5F : 0.8F;
      float from = s.card == Rift.LANTERN ? 3.3F : s.card == Rift.HEART ? 4.9F : Rift.CARDS[s.card].is(Rift.FLY) ? 1.7F : 1.15F;
      float y = mix(end, from, Math.min(1.0F, left / 4.5F)) + (s.card == Rift.CINDERTOAD ? (float)Math.sin(Math.min(1.0F, left / 4.5F) * Math.PI) * 1.3F : 0.0F);
      Mesh m = this.solid;
      int team = this.team(s.side, ours);
      switch (s.card) {
         case Rift.REEDSHOT, Rift.SPOREPOT -> {
            float size = s.card == Rift.SPOREPOT ? 1.5F : 1.0F;
            m.push();
            m.pose.translate(x, y, z).rotateY((float)Math.atan2(dx, dy)).scale(size);
            m.box(-0.02F, -0.02F, -0.34F, 0.02F, 0.02F, 0.28F, 0xFFD8C090, Mesh.COLOR, 0.0F);
            m.box(-0.04F, -0.04F, 0.26F, 0.04F, 0.04F, 0.4F, STEEL, Mesh.METAL, 0.25F);
            m.box(-0.05F, -0.01F, -0.4F, 0.05F, 0.01F, -0.22F, team, Mesh.COLOR, 0.2F);
            m.pop();
         }
         case Rift.CINDERTOAD -> {
            m.push();
            m.pose.translate(x, y, z).rotateXYZ(time * 7.0F, time * 5.0F, 0.0F);
            this.brick(0.19F, 0.19F, 0.19F, 0.4F, MAGMA, MAGMA, MAGMA, 0xFFFFFFFF);
            m.pop();
            this.halo(x, y, z, 1.0F, 0xD9FF8A30);
            this.spark(x, y, z, 0.0F, 0.3F, 0.0F, 0.35F, 0.07F, 0.0F, 0xFFFFA040);
         }
         case Rift.STORMRAY -> {
            float px = x;
            float pz = z;
            float py = y;
            for (int i = 0; i < 4; i++) {
               int h = hash((int)(time * 30.0F) * 7 + i);
               float nx = px - dx / K / Math.max(0.2F, left) * 0.28F + (part(h, 1) - 0.5F) * 0.3F;
               float nz = pz - dy / K / Math.max(0.2F, left) * 0.28F + (part(h, 2) - 0.5F) * 0.3F;
               float ny = py + 0.12F + (part(h, 3) - 0.5F) * 0.25F;
               this.band(px, py, pz, 0.09F, 0xFFE8FAFF, nx, ny, nz, 0.06F, 0xC080D0FF);
               px = nx;
               pz = nz;
               py = ny;
            }

            this.halo(x, y, z, 0.9F, 0xD98FD8FF);
         }
         case Rift.WELLKEEPER -> {
            this.crystal(x, y, z, 0.1F, 0.16F, time * 9.0F, 0xFF9CF5C8);
            this.halo(x, y, z, 0.55F, 0xB36CF0B0);
         }
         default -> {
            this.crystal(x, y, z, 0.11F, 0.2F, time * 12.0F, team);
            this.halo(x, y, z, 0.7F, team & 0xFFFFFF | 0xCC000000);
         }
      }

      m.texture(Blocks.texture());
   }

   /** Hagel auf einen Kreis; t laeuft von 0 bis 1. */
   void storm(float x, float z, float r, float t) {
      this.disc(x, 0.06F, z, 0.0F, r, 36, Canvas.mix(0x66BFE8FF, 0x00BFE8FF, t));
      this.disc(x, 0.065F, z, r - 0.09F, r, 44, Canvas.mix(0xE6E8FAFF, 0x00E8FAFF, t));
      for (int i = 0; i < 26; i++) {
         double a = i * 2.4;
         float q = r * (float)Math.sqrt((i + 0.5F) / 26.0F);
         float px = x + (float)Math.cos(a) * q;
         float pz = z + (float)Math.sin(a) * q;
         float k = t * 2.4F - i % 7 * 0.16F;
         if (k > 0.0F && k < 1.0F) {
            this.crystal(px + (1.0F - k) * 0.8F, (1.0F - k) * 8.0F + 0.2F, pz - (1.0F - k) * 0.5F, 0.13F, 0.36F, i, 0xFFCDEFFF);
         } else if (k >= 1.0F && k < 1.5F) {
            this.halo(px, 0.25F, pz, 0.9F * (1.5F - k) * 2.0F, 0xB3CDEFFF);
         }
      }
   }

   /** Welle, die am Boden auseinanderlaeuft. */
   void wave(float x, float z, float r, float t, int color) {
      float k = 1.0F - (1.0F - t) * (1.0F - t);
      float w = 0.05F + 0.28F * (1.0F - t);
      int c = Canvas.mix(color & 0xFFFFFF | 0xD9000000, color & 0xFFFFFF, t);
      this.disc(x, 0.07F, z, Math.max(0.0F, r * k - w), r * k, 36, c);
      this.pool(x, 0.08F, z, r * 1.3F, r * 1.3F, Canvas.mix(color & 0xFFFFFF | 0x80000000, color & 0xFFFFFF, t), false);
   }
}
