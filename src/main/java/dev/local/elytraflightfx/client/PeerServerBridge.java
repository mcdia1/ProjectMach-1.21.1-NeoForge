package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.network.ContrailNetwork;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap.Types;

final class PeerServerBridge implements ServerBridge {
   static final PeerServerBridge INSTANCE = new PeerServerBridge();
   private static final long READY_TTL_NS = 2000000000L;
   private static final long NOT_READY_TTL_NS = 500000000L;
   private static final long QUERY_RETRY_NS = 1000000000L;
   private static final long STATUS_ACTIVE_NS = 40000000L;
   private static final long STATUS_IDLE_NS = 1000000000L;
   private static final int QUERY_BUDGET_PER_TICK = 8;
   private static final int MAX_CACHED = 4096;
   private static Object session;
   private static boolean supported;
   private static boolean allowed;
   private static int nextSeq = 1;
   private static int serverWorldHash = Integer.MIN_VALUE;
   private static boolean anchorPending;
   private static int anchorSeqSent = -1;
   private static int anchorSeqDone = -1;
   private static int anchorSurface = Integer.MIN_VALUE;
   private static boolean bodyProtectSent;
   private static long bodyProtectSentAt;
   private static final Map<Long, Integer> chunkReady = new HashMap<>();
   private static final Map<Long, Long> chunkReadyAt = new HashMap<>();
   private static final Map<Long, Integer> chunkOnDisk = new HashMap<>();
   private static final Map<Long, Integer> surfaceByChunk = new HashMap<>();
   private static final Set<Long> chunkQueryInFlight = new HashSet<>();
   private static final Map<Long, Long> chunkQuerySentAt = new HashMap<>();
   private static final Set<Long> diskQueryInFlight = new HashSet<>();
   private static final Set<Long> surfaceQueryInFlight = new HashSet<>();
   private static final Map<Long, Long> surfaceSentAt = new HashMap<>();
   private static long statusSentAt;
   private static long statusReplyAt;
   private static int serverTickMs = -1;
   private static int serverTickAgeMs = -1;
   private static int serverPendingTasks = -1;
   private static int queryBudget;

   private PeerServerBridge() {
   }

   static boolean active(Minecraft mc) {
      if (mc != null && mc.getConnection() != null) {
         if (mc.getSingleplayerServer() != null) {
            return false;
         } else {
            Object connection = mc.getConnection();
            if (connection != session) {
               resetSession();
               session = connection;
               send(0, 0.0, 0.0, 0.0, 0.0F, 0.0F, 0, 0);
            }

            return supported && allowed;
         }
      } else {
         if (session != null) {
            resetSession();
         }

         return false;
      }
   }

   private static void resetSession() {
      session = null;
      supported = false;
      allowed = false;
      nextSeq = 1;
      serverWorldHash = Integer.MIN_VALUE;
      anchorPending = false;
      anchorSeqSent = -1;
      anchorSeqDone = -1;
      anchorSurface = Integer.MIN_VALUE;
      bodyProtectSent = false;
      bodyProtectSentAt = 0L;
      chunkReady.clear();
      chunkReadyAt.clear();
      chunkOnDisk.clear();
      surfaceByChunk.clear();
      chunkQueryInFlight.clear();
      chunkQuerySentAt.clear();
      diskQueryInFlight.clear();
      surfaceQueryInFlight.clear();
      surfaceSentAt.clear();
      statusSentAt = 0L;
      statusReplyAt = 0L;
      serverTickMs = -1;
      serverTickAgeMs = -1;
      serverPendingTasks = -1;
      queryBudget = 0;
   }

   private static void send(int op, double x, double y, double z, float yaw, float pitch, int a, int b) {
      int seq = nextSeq++;

      try {
         ContrailNetwork.sendPeerRequest(seq, op, x, y, z, yaw, pitch, a, b);
      } catch (Throwable var13) {
      }
   }

   private static int sendWithSeq(int op, double x, double y, double z, float yaw, float pitch, int a, int b) {
      int seq = nextSeq++;

      try {
         ContrailNetwork.sendPeerRequest(seq, op, x, y, z, yaw, pitch, a, b);
         return seq;
      } catch (Throwable var13) {
         return -1;
      }
   }

   static void acceptReply(int seq, int op, int status, int i1, int i2, int i3) {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.getConnection() != null) {
         if (session != mc.getConnection()) {
            resetSession();
            session = mc.getConnection();
         }

         boolean ok = status == 1;
         switch (op) {
            case 0:
               supported = true;
               allowed = ok;
               serverWorldHash = i1;
               MachProbe.event("peer_bridge", "hello allowed=" + ok + " world=" + i1);
               break;
            case 1:
               if (seq != anchorSeqSent || !anchorPending) {
                  return;
               }

               anchorPending = false;
               if (ok) {
                  anchorSeqDone = seq;
                  anchorSurface = i1;
                  MachProbe.event("peer_anchor", "applied seq=" + seq + " surface=" + i1);
               } else {
                  MachProbe.event("peer_anchor", "failed seq=" + seq);
               }
               break;
            case 2:
            case 3:
            case 4: {
               long key = ChunkPos.asLong(i1, i2);
               chunkQueryInFlight.remove(key);
               chunkQuerySentAt.remove(key);
               cacheReady(key, ok);
               break;
            }
            case 5: {
               long key = ChunkPos.asLong(i1, i2);
               chunkReady.remove(key);
               chunkReadyAt.remove(key);
               chunkQueryInFlight.remove(key);
               break;
            }
            case 6: {
               long key = ChunkPos.asLong(i1, i2);
               chunkQueryInFlight.remove(key);
               chunkQuerySentAt.remove(key);
               cacheReady(key, i3 == 1);
               break;
            }
            case 7: {
               long key = ChunkPos.asLong(i1, i2);
               diskQueryInFlight.remove(key);
               chunkOnDisk.put(key, i3 == 1 ? 1 : 0);
               break;
            }
            case 8: {
               long key = ChunkPos.asLong(i1 >> 4, i2 >> 4);
               surfaceQueryInFlight.remove(key);
               surfaceSentAt.remove(key);
               if (ok) {
                  surfaceByChunk.put(key, i3);
               }
            }
            case 9:
            case 10:
            case 11:
            default:
               break;
            case 12:
               statusReplyAt = System.nanoTime();
               serverTickMs = i1;
               serverTickAgeMs = i2;
               serverPendingTasks = i3;
         }
      }
   }

   private static void cacheReady(long key, boolean ready) {
      if (chunkReady.size() > 4096) {
         chunkReady.clear();
         chunkReadyAt.clear();
      }

      chunkReady.put(key, ready ? 1 : 0);
      chunkReadyAt.put(key, System.nanoTime());
   }

   @Override
   public boolean local() {
      return false;
   }

   @Override
   public boolean canReanchor() {
      return supported && allowed;
   }

   @Override
   public boolean hasChunk(LocalPlayer player, BlockPos pos) {
      if (player != null && player.level() != null) {
         if (clientHasChunk(player, pos.getX() >> 4, pos.getZ() >> 4)) {
            return true;
         } else {
            Integer ready = chunkReady.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
            return ready != null && ready == 1;
         }
      } else {
         return false;
      }
   }

   private static boolean clientHasChunk(LocalPlayer player, int chunkX, int chunkZ) {
      return player.level().getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false) != null;
   }

   @Override
   public int surface(LocalPlayer player, int x, int z) {
      if (player != null && player.level() != null) {
         ChunkAccess chunk = player.level().getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false);
         if (chunk != null) {
            int height = chunk.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
            if (height > player.level().getMinBuildHeight()) {
               return height;
            }
         }

         Integer sampled = surfaceByChunk.get(ChunkPos.asLong(x >> 4, z >> 4));
         return sampled == null ? Integer.MIN_VALUE : sampled;
      } else {
         return Integer.MIN_VALUE;
      }
   }

   @Override
   public boolean isFluid(LocalPlayer player, BlockPos pos) {
      return player != null
         && player.level() != null
         && clientHasChunk(player, pos.getX() >> 4, pos.getZ() >> 4)
         && !player.level().getFluidState(pos).isEmpty();
   }

   @Override
   public void requestChunk(LocalPlayer player, BlockPos pos) {
      send(3, 0.0, 0.0, 0.0, 0.0F, 0.0F, pos.getX() >> 4, pos.getZ() >> 4);
   }

   @Override
   public void pushChunk(LocalPlayer player, int chunkX, int chunkZ) {
      long key = ChunkPos.asLong(chunkX, chunkZ);
      if (!chunkQueryInFlight.contains(key)) {
         markQuery(key);
         send(2, 0.0, 0.0, 0.0, 0.0F, 0.0F, chunkX, chunkZ);
      }
   }

   @Override
   public void pregenerateChunk(LocalPlayer player, int chunkX, int chunkZ) {
      long key = ChunkPos.asLong(chunkX, chunkZ);
      if (!chunkQueryInFlight.contains(key)) {
         markQuery(key);
         send(3, 0.0, 0.0, 0.0, 0.0F, 0.0F, chunkX, chunkZ);
      }
   }

   @Override
   public boolean serverChunkReady(LocalPlayer player, int chunkX, int chunkZ) {
      long key = ChunkPos.asLong(chunkX, chunkZ);
      Integer cached = chunkReady.get(key);
      Long at = chunkReadyAt.get(key);
      long now = System.nanoTime();
      if (cached != null && at != null) {
         long ttl = cached == 1 ? 2000000000L : 500000000L;
         if (now - at < ttl) {
            return cached == 1;
         }
      }

      if (!chunkQueryInFlight.contains(key) && queryBudget > 0) {
         Long sentAt = chunkQuerySentAt.get(key);
         if (sentAt == null || now - sentAt > 1000000000L) {
            queryBudget--;
            markQuery(key);
            chunkQuerySentAt.put(key, now);
            send(6, 0.0, 0.0, 0.0, 0.0F, 0.0F, chunkX, chunkZ);
         }
      }

      return false;
   }

   @Override
   public boolean chunkExistsOnDisk(LocalPlayer player, int chunkX, int chunkZ) {
      long key = ChunkPos.asLong(chunkX, chunkZ);
      Integer cached = chunkOnDisk.get(key);
      if (cached != null) {
         return cached == 1;
      } else {
         if (diskQueryInFlight.size() < 64 && !diskQueryInFlight.contains(key)) {
            diskQueryInFlight.add(key);
            send(7, 0.0, 0.0, 0.0, 0.0F, 0.0F, chunkX, chunkZ);
         }

         return false;
      }
   }

   @Override
   public void forceLoadChunk(LocalPlayer player, int chunkX, int chunkZ) {
      send(4, 0.0, 0.0, 0.0, 0.0F, 0.0F, chunkX, chunkZ);
   }

   @Override
   public void unforceChunk(LocalPlayer player, int chunkX, int chunkZ) {
      send(5, 0.0, 0.0, 0.0, 0.0F, 0.0F, chunkX, chunkZ);
   }

   @Override
   public boolean syncPlayer(LocalPlayer player) {
      return player == null ? false : this.syncPlayerTo(player, player.getX(), player.getY(), player.getZ());
   }

   @Override
   public boolean syncPlayerTo(LocalPlayer player, double x, double y, double z) {
      if (player == null) {
         return false;
      } else {
         int seq = sendWithSeq(1, x, y, z, player.getYRot(), player.getXRot(), 0, 0);
         if (seq < 0) {
            return false;
         } else {
            anchorSeqSent = seq;
            anchorPending = true;
            return true;
         }
      }
   }

   @Override
   public boolean syncPending() {
      return anchorPending;
   }

   @Override
   public boolean syncApplied() {
      return !anchorPending && anchorSeqSent >= 0 && anchorSeqDone >= anchorSeqSent;
   }

   @Override
   public void alignPlayer(LocalPlayer player) {
      if (player != null) {
         this.syncPlayerTo(player, player.getX(), player.getY(), player.getZ());
      }
   }

   @Override
   public void syncRotation(LocalPlayer player) {
      if (player != null) {
         send(9, 0.0, 0.0, 0.0, player.getYRot(), player.getXRot(), 0, 0);
      }
   }

   @Override
   public void setBodyProtected(LocalPlayer player, boolean protect) {
      long now = System.nanoTime();
      if (protect != bodyProtectSent || now - bodyProtectSentAt >= 1000000000L) {
         bodyProtectSent = protect;
         bodyProtectSentAt = now;
         send(13, 0.0, 0.0, 0.0, 0.0F, 0.0F, protect ? 1 : 0, 0);
      }
   }

   @Override
   public boolean beginSurfaceRescue(LocalPlayer player, double x, double y, double z, int reason) {
      if (supported && allowed) {
         send(15, x, y, z, 0.0F, 0.0F, reason, 0);
         MachProbe.event("surface_tp_request", "peer x=" + Math.round(x) + " y=" + Math.round(y) + " z=" + Math.round(z) + " reason=" + reason);
         return true;
      } else {
         return false;
      }
   }

   @Override
   public boolean canSurfaceRescue() {
      return supported && allowed;
   }

   @Override
   public boolean canPathHeights() {
      return supported && allowed;
   }

   @Override
   public void requestPathHeights(LocalPlayer player, int[] xs, int[] zs) {
      if (supported && allowed && xs != null && zs != null && xs.length != 0) {
         int count = Math.min(Math.min(xs.length, zs.length), 6);
         ContrailNetwork.requestPathHeights(Arrays.copyOf(xs, count), Arrays.copyOf(zs, count));
      }
   }

   @Override
   public boolean resumeFlightAt(LocalPlayer player, double x, double y, double z, float yaw, float pitch) {
      send(14, x, y, z, yaw, pitch, 0, 0);
      return true;
   }

   static int currentWorldHash() {
      return serverWorldHash;
   }

   @Override
   public boolean clearServerGlide(LocalPlayer player) {
      send(10, 0.0, 0.0, 0.0, 0.0F, 0.0F, 0, 0);
      return true;
   }

   @Override
   public void widenClientCache(LocalPlayer player, int radiusChunks) {
      send(11, 0.0, 0.0, 0.0, 0.0F, 0.0F, Math.max(2, Math.min(64, radiusChunks)), 0);
   }

   @Override
   public void requestSurface(LocalPlayer player, int blockX, int blockZ) {
      long key = ChunkPos.asLong(blockX >> 4, blockZ >> 4);
      if (!surfaceQueryInFlight.contains(key) && surfaceQueryInFlight.size() < 64) {
         surfaceQueryInFlight.add(key);
         surfaceSentAt.put(key, System.nanoTime());
         send(8, 0.0, 0.0, 0.0, 0.0F, 0.0F, blockX, blockZ);
      }
   }

   @Override
   public int sampledSurface(int blockX, int blockZ) {
      Integer sampled = surfaceByChunk.get(ChunkPos.asLong(blockX >> 4, blockZ >> 4));
      return sampled == null ? Integer.MIN_VALUE : sampled;
   }

   @Override
   public int landingSurface() {
      return anchorSurface;
   }

   @Override
   public float tickRatio() {
      long now = System.nanoTime();
      if (statusReplyAt == 0L || now - statusReplyAt > 2000000000L) {
         return -1.0F;
      } else {
         return serverTickMs <= 70 ? 1.0F : Math.max(0.05F, Math.min(1.0F, 50.0F / Math.max(1, serverTickMs)));
      }
   }

   @Override
   public long observedServerTickAgeMs() {
      if (statusReplyAt == 0L) {
         return -1L;
      } else {
         long now = System.nanoTime();
         return now - statusReplyAt > 2000000000L ? -1L : (now - statusReplyAt) / 1000000L + Math.max(0, serverTickAgeMs);
      }
   }

   @Override
   public long observedServerTickMs() {
      return statusReplyAt == 0L ? -1L : serverTickMs;
   }

   @Override
   public int pendingTasks() {
      long now = System.nanoTime();
      return statusReplyAt != 0L && now - statusReplyAt <= 2000000000L ? serverPendingTasks : -1;
   }

   @Override
   public int viewDistance() {
      Minecraft mc = Minecraft.getInstance();
      return mc.options == null ? -1 : Math.max(2, mc.options.getEffectiveRenderDistance());
   }

   @Override
   public int trackingViewDistance() {
      return this.viewDistance();
   }

   @Override
   public boolean setViewDistance(int distance) {
      return false;
   }

   @Override
   public void sample(Minecraft mc) {
      queryBudget = 8;
      if (mc != null && mc.getConnection() != null) {
         if (active(mc)) {
            long now = System.nanoTime();
            LocalPlayer player = mc.player;
            boolean flying = player != null && (player.isFallFlying() || ChunkSkip.isSkipping());
            long period = flying ? 40000000L : 1000000000L;
            if (now - statusSentAt >= period) {
               statusSentAt = now;
               send(12, 0.0, 0.0, 0.0, 0.0F, 0.0F, 0, 0);
            }

            chunkQueryInFlight.removeIf(key -> {
               Long sentAt = chunkQuerySentAt.get(key);
               return sentAt != null && now - sentAt > 3000000000L;
            });
            if (diskQueryInFlight.size() > 256) {
               diskQueryInFlight.clear();
            }

            surfaceQueryInFlight.removeIf(key -> {
               Long sentAt = surfaceSentAt.get(key);
               return sentAt == null || now - sentAt > 5000000000L;
            });
            if (surfaceQueryInFlight.size() > 256) {
               surfaceQueryInFlight.clear();
            }
         }
      } else {
         if (session != null) {
            resetSession();
         }
      }
   }

   @Override
   public void serverTick() {
   }

   private static void markQuery(long key) {
      chunkQueryInFlight.add(key);
      chunkQuerySentAt.put(key, System.nanoTime());
   }
}
