package com.vexor.phone.maps;

import com.vexor.phone.Data;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Die Karte der Welt von oben: nur die Oberflaeche, nur dort, wo man schon war. Keine Hoehlen, keine Erze, keine anderen Spieler.
 *
 * Eine Kachel sind 128 x 128 Bloecke. Sie liegen gepackt auf diesem PC, je Welt und Dimension ein Ordner.
 */
public final class Atlas {
   static final int SIDE = 128;
   private static final int KEEP = 420;
   private static final long AGAIN = 12_000_000_000L;

   static final class Tile {
      final int x;
      final int z;
      int[] pixels;
      Tex tex;
      boolean stale;
      boolean unsaved;
      long used = System.nanoTime();

      Tile(int x, int z) {
         this.x = x;
         this.z = z;
      }
   }

   private record Loaded(String world, long key, int[] pixels) {
   }

   private static final Long2ObjectOpenHashMap<Tile> TILES = new Long2ObjectOpenHashMap<>();
   private static final Long2LongOpenHashMap SEEN = new Long2LongOpenHashMap();
   private static final Queue<Loaded> ARRIVED = new ConcurrentLinkedQueue<>();
   private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
   private static final int[] SPIRAL = spiral(16);
   private static ClientLevel level;
   private static String world = "";
   private static int cursor;
   private static long center = Long.MIN_VALUE;
   private static long savedAt;
   private static ByteBuffer buffer;

   private Atlas() {
   }

   /** Schluessel der Welt, in der man gerade ist, oder leer. */
   public static String world() {
      return world;
   }

   /** Welten mit Decke haben von oben nichts zu zeigen. */
   public static boolean blind() {
      return level != null && level.dimensionType().hasCeiling();
   }

   private static int[] spiral(int r) {
      List<int[]> all = new ArrayList<>();
      for (int dx = -r; dx <= r; dx++) {
         for (int dz = -r; dz <= r; dz++) {
            if (dx * dx + dz * dz <= (r + 0.5) * (r + 0.5)) {
               all.add(new int[]{dx, dz});
            }
         }
      }

      all.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));
      return all.stream().mapToInt(a -> a[0] << 16 | a[1] & 0xFFFF).toArray();
   }

   // ------------------------------------------------------------ Takt

   /** @param watching die Karte ist zu sehen: dann schneller, und Altes wird aufgefrischt */
   public static void tick(Minecraft mc, boolean watching) {
      if (mc.level != level) {
         enter(mc);
      }

      if (level == null || mc.player == null) {
         return;
      }

      for (Loaded l; (l = ARRIVED.poll()) != null;) {
         merge(l);
      }

      if (blind()) {
         return;
      }

      int px = mc.player.blockPosition().getX() >> 4;
      int pz = mc.player.blockPosition().getZ() >> 4;
      long here = ChunkPos.pack(px, pz);
      if (here != center) {
         center = here;
         cursor = 0;
      }

      long now = System.nanoTime();
      long until = now + (watching ? 1_200_000L : 1L);
      for (int i = 0; i < (watching ? 200 : 24); i++) {
         if (cursor >= SPIRAL.length) {
            cursor = 0;
            break;
         }

         int o = SPIRAL[cursor++];
         int cx = px + (o >> 16);
         int cz = pz + (short)o;
         long key = ChunkPos.pack(cx, cz);
         long last = SEEN.get(key);
         if (last != 0L && (!watching || now - last < AGAIN)) {
            continue;
         }

         LevelChunk chunk = level.getChunkSource().getChunk(cx, cz, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false);
         if (chunk == null) {
            continue;
         }

         SEEN.put(key, now);
         scan(chunk, cx, cz);
         if (System.nanoTime() > until) {
            break;
         }
      }

      if (now - savedAt > 20_000_000_000L) {
         savedAt = now;
         save();
         trim(now);
      }
   }

   private static void enter(Minecraft mc) {
      save();
      for (Tile t : TILES.values()) {
         if (t.tex != null) {
            t.tex.close();
         }
      }

      TILES.clear();
      SEEN.clear();
      ARRIVED.clear();
      center = Long.MIN_VALUE;
      cursor = 0;
      level = mc.level;
      world = level == null ? "" : key(mc);
   }

   private static String key(Minecraft mc) {
      String where;
      if (mc.getSingleplayerServer() != null) {
         where = "s:" + mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
      } else {
         var server = mc.getCurrentServer();
         where = "m:" + (server == null ? "" : server.ip);
      }

      // Hinter einer Adresse stecken oft mehrere Welten; am Startwert der Landschaften lassen sie sich unterscheiden.
      long seed = 0L;
      try {
         var f = BiomeManager.class.getDeclaredField("biomeZoomSeed");
         f.setAccessible(true);
         seed = f.getLong(level.getBiomeManager());
      } catch (ReflectiveOperationException | RuntimeException e) {
         Data.LOG.warn("[Vexor] Handy: Karte ohne Startwert der Welt: {}", e.toString());
      }

      try {
         byte[] h = MessageDigest.getInstance("SHA-256").digest((where + "|" + level.dimension().identifier() + "|" + seed).getBytes(StandardCharsets.UTF_8));
         return HexFormat.of().formatHex(h, 0, 10);
      } catch (java.security.NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }
   }

   // ------------------------------------------------------------ Kacheln

   /** Die Kachel, oder null, solange es dort nichts zu sehen gibt. */
   static Tile get(int tx, int tz) {
      Tile t = open(tx, tz);
      t.used = System.nanoTime();
      return t.pixels == null ? null : t;
   }

   private static Tile open(int tx, int tz) {
      long key = ChunkPos.pack(tx, tz);
      Tile t = TILES.get(key);
      if (t == null) {
         t = new Tile(tx, tz);
         TILES.put(key, t);
         String w = world;
         Path file = file(w, tx, tz);
         Pictures.background(() -> {
            int[] p = read(file);
            if (p != null) {
               ARRIVED.add(new Loaded(w, key, p));
            }
         });
      }

      return t;
   }

   private static void merge(Loaded l) {
      Tile t = l.world.equals(world) ? TILES.get(l.key) : null;
      if (t == null) {
         return;
      }

      if (t.pixels == null) {
         t.pixels = l.pixels;
      } else {
         for (int i = 0; i < t.pixels.length; i++) {
            if (t.pixels[i] == 0) {
               t.pixels[i] = l.pixels[i];
            }
         }
      }

      t.stale = true;
   }

   /** Bild der Kachel auf der Grafikkarte; {@code budget} zaehlt, wie viele in diesem Bild noch erneuert werden duerfen. */
   static Tex texture(Tile t, int[] budget) {
      if ((t.tex == null || t.stale) && budget[0] > 0) {
         budget[0]--;
         if (buffer == null) {
            buffer = ByteBuffer.allocateDirect(SIDE * SIDE * 4).order(ByteOrder.LITTLE_ENDIAN);
         }

         buffer.clear();
         buffer.asIntBuffer().put(t.pixels);
         if (t.tex == null) {
            t.tex = Tex.image("map", SIDE, SIDE, false);
         }

         t.tex.write(buffer, 0, 0, SIDE, SIDE);
         t.stale = false;
      }

      return t.tex;
   }

   private static void trim(long now) {
      if (TILES.size() <= KEEP) {
         return;
      }

      List<Tile> old = new ArrayList<>(TILES.values());
      old.removeIf(t -> now - t.used < 10_000_000_000L || t.unsaved);
      old.sort((a, b) -> Long.compare(a.used, b.used));
      for (Tile t : old.subList(0, Math.min(old.size(), TILES.size() - KEEP))) {
         if (t.tex != null) {
            t.tex.close();
         }

         TILES.remove(ChunkPos.pack(t.x, t.z));
      }
   }

   // ------------------------------------------------------------ Malen

   private static void scan(LevelChunk chunk, int cx, int cz) {
      Tile t = open(cx >> 3, cz >> 3);
      if (t.pixels == null) {
         t.pixels = new int[SIDE * SIDE];
      }

      int ox = (cx & 7) << 4;
      int oz = (cz & 7) << 4;
      LevelChunk north = level.getChunkSource().getChunk(cx, cz - 1, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false);
      boolean changed = false;
      for (int x = 0; x < 16; x++) {
         int before = north == null ? Integer.MIN_VALUE : north.getHeight(Heightmap.Types.MOTION_BLOCKING, x, 15);
         for (int z = 0; z < 16; z++) {
            int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            int c = color(chunk, (cx << 4) + x, y, (cz << 4) + z, before == Integer.MIN_VALUE ? y : before);
            before = y;
            int i = (oz + z) * SIDE + ox + x;
            if (c != 0 && t.pixels[i] != c) {
               t.pixels[i] = c;
               changed = true;
            }
         }
      }

      if (changed) {
         t.stale = true;
         t.unsaved = true;
      }
   }

   /** Farbe als R, G, B, A im Speicher; 0 = hier ist nichts. */
   private static int color(LevelChunk chunk, int x, int y, int z, int north) {
      int low = level.getMinY();
      for (int i = 0; i < 8 && y >= low; i++, y--) {
         BlockState s = chunk.getBlockState(POS.set(x, y, z));
         MapColor m = s.getMapColor(level, POS);
         if (m == MapColor.NONE) {
            continue;
         }

         float light;
         if (m == MapColor.WATER) {
            int deep = 0;
            while (deep < 12 && y - deep > low && !chunk.getBlockState(POS.set(x, y - deep, z)).getFluidState().isEmpty()) {
               deep++;
            }

            light = 1.18F - deep * 0.032F;
         } else {
            light = Math.max(0.74F, Math.min(1.2F, 1.0F + (y - north) * 0.09F));
         }

         int base = m == MapColor.WATER ? 0xFF4A9DEB : m == MapColor.GRASS ? 0xFF86BE4E : m == MapColor.PLANT ? 0xFF3F8F3A : m.col;
         int r = tone(base >> 16 & 255, light);
         int g = tone(base >> 8 & 255, light);
         int b = tone(base & 255, light);
         return 0xFF000000 | b << 16 | g << 8 | r;
      }

      return 0;
   }

   /** Etwas heller und weicher als eine Karte im Spiel, damit Linie und Schrift gut darauf stehen. */
   private static int tone(int v, float light) {
      return Math.max(0, Math.min(255, Math.round((v * 0.86F + 26.0F) * light)));
   }

   // ------------------------------------------------------------ Speichern

   private static Path file(String world, int x, int z) {
      return Data.DIR.resolve("maps").resolve(world).resolve(x + "_" + z + ".map");
   }

   /** Schreibt alles Neue; das Packen passiert im Hintergrund. */
   private static void save() {
      for (Tile t : TILES.values()) {
         if (t.unsaved && t.pixels != null) {
            t.unsaved = false;
            int[] copy = t.pixels.clone();
            Path file = file(world, t.x, t.z);
            Pictures.background(() -> write(file, copy));
         }
      }
   }

   private static void write(Path file, int[] pixels) {
      try {
         // Was schon auf der Platte liegt und hier noch fehlt, bleibt erhalten.
         int[] old = read(file);
         ByteBuffer raw = ByteBuffer.allocate(pixels.length * 4).order(ByteOrder.LITTLE_ENDIAN);
         for (int i = 0; i < pixels.length; i++) {
            raw.putInt(pixels[i] == 0 && old != null ? old[i] : pixels[i]);
         }

         Deflater d = new Deflater(Deflater.BEST_SPEED);
         ByteArrayOutputStream out = new ByteArrayOutputStream(16384);
         try {
            d.setInput(raw.array());
            d.finish();
            byte[] part = new byte[16384];
            while (!d.finished()) {
               out.write(part, 0, d.deflate(part));
            }
         } finally {
            d.end();
         }

         Files.createDirectories(file.getParent());
         Path temp = file.resolveSibling(file.getFileName() + ".neu");
         Files.write(temp, out.toByteArray());
         Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
      } catch (Exception e) {
         Data.LOG.warn("[Vexor] Handy: Karte laesst sich nicht speichern: {}", e.toString());
      }
   }

   private static int[] read(Path file) {
      if (!Files.isRegularFile(file)) {
         return null;
      }

      Inflater i = new Inflater();
      try {
         byte[] raw = new byte[SIDE * SIDE * 4];
         i.setInput(Files.readAllBytes(file));
         int n = 0;
         while (n < raw.length) {
            int got = i.inflate(raw, n, raw.length - n);
            if (got <= 0) {
               return null;
            }

            n += got;
         }

         int[] out = new int[SIDE * SIDE];
         ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(out);
         return out;
      } catch (Exception e) {
         Data.LOG.warn("[Vexor] Handy: Kartenstueck {} ist nicht lesbar: {}", file.getFileName(), e.toString());
         return null;
      } finally {
         i.end();
      }
   }
}
