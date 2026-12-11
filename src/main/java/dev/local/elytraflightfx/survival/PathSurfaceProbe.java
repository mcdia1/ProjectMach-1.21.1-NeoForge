package dev.local.elytraflightfx.survival;

import dev.local.elytraflightfx.client.PathHeights;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PathSurfaceProbe {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final AtomicLong REQUESTS = new AtomicLong();
   private static final AtomicLong SAMPLES = new AtomicLong();
   private static final AtomicLong RESOLVED = new AtomicLong();

   private PathSurfaceProbe() {
   }

   public static void request(MinecraftServer server, ResourceKey<Level> dimension, int[] xs, int[] zs) {
      if (server != null && dimension != null && xs != null && zs != null && xs.length != 0 && server.isSingleplayer()) {
         int[] reqX = (int[])xs.clone();
         int[] reqZ = (int[])zs.clone();
         server.execute(() -> compute(server, dimension, reqX, reqZ));
      }
   }

   private static void compute(MinecraftServer server, ResourceKey<Level> dimension, int[] xs, int[] zs) {
      ServerLevel level = server.getLevel(dimension);
      if (level != null) {
         long startNs = System.nanoTime();
         int resolved = 0;

         for (int i = 0; i < xs.length; i++) {
            int height = surfaceAt(level, xs[i], zs[i]);
            if (height != Integer.MIN_VALUE) {
               PathHeights.offer(xs[i], zs[i], height);
               resolved++;
            }
         }

         long tookUs = (System.nanoTime() - startNs) / 1000L;
         long requests = REQUESTS.incrementAndGet();
         SAMPLES.addAndGet(xs.length);
         RESOLVED.addAndGet(resolved);
         if (requests % 20L == 0L) {
            LOG.info(
               "[projectmach] path probe batch={} resolved={} took={}us totalSamples={} totalResolved={}",
               new Object[]{xs.length, resolved, tookUs, SAMPLES.get(), RESOLVED.get()}
            );
         }
      }
   }

   public static int surfaceAt(ServerLevel level, int x, int z) {
      if (level == null) {
         return Integer.MIN_VALUE;
      } else {
         try {
            if (level.dimension() == Level.NETHER) {
               return netherSurfaceAt(level, x, z);
            }

            BlockPos pos = new BlockPos(x, 0, z);
            if (level.hasChunkAt(pos)) {
               int height = level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x, z);
               if (height > level.getMinBuildHeight() + 1 && height < level.getMaxBuildHeight()) {
                  return height;
               }
            }

            if (level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator noise) {
               int height = noise.getBaseHeight(x, z, Types.MOTION_BLOCKING_NO_LEAVES, level, level.getChunkSource().randomState());
               if (height > level.getMinBuildHeight() + 1 && height < level.getMaxBuildHeight()) {
                  return height;
               }
            }

            for (int radius = 1; radius <= 8; radius++) {
               for (int dx = -radius; dx <= radius; dx++) {
                  for (int dz = -radius; dz <= radius; dz++) {
                     if (Math.max(Math.abs(dx), Math.abs(dz)) == radius) {
                        BlockPos ring = new BlockPos(x + dx, 0, z + dz);
                        if (level.hasChunkAt(ring)) {
                           int height = level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, ring.getX(), ring.getZ());
                           if (height > level.getMinBuildHeight() + 1 && height < level.getMaxBuildHeight()) {
                              return height;
                           }
                        }
                     }
                  }
               }
            }
         } catch (Throwable var10) {
         }

         return Integer.MIN_VALUE;
      }
   }

   private static int netherSurfaceAt(ServerLevel level, int x, int z) {
      BlockPos base = new BlockPos(x, 0, z);
      if (!level.hasChunkAt(base)) {
         return Integer.MIN_VALUE;
      } else {
         int min = level.getMinBuildHeight() + 1;
         int max = level.getMaxBuildHeight() - 3;

         for (int y = max; y >= min; y--) {
            BlockPos below = new BlockPos(x, y - 1, z);
            BlockPos feet = new BlockPos(x, y, z);
            BlockPos head = new BlockPos(x, y + 1, z);
            BlockState belowState = level.getBlockState(below);
            if (!belowState.getCollisionShape(level, below).isEmpty() && belowState.getFluidState().isEmpty()) {
               BlockState feetState = level.getBlockState(feet);
               if (feetState.getCollisionShape(level, feet).isEmpty() && feetState.getFluidState().isEmpty()) {
                  BlockState headState = level.getBlockState(head);
                  if (headState.getCollisionShape(level, head).isEmpty()) {
                     return y;
                  }
               }
            }
         }

         return Integer.MIN_VALUE;
      }
   }
}
