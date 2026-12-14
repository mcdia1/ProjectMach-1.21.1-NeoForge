package dev.local.elytraflightfx.survival;

import dev.local.elytraflightfx.client.ChunkSkip;
import dev.local.elytraflightfx.client.MachProbe;
import dev.local.elytraflightfx.item.MachDriveItem;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.api.distmarker.Dist;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@EventBusSubscriber(
   modid = "projectmach"
)
public final class SurfaceRescue {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final double END_VOID_LIFT_Y = 200.0;
   public static final int REASON_SURFACE = 0;
   public static final int REASON_VOID = 1;
   private static final Map<UUID, SurfaceRescue.Request> REQUESTS = new HashMap<>();

   private SurfaceRescue() {
   }

   public static void request(MinecraftServer server, UUID id, ResourceKey<Level> dimension, double x, double y, double z, int reason) {
      if (server != null && id != null && dimension != null) {
         int bx = (int)Math.floor(x);
         int bz = (int)Math.floor(z);
         SurfaceRescue.Request existing = REQUESTS.get(id);
         if (existing == null || existing.x != bx || existing.z != bz || existing.dimension != dimension || existing.reason != reason) {
            if (existing != null) {
               releaseTicket(server, existing);
            }
            SurfaceRescue.Request request = new SurfaceRescue.Request(id, dimension, bx, bz, reason);
            REQUESTS.put(id, request);
            armTicket(server, request);
            LOG.info("[projectmach] surface tp: requested column {} {} (point to point)", bx, bz);
         }
      }
   }

   private static void armTicket(MinecraftServer server, SurfaceRescue.Request request) {
      try {
         ServerLevel level = server.getLevel(request.dimension);
         if (level == null) {
            return;
         }

         ChunkPos pos = new ChunkPos(request.x >> 4, request.z >> 4);
         request.ticket = pos;
         level.getChunkSource().addRegionTicket(TicketType.UNKNOWN, pos, 1, pos);
      } catch (Throwable var4) {
      }
   }

   private static void releaseTicket(MinecraftServer server, SurfaceRescue.Request request) {
      if (request.ticket != null) {
         try {
            ServerLevel level = server.getLevel(request.dimension);
            if (level != null) {
               level.getChunkSource().removeRegionTicket(TicketType.UNKNOWN, request.ticket, 1, request.ticket);
            }
         } catch (Throwable var3) {
         }

         request.ticket = null;
      }
   }

   private static double survivalTargetY(ServerLevel level, int x, int z, int reason) {
      if (level.dimension() == Level.NETHER) {
         return netherTargetY(level, x, z);
      } else if (level.dimension() == Level.END && reason == 1) {
         return Math.min(200.0, level.getMaxBuildHeight() - 2.0);
      } else {
         if (level.hasChunkAt(new BlockPos(x, 0, z))) {
            int height = level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (height > level.getMinBuildHeight() + 1 && height < level.getMaxBuildHeight()) {
               return Math.min(height + 1.0, level.getMaxBuildHeight() - 2.0);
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
                           return Math.min(height + 1.0, level.getMaxBuildHeight() - 2.0);
                        }
                     }
                  }
               }
            }
         }

         return level.dimension() == Level.END ? Math.min(200.0, level.getMaxBuildHeight() - 2.0) : Double.NaN;
      }
   }

   private static double netherTargetY(ServerLevel level, int x, int z) {
      BlockPos base = new BlockPos(x, 0, z);
      if (!level.hasChunkAt(base)) {
         return Double.NaN;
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
                     return y + 0.1;
                  }
               }
            }
         }

         return Double.NaN;
      }
   }

   @SubscribeEvent
   public static void onServerTick(ServerTickEvent.Post event) {
      if (!REQUESTS.isEmpty()) {
         MinecraftServer server = event.getServer();
         if (server != null) {
            Iterator<Entry<UUID, SurfaceRescue.Request>> iterator = REQUESTS.entrySet().iterator();

            while (iterator.hasNext()) {
               SurfaceRescue.Request request = iterator.next().getValue();
               ServerPlayer player = server.getPlayerList().getPlayer(request.id);
               ServerLevel level = server.getLevel(request.dimension);
               if (player != null && level != null && player.serverLevel() == level && player.isAlive()
                  && !player.isSpectator() && MachDriveItem.isWorn(player) && ++request.age <= 120) {
                  if (level.getChunkSource().getChunkNow(request.x >> 4, request.z >> 4) == null) {
                     armTicket(server, request);
                  } else {
                     BlockPos column = new BlockPos(request.x, 0, request.z);
                     if (level.hasChunkAt(column)) {
                        double targetY = survivalTargetY(level, request.x, request.z, request.reason);
                        if (Double.isNaN(targetY)) {
                           if (FMLEnvironment.dist == Dist.CLIENT) {
                              IntegratedClient.report("no safe target at " + request.x + "," + request.z);
                           }
                           releaseTicket(server, request);
                           iterator.remove();
                        } else {
                           player.connection.teleport(request.x + 0.5, targetY, request.z + 0.5, player.getYRot(), player.getXRot());

                           if (FMLEnvironment.dist == Dist.CLIENT) {
                              if (server.isSingleplayer()) {
                                 IntegratedClient.acknowledge(player.getUUID());
                              }
                              IntegratedClient.report("teleported to " + request.x + "," + String.format("%.1f", targetY) + "," + request.z);
                           }
                           LOG.info(
                              "[projectmach] surface tp: teleported the player to y={} at {} {}",
                              new Object[]{String.format("%.1f", targetY), request.x, request.z}
                           );
                           releaseTicket(server, request);
                           iterator.remove();
                        }
                     }
                  }
               } else {
                  releaseTicket(server, request);
                  iterator.remove();
               }
            }
         }
      }
   }

   @SubscribeEvent
   public static void onLoggedOut(PlayerLoggedOutEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         SurfaceRescue.Request request = REQUESTS.remove(player.getUUID());
         if (request != null) {
            MinecraftServer server = player.getServer();
            if (server != null) {
               releaseTicket(server, request);
            }
         }
      }
   }

   @SubscribeEvent
   public static void onServerStopped(ServerStoppedEvent event) {
      REQUESTS.clear();
   }

   private static final class IntegratedClient {
      static void acknowledge(UUID playerId) {
         Minecraft mc = Minecraft.getInstance();
         mc.execute(() -> {
            if (mc.player != null && mc.player.getUUID().equals(playerId)) {
               ChunkSkip.noteServerSurfaceTeleport();
            }
         });
      }

      static void report(String detail) {
         Minecraft.getInstance().execute(() -> MachProbe.event("surface_tp_server", detail));
      }
   }

   private static final class Request {
      final UUID id;
      final ResourceKey<Level> dimension;
      final int x;
      final int z;
      final int reason;
      int age;
      ChunkPos ticket;

      Request(UUID id, ResourceKey<Level> dimension, int x, int z, int reason) {
         this.id = id;
         this.dimension = dimension;
         this.x = x;
         this.z = z;
         this.reason = reason;
      }
   }
}
