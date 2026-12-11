package dev.local.elytraflightfx.network;

import dev.local.elytraflightfx.survival.BodyGuard;
import dev.local.elytraflightfx.survival.MachCoreData;
import dev.local.elytraflightfx.survival.PathSurfaceProbe;
import dev.local.elytraflightfx.survival.SurfaceRescue;
import dev.local.elytraflightfx.survival.SurvivalConfig;
import java.io.RandomAccessFile;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundSetChunkCacheRadiusPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@EventBusSubscriber(
   modid = "projectmach"
)
public final class PeerBridgeServer {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final int MAX_CHUNK_QUEUE = 256;
   private static final int MAX_SURFACE_QUEUE = 16;
   private static final int CHUNK_BUDGET_PER_TICK = 8;
   private static final int SURFACE_BUDGET_PER_TICK = 2;
   private static final int JOB_TIMEOUT_TICKS = 200;
   private static final int ANCHOR_TIMEOUT_TICKS = 600;
   private static final int MAX_CHUNK_COORD = 2000000;
   private static final Map<UUID, PeerBridgeServer.PeerState> PEERS = new HashMap<>();
   private static volatile long lastTickEndNs;
   private static volatile long lastTickMs;
   private static boolean anchorProbed;
   private static boolean pushProbed;

   private PeerBridgeServer() {
   }

   @SubscribeEvent
   public static void onServerTick(ServerTickEvent.Post event) {
      {
         MinecraftServer server = event.getServer();
         if (server != null) {
            long now = System.nanoTime();
            if (lastTickEndNs != 0L) {
               lastTickMs = Math.min((now - lastTickEndNs) / 1000000L, 5000L);
            } else {
               lastTickMs = 0L;
            }

            lastTickEndNs = now;
            if (!SurvivalConfig.peerChunkSkip()) {
               if (!PEERS.isEmpty()) {
                  PEERS.clear();
               }
            } else if (!PEERS.isEmpty()) {
               for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                  PeerBridgeServer.PeerState state = PEERS.get(player.getUUID());
                  if (state != null) {
                     if (!player.hasDisconnected() && !player.isRemoved()) {
                        try {
                           pumpResume(player, state);
                           pumpAnchor(player, state);
                           pumpChunks(player, state);
                           pumpSurfaces(player, state);
                        } catch (Throwable var8) {
                           LOG.debug("[projectmach] peer pump failed for {}: {}", player.getName().getString(), var8.toString());
                        }
                     } else {
                        PEERS.remove(player.getUUID());
                     }
                  }
               }
            }
         }
      }
   }

   public static int worldIdentity(MinecraftServer server) {
      if (server == null) {
         return 0;
      } else {
         String name = server.getWorldData().getLevelName();
         long seed = 0L;

         try {
            if (server.overworld() != null) {
               seed = server.overworld().getSeed();
            }
         } catch (Throwable var5) {
         }

         return 31 * name.hashCode() + Long.hashCode(seed);
      }
   }

   @SubscribeEvent
   public static void onLogin(PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         ContrailNetwork.sendPeerHello(player, SurvivalConfig.peerChunkSkip(), worldIdentity(player.server));
      }
   }

   @SubscribeEvent
   public static void onLogout(PlayerLoggedOutEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         releaseForced(player.serverLevel(), PEERS.remove(player.getUUID()));
      }
   }

   public static void handlePathHeights(ServerPlayer from, int[] xs, int[] zs) {
      if (from != null && !from.hasDisconnected() && xs != null && zs != null && xs.length != 0) {
         if (SurvivalConfig.peerChunkSkip() && MachCoreData.hasCore(from)) {
            int count = Math.min(Math.min(xs.length, zs.length), 12);
            int[] hx = Arrays.copyOf(xs, count);
            int[] hz = Arrays.copyOf(zs, count);
            int[] hs = new int[count];
            ServerLevel level = from.serverLevel();

            for (int i = 0; i < count; i++) {
               hs[i] = PathSurfaceProbe.surfaceAt(level, hx[i], hz[i]);
            }

            ContrailNetwork.sendPathHeights(from, hx, hz, hs);
         }
      }
   }

   public static void handleRequest(ServerPlayer from, int seq, int op, double x, double y, double z, float yaw, float pitch, int a, int b) {
      if (from != null && !from.hasDisconnected()) {
         if (op == 0) {
            ContrailNetwork.sendPeerHello(from, SurvivalConfig.peerChunkSkip(), worldIdentity(from.server));
         } else if (SurvivalConfig.peerChunkSkip()) {
            if (op == 12) {
               ContrailNetwork.sendPeerReply(from, seq, op, 1, (int)Math.min(2147483647L, lastTickMs), (int)serverTickAgeMs(), pendingTasks(from));
            } else if (op == 13) {
               BodyGuard.protect(from, a != 0);
            } else if (MachCoreData.hasCore(from)) {
               PeerBridgeServer.PeerState state = PEERS.computeIfAbsent(from.getUUID(), key -> new PeerBridgeServer.PeerState());
               switch (op) {
                  case 1:
                     state.anchorPending = true;
                     state.anchorSeq = seq;
                     state.ax = x;
                     state.ay = y;
                     state.az = z;
                     state.anchorYaw = yaw;
                     state.anchorPitch = pitch;
                     state.anchorWait = 0;
                     break;
                  case 2:
                  case 3:
                  case 4:
                  case 5:
                  case 6:
                  case 7:
                  case 12:
                  case 13:
                  default:
                     if (!validChunk(a, b)) {
                        ContrailNetwork.sendPeerReply(from, seq, op, 0, 0, 0, 0);
                        return;
                     }

                     if (state.chunks.size() >= 256) {
                        state.chunks.pollFirst();
                     }

                     state.chunks.addLast(new int[]{op, a, b, seq, 0});
                     break;
                  case 8:
                     if (validChunk(a >> 4, b >> 4)) {
                        if (state.surfaces.size() >= 16) {
                           state.surfaces.pollFirst();
                        }

                        state.surfaces.addLast(new int[]{a, b, seq, 0});
                     }
                     break;
                  case 9:
                     from.setYRot(yaw);
                     from.setXRot(pitch);
                     from.setDeltaMovement(0.0, 0.0, 0.0);
                     from.fallDistance = 0.0F;
                     break;
                  case 10:
                     try {
                        if (from.isFallFlying()) {
                           from.stopFallFlying();
                        }
                     } catch (Throwable var18) {
                     }
                     break;
                  case 11:
                     int radius = Math.max(2, Math.min(64, a));

                     try {
                        from.connection.send(new ClientboundSetChunkCacheRadiusPacket(radius));
                     } catch (Throwable var17) {
                     }
                     break;
                  case 14:
                     state.resumePending = true;
                     state.rx = x;
                     state.ry = y;
                     state.rz = z;
                     state.resumeYaw = yaw;
                     state.resumePitch = pitch;
                     state.resumeWait = 0;
                     break;
                  case 15:
                     try {
                        SurfaceRescue.request(from.getServer(), from.getUUID(), from.serverLevel().dimension(), x, y, z, a);
                     } catch (Throwable var16) {
                     }
               }
            }
         }
      }
   }

   private static void pumpAnchor(ServerPlayer player, PeerBridgeServer.PeerState state) {
      if (state.anchorPending) {
         if (++state.anchorWait > 600) {
            state.anchorPending = false;
            ContrailNetwork.sendPeerReply(player, state.anchorSeq, 1, 0, 0, 0, 0);
         } else {
            ServerLevel level = player.serverLevel();
            int blockX = Mth.floor(state.ax);
            int blockZ = Mth.floor(state.az);
            int chunkX = blockX >> 4;
            int chunkZ = blockZ >> 4;
            LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (chunk == null) {
               ticket(level, chunkX, chunkZ);
            } else {
               int seq = state.anchorSeq;

               try {
                  int surface = sampleLandingSurface(chunk, blockX, blockZ);
                  state.anchorPending = false;
                  state.anchorWait = 0;
                  player.setPos(state.ax, state.ay, state.az);
                  player.setYRot(state.anchorYaw);
                  player.setXRot(state.anchorPitch);
                  player.setDeltaMovement(0.0, 0.0, 0.0);
                  player.fallDistance = 0.0F;
                  resetMoveBookkeeping(player, state.ax, state.ay, state.az);
                  level.getChunkSource().move(player);
                  ContrailNetwork.sendPeerReply(player, seq, 1, 1, surface, 0, 0);
                  if (!anchorProbed) {
                     anchorProbed = true;
                     LOG.info(
                        "[projectmach] peer anchor applied for {} at {},{},{} surface={}",
                        new Object[]{player.getName().getString(), Mth.floor(state.ax), Mth.floor(state.ay), Mth.floor(state.az), surface}
                     );
                  }
               } catch (Throwable var10) {
                  state.anchorPending = false;
                  ContrailNetwork.sendPeerReply(player, seq, 1, 0, 0, 0, 0);
                  LOG.debug("[projectmach] peer anchor failed for {}: {}", player.getName().getString(), var10.toString());
               }
            }
         }
      }
   }

   private static void pumpResume(ServerPlayer player, PeerBridgeServer.PeerState state) {
      if (state.resumePending) {
         if (++state.resumeWait > 600) {
            state.resumePending = false;
            LOG.info("[projectmach] peer resume gave up for {} (destination chunk never loaded)", player.getName().getString());
         } else {
            ServerLevel level = player.serverLevel();
            int chunkX = Mth.floor(state.rx) >> 4;
            int chunkZ = Mth.floor(state.rz) >> 4;
            if (level.getChunkSource().getChunkNow(chunkX, chunkZ) == null) {
               ticket(level, chunkX, chunkZ);
            } else {
               state.resumePending = false;

               try {
                  player.setDeltaMovement(0.0, 0.0, 0.0);
                  player.fallDistance = 0.0F;
                  player.connection.teleport(state.rx, state.ry, state.rz, state.resumeYaw, state.resumePitch);
                  LOG.info(
                     "[projectmach] peer resume teleport for {} to {},{},{}",
                     new Object[]{player.getName().getString(), Mth.floor(state.rx), Mth.floor(state.ry), Mth.floor(state.rz)}
                  );
               } catch (Throwable var6) {
                  LOG.debug("[projectmach] peer resume failed for {}: {}", player.getName().getString(), var6.toString());
               }
            }
         }
      }
   }

   private static void pumpChunks(ServerPlayer player, PeerBridgeServer.PeerState state) {
      int budget = 8;
      ServerLevel level = player.serverLevel();

      while (budget-- > 0 && !state.chunks.isEmpty()) {
         int[] job = state.chunks.pollFirst();

         try {
            processChunkJob(player, level, state, job);
         } catch (Throwable var6) {
            reply(player, job[3], job[0], 0, job[1], job[2], 0);
         }
      }
   }

   private static void processChunkJob(ServerPlayer player, ServerLevel level, PeerBridgeServer.PeerState state, int[] job) {
      int op = job[0];
      int chunkX = job[1];
      int chunkZ = job[2];
      int seq = job[3];
      int wait = job[4];
      long key = ChunkPos.asLong(chunkX, chunkZ);
      if (op == 5) {
         ChunkPos pos = new ChunkPos(chunkX, chunkZ);
         level.getChunkSource().removeRegionTicket(TicketType.FORCED, pos, 0, pos);
         state.forced.remove(key);
         reply(player, seq, op, 1, chunkX, chunkZ, 0);
      } else if (op == 6) {
         boolean ready = level.getChunkSource().hasChunk(chunkX, chunkZ);
         reply(player, seq, op, 1, chunkX, chunkZ, ready ? 1 : 0);
      } else if (op == 7) {
         boolean exists = chunkExistsOnDisk(level, chunkX, chunkZ);
         reply(player, seq, op, 1, chunkX, chunkZ, exists ? 1 : 0);
      } else if (level.getChunkSource().hasChunk(chunkX, chunkZ)) {
         if (op == 2) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (chunk != null) {
               pushChunk(player, level, chunk);
               if (!pushProbed) {
                  pushProbed = true;
                  LOG.info("[projectmach] peer chunk push for {} chunk={},{}", new Object[]{player.getName().getString(), chunkX, chunkZ});
               }
            }
         }

         reply(player, seq, op, 1, chunkX, chunkZ, 0);
      } else {
         if (op == 4 && state.forced.add(key)) {
            ChunkPos pos = new ChunkPos(chunkX, chunkZ);
            level.getChunkSource().addRegionTicket(TicketType.FORCED, pos, 0, pos);
         } else {
            ticket(level, chunkX, chunkZ);
         }

         if (wait < 200) {
            job[4] = wait + 1;
            state.chunks.addLast(job);
         }
      }
   }

   private static void pumpSurfaces(ServerPlayer player, PeerBridgeServer.PeerState state) {
      int budget = 2;
      ServerLevel level = player.serverLevel();

      while (budget-- > 0 && !state.surfaces.isEmpty()) {
         int[] probe = state.surfaces.pollFirst();
         int blockX = probe[0];
         int blockZ = probe[1];
         int seq = probe[2];
         int wait = probe[3];
         int chunkX = blockX >> 4;
         int chunkZ = blockZ >> 4;
         LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
         if (chunk == null) {
            ticket(level, chunkX, chunkZ);
            if (wait < 200) {
               probe[3] = wait + 1;
               state.surfaces.addLast(probe);
            }
         } else {
            int surface = sampleLandingSurface(chunk, blockX, blockZ);
            ContrailNetwork.sendPeerReply(player, seq, 8, surface == Integer.MIN_VALUE ? 0 : 1, blockX, blockZ, surface);
         }
      }
   }

   private static void reply(ServerPlayer player, int seq, int op, int status, int chunkX, int chunkZ) {
      ContrailNetwork.sendPeerReply(player, seq, op, status, chunkX, chunkZ, 0);
   }

   private static void reply(ServerPlayer player, int seq, int op, int status, int chunkX, int chunkZ, int flag) {
      ContrailNetwork.sendPeerReply(player, seq, op, status, chunkX, chunkZ, flag);
   }

   private static void ticket(ServerLevel level, int chunkX, int chunkZ) {
      try {
         if (level.getChunkSource().hasChunk(chunkX, chunkZ)) {
            return;
         }

         ChunkPos pos = new ChunkPos(chunkX, chunkZ);
         level.getChunkSource().addRegionTicket(TicketType.UNKNOWN, pos, 0, pos);
      } catch (Throwable var4) {
      }
   }

   private static void pushChunk(ServerPlayer player, ServerLevel level, LevelChunk chunk) {
      try {
         player.connection.send(new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null));
      } catch (Throwable var4) {
      }
   }

   private static int sampleLandingSurface(LevelChunk chunk, int blockX, int blockZ) {
      int best = Integer.MIN_VALUE;
      int minY = chunk.getMinBuildHeight();

      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            int height = chunk.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, blockX + dx & 15, blockZ + dz & 15);
            if (height > minY && height > best) {
               best = height;
            }
         }
      }

      return best;
   }

   private static boolean validChunk(int chunkX, int chunkZ) {
      return Math.abs((long)chunkX) <= 2000000L && Math.abs((long)chunkZ) <= 2000000L;
   }

   private static long serverTickAgeMs() {
      long last = lastTickEndNs;
      return last == 0L ? 0L : Math.min((System.nanoTime() - last) / 1000000L, 10000L);
   }

   private static int pendingTasks(ServerPlayer player) {
      try {
         return player.serverLevel().getChunkSource().getPendingTasksCount();
      } catch (Throwable var2) {
         return -1;
      }
   }

   private static void releaseForced(ServerLevel level, PeerBridgeServer.PeerState state) {
      if (state != null && !state.forced.isEmpty() && level != null) {
         for (long key : state.forced) {
            try {
               ChunkPos pos = new ChunkPos(key);
               level.getChunkSource().removeRegionTicket(TicketType.FORCED, pos, 0, pos);
            } catch (Throwable var6) {
            }
         }

         state.forced.clear();
      }
   }

   private static boolean chunkExistsOnDisk(ServerLevel level, int chunkX, int chunkZ) {
      try {
         MinecraftServer server = level.getServer();
         Path root = server.getWorldPath(LevelResource.ROOT);
         String dimensionFolder = dimensionFolder(level.dimension().location());
         Path regionDir = dimensionFolder.isEmpty() ? root.resolve("region") : root.resolve(dimensionFolder).resolve("region");
         Path file = regionDir.resolve("r." + (chunkX >> 5) + "." + (chunkZ >> 5) + ".mca");
         if (!Files.exists(file)) {
            return false;
         } else {
            byte[] header = new byte[4096];

            try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
               raf.readFully(header);
            }

            int index = (chunkX & 31) + (chunkZ & 31) * 32;
            int offset = index * 4;
            int sectorOffset = (header[offset] & 255) << 16 | (header[offset + 1] & 255) << 8 | header[offset + 2] & 255;
            int sectorCount = header[offset + 3] & 255;
            return sectorOffset != 0 && sectorCount != 0;
         }
      } catch (Throwable var15) {
         return false;
      }
   }

   private static String dimensionFolder(ResourceLocation id) {
      if (id.equals(Level.OVERWORLD.location())) {
         return "";
      } else if (id.equals(Level.NETHER.location())) {
         return "DIM-1";
      } else {
         return id.equals(Level.END.location()) ? "DIM1" : "dimensions/" + id.getNamespace() + "/" + id.getPath();
      }
   }

   private static void resetMoveBookkeeping(ServerPlayer serverPlayer, double x, double y, double z) {
      Object listener = serverPlayer.connection;
      if (listener != null) {
         resetMoveField(listener, x, "firstGoodX", "firstGoodX");
         resetMoveField(listener, y, "firstGoodY", "firstGoodY");
         resetMoveField(listener, z, "firstGoodZ", "firstGoodZ");
         resetMoveField(listener, x, "lastGoodX", "lastGoodX");
         resetMoveField(listener, y, "lastGoodY", "lastGoodY");
         resetMoveField(listener, z, "lastGoodZ", "lastGoodZ");
      }
   }

   private static void resetMoveField(Object target, double value, String srg, String official) {
      for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
         for (String name : new String[]{srg, official}) {
            try {
               Field field = type.getDeclaredField(name);
               field.setAccessible(true);
               field.setDouble(target, value);
               return;
            } catch (Throwable var11) {
            }
         }
      }
   }

   private static final class PeerState {
      boolean anchorPending;
      int anchorSeq;
      double ax;
      double ay;
      double az;
      float anchorYaw;
      float anchorPitch;
      int anchorWait;
      boolean resumePending;
      double rx;
      double ry;
      double rz;
      float resumeYaw;
      float resumePitch;
      int resumeWait;
      final ArrayDeque<int[]> chunks = new ArrayDeque<>();
      final ArrayDeque<int[]> surfaces = new ArrayDeque<>();
      final Set<Long> forced = new HashSet<>();
   }
}
