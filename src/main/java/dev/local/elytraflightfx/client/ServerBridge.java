package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.survival.BodyGuard;
import dev.local.elytraflightfx.survival.PathSurfaceProbe;
import dev.local.elytraflightfx.survival.SurfaceRescue;
import java.io.RandomAccessFile;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundSetChunkCacheRadiusPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.LoggerFactory;

public interface ServerBridge {
   ServerBridge NONE = new ServerBridge.NoServer();
   ServerBridge LOCAL = new ServerBridge.Local();
   int RESCUE_SURFACE = 0;
   int RESCUE_VOID = 1;

   boolean local();

   default boolean canReanchor() {
      return false;
   }

   default long observedServerTickAgeMs() {
      return -1L;
   }

   default long observedServerTickMs() {
      return -1L;
   }

   boolean hasChunk(LocalPlayer var1, BlockPos var2);

   int surface(LocalPlayer var1, int var2, int var3);

   boolean isFluid(LocalPlayer var1, BlockPos var2);

   void requestChunk(LocalPlayer var1, BlockPos var2);

   void pushChunk(LocalPlayer var1, int var2, int var3);

   void pregenerateChunk(LocalPlayer var1, int var2, int var3);

   boolean serverChunkReady(LocalPlayer var1, int var2, int var3);

   boolean chunkExistsOnDisk(LocalPlayer var1, int var2, int var3);

   void forceLoadChunk(LocalPlayer var1, int var2, int var3);

   void unforceChunk(LocalPlayer var1, int var2, int var3);

   boolean syncPlayer(LocalPlayer var1);

   default boolean syncPlayerTo(LocalPlayer player, double x, double y, double z) {
      return false;
   }

   void alignPlayer(LocalPlayer var1);

   default void syncRotation(LocalPlayer player) {
   }

   void widenClientCache(LocalPlayer var1, int var2);

   float tickRatio();

   int pendingTasks();

   int viewDistance();

   int trackingViewDistance();

   boolean setViewDistance(int var1);

   void sample(Minecraft var1);

   default void requestSurface(LocalPlayer player, int blockX, int blockZ) {
   }

   default int sampledSurface(int blockX, int blockZ) {
      return Integer.MIN_VALUE;
   }

   default boolean canPathHeights() {
      return false;
   }

   default void requestPathHeights(LocalPlayer player, int[] xs, int[] zs) {
   }

   default int landingSurface() {
      return Integer.MIN_VALUE;
   }

   default void serverTick() {
   }

   default boolean syncPending() {
      return false;
   }

   default boolean syncApplied() {
      return true;
   }

   default void setBodyProtected(LocalPlayer player, boolean protect) {
   }

   default boolean beginSurfaceRescue(LocalPlayer player, double x, double y, double z) {
      return this.beginSurfaceRescue(player, x, y, z, 0);
   }

   default boolean beginSurfaceRescue(LocalPlayer player, double x, double y, double z, int reason) {
      return false;
   }

   default boolean canSurfaceRescue() {
      return false;
   }

   default boolean resumeFlightAt(LocalPlayer player, double x, double y, double z, float yaw, float pitch) {
      return false;
   }

   default boolean clearServerGlide(LocalPlayer player) {
      return false;
   }

   static ServerBridge current(Minecraft mc) {
      if (mc == null) {
         return NONE;
      } else if (mc.getSingleplayerServer() != null) {
         return LOCAL;
      } else {
         return (ServerBridge)(PeerServerBridge.active(mc) ? PeerServerBridge.INSTANCE : NONE);
      }
   }

   public static final class Local implements ServerBridge {
      private int lastServerTick = -1;
      private int accServer;
      private int accClient;
      private float ratio = -1.0F;
      private int viewDistanceOverride = -1;
      private volatile boolean syncPending;
      private volatile double syncX;
      private volatile double syncY;
      private volatile double syncZ;
      private volatile UUID syncPlayerId;
      private volatile ResourceKey<Level> syncDimension;
      private volatile int syncRequested;
      private volatile int syncDone;
      private volatile float syncYaw;
      private volatile float syncPitch;
      private int syncWaitTicks;
      private volatile boolean resumePending;
      private volatile double resumeX;
      private volatile double resumeY;
      private volatile double resumeZ;
      private volatile float resumeYaw;
      private volatile float resumePitch;
      private volatile UUID resumePlayerId;
      private volatile ResourceKey<Level> resumeDimension;
      private int resumeWaitTicks;
      private volatile int probeX = Integer.MIN_VALUE;
      private volatile int probeZ = Integer.MIN_VALUE;
      private volatile ResourceKey<Level> probeDimension;
      private volatile int probeSurface = Integer.MIN_VALUE;
      private volatile int probeChunkX = Integer.MIN_VALUE;
      private volatile int probeChunkZ = Integer.MIN_VALUE;
      private volatile int anchorSurface = Integer.MIN_VALUE;
      private final Map<Path, byte[]> regionHeaders = new HashMap<>();
      private final Map<Path, Long> regionStamps = new HashMap<>();
      private boolean bodyProtected;
      private long bodyProtectedSentAt;

      @Override
      public boolean local() {
         return true;
      }

      @Override
      public boolean canReanchor() {
         return true;
      }

      private ServerLevel level(LocalPlayer player) {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         return server != null && player != null ? server.getLevel(player.level().dimension()) : null;
      }

      private ServerPlayer serverPlayer(LocalPlayer player) {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         if (server != null && player != null) {
            for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
               if (candidate.getUUID().equals(player.getUUID())) {
                  return candidate;
               }
            }

            return null;
         } else {
            return null;
         }
      }

      @Override
      public boolean hasChunk(LocalPlayer player, BlockPos pos) {
         ServerLevel level = this.level(player);
         return level != null && level.hasChunkAt(pos);
      }

      @Override
      public int surface(LocalPlayer player, int x, int z) {
         if (player != null && player.level() != null) {
            ChunkAccess chunk = player.level().getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false);
            return chunk == null ? Integer.MIN_VALUE : chunk.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
         } else {
            return Integer.MIN_VALUE;
         }
      }

      @Override
      public boolean isFluid(LocalPlayer player, BlockPos pos) {
         return player != null && player.level() != null
            ? player.level().getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false) instanceof LevelChunk levelChunk
               && !levelChunk.getFluidState(pos).isEmpty()
            : false;
      }

      @Override
      public void pushChunk(LocalPlayer player, int chunkX, int chunkZ) {
         if (!validChunkCoord(chunkX, chunkZ)) {
            MachProbe.event("chunk_coord_reject", "push " + chunkX + "," + chunkZ);
         } else {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            ServerLevel level = this.level(player);
            if (server != null && level != null) {
               MachProbe.event("push_begin", "chunk=" + chunkX + "," + chunkZ);
               server.execute(() -> {
                  try {
                     ServerPlayer serverPlayer = this.serverPlayer(player);
                     if (serverPlayer == null) {
                        MachProbe.event("push_fail", "chunk=" + chunkX + "," + chunkZ + " no server player");
                        return;
                     }

                     LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                     if (chunk == null) {
                        MachProbe.event("push_wait", "chunk=" + chunkX + "," + chunkZ);
                        return;
                     }

                     int highest = chunk.getHighestFilledSectionIndex();
                     ClientboundLevelChunkWithLightPacket packet = new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null);
                     serverPlayer.connection.send(packet);
                     MachProbe.event("push_sent", "chunk=" + chunkX + "," + chunkZ + " highest=" + highest);
                  } catch (Throwable var9) {
                     MachProbe.event("push_fail", "chunk=" + chunkX + "," + chunkZ + " " + var9.getClass().getSimpleName() + ": " + var9.getMessage());
                  }
               });
            } else {
               MachProbe.event("push_fail", "chunk=" + chunkX + "," + chunkZ + " no server/level");
            }
         }
      }

      @Override
      public void pregenerateChunk(LocalPlayer player, int chunkX, int chunkZ) {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         ServerLevel level = this.level(player);
         if (server != null && level != null) {
            server.execute(() -> {
               try {
                  if (level.getChunkSource().hasChunk(chunkX, chunkZ)) {
                     return;
                  }

                  ChunkPos pos = new ChunkPos(chunkX, chunkZ);
                  level.getChunkSource().addRegionTicket(TicketType.UNKNOWN, pos, 0, pos);
               } catch (Throwable var4x) {
               }
            });
         }
      }

      @Override
      public boolean serverChunkReady(LocalPlayer player, int chunkX, int chunkZ) {
         ServerLevel level = this.level(player);
         return level != null && level.getChunkSource().hasChunk(chunkX, chunkZ);
      }

      @Override
      public boolean chunkExistsOnDisk(LocalPlayer player, int chunkX, int chunkZ) {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         ServerLevel level = this.level(player);
         if (server != null && level != null) {
            try {
               Path root = server.getWorldPath(LevelResource.ROOT);
               String dimFolder = dimensionFolder(level.dimension().location());
               Path regionDir = dimFolder.isEmpty() ? root.resolve("region") : root.resolve(dimFolder).resolve("region");
               Path file = regionDir.resolve("r." + (chunkX >> 5) + "." + (chunkZ >> 5) + ".mca");
               byte[] header = this.regionHeader(file);
               if (header == null) {
                  return false;
               } else {
                  int index = (chunkX & 31) + (chunkZ & 31) * 32;
                  int i = index * 4;
                  int sectorOffset = (header[i] & 255) << 16 | (header[i + 1] & 255) << 8 | header[i + 2] & 255;
                  int sectorCount = header[i + 3] & 255;
                  return sectorOffset != 0 && sectorCount != 0;
               }
            } catch (Throwable var15) {
               return false;
            }
         } else {
            return false;
         }
      }

      private static boolean validChunkCoord(int chunkX, int chunkZ) {
         return Math.abs((long)chunkX) <= 2000000L && Math.abs((long)chunkZ) <= 2000000L;
      }

      private byte[] regionHeader(Path file) {
         try {
            long stamp = Files.getLastModifiedTime(file).toMillis();
            Long cachedStamp = this.regionStamps.get(file);
            byte[] cached = this.regionHeaders.get(file);
            if (cached != null && cachedStamp != null && cachedStamp == stamp) {
               return cached;
            } else {
               byte[] header = new byte[4096];
               RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r");

               try {
                  raf.readFully(header);
               } catch (Throwable var11) {
                  try {
                     raf.close();
                  } catch (Throwable var10) {
                     var11.addSuppressed(var10);
                  }

                  throw var11;
               }

               raf.close();
               if (this.regionHeaders.size() > 24) {
                  this.regionHeaders.clear();
                  this.regionStamps.clear();
               }

               this.regionHeaders.put(file, header);
               this.regionStamps.put(file, stamp);
               return header;
            }
         } catch (Throwable var12) {
            return null;
         }
      }

      @Override
      public void forceLoadChunk(LocalPlayer player, int chunkX, int chunkZ) {
         if (!validChunkCoord(chunkX, chunkZ)) {
            MachProbe.event("chunk_coord_reject", "force " + chunkX + "," + chunkZ);
         } else {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            ServerLevel level = this.level(player);
            if (server != null && level != null) {
               server.execute(() -> {
                  try {
                     ChunkPos pos = new ChunkPos(chunkX, chunkZ);
                     if (!level.getChunkSource().hasChunk(chunkX, chunkZ)) {
                        level.getChunkSource().addRegionTicket(TicketType.FORCED, pos, 0, pos);
                     }
                  } catch (Throwable var4x) {
                  }
               });
            }
         }
      }

      @Override
      public void unforceChunk(LocalPlayer player, int chunkX, int chunkZ) {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         ServerLevel level = this.level(player);
         if (server != null && level != null) {
            server.execute(() -> {
               try {
                  ChunkPos pos = new ChunkPos(chunkX, chunkZ);
                  level.getChunkSource().removeRegionTicket(TicketType.FORCED, pos, 0, pos);
               } catch (Throwable var4x) {
               }
            });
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

      @Override
      public void requestChunk(LocalPlayer player, BlockPos pos) {
         ServerLevel level = this.level(player);
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         if (level != null && server != null) {
            int cx = pos.getX() >> 4;
            int cz = pos.getZ() >> 4;
            if (!level.hasChunkAt(pos)) {
               server.execute(() -> {
                  try {
                     if (level.getChunkSource().hasChunk(cx, cz)) {
                        return;
                     }

                     ChunkPos ticketPos = new ChunkPos(cx, cz);
                     level.getChunkSource().addRegionTicket(TicketType.UNKNOWN, ticketPos, 0, ticketPos);
                  } catch (Throwable var4x) {
                  }
               });
            }
         }
      }

      @Override
      public boolean syncPlayer(LocalPlayer player) {
         return player == null ? false : this.syncPlayerTo(player, player.getX(), player.getY(), player.getZ());
      }

      @Override
      public boolean syncPlayerTo(LocalPlayer player, double x, double y, double z) {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         if (server != null && player != null) {
            this.syncX = x;
            this.syncY = y;
            this.syncZ = z;
            this.syncYaw = player.getYRot();
            this.syncPitch = player.getXRot();
            this.syncPlayerId = player.getUUID();
            this.syncDimension = player.level().dimension();
            this.syncRequested++;
            this.syncPending = true;
            this.syncWaitTicks = 0;
            return true;
         } else {
            return false;
         }
      }

      @Override
      public boolean syncPending() {
         return this.syncPending;
      }

      @Override
      public boolean syncApplied() {
         return !this.syncPending && this.syncRequested > 0 && this.syncDone >= this.syncRequested;
      }

      @Override
      public void syncRotation(LocalPlayer player) {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         if (server != null && player != null) {
            float yaw = player.getYRot();
            float pitch = player.getXRot();
            UUID id = player.getUUID();
            server.execute(() -> {
               try {
                  ServerPlayer serverPlayer = server.getPlayerList().getPlayer(id);
                  if (serverPlayer != null) {
                     serverPlayer.setYRot(yaw);
                     serverPlayer.setXRot(pitch);
                     serverPlayer.setDeltaMovement(0.0, 0.0, 0.0);
                     serverPlayer.fallDistance = 0.0F;
                  }
               } catch (Throwable var5x) {
               }
            });
         }
      }

      @Override
      public void setBodyProtected(LocalPlayer player, boolean protect) {
         long now = System.nanoTime();
         if (protect != this.bodyProtected || now - this.bodyProtectedSentAt >= 1000000000L) {
            this.bodyProtected = protect;
            this.bodyProtectedSentAt = now;
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            if (server != null && player != null) {
               UUID id = player.getUUID();
               server.execute(() -> {
                  try {
                     ServerPlayer serverPlayer = server.getPlayerList().getPlayer(id);
                     if (serverPlayer != null) {
                        BodyGuard.protect(serverPlayer, protect);
                     }
                  } catch (Throwable var4) {
                  }
               });
            }
         }
      }

      @Override
      public boolean beginSurfaceRescue(LocalPlayer player, double x, double y, double z, int reason) {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         if (server != null && player != null && player.level() != null) {
            UUID id = player.getUUID();
            ResourceKey<Level> dimension = player.level().dimension();
            server.execute(() -> SurfaceRescue.request(server, id, dimension, x, y, z, reason));
            return true;
         } else {
            return false;
         }
      }

      @Override
      public boolean canSurfaceRescue() {
         return true;
      }

      @Override
      public boolean resumeFlightAt(LocalPlayer player, double x, double y, double z, float yaw, float pitch) {
         if (player != null && player.level() != null) {
            this.resumeX = x;
            this.resumeY = y;
            this.resumeZ = z;
            this.resumeYaw = yaw;
            this.resumePitch = pitch;
            this.resumePlayerId = player.getUUID();
            this.resumeDimension = player.level().dimension();
            this.resumeWaitTicks = 0;
            this.resumePending = true;
            return true;
         } else {
            return false;
         }
      }

      private void pumpResume(MinecraftServer server) {
         if (this.resumePending) {
            if (++this.resumeWaitTicks > 600) {
               this.resumePending = false;
               MachProbe.event("flight_resume", "teleport gave up (destination chunk never loaded)");
            } else {
               UUID id = this.resumePlayerId;
               ResourceKey<Level> dimension = this.resumeDimension;
               if (id != null && dimension != null) {
                  ServerLevel level = server.getLevel(dimension);
                  if (level == null) {
                     this.resumePending = false;
                  } else {
                     int chunkX = Mth.floor(this.resumeX) >> 4;
                     int chunkZ = Mth.floor(this.resumeZ) >> 4;
                     if (level.getChunkSource().getChunkNow(chunkX, chunkZ) == null) {
                        ChunkPos pos = new ChunkPos(chunkX, chunkZ);
                        level.getChunkSource().addRegionTicket(TicketType.UNKNOWN, pos, 0, pos);
                     } else {
                        ServerPlayer serverPlayer = server.getPlayerList().getPlayer(id);
                        if (serverPlayer != null) {
                           this.resumePending = false;

                           try {
                              serverPlayer.setDeltaMovement(0.0, 0.0, 0.0);
                              serverPlayer.fallDistance = 0.0F;
                              serverPlayer.connection.teleport(this.resumeX, this.resumeY, this.resumeZ, this.resumeYaw, this.resumePitch);
                              MachProbe.event(
                                 "flight_resume",
                                 "teleport x="
                                    + String.format(Locale.ROOT, "%.0f", this.resumeX)
                                    + " y="
                                    + String.format(Locale.ROOT, "%.0f", this.resumeY)
                                    + " z="
                                    + String.format(Locale.ROOT, "%.0f", this.resumeZ)
                              );
                           } catch (Throwable var9) {
                              MachProbe.event("flight_resume", "teleport failed: " + var9);
                           }
                        }
                     }
                  }
               } else {
                  this.resumePending = false;
               }
            }
         }
      }

      @Override
      public boolean clearServerGlide(LocalPlayer player) {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         if (server != null && player != null) {
            UUID id = player.getUUID();
            server.execute(() -> {
               try {
                  for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
                     if (candidate.getUUID().equals(id) && candidate.isFallFlying()) {
                        candidate.stopFallFlying();
                        MachProbe.event("server_glide_cleared", "");
                     }
                  }
               } catch (Throwable var4) {
               }
            });
            return true;
         } else {
            return false;
         }
      }

      @Override
      public void requestSurface(LocalPlayer player, int blockX, int blockZ) {
         if (player != null && player.level() != null) {
            this.probeX = blockX;
            this.probeZ = blockZ;
            this.probeDimension = player.level().dimension();
         }
      }

      @Override
      public int sampledSurface(int blockX, int blockZ) {
         return this.probeSurface != Integer.MIN_VALUE && this.probeChunkX == blockX >> 4 && this.probeChunkZ == blockZ >> 4
            ? this.probeSurface
            : Integer.MIN_VALUE;
      }

      @Override
      public boolean canPathHeights() {
         return Minecraft.getInstance().getSingleplayerServer() != null;
      }

      @Override
      public void requestPathHeights(LocalPlayer player, int[] xs, int[] zs) {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         if (server != null && player != null && player.level() != null) {
            PathSurfaceProbe.request(server, player.level().dimension(), xs, zs);
         }
      }

      @Override
      public int landingSurface() {
         return this.anchorSurface;
      }

      private void pumpProbe(MinecraftServer server) {
         int px = this.probeX;
         int pz = this.probeZ;
         ResourceKey<Level> dimension = this.probeDimension;
         if (px != Integer.MIN_VALUE && dimension != null) {
            ServerLevel level = server.getLevel(dimension);
            if (level != null) {
               int cx = px >> 4;
               int cz = pz >> 4;
               LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
               if (chunk == null) {
                  ChunkPos ticketPos = new ChunkPos(cx, cz);
                  level.getChunkSource().addRegionTicket(TicketType.UNKNOWN, ticketPos, 0, ticketPos);
               } else {
                  int surface = sampleLandingSurface(chunk, px, pz);
                  this.probeSurface = surface;
                  this.probeChunkX = cx;
                  this.probeChunkZ = cz;
               }
            }
         }
      }

      private static int sampleLandingSurface(LevelChunk chunk, int blockX, int blockZ) {
         int best = Integer.MIN_VALUE;
         int minY = chunk.getMinBuildHeight();

         for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
               int h = chunk.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, blockX + dx & 15, blockZ + dz & 15);
               if (h > minY && h > best) {
                  best = h;
               }
            }
         }

         return best;
      }

      @Override
      public void serverTick() {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         if (server == null) {
            this.syncPending = false;
         } else {
            this.pumpProbe(server);
            this.pumpResume(server);
            if (this.syncPending) {
               if (++this.syncWaitTicks > 600) {
                  this.syncPending = false;
                  this.syncWaitTicks = 0;
                  MachProbe.event("anchor_timeout", "destination chunk never loaded");
               } else if (this.syncPlayerId != null && this.syncDimension != null) {
                  ServerLevel level = server.getLevel(this.syncDimension);
                  if (level == null) {
                     this.syncPending = false;
                  } else {
                     int cx = Mth.floor(this.syncX) >> 4;
                     int cz = Mth.floor(this.syncZ) >> 4;
                     LevelChunk ready = level.getChunkSource().getChunkNow(cx, cz);
                     if (ready == null) {
                        ChunkPos ticketPos = new ChunkPos(cx, cz);
                        level.getChunkSource().addRegionTicket(TicketType.UNKNOWN, ticketPos, 0, ticketPos);
                     } else {
                        ServerPlayer serverPlayer = null;

                        for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
                           if (candidate.getUUID().equals(this.syncPlayerId)) {
                              serverPlayer = candidate;
                              break;
                           }
                        }

                        if (serverPlayer == null) {
                           this.syncPending = false;
                        } else {
                           int requested = this.syncRequested;

                           try {
                              this.anchorSurface = sampleLandingSurface(ready, Mth.floor(this.syncX), Mth.floor(this.syncZ));
                              serverPlayer.setPos(this.syncX, this.syncY, this.syncZ);
                              serverPlayer.setYRot(this.syncYaw);
                              serverPlayer.setXRot(this.syncPitch);
                              resetMoveBookkeeping(serverPlayer, this.syncX, this.syncY, this.syncZ);
                              this.syncDone = requested;
                              this.syncPending = this.syncRequested != requested;
                           } catch (Throwable var9) {
                           }
                        }
                     }
                  }
               } else {
                  this.syncPending = false;
               }
            }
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

      @Override
      public void alignPlayer(LocalPlayer player) {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         if (server != null && player != null && player.level() != null) {
            double px = player.getX();
            double py = player.getY();
            double pz = player.getZ();
            float yaw = player.getYRot();
            float pitch = player.getXRot();
            ResourceKey<Level> dimension = player.level().dimension();
            server.execute(() -> {
               try {
                  ServerLevel level = server.getLevel(dimension);
                  if (level == null) {
                     return;
                  }

                  if (level.getChunkSource().getChunkNow(Mth.floor(px) >> 4, Mth.floor(pz) >> 4) == null) {
                     return;
                  }

                  ServerPlayer serverPlayer = this.serverPlayer(player);
                  if (serverPlayer == null) {
                     return;
                  }

                  serverPlayer.setDeltaMovement(0.0, 0.0, 0.0);
                  serverPlayer.fallDistance = 0.0F;
                  serverPlayer.teleportTo(level, px, py, pz, yaw, pitch);
               } catch (Throwable var14) {
               }
            });
         }
      }

      @Override
      public void widenClientCache(LocalPlayer player, int radiusChunks) {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         if (server != null) {
            int radius = Math.min(64, Math.max(12, radiusChunks));
            server.execute(() -> {
               try {
                  ServerPlayer serverPlayer = this.serverPlayer(player);
                  if (serverPlayer != null) {
                     serverPlayer.connection.send(new ClientboundSetChunkCacheRadiusPacket(radius));
                  }
               } catch (Throwable var4x) {
               }
            });
         }
      }

      @Override
      public float tickRatio() {
         return this.ratio;
      }

      @Override
      public int pendingTasks() {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         ServerLevel level = server == null ? null : server.overworld();
         return level == null ? -1 : level.getChunkSource().getPendingTasksCount();
      }

      @Override
      public int viewDistance() {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         return server == null ? -1 : server.getPlayerList().getViewDistance();
      }

      @Override
      public int trackingViewDistance() {
         return this.viewDistanceOverride >= 0 ? this.viewDistanceOverride : this.viewDistance();
      }

      @Override
      public boolean setViewDistance(int distance) {
         MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
         if (server == null) {
            return false;
         } else {
            this.viewDistanceOverride = distance;
            server.execute(() -> {
               try {
                  for (ServerLevel level : server.getAllLevels()) {
                     level.getChunkSource().setViewDistance(distance);
                  }
               } catch (Throwable var4) {
                  LoggerFactory.getLogger("ProjectMach").warn("[projectmach] view distance change to {} failed: {}", distance, var4.toString());
               }
            });
            return true;
         }
      }

      @Override
      public void sample(Minecraft mc) {
         MinecraftServer server = mc == null ? null : mc.getSingleplayerServer();
         if (server == null) {
            this.lastServerTick = -1;
            this.accServer = 0;
            this.accClient = 0;
            this.ratio = -1.0F;
         } else {
            int tick = server.getTickCount();
            if (this.lastServerTick >= 0 && tick >= this.lastServerTick) {
               this.accServer = this.accServer + (tick - this.lastServerTick);
            }

            this.lastServerTick = tick;
            this.accClient++;
            if (this.accClient >= 20) {
               this.ratio = (float)this.accServer / this.accClient;
               this.accServer = 0;
               this.accClient = 0;
            }
         }
      }
   }

   public static final class NoServer implements ServerBridge {
      @Override
      public boolean local() {
         return false;
      }

      @Override
      public boolean hasChunk(LocalPlayer player, BlockPos pos) {
         return player != null && player.level().hasChunkAt(pos);
      }

      @Override
      public int surface(LocalPlayer player, int x, int z) {
         return Integer.MIN_VALUE;
      }

      @Override
      public boolean isFluid(LocalPlayer player, BlockPos pos) {
         return player != null && player.level() != null && player.level().hasChunkAt(pos) && !player.level().getFluidState(pos).isEmpty();
      }

      @Override
      public void requestChunk(LocalPlayer player, BlockPos pos) {
      }

      @Override
      public void pushChunk(LocalPlayer player, int chunkX, int chunkZ) {
      }

      @Override
      public void pregenerateChunk(LocalPlayer player, int chunkX, int chunkZ) {
      }

      @Override
      public boolean serverChunkReady(LocalPlayer player, int chunkX, int chunkZ) {
         return false;
      }

      @Override
      public boolean chunkExistsOnDisk(LocalPlayer player, int chunkX, int chunkZ) {
         return false;
      }

      @Override
      public void forceLoadChunk(LocalPlayer player, int chunkX, int chunkZ) {
      }

      @Override
      public void unforceChunk(LocalPlayer player, int chunkX, int chunkZ) {
      }

      @Override
      public boolean syncPlayer(LocalPlayer player) {
         return false;
      }

      @Override
      public void alignPlayer(LocalPlayer player) {
      }

      @Override
      public void widenClientCache(LocalPlayer player, int radiusChunks) {
      }

      @Override
      public float tickRatio() {
         return -1.0F;
      }

      @Override
      public int pendingTasks() {
         return -1;
      }

      @Override
      public int viewDistance() {
         return -1;
      }

      @Override
      public int trackingViewDistance() {
         return -1;
      }

      @Override
      public boolean setViewDistance(int distance) {
         return false;
      }

      @Override
      public void sample(Minecraft mc) {
      }
   }
}
