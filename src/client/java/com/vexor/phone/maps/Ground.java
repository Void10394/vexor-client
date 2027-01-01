package com.vexor.phone.maps;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Wo kann man in der geladenen Welt stehen? Liest nur, was der Client ohnehin schon hat. */
final class Ground {
   static final double NONE = Double.NaN;
   /** Hoechster Schritt nach oben (ein Sprung) und tiefster nach unten ohne Schaden. */
   static final double UP = 1.25;
   static final double DOWN = 3.1;
   private final ClientLevel level;
   private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
   private LevelChunk last;
   private int lastX = Integer.MIN_VALUE;
   private int lastZ;
   /** Fuehrte der letzte Aufruf von {@link #stand} ins Wasser? */
   boolean water;

   Ground(ClientLevel level) {
      this.level = level;
   }

   LevelChunk chunk(int cx, int cz) {
      if (this.last == null || cx != this.lastX || cz != this.lastZ) {
         this.last = this.level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
         this.lastX = cx;
         this.lastZ = cz;
      }

      return this.last;
   }

   boolean loaded(int x, int z) {
      return this.chunk(x >> 4, z >> 4) != null;
   }

   private BlockState at(int x, int y, int z) {
      LevelChunk c = this.chunk(x >> 4, z >> 4);
      return c == null ? Blocks.VOID_AIR.defaultBlockState() : c.getBlockState(this.pos.set(x, y, z));
   }

   /** Oberster Block, der einen aufhaelt oder Wasser ist; Blaetter zaehlen nicht. */
   int top(int x, int z) {
      LevelChunk c = this.chunk(x >> 4, z >> 4);
      return c == null ? Integer.MIN_VALUE : c.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
   }

   /** Der Boden unter freiem Himmel, unabhaengig davon, wo man gerade ist. */
   double surface(int x, int z) {
      int y = this.top(x, z);
      if (y == Integer.MIN_VALUE) {
         return NONE;
      }

      BlockState s = this.at(x, y, z);
      if (s.getFluidState().is(FluidTags.WATER)) {
         return y + 0.9;
      }

      VoxelShape shape = s.getCollisionShape(this.level, this.pos.set(x, y, z));
      return shape.isEmpty() ? y : y + shape.max(Direction.Axis.Y);
   }

   private boolean free(int x, int y, int z) {
      BlockState s = this.at(x, y, z);
      if (s.isAir()) {
         return true;
      }

      if (s.is(BlockTags.WOODEN_DOORS) || s.is(BlockTags.FENCE_GATES)) {
         return true;
      }

      if (hurts(s) || s.is(Blocks.COBWEB)) {
         return false;
      }

      return s.getCollisionShape(this.level, this.pos.set(x, y, z)).isEmpty();
   }

   private static boolean hurts(BlockState s) {
      return s.getFluidState().is(FluidTags.LAVA)
         || s.is(BlockTags.FIRE)
         || s.is(BlockTags.CAMPFIRES)
         || s.is(Blocks.MAGMA_BLOCK)
         || s.is(Blocks.CACTUS)
         || s.is(Blocks.SWEET_BERRY_BUSH)
         || s.is(Blocks.WITHER_ROSE)
         || s.is(Blocks.POWDER_SNOW);
   }

   /**
    * Hoehe, auf der man in dieser Spalte steht, wenn man von {@code near} kommt; {@link #NONE}, wenn man dort nicht hinkommt.
    */
   double stand(int x, int z, double near) {
      this.water = false;
      if (!this.loaded(x, z)) {
         return NONE;
      }

      int head = (int)Math.floor(near) + 1;
      int from = (int)Math.floor(near + UP - 1.0);
      int to = (int)Math.floor(near - DOWN) - 1;
      // Beim Hinuntergehen muss auch dort Platz sein, wo der Koerper vorher war.
      for (int y = head; y > from; y--) {
         if (!this.free(x, y, z)) {
            return NONE;
         }
      }

      for (int y = from; y >= to; y--) {
         BlockState s = this.at(x, y, z);
         if (hurts(s)) {
            return NONE;
         }

         FluidState f = s.getFluidState();
         double top;
         if (f.is(FluidTags.WATER)) {
            // Wer taucht, kommt erst einmal nach oben.
            int up = y;
            while (up < y + 24 && this.at(x, up + 1, z).getFluidState().is(FluidTags.WATER)) {
               up++;
            }

            this.water = true;
            return this.free(x, up + 1, z) && this.free(x, up + 2, z) ? up + 0.9 : NONE;
         } else if (this.free(x, y, z)) {
            continue;
         } else {
            top = y + s.getCollisionShape(this.level, this.pos.set(x, y, z)).max(Direction.Axis.Y);
         }

         if (top > near + UP || top < near - DOWN || !this.free(x, y + 1, z) || !this.free(x, y + 2, z)) {
            return NONE;
         }

         return top;
      }

      return NONE;
   }
}
