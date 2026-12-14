package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ChunkSkip {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final double THRESHOLD_FLOOR = 7.0;
   private static final double THRESHOLD_START = 10.0;
   private static final double SKIP_MIN_SPEED = 8.0;
   private static final int REENGAGE_COOLDOWN_TICKS = 20;
   private static final double RAISE_PER_TICK = 0.02;
   private static final int RESCUE_RETRY_TICKS = 5;
   private static final double VOID_MARGIN = 1.0;
   private static final int VOID_RESCUE_TICKS = 60;
   private static final double TERRAIN_SIGNAL_SPEED = 10.0;
   private static final double HEALTH_SIGNAL_SPEED = 8.0;
   private static final double SETTLE_TOLERANCE = 2.0;
   private static final int SETTLE_GRACE_TICKS = 40;
   private static final int CLIENT_CHUNK_PATIENCE = 60;
   private static final int BURROW_TICKS = 10;
   private static final int LANDING_SYNC_DELAY_TICKS = 40;
   private static final int POST_LOAD_GRACE_TICKS = 40;
   private static final double LOD_LOAD_MARGIN = 8.0;
   private static final double LOD_CONTACT_MARGIN = 12.0;
   private static final int LOD_SAMPLES_PER_TICK = 12;
   private static final int PATH_REQUEST_LIMIT = 6;
   private static final int LOD_LOAD_COOLDOWN_TICKS = 20;
   private static final int FLIGHT_VIEW_DISTANCE = 2;
   private static final long SERVER_LAG_TICK_MS = 70L;
   private static final double SERVER_SKIP_MIN_ENGAGE_SPEED = 1.5;
   private static final double TERRAIN_SKIP_MIN_ENGAGE_SPEED = 5.0;
   private static final double SERVER_SKIP_MIN_HEIGHT = 20.0;
   private static final int SERVER_SKIP_HOLD_TICKS = 60;
   private static final long CLIENT_LAG_TICK_MS = 100L;
   private static double threshold = 10.0;
   private static boolean initialised;
   private static boolean skipWanted;
   private static boolean skipThisTick;
   private static boolean wasSkipping;
   private static boolean rescuePending;
   private static int rescueCooldown;
   private static int rescueAttempts;
   private static boolean voidHold;
   private static int voidEscapeTicks;
   private static int voidStuckTicks;
   private static int roofFloorGrace;
   private static final int ROOF_FLOOR_GRACE_TICKS = 240;
   private static double settledY = Double.NaN;
   private static int settleGrace;
   private static boolean inhibitPackets;
   private static Object lastLevel;
   private static boolean viewDistanceApplied;
   private static int burrowTicks;
   private static boolean forceLanding;
   private static int reengageCooldown;
   private static int preloadChunkX = Integer.MIN_VALUE;
   private static int preloadChunkZ = Integer.MIN_VALUE;
   private static int preloadAttempts;
   private static int preloadCooldown;
   private static int preloadHoldTicks;
   private static boolean preloadDone;
   private static int preloadBudget;
   private static int forcedChunkX = Integer.MIN_VALUE;
   private static int forcedChunkZ = Integer.MIN_VALUE;
   private static boolean landingApproachSynced;
   private static int pushCooldown;
   private static int pushProbeX = Integer.MIN_VALUE;
   private static int pushProbeZ;
   private static boolean pushProbePending;
   private static final int[][] LANDING_PATCH = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
   private static int patchIndex;
   private static int patchCooldown;
   private static int landingSyncDelay;
   private static int predictChunkX = Integer.MIN_VALUE;
   private static int predictChunkZ = Integer.MIN_VALUE;
   private static int predictCooldown;
   private static boolean landingHoldActive;
   private static int landingHoldTicks;
   private static int landingRetryCooldown;
   private static final int LANDING_HOLD_TIMEOUT_TICKS = 400;
   private static int postLandingCountdown;
   private static int terrainLoadGrace;
   private static int terrainLoadedTicks;
   private static int postLandingPushTicks;
   private static int skipOnTicks;
   private static int skipOffTicks;
   private static int appliedViewDistance = -1;
   private static int catchUpCooldown;
   private static boolean hoverCatchUpRequested;
   private static boolean surfaceTpPending;
   private static int surfaceTpStartTick;
   private static double surfaceTpTargetX;
   private static double surfaceTpTargetZ;
   private static volatile boolean surfaceTpAcked;
   private static int surfaceTpLastRetick;
   private static final int SURFACE_TP_MAX_WAIT_TICKS = 300;
   private static int surfaceTpCancelCooldown;
   private static int surfaceTpReason;
   private static double surfaceTpStartX;
   private static double surfaceTpStartY;
   private static double surfaceTpStartZ;
   private static int solidStuckTicks;
   private static final int SOLID_STUCK_TRIGGER_TICKS = 20;
   private static final ConcurrentHashMap<Long, double[]> LOD_HEIGHT_CACHE = new ConcurrentHashMap<>();
   private static final Set<Long> LOD_HEIGHT_PENDING = ConcurrentHashMap.newKeySet();
   private static final ExecutorService LOD_HEIGHT_POOL = Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "projectmach-lod-height");
      thread.setDaemon(true);
      return thread;
   });
   private static int lodHeightBudget;
   private static volatile double lodHitX = Double.NaN;
   private static volatile double lodHitY = Double.NaN;
   private static volatile double lodHitZ = Double.NaN;
   private static volatile double lodHitDist = Double.NaN;
   private static volatile double lodCastX = Double.NaN;
   private static volatile double lodCastY = Double.NaN;
   private static volatile double lodCastZ = Double.NaN;
   private static volatile long lodHitAtMs;
   private static volatile boolean lodRayPending;
   private static final AtomicInteger LOD_QUERY_COUNT = new AtomicInteger();
   private static final AtomicInteger LOD_RAY_COUNT = new AtomicInteger();
   private static final AtomicLong PATH_SAMPLES_REQUESTED = new AtomicLong();
   private static final AtomicLong PATH_SAMPLES_RESOLVED = new AtomicLong();
   private static Level lodHeightLevel;
   private static final long LOD_HEIGHT_TTL_MS = 2000L;
   private static final long LOD_HEIGHT_NAN_TTL_MS = 2000L;
   private static int savedRenderDistance = -1;
   private static int playerRenderDistance = -1;
   private static final Path RENDER_DISTANCE_FILE = FMLPaths.CONFIGDIR.get().resolve("projectmach-flight-render-distance.txt");
   private static boolean renderDistanceRecovered;
   private static boolean preloadActive;
   private static int preloadRadius;
   private static int preloadTotal;
   private static int keyPreloadDone;
   private static boolean preloadMode;
   private static boolean preloadGiveUp;
   private static int preloadRetarget;
   private static int modeNoticeTicks;
   private static boolean fallbackLoad;
   private static int viewRampTicks;
   private static int shrinkSettleTicks;
   private static int levelAgeTicks;
   private static int groundViewResyncTicks;
   private static int lastPlayerListViewDistance = -1;
   private static final int PLAYER_LIST_RESYNC_TICKS = 5;
   private static boolean landingAnchorStarted;
   private static int landingAnchorTicks;
   private static boolean hoverLoadPending;
   private static boolean modeNoticeOn;
   private static int preloadCacheRadius = 12;
   private static int intentDescentTicks;
   private static int intentPullUpTicks;
   private static double intentLastVy;
   private static boolean intentCommitted;
   private static double preloadMarkX;
   private static double preloadMarkY;
   private static double preloadMarkZ;
   private static boolean preloadMarkValid;
   private static boolean scanActive;
   private static double scanEyeX;
   private static double scanEyeY;
   private static double scanEyeZ;
   private static double scanDirX;
   private static double scanDirY;
   private static double scanDirZ;
   private static double scanDistance;
   private static int scanCooldown;
   private static boolean refineActive;
   private static double refineLo;
   private static double refineHi;
   private static int refineIter;
   private static int markerIdleTicks;
   private static double markerLastDistance = Double.NaN;
   private static int markerCheckTicks;
   private static final Set<Long> SCAN_TICKETED = new HashSet<>();
   private static int keyPreloadChunkX;
   private static int keyPreloadChunkZ;
   private static int keyPreloadDoneFlash;
   private static int preloadTicks;
   private static final Set<Long> PRELOAD_TICKETED = new HashSet<>();
   private static volatile long lastServerTickMs;
   private static volatile long lastServerAgeMs;
   private static int serverSlowTicks;
   private static long lastClientTickMs;
   private static int clientSlowTicks;
   private static int landingPushCooldown;
   private static int serverSkipHold;
   private static int landingSurfaceChunkX = Integer.MIN_VALUE;
   private static int landingSurfaceChunkZ = Integer.MIN_VALUE;
   private static volatile long lastServerTickEndNs;
   private static volatile boolean serverTickClockValid;
   private static long lastSlowServerLogNs;
   private static Field optionValueField;
   private static Field lastViewDistanceField;
   private static boolean directRenderDistanceWarned;
   private static long pauseStartedNs;
   private static long pauseEndedNs;
   private static final double FAST_PACKET_LIMIT = 8.0;
   private static boolean speedGateClosed;

   private static boolean testShrinkClientRd() {
      return !FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.TEST_SHRINK_CLIENT_RENDER_DISTANCE.get();
   }

   private static boolean testShrinkServerViewDistance() {
      return !FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.TEST_SHRINK_SERVER_VIEW_DISTANCE.get();
   }

   private static boolean testWriteDhOverdraw() {
      return !FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.TEST_WRITE_DH_OVERDRAW.get();
   }

   private static boolean testBypassRenderDistanceRebuild() {
      return FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.TEST_BYPASS_RENDER_DISTANCE_REBUILD.get();
   }

   private static boolean setRenderDistanceDirect(Minecraft mc, int value) {
      try {
         if (optionValueField == null) {
            optionValueField = findField(OptionInstance.class, "value", "value");
         }

         if (lastViewDistanceField == null) {
            lastViewDistanceField = findField(LevelRenderer.class, "lastViewDistance", "lastViewDistance");
         }

         optionValueField.set(mc.options.renderDistance(), value);
         lastViewDistanceField.setInt(mc.levelRenderer, mc.options.getEffectiveRenderDistance());
         return true;
      } catch (Throwable var3) {
         if (!directRenderDistanceWarned) {
            directRenderDistanceWarned = true;
            LOG.warn("[projectmach] direct render distance change unavailable: {}", var3.toString());
         }

         return false;
      }
   }

   private static Field findField(Class<?> type, String official, String srg) throws NoSuchFieldException {
      for (String name : new String[]{official, srg}) {
         try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field;
         } catch (NoSuchFieldException var8) {
         }
      }

      throw new NoSuchFieldException(official);
   }

   private static void setClientRenderDistance(Minecraft mc, int value, String reason) {
      if (mc.options != null) {
         int before = (Integer)mc.options.renderDistance().get();
         if (before != value) {
            boolean direct = testBypassRenderDistanceRebuild() && setRenderDistanceDirect(mc, value);
            long start = System.nanoTime();
            if (!direct) {
               mc.options.renderDistance().set(value);
            }

            long ms = (System.nanoTime() - start) / 1000000L;
            LOG.info(
               "[projectmach] client render distance {} -> {} ({}) took {} ms{}",
               new Object[]{before, value, reason, ms, direct ? " [direct, no allChanged]" : ""}
            );
            MachProbe.event("rd_change", before + "->" + value + " " + reason + " " + (direct ? "direct" : "set") + " " + ms + " ms");
         }
      }
   }

   public static boolean shouldSkipCollision(LocalPlayer player, double horizontalSpeed) {
      if (player == null || player.isSpectator() || !FxConfig.SPEC.isLoaded() || !FxConfig.chunkSkipEnabled(Minecraft.getInstance().level)) {
         skipWanted = false;
         skipThisTick = false;
         serverSkipHold = 0;
         serverSlowTicks = 0;
         clientSlowTicks = 0;
         return false;
      } else if (!ElytraPhysics.wearingUnit(player) || !player.isFallFlying()) {
         skipWanted = false;
         skipThisTick = false;
         serverSkipHold = 0;
         serverSlowTicks = 0;
         clientSlowTicks = 0;
         return false;
      } else if (forceLanding) {
         skipWanted = false;
         skipThisTick = false;
         serverSkipHold = 0;
         serverSlowTicks = 0;
         clientSlowTicks = 0;
         return false;
      } else {
         skipWanted = evaluate(player, horizontalSpeed);
         skipThisTick = skipWanted || rescuePending;
         return skipThisTick;
      }
   }

   private static boolean evaluate(LocalPlayer player, double horizontalSpeed) {
      Minecraft mc = Minecraft.getInstance();
      double ceiling = Math.max(7.0, FxConfig.chunkSkipSpeed(mc.level));
      if (!initialised) {
         initialised = true;
         threshold = Math.min(10.0, ceiling);
      }

      ServerBridge bridge = ServerBridge.current(mc);
      boolean rawTerrainMissing = terrainMissing(player, bridge);
      boolean rawUnhealthy = serverUnhealthy(bridge);
      boolean terrainMissing = horizontalSpeed >= 10.0 && rawTerrainMissing;
      boolean unhealthy = horizontalSpeed >= 8.0 && rawUnhealthy;
      boolean earlyEnabled = !FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.EARLY_SKIP_ON_LAG.get();
      if (lastServerTickMs >= 70L) {
         serverSlowTicks++;
      } else {
         serverSlowTicks = 0;
      }

      if (lastClientTickMs >= 100L) {
         clientSlowTicks++;
      } else {
         clientSlowTicks = 0;
      }

      long serverAgeMs = 0L;
      if (serverTickClockValid && lastServerTickEndNs != 0L) {
         serverAgeMs = (System.nanoTime() - lastServerTickEndNs) / 1000000L;
         if (serverAgeMs > 10000L) {
            serverAgeMs = 0L;
         }
      }

      lastServerAgeMs = serverAgeMs;
      boolean serverStuckNow = serverAgeMs >= 120L;
      boolean serverBehindNow = rawUnhealthy || serverSlowTicks >= 2 || serverStuckNow;
      boolean clientStutterNow = clientSlowTicks >= 2;
      boolean canDrop = canDropCollisionNow(player, mc);
      boolean serverLagUrgent = serverBehindNow && horizontalSpeed >= 1.5;
      boolean terrainUrgent = rawTerrainMissing && horizontalSpeed >= 5.0;
      boolean clientStutterUrgent = clientStutterNow && horizontalSpeed >= 2.0;
      boolean urgent = earlyEnabled && canDrop && (serverLagUrgent || terrainUrgent || clientStutterUrgent);
      if (urgent) {
         serverSkipHold = 60;
      } else if (serverSkipHold > 0) {
         serverSkipHold--;
      }

      boolean held = earlyEnabled && serverSkipHold > 0 && horizontalSpeed >= 1.0 && canDrop;
      double gate = wasSkipping ? threshold * 0.9 : threshold;
      boolean speedTrigger = horizontalSpeed >= Math.max(gate, 8.0) && (reengageCooldown <= 0 || horizontalSpeed >= threshold * 1.3);
      boolean wanted = speedTrigger || terrainMissing || unhealthy || urgent || held;
      boolean learnTerrain = horizontalSpeed >= 5.0 && rawTerrainMissing;
      boolean learnHealth = horizontalSpeed >= 4.0 && rawUnhealthy;
      if (learnTerrain || learnHealth) {
         double cut = Math.max(7.0, Math.min(threshold, horizontalSpeed * 0.8));
         if (cut < threshold) {
            threshold = cut;
         }
      } else if (horizontalSpeed < threshold) {
         threshold = Math.min(ceiling, threshold + 0.02);
      }

      if (urgent) {
         skipOnTicks = 3;
         skipOffTicks = 0;
         return true;
      } else {
         if (wanted) {
            skipOnTicks++;
            skipOffTicks = 0;
         } else {
            skipOffTicks++;
            skipOnTicks = 0;
         }

         return wasSkipping ? skipOffTicks < 10 : skipOnTicks >= 3;
      }
   }

   private static boolean canDropCollisionNow(LocalPlayer player, Minecraft mc) {
      if (isLandingIntent()) {
         return false;
      } else {
         double above = Double.NaN;
         if (mc.level != null && mc.level.hasChunkAt(player.blockPosition())) {
            BlockPos feet = player.blockPosition();
            double surface = surfaceEstimate(player, mc, null, feet);
            if (!Double.isNaN(surface)) {
               above = player.getY() - surface;
            }
         }

         if (!Double.isNaN(above) && above < 20.0) {
            return false;
         } else {
            double vy = player.getDeltaMovement().y;
            return !(vy < -0.15) || !Double.isNaN(above) && !(above < 80.0);
         }
      }
   }

   private static boolean terrainMissing(LocalPlayer player, ServerBridge bridge) {
      BlockPos feet = player.blockPosition();
      if (!bridge.hasChunk(player, feet)) {
         return true;
      } else {
         Vec3 motion = player.getDeltaMovement();
         double horizontal = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
         if (horizontal < 0.05) {
            return false;
         } else {
            int aheadX = feet.getX() + (int)Math.round(motion.x / horizontal * 16.0);
            int aheadZ = feet.getZ() + (int)Math.round(motion.z / horizontal * 16.0);
            return !bridge.hasChunk(player, new BlockPos(aheadX, feet.getY(), aheadZ));
         }
      }
   }

   private static boolean serverUnhealthy(ServerBridge bridge) {
      float ratio = bridge.tickRatio();
      return ratio >= 0.0F && ratio < 0.9F;
   }

   private static double clientColumnSurface(Minecraft mc, BlockPos feet) {
      if (mc != null && mc.level != null && mc.level.hasChunkAt(feet)) {
         if (mc.level.dimension() == Level.NETHER) {
            return Double.NaN;
         } else {
            int surface = mc.level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, feet.getX(), feet.getZ());
            if (surface > mc.level.getMinBuildHeight() && surface < mc.level.getMaxBuildHeight()) {
               return mc.level.getBlockState(new BlockPos(feet.getX(), surface - 1, feet.getZ())).isAir() ? Double.NaN : surface;
            } else {
               return Double.NaN;
            }
         }
      } else {
         return Double.NaN;
      }
   }

   private static double surfaceEstimate(LocalPlayer player, Minecraft mc, ServerBridge bridge, BlockPos feet) {
      if (isNether(mc)) {
         return netherSurfaceEstimate(player, mc, feet);
      } else {
         if (bridge != null) {
            int sampled = bridge.sampledSurface(feet.getX(), feet.getZ());
            if (sampled != Integer.MIN_VALUE) {
               return sampled;
            }
         }

         if (mc.level != null && mc.level.hasChunkAt(feet)) {
            int surface = mc.level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, feet.getX(), feet.getZ());
            if (surface > mc.level.getMinBuildHeight()) {
               return surface;
            }
         }

         return Double.NaN;
      }
   }

   public static double radarAltitude(LocalPlayer player) {
      if (player != null && player.level() != null) {
         Minecraft mc = Minecraft.getInstance();
         BlockPos feet = player.blockPosition();
         double ground = Double.NaN;
         if (isNether(mc)) {
            ground = netherSurfaceEstimate(player, mc, feet);
         }

         if (Double.isNaN(ground) && player.level().hasChunkAt(feet)) {
            int h = player.level().getHeight(Types.MOTION_BLOCKING_NO_LEAVES, feet.getX(), feet.getZ());
            if (h > player.level().getMinBuildHeight()
               && h < player.level().getMaxBuildHeight()
               && !player.level().getBlockState(new BlockPos(feet.getX(), h - 1, feet.getZ())).isAir()) {
               ground = h;
            }
         }

         if (Double.isNaN(ground)) {
            ServerBridge bridge = ServerBridge.current(mc);
            if (bridge != null) {
               int sampled = bridge.sampledSurface(feet.getX(), feet.getZ());
               if (sampled != Integer.MIN_VALUE) {
                  ground = sampled;
               }
            }
         }

         if (Double.isNaN(ground)) {
            if (player.onGround() && !player.isFallFlying()) {
               return 0.0;
            }

            ground = player.level().getSeaLevel();
         }

         return Math.max(0.0, player.getY() - ground);
      } else {
         return Double.NaN;
      }
   }

   private static boolean isNether(Minecraft mc) {
      return mc.level != null && mc.level.dimension() == Level.NETHER;
   }

   private static boolean isEnd(Minecraft mc) {
      return mc.level != null && mc.level.dimension() == Level.END;
   }

   private static boolean netherBlocked(Minecraft mc, BlockPos column, int y) {
      BlockPos pos = new BlockPos(column.getX(), y, column.getZ());
      return !mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty();
   }

   private static boolean netherFluid(Minecraft mc, BlockPos column, int y) {
      BlockPos pos = new BlockPos(column.getX(), y, column.getZ());
      return !mc.level.getBlockState(pos).getFluidState().isEmpty();
   }

   private static double netherSurfaceEstimate(LocalPlayer player, Minecraft mc, BlockPos feet) {
      if (mc.level != null && mc.level.hasChunkAt(feet)) {
         int minY = mc.level.getMinBuildHeight();
         int maxY = mc.level.getMaxBuildHeight() - 1;
         int startY = Math.max(minY, Math.min(maxY, Mth.floor(player.getY())));
         if (netherBlocked(mc, feet, startY)) {
            int y = startY;

            while (y < maxY && netherBlocked(mc, feet, y + 1)) {
               y++;
            }

            return y + 1.0;
         } else {
            for (int y = startY; y >= minY; y--) {
               if (netherBlocked(mc, feet, y) || netherFluid(mc, feet, y)) {
                  return y + 1.0;
               }
            }

            for (int yx = minY + 1; yx < maxY; yx++) {
               if (netherBlocked(mc, feet, yx - 1) && !netherBlocked(mc, feet, yx) && !netherBlocked(mc, feet, yx + 1) && !netherFluid(mc, feet, yx)) {
                  return yx;
               }
            }

            return Double.NaN;
         }
      } else {
         return Double.NaN;
      }
   }

   private static boolean safeTeleportSpot(Minecraft mc, double x, double y, double z) {
      if (mc.level == null) {
         return false;
      } else {
         int bx = Mth.floor(x);
         int bz = Mth.floor(z);
         int by = Mth.floor(y);
         BlockPos feet = new BlockPos(bx, by, bz);
         if (mc.level.getFluidState(feet).isEmpty() && mc.level.getFluidState(feet.above()).isEmpty() && mc.level.getFluidState(feet.below()).isEmpty()) {
            for (int dy = 1; dy <= 4; dy++) {
               BlockPos below = feet.below(dy);
               if (!mc.level.getBlockState(below).getCollisionShape(mc.level, below).isEmpty()) {
                  return true;
               }
            }

            return false;
         } else {
            return false;
         }
      }
   }

   private static int netherLowestStand(Minecraft mc, BlockPos column) {
      if (mc.level != null && mc.level.hasChunkAt(column)) {
         int minY = mc.level.getMinBuildHeight();
         int maxY = mc.level.getMaxBuildHeight() - 1;

         for (int y = minY + 1; y < maxY; y++) {
            new BlockPos(column.getX(), y, column.getZ());
            boolean solidFloor = netherBlocked(mc, column, y - 1);
            boolean airHere = !netherBlocked(mc, column, y) && !netherBlocked(mc, column, y + 1);
            boolean dry = !netherFluid(mc, column, y) && !netherFluid(mc, column, y + 1) && !netherFluid(mc, column, y - 1);
            if (solidFloor && airHere && dry) {
               return y;
            }
         }

         return minY - 1;
      } else {
         return mc.level == null ? Integer.MIN_VALUE : mc.level.getMinBuildHeight() - 1;
      }
   }

   private static double netherRoofFloor(Minecraft mc) {
      if (mc.level != null && mc.player != null) {
         BlockPos feet = mc.player.blockPosition();
         int minY = mc.level.getMinBuildHeight();
         int maxY = mc.level.getMaxBuildHeight() - 1;

         for (int y = maxY; y >= minY; y--) {
            BlockPos pos = new BlockPos(feet.getX(), y, feet.getZ());
            if (!mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty()) {
               return y + 1.0;
            }
         }

         return 128.0;
      } else {
         return 128.0;
      }
   }

   private static boolean aboveNetherRoof(LocalPlayer player, Minecraft mc) {
      return isNether(mc) && player.getY() >= netherRoofFloor(mc) - 2.0;
   }

   private static double landingGround(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
      if (!isNether(mc) && bridge != null) {
         int landing = bridge.landingSurface();
         if (landing != Integer.MIN_VALUE && mc.level != null && landing > mc.level.getMinBuildHeight()) {
            return landing;
         }
      }

      double estimate = surfaceEstimate(player, mc, bridge, player.blockPosition());
      if (!Double.isNaN(estimate)) {
         return estimate;
      } else {
         return aboveNetherRoof(player, mc) ? Math.max(player.getY() - 1.0, netherRoofFloor(mc)) : Double.NaN;
      }
   }

   public static Vec3 landingFlare(LocalPlayer player, Vec3 next) {
      if (player != null && !(next.y >= -1.0) && ElytraPhysics.wearingUnit(player)) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level == null) {
            return next;
         } else {
            double surface = surfaceEstimate(player, mc, ServerBridge.current(mc), player.blockPosition());
            if (Double.isNaN(surface)) {
               return next;
            } else {
               double above = player.getY() - surface;
               if (above <= 0.0) {
                  return next;
               } else {
                  BlockPos surfaceBlock = new BlockPos(Mth.floor(player.getX()), (int)Math.floor(surface) - 1, Mth.floor(player.getZ()));
                  if (!player.level().getFluidState(surfaceBlock).isEmpty()) {
                     return next;
                  } else {
                     double descent = -next.y;
                     double window = Math.max(6.0, descent * 10.0);
                     if (above > window) {
                        return next;
                     } else {
                        double allowed = Math.max(0.3, Math.min(descent, above / 5.0));
                        return new Vec3(next.x, -allowed, next.z);
                     }
                  }
               }
            }
         }
      } else {
         return next;
      }
   }

   private static boolean isStuckInSolid(LocalPlayer player, Minecraft mc) {
      if (player == null || mc.level == null || !mc.level.hasChunkAt(player.blockPosition())) {
         return false;
      }
      // The top of a stair's shape and a heightmap above a cave are not collisions.
      if (player.isInWall()) {
         return true;
      }
      BlockPos feet = player.blockPosition();
      BlockState state = mc.level.getBlockState(feet);
      if (!state.blocksMotion()) {
         return false;
      }
      VoxelShape shape = state.getCollisionShape(mc.level, feet, net.minecraft.world.phys.shapes.CollisionContext.of(player));
      var body = player.getBoundingBox().deflate(0.001).move(-feet.getX(), -feet.getY(), -feet.getZ());
      return shape.toAabbs().stream().anyMatch(body::intersects);
   }

   private static boolean isAtVoidFloor(LocalPlayer player, Minecraft mc) {
      if (player == null || mc.level == null) {
         return false;
      }
      double floor = mc.level.getMinBuildHeight();
      return player.getY() < floor || (voidHold && player.getY() <= floor);
   }

   private static boolean clientChunkUsable(Minecraft mc, int chunkX, int chunkZ) {
      if (mc.level == null) {
         return false;
      } else {
         LevelChunk chunk = mc.level.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
         return chunk != null && chunk.getHighestFilledSectionIndex() >= 0;
      }
   }

   private static void updateLodRay(LocalPlayer player, Minecraft mc) {
      if (!lodRayPending) {
         Vec3 motion = player.getDeltaMovement();
         double speed = motion.length();
         if (!(speed < 0.05)) {
            double eyeX = player.getX();
            double eyeY = player.getY() + 1.0;
            double eyeZ = player.getZ();
            double dirX = motion.x / speed;
            double dirY = motion.y / speed;
            double dirZ = motion.z / speed;
            int maxDistance = (int)Math.max(64.0, Math.min(512.0, 48.0 + speed * 3.0));
            lodCastX = eyeX;
            lodCastY = eyeY;
            lodCastZ = eyeZ;
            lodRayPending = true;
            LOD_HEIGHT_POOL.execute(
               () -> {
                  try {
                     long rayStart = System.nanoTime();
                     Vec3 hit = DhCompat.raycast(Minecraft.getInstance(), new Vec3(eyeX, eyeY, eyeZ), new Vec3(dirX, dirY, dirZ), maxDistance);
                     if (LOD_RAY_COUNT.incrementAndGet() % 10 == 0) {
                        LOG.info(
                           "[projectmach] lod ray speed={} maxD={} hit={} took={}ms",
                           new Object[]{
                              String.format("%.1f", speed),
                              maxDistance,
                              hit == null ? "null" : String.format("%.1f,%.1f,%.1f", hit.x, hit.y, hit.z),
                              (System.nanoTime() - rayStart) / 1000000L
                           }
                        );
                     }

                     if (hit != null) {
                        lodHitX = hit.x;
                        lodHitY = hit.y;
                        lodHitZ = hit.z;
                        lodHitDist = Math.sqrt(
                           (hit.x - eyeX) * (hit.x - eyeX)
                              + (hit.y - eyeY) * (hit.y - eyeY)
                              + (hit.z - eyeZ) * (hit.z - eyeZ)
                        );
                        lodHitAtMs = System.currentTimeMillis();
                     }
                  } catch (Throwable var21) {
                  } finally {
                     lodRayPending = false;
                  }
               }
            );
         }
      }
   }

   private static boolean lodRayContact(LocalPlayer player) {
      if (!Double.isNaN(lodHitX) && System.currentTimeMillis() - lodHitAtMs <= 800L) {
         double speed = player.getDeltaMovement().length();
         double travelled = Math.sqrt(
            (player.getX() - lodCastX) * (player.getX() - lodCastX)
               + (player.getY() + 1.0 - lodCastY) * (player.getY() + 1.0 - lodCastY)
               + (player.getZ() - lodCastZ) * (player.getZ() - lodCastZ)
         );
         double remaining = lodHitDist - travelled;
         double margin = Math.max(8.0, speed * 1.2 + 8.0);
         if (remaining <= margin && remaining > -speed * 2.0) {
            return true;
         } else {
            double dx = player.getX() - lodHitX;
            double dy = player.getY() - lodHitY;
            double dz = player.getZ() - lodHitZ;
            double reach = Math.max(10.0, speed + 6.0);
            return dx * dx + dy * dy + dz * dz <= reach * reach;
         }
      } else {
         return false;
      }
   }

   // A depth sample or a flight-path prediction is a loading hint, never a teleport destination.
   private static void preloadContact(LocalPlayer player, Minecraft mc, ServerBridge bridge, int x, int z) {
      int cx = x >> 4;
      int cz = z >> 4;
      if (predictCooldown > 0 || Math.abs(cx - player.chunkPosition().x) > 1
         || Math.abs(cz - player.chunkPosition().z) > 1 || clientChunkUsable(mc, cx, cz)) {
         return;
      }
      predictCooldown = 5;
      if (bridge.serverChunkReady(player, cx, cz)) {
         bridge.pushChunk(player, cx, cz);
      } else {
         bridge.pregenerateChunk(player, cx, cz);
      }
   }

   private static void maybeLoadForTerrainContact(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
      if (player != null && mc != null && mc.level != null && bridge != null) {
         if (!surfaceTpPending && player.isFallFlying()) {
            if (skipWanted) {
               if (player.tickCount % 100 == 0) {
                  LOG.info(
                     "[projectmach] lod stats pending={} budget={} queries={} rays={} pathReq={} pathHit={}",
                     new Object[]{
                        LOD_HEIGHT_PENDING.size(),
                        lodHeightBudget,
                        LOD_QUERY_COUNT.get(),
                        LOD_RAY_COUNT.get(),
                        PATH_SAMPLES_REQUESTED.get(),
                        PATH_SAMPLES_RESOLVED.get()
                     }
                  );
               }

               Vec3 flightMotion = player.getDeltaMovement();
               if (flightMotion.length() > 1.0) {
                  int samples = 12;
                  boolean sweep = bridge.canPathHeights();
                  int[] pathX = sweep ? new int[6] : null;
                  int[] pathZ = sweep ? new int[6] : null;
                  int pathCount = 0;

                  for (int i = 1; i <= samples; i++) {
                     double t = 1.0 + 2.0 * i / samples;
                     int pfX = Mth.floor(player.getX() + flightMotion.x * t);
                     int pfZ = Mth.floor(player.getZ() + flightMotion.z * t);
                     lodHeightAsync(pfX, pfZ);
                     if (pathX != null && pathCount < 6 && PathHeights.get(pfX, pfZ) == Integer.MIN_VALUE) {
                        pathX[pathCount] = pfX;
                        pathZ[pathCount] = pfZ;
                        pathCount++;
                     }
                  }

                  if (pathX != null && pathCount > 0) {
                     int[] reqX = Arrays.copyOf(pathX, pathCount);
                     int[] reqZ = Arrays.copyOf(pathZ, pathCount);
                     bridge.requestPathHeights(player, reqX, reqZ);
                     PATH_SAMPLES_REQUESTED.addAndGet(pathCount);
                  }
               }

               if (predictCooldown > 0) {
                  predictCooldown--;
               }
               updateLodRay(player, mc);
               BlockPos hullColumn = player.blockPosition();
               double hullSurface = coarseTerrainHeight(player, mc, bridge, hullColumn);
               if (!Double.isNaN(hullSurface) && player.getY() + 1.0 < hullSurface) {
                  MachProbe.event("lod_contact", "hull y=" + String.format("%.1f", player.getY()) + " terrain=" + String.format("%.1f", hullSurface));
                  preloadContact(player, mc, bridge, hullColumn.getX(), hullColumn.getZ());
               } else if (LodDepthCollision.contact(player)) {
                  int depthX = LodDepthCollision.hitBlockX();
                  int depthZ = LodDepthCollision.hitBlockZ();
                  MachProbe.event("lod_contact", "depth at=" + depthX + "," + depthZ + " took=" + LodDepthCollision.lastReadMicros() + "us");
                  preloadContact(player, mc, bridge, depthX, depthZ);
               } else if (lodRayContact(player)) {
                  int hitX = Mth.floor(lodHitX);
                  int hitZ = Mth.floor(lodHitZ);
                  MachProbe.event("lod_contact", "ray y=" + String.format("%.1f", lodHitY) + " at=" + hitX + "," + hitZ);
                  lodHitX = Double.NaN;
                  preloadContact(player, mc, bridge, hitX, hitZ);
               } else {
                  Vec3 motion = player.getDeltaMovement();
                  if (player.tickCount % 20 == 0) {
                     int probeX = Mth.floor(player.getX());
                     int probeZ = Mth.floor(player.getZ());
                     int probe2X = Mth.floor(player.getX() + motion.x * 2.0);
                     int probe2Z = Mth.floor(player.getZ() + motion.z * 2.0);
                     int probe4X = Mth.floor(player.getX() + motion.x * 4.0);
                     int probe4Z = Mth.floor(player.getZ() + motion.z * 4.0);
                     LOG.info(
                        "[projectmach] lod probe y={} feet={} ahead2={} ahead4={} dh={} chunkFeet={} chunkAhead2={}",
                        new Object[]{
                           String.format("%.1f", player.getY()),
                           String.format("%.1f", lodHeightAsync(probeX, probeZ)),
                           String.format("%.1f", lodHeightAsync(probe2X, probe2Z)),
                           String.format("%.1f", lodHeightAsync(probe4X, probe4Z)),
                           DhCompat.isAvailable(),
                           clientChunkUsable(mc, probeX >> 4, probeZ >> 4),
                           clientChunkUsable(mc, probe2X >> 4, probe2Z >> 4)
                        }
                     );
                  }

                  int samplesNow = 24;
                  int slamX = Mth.floor(player.getX() + motion.x);
                  int slamZ = Mth.floor(player.getZ() + motion.z);
                  double slamSurface = PathHeights.get(slamX, slamZ);
                  if (slamSurface == -2.1474836E9F) {
                     slamSurface = lodHeightCached(slamX, slamZ);
                  }

                  if (isNether(mc) && !Double.isNaN(slamSurface) && slamSurface >= mc.level.getMaxBuildHeight() - 3.0) {
                     slamSurface = Double.NaN;
                  }

                  if (!Double.isNaN(slamSurface) && player.getY() + motion.y * 2.0 <= slamSurface + 12.0) {
                     MachProbe.event(
                        "lod_contact",
                        "slam y="
                           + String.format("%.1f", player.getY())
                           + " vy="
                           + String.format("%.2f", motion.y)
                           + " terrain="
                           + String.format("%.1f", slamSurface)
                     );
                     preloadContact(player, mc, bridge, slamX, slamZ);
                  } else {
                     double contactMargin = 12.0;
                     int scanKnown = 0;
                     double scanMinGap = Double.MAX_VALUE;

                     for (int ix = 1; ix <= samplesNow; ix++) {
                        double t = 2.0 * ix / samplesNow;
                        double px = player.getX() + motion.x * t;
                        double py = player.getY() + motion.y * t;
                        double pz = player.getZ() + motion.z * t;
                        int bx = Mth.floor(px);
                        int bz = Mth.floor(pz);
                        if (!clientChunkUsable(mc, bx >> 4, bz >> 4)) {
                           int serverHeight = PathHeights.get(bx, bz);
                           double surface;
                           if (serverHeight != Integer.MIN_VALUE) {
                              surface = serverHeight;
                              PATH_SAMPLES_RESOLVED.incrementAndGet();
                           } else {
                              surface = lodHeightCached(bx, bz);
                           }

                           if (isNether(mc) && !Double.isNaN(surface) && surface >= mc.level.getMaxBuildHeight() - 3.0) {
                              surface = Double.NaN;
                           }

                           if (!Double.isNaN(surface)) {
                              scanKnown++;
                              double gap = py - surface;
                              if (gap < scanMinGap) {
                                 scanMinGap = gap;
                              }
                           }

                           if (!Double.isNaN(surface) && !(py > surface + contactMargin)) {
                              MachProbe.event(
                                 "lod_contact",
                                 "seg y=" + String.format("%.1f", py) + " terrain=" + String.format("%.1f", surface) + " t=" + String.format("%.2f", t)
                              );
                              preloadContact(player, mc, bridge, bx, bz);
                              return;
                           }
                        }
                     }

                     if (player.tickCount % 10 == 0) {
                        LOG.info(
                           "[projectmach] seg scan known={}/{} minGap={} y={} vy={} spd={}",
                           new Object[]{
                              scanKnown,
                              samplesNow,
                              scanMinGap == Double.MAX_VALUE ? "none" : String.format("%.1f", scanMinGap),
                              String.format("%.1f", player.getY()),
                              String.format("%.2f", motion.y),
                              String.format("%.1f", motion.length())
                           }
                        );
                     }
                  }
               }
            }
         }
      }
   }

   private static double lodHeightCached(int x, int z) {
      long key = (long)x << 32 ^ z & 4294967295L;
      double[] cached = LOD_HEIGHT_CACHE.get(key);
      if (cached == null) {
         return Double.NaN;
      } else {
         long ttl = Double.isNaN(cached[0]) ? 2000L : 2000L;
         return System.currentTimeMillis() - (long)cached[1] >= ttl ? Double.NaN : cached[0];
      }
   }

   private static double lodHeightAsync(int x, int z) {
      Minecraft mcNow = Minecraft.getInstance();
      if (mcNow != null && mcNow.level != lodHeightLevel) {
         lodHeightLevel = mcNow.level;
         LOD_HEIGHT_CACHE.clear();
         LOD_HEIGHT_PENDING.clear();
         PathHeights.clear();
      }

      long key = (long)x << 32 ^ z & 4294967295L;
      long now = System.currentTimeMillis();
      double[] cached = LOD_HEIGHT_CACHE.get(key);
      if (cached != null) {
         long ttl = Double.isNaN(cached[0]) ? 2000L : 2000L;
         if (now - (long)cached[1] < ttl) {
            return cached[0];
         }
      }

      if (lodHeightBudget > 0 && LOD_HEIGHT_PENDING.size() < 48 && LOD_HEIGHT_PENDING.add(key)) {
         lodHeightBudget--;
         LOD_HEIGHT_POOL.execute(
            () -> {
               double height = Double.NaN;
               long queryStartNs = System.nanoTime();

               try {
                  height = DhCompat.lodSurfaceHeightAt(x, z);
               } catch (Throwable var10) {
               }

               long queryMs = (System.nanoTime() - queryStartNs) / 1000000L;
               LOD_HEIGHT_CACHE.put(key, new double[]{height, System.currentTimeMillis()});
               if (LOD_QUERY_COUNT.incrementAndGet() % 40 == 0) {
                  LOG.info(
                     "[projectmach] lod column {} {} height={} took={}ms pending={} points={}",
                     new Object[]{x, z, String.format("%.1f", height), queryMs, LOD_HEIGHT_PENDING.size(), DhCompat.describeColumn(x, z)}
                  );
               }

               LOD_HEIGHT_PENDING.remove(key);
               if (LOD_HEIGHT_CACHE.size() > 4096) {
                  LOD_HEIGHT_CACHE.clear();
               }
            }
         );
      }

      return cached == null ? Double.NaN : cached[0];
   }

   private static double coarseTerrainHeight(LocalPlayer player, Minecraft mc, ServerBridge bridge, BlockPos feet) {
      double result = Double.NaN;
      if (clientChunkUsable(mc, feet.getX() >> 4, feet.getZ() >> 4)) {
         double client = surfaceEstimate(player, mc, bridge, feet);
         if (!Double.isNaN(client)) {
            result = client;
         }
      }

      if (Double.isNaN(result)) {
         double lod = lodHeightAsync(feet.getX(), feet.getZ());
         if (!Double.isNaN(lod)) {
            result = lod;
         }
      }

      if (Double.isNaN(result) && bridge != null) {
         int sampled = bridge.sampledSurface(feet.getX(), feet.getZ());
         if (sampled != Integer.MIN_VALUE) {
            result = sampled;
         }
      }

      return isNether(mc) && !Double.isNaN(result) && result >= mc.level.getMaxBuildHeight() - 3.0 ? Double.NaN : result;
   }

   private static boolean nearTerrainContact(LocalPlayer player, Minecraft mc, ServerBridge bridge, BlockPos feet) {
      if (player != null && mc != null && mc.level != null) {
         double surface = coarseTerrainHeight(player, mc, bridge, feet);
         return !Double.isNaN(surface) && player.getY() <= surface + 8.0;
      } else {
         return false;
      }
   }

   private static void preloadLandingChunks(LocalPlayer player, Minecraft mc, ServerBridge bridge, BlockPos feet) {
      int chunkX = feet.getX() >> 4;
      int chunkZ = feet.getZ() >> 4;
      if (chunkX != preloadChunkX || chunkZ != preloadChunkZ) {
         preloadChunkX = chunkX;
         preloadChunkZ = chunkZ;
         preloadAttempts = 0;
         preloadDone = false;
         preloadHoldTicks = 0;
      }

      if (!preloadDone) {
         if (clientChunkUsable(mc, chunkX, chunkZ)) {
            preloadDone = true;
            MachProbe.event("preload_ok", "y=" + String.format("%.1f", player.getY()));
         } else {
            double ground = coarseTerrainHeight(player, mc, bridge, feet);
            if (isNether(mc)) {
               double column = netherSurfaceEstimate(player, mc, feet);
               if (!Double.isNaN(column)) {
                  ground = column;
               }
            }

            if (!Double.isNaN(ground) && player.getY() < ground + 2.0 && player.getDeltaMovement().y <= 0.0) {
               // Pause descent only while the real landing column is missing. Do not move to a LOD height.
               player.setDeltaMovement(0.0, 0.0, 0.0);
               player.fallDistance = 0.0F;
               preloadHoldTicks++;
               if (preloadHoldTicks == 20) {
                  MachProbe.event("preload_hold", "y=" + String.format("%.1f", ground));
               }

               if (preloadHoldTicks > 100) {
                  MachProbe.event("preload_giveup", "y=" + String.format("%.1f", player.getY()));
                  bridge.syncPlayer(player);
                  inhibitPackets = false;
                  preloadDone = true;
                  return;
               }
            }

            if (preloadCooldown > 0) {
               preloadCooldown--;
            } else {
               preloadCooldown = 4;
               if (!bridge.serverChunkReady(player, chunkX, chunkZ)) {
                  bridge.pregenerateChunk(player, chunkX, chunkZ);
               } else {
                  preloadAttempts++;
                  bridge.pushChunk(player, chunkX, chunkZ);
               }
            }
         }
      }
   }

   private static void resetPreload() {
      preloadChunkX = Integer.MIN_VALUE;
      preloadChunkZ = Integer.MIN_VALUE;
      preloadAttempts = 0;
      preloadCooldown = 0;
      preloadHoldTicks = 0;
      preloadDone = false;
   }

   private static boolean ritualEnabled() {
      return FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.ENABLE_LANDING_RITUAL.get();
   }

   public static boolean isLandingCountdownActive() {
      return postLandingCountdown > 0;
   }

   public static int getLandingCountdownSeconds() {
      return (postLandingCountdown + 19) / 20;
   }

   public static boolean isTerrainLoading() {
      return terrainLoadGrace > 0 || hoverLoadPending;
   }

   public static boolean isTerrainLoadedJustNow() {
      return terrainLoadedTicks > 0;
   }

   public static boolean isLandingHoldActive() {
      return landingHoldActive;
   }

   public static boolean isPushProbeTarget(int chunkX, int chunkZ) {
      return chunkX == pushProbeX && chunkZ == pushProbeZ;
   }

   private static void resetPrediction() {
      predictChunkX = Integer.MIN_VALUE;
      predictChunkZ = Integer.MIN_VALUE;
      predictCooldown = 0;
   }

   private static void keepLandingHold(LocalPlayer player) {
      // The estimated surface can be far above a cave. Wait at the current position.
      player.setDeltaMovement(0.0, 0.0, 0.0);
      player.fallDistance = 0.0F;
   }

   private static void ritualFlightMonitor(LocalPlayer player, Minecraft mc, ServerBridge bridge, BlockPos feet, boolean skipping) {
      if (!skipping && !surfaceTpPending) {
         Vec3 motion = player.getDeltaMovement();
         double descent = Math.max(0.0, -motion.y);
         int chunkX = feet.getX() >> 4;
         int chunkZ = feet.getZ() >> 4;
         double estimated = surfaceEstimate(player, mc, bridge, feet);
         double ground = estimated;
         if (Double.isNaN(estimated)) {
            double lod = lodHeightAsync(feet.getX(), feet.getZ());
            if (!Double.isNaN(lod)) {
               ground = lod;
            }
         }

         boolean nearTerrain = nearTerrainContact(player, mc, bridge, feet);
         if (!skipping && nearTerrain && !Double.isNaN(ground)) {
            double tti = descent > 0.05 ? Math.max(0.0, Math.min(120.0, (player.getY() - ground) / descent)) : 0.0;
            int predictX = Mth.floor(player.getX() + motion.x * tti);
            int predictZ = Mth.floor(player.getZ() + motion.z * tti);
            if ((player.tickCount & 7) == 0) {
               bridge.requestSurface(player, predictX, predictZ);
            }

            if (player.getY() < ground + 40.0 && (player.tickCount & 3) == 0) {
               bridge.requestSurface(player, feet.getX(), feet.getZ());
            }
         }

         if (prelandEnabled() && !skipping && nearTerrain && !Double.isNaN(ground)) {
            double ttix = descent > 0.05 ? (player.getY() - ground) / descent : 0.0;
            if (ttix <= 200.0 && !clientChunkUsable(mc, chunkX, chunkZ) && bridge.serverChunkReady(player, chunkX, chunkZ)) {
               if (pushCooldown > 0) {
                  pushCooldown--;
               } else {
                  pushCooldown = 10;
                  bridge.pushChunk(player, chunkX, chunkZ);
                  pushProbeX = chunkX;
                  pushProbeZ = chunkZ;
                  pushProbePending = true;
               }
            }

            if (clientChunkUsable(mc, chunkX, chunkZ) && patchIndex < LANDING_PATCH.length) {
               if (patchCooldown > 0) {
                  patchCooldown--;
               } else {
                  int[] offset = LANDING_PATCH[patchIndex];
                  int patchX = chunkX + offset[0];
                  int patchZ = chunkZ + offset[1];
                  if (clientChunkUsable(mc, patchX, patchZ)) {
                     patchIndex++;
                  } else if (bridge.serverChunkReady(player, patchX, patchZ)) {
                     bridge.pushChunk(player, patchX, patchZ);
                     patchIndex++;
                     patchCooldown = 6;
                  }
               }
            }
         }

         if (nearTerrain && !Double.isNaN(ground) && !clientChunkUsable(mc, chunkX, chunkZ)
            && motion.y < 0.0 && player.getY() < ground + 2.0 && landingRetryCooldown == 0) {
            boolean first = !landingHoldActive;
            landingHoldActive = true;
            landingHoldTicks = 0;
            fallbackLoad = true;
            keepLandingHold(player);
            bridge.requestSurface(player, feet.getX(), feet.getZ());
            if (first) {
               MachProbe.event(
                  "catch_hold", "y=" + String.format("%.1f", player.getY()) + " ground=" + String.format("%.1f", ground) + " preland=" + prelandEnabled()
               );
               landingSurfaceChunkX = feet.getX() >> 4;
               landingSurfaceChunkZ = feet.getZ() >> 4;
               bridge.syncPlayer(player);
               MachProbe.event("landing_anchor", "request (catch) y=" + String.format("%.1f", player.getY()));
            }
         }
      }
   }

   private static boolean landedForLoad(LocalPlayer player) {
      return player.onGround() || player.verticalCollisionBelow ? true : !player.isFallFlying() && !ElytraPhysics.isHovering(player);
   }

   private static boolean catchUpEnabled() {
      return FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.CATCH_UP_WHEN_SLOW.get();
   }

   private static boolean prelandEnabled() {
      return FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.PRELOAD_BEFORE_LANDING.get();
   }

   private static void preloadOneLandingChunk(LocalPlayer player, Minecraft mc, ServerBridge bridge, BlockPos feet) {
      int chunkX = feet.getX() >> 4;
      int chunkZ = feet.getZ() >> 4;
      if (chunkX != preloadChunkX || chunkZ != preloadChunkZ) {
         preloadChunkX = chunkX;
         preloadChunkZ = chunkZ;
         preloadCooldown = 0;
         preloadAttempts = 0;
         preloadDone = false;
         preloadBudget--;
         MachProbe.event(
            "preload_start", "chunk=" + chunkX + "," + chunkZ + " disk=" + bridge.chunkExistsOnDisk(player, chunkX, chunkZ) + " budget=" + preloadBudget
         );
      }

      if (clientChunkUsable(mc, chunkX, chunkZ)) {
         if (!preloadDone) {
            preloadDone = true;
            MachProbe.event("preload_ok", "y=" + String.format("%.1f", player.getY()));
         }
      } else if (preloadCooldown > 0) {
         preloadCooldown--;
      } else {
         preloadCooldown = 8;
         if (!bridge.serverChunkReady(player, chunkX, chunkZ)) {
            bridge.pregenerateChunk(player, chunkX, chunkZ);
         } else {
            if (preloadAttempts < 3) {
               preloadAttempts++;
               bridge.pushChunk(player, chunkX, chunkZ);
               MachProbe.event("preload_push", "chunk=" + chunkX + "," + chunkZ + " attempt=" + preloadAttempts);
            }
         }
      }
   }

   private static void startTargetedPreload(LocalPlayer player) {
      Minecraft mc = Minecraft.getInstance();
      ServerBridge bridge = ServerBridge.current(mc);
      if (!preloadActive && !scanActive) {
         double maxDist = 256.0;
         Vec3 look = player.getViewVector(1.0F);
         Vec3 eye = player.getEyePosition();
         preloadMarkX = eye.x + look.x * 48.0;
         preloadMarkY = eye.y + look.y * 48.0;
         preloadMarkZ = eye.z + look.z * 48.0;
         preloadMarkValid = true;
         markerIdleTicks = 0;
         markerLastDistance = Double.NaN;
         HitResult hit = player.pick(maxDist, 0.0F, false);
         if (hit.getType() == Type.BLOCK) {
            BlockHitResult blockHit = (BlockHitResult)hit;
            finishAim(
               player, bridge, blockHit.getBlockPos().getX() + 0.5, blockHit.getBlockPos().getY() + 1.0, blockHit.getBlockPos().getZ() + 0.5, "pick"
            );
         } else {
            MachProbe.event("aim_press", "scan");
            scanActive = true;
            scanEyeX = eye.x;
            scanEyeY = eye.y;
            scanEyeZ = eye.z;
            scanDirX = look.x;
            scanDirY = look.y;
            scanDirZ = look.z;
            scanDistance = 8.0;
            scanCooldown = 0;
            markerIdleTicks = 0;
            markerLastDistance = Double.NaN;
            MachProbe.event("aim_scan", "start");
         }
      } else {
         cancelTargeting(player);
      }
   }

   private static void finishAim(LocalPlayer player, ServerBridge bridge, double px, double py, double pz, String source) {
      int radius = FxConfig.SPEC.isLoaded() ? (Integer)FxConfig.PRELOAD_PATCH_RADIUS.get() : 2;
      cancelTargeting(player);
      preloadRadius = radius;
      keyPreloadChunkX = Mth.floor(px) >> 4;
      keyPreloadChunkZ = Mth.floor(pz) >> 4;
      preloadTotal = (radius * 2 + 1) * (radius * 2 + 1);
      keyPreloadDone = 0;
      preloadTicks = 0;
      preloadActive = true;
      preloadGiveUp = false;
      preloadMarkX = px;
      preloadMarkY = py;
      preloadMarkZ = pz;
      preloadMarkValid = true;
      int distX = Math.abs(keyPreloadChunkX - (player.blockPosition().getX() >> 4));
      int distZ = Math.abs(keyPreloadChunkZ - (player.blockPosition().getZ() >> 4));
      bridge.widenClientCache(player, Math.min(40, Math.max(16, Math.max(distX, distZ) + radius + 4)));
      MachProbe.event("preload_aim", "chunk=" + keyPreloadChunkX + "," + keyPreloadChunkZ + " r=" + radius + " source=" + source);
   }

   private static void cancelTargeting(LocalPlayer player) {
      preloadActive = false;
      scanActive = false;
      preloadMarkValid = false;
      keyPreloadDoneFlash = 0;
      releasePreloadTickets(player);
      releaseScanTickets(player);
   }

   private static void releaseScanTickets(LocalPlayer player) {
      if (!SCAN_TICKETED.isEmpty()) {
         ServerBridge bridge = ServerBridge.current(Minecraft.getInstance());

         for (long key : SCAN_TICKETED) {
            bridge.unforceChunk(player, (int)(key >> 32), (int)key);
         }

         SCAN_TICKETED.clear();
      }
   }

   private static void refineStep(LocalPlayer player, ServerBridge bridge) {
      if (scanCooldown > 0) {
         scanCooldown--;
      } else if (refineIter >= 5) {
         refineActive = false;
         scanActive = false;
         releaseScanTickets(player);
         double d = (refineLo + refineHi) * 0.5;
         double rayY = scanEyeY + scanDirY * d;
         double x = scanEyeX + scanDirX * d;
         double z = scanEyeZ + scanDirZ * d;
         int bx = Mth.floor(x);
         int bz = Mth.floor(z);
         int surface = bridge.surface(player, bx, bz);
         if (surface == Integer.MIN_VALUE) {
            surface = (int)Math.round(rayY);
         }

         finishAim(player, bridge, x, surface + 1.0, z, "scan");
      } else {
         double mid = (refineLo + refineHi) * 0.5;
         double rayY = scanEyeY + scanDirY * mid;
         double x = scanEyeX + scanDirX * mid;
         double z = scanEyeZ + scanDirZ * mid;
         int bx = Mth.floor(x);
         int bz = Mth.floor(z);
         int cx = bx >> 4;
         int cz = bz >> 4;
         if (!bridge.serverChunkReady(player, cx, cz)) {
            bridge.forceLoadChunk(player, cx, cz);
            SCAN_TICKETED.add((long)cx << 32 ^ cz & 4294967295L);
            scanCooldown = 1;
         } else {
            int surface = bridge.surface(player, bx, bz);
            if (surface != Integer.MIN_VALUE && rayY <= surface + 1.0) {
               refineHi = mid;
            } else {
               refineLo = mid;
            }

            refineIter++;
            scanCooldown = 1;
         }
      }
   }

   private static void scanStep(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
      if (refineActive) {
         refineStep(player, bridge);
      } else if (scanCooldown > 0) {
         scanCooldown--;
      } else if (scanDistance > 512.0) {
         cancelTargeting(player);
         MachProbe.event("aim_scan", "miss");
      } else {
         double rayY = scanEyeY + scanDirY * scanDistance;
         double x = scanEyeX + scanDirX * scanDistance;
         double z = scanEyeZ + scanDirZ * scanDistance;
         preloadMarkX = x;
         preloadMarkY = rayY;
         preloadMarkZ = z;
         preloadMarkValid = true;
         int bx = Mth.floor(x);
         int bz = Mth.floor(z);
         int cx = bx >> 4;
         int cz = bz >> 4;
         if (!bridge.serverChunkReady(player, cx, cz)) {
            bridge.forceLoadChunk(player, cx, cz);
            SCAN_TICKETED.add((long)cx << 32 ^ cz & 4294967295L);
            scanCooldown = 2;
         } else {
            int surface = bridge.surface(player, bx, bz);
            if (surface != Integer.MIN_VALUE && rayY <= surface + 1.0) {
               refineActive = true;
               refineLo = Math.max(0.0, scanDistance - 8.0);
               refineHi = scanDistance;
               refineIter = 0;
            }

            scanDistance += 8.0;
            scanCooldown = 1;
         }
      }
   }

   private static void tickMarkerLifetime(LocalPlayer player) {
      if (!preloadMarkValid) {
         markerIdleTicks = 0;
         markerLastDistance = Double.NaN;
      } else {
         double dx = player.getX() - preloadMarkX;
         double dz = player.getZ() - preloadMarkZ;
         double distance = Math.sqrt(dx * dx + dz * dz);
         if (Double.isNaN(markerLastDistance)) {
            markerLastDistance = distance;
            markerIdleTicks = 0;
         } else {
            markerCheckTicks++;
            if (markerCheckTicks >= 10) {
               markerCheckTicks = 0;
               if (distance < markerLastDistance - 1.0) {
                  markerIdleTicks = 0;
               } else {
                  markerIdleTicks += 10;
               }

               markerLastDistance = distance;
            }

            if (distance <= 24.0) {
               cancelTargeting(player);
               MachProbe.event("marker_arrived", "dist=" + String.format("%.1f", distance));
            } else {
               if (markerIdleTicks >= 300) {
                  cancelTargeting(player);
                  MachProbe.event("marker_timeout", "dist=" + String.format("%.1f", distance));
               }
            }
         }
      }
   }

   private static void tickTargetedPreload(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
      if (scanActive) {
         scanStep(player, mc, bridge);
      } else {
         tickMarkerLifetime(player);
         if (keyPreloadDoneFlash > 0) {
            keyPreloadDoneFlash--;
         }

         if (preloadActive || keyPreloadDoneFlash > 0) {
            if (!preloadMarkValid) {
               double surface = surfaceEstimate(player, mc, bridge, BlockPos.containing(preloadMarkX, preloadMarkY, preloadMarkZ));
               if (!Double.isNaN(surface)) {
                  preloadMarkY = surface + 0.2;
                  preloadMarkValid = true;
               }
            }

            if (preloadActive) {
               preloadTicks++;
               int done = 0;
               int maxActions = (preloadTicks & 1) == 0 ? 2 : 1;
               int actions = 0;

               for (int dz = -preloadRadius; dz <= preloadRadius; dz++) {
                  for (int dx = -preloadRadius; dx <= preloadRadius; dx++) {
                     int cx = keyPreloadChunkX + dx;
                     int cz = keyPreloadChunkZ + dz;
                     if (clientChunkUsable(mc, cx, cz)) {
                        done++;
                     } else if (actions < maxActions) {
                        long key = (long)cx << 32 ^ cz & 4294967295L;
                        if (!PRELOAD_TICKETED.contains(key)) {
                           bridge.forceLoadChunk(player, cx, cz);
                           PRELOAD_TICKETED.add(key);
                           actions++;
                        } else if (bridge.serverChunkReady(player, cx, cz)) {
                           bridge.pushChunk(player, cx, cz);
                           actions++;
                        }
                     }
                  }
               }

               keyPreloadDone = done;
               if (keyPreloadDone >= preloadTotal) {
                  preloadActive = false;
                  keyPreloadDoneFlash = 80;
                  releasePreloadTickets(player);
                  MachProbe.event("preload_ready", "chunks=" + preloadTotal);
               } else if (preloadTicks > 600) {
                  preloadActive = false;
                  releasePreloadTickets(player);
                  MachProbe.event("preload_abort", "done=" + keyPreloadDone + "/" + preloadTotal);
               }
            }
         }
      }
   }

   private static void releasePreloadTickets(LocalPlayer player) {
      if (!PRELOAD_TICKETED.isEmpty()) {
         ServerBridge bridge = ServerBridge.current(Minecraft.getInstance());

         for (long key : PRELOAD_TICKETED) {
            int cx = (int)(key >> 32);
            int cz = (int)key;
            bridge.unforceChunk(player, cx, cz);
         }

         PRELOAD_TICKETED.clear();
      }
   }

   public static boolean isPreloadActive() {
      return preloadActive;
   }

   public static int getPreloadDone() {
      return keyPreloadDone;
   }

   public static int getPreloadTotal() {
      return preloadTotal;
   }

   public static boolean isPreloadReadyFlash() {
      return keyPreloadDoneFlash > 0;
   }

   public static boolean isPreloadMarkerVisible() {
      return preloadMarkValid;
   }

   public static boolean isScanActive() {
      return scanActive;
   }

   public static int getMarkerTimeoutSeconds() {
      return preloadMarkValid && !scanActive ? Math.max(0, (300 - markerIdleTicks) / 20) : -1;
   }

   public static double getPreloadMarkX() {
      return preloadMarkX;
   }

   public static double getPreloadMarkY() {
      return preloadMarkY;
   }

   public static double getPreloadMarkZ() {
      return preloadMarkZ;
   }

   public static int getPreloadRadiusChunks() {
      return preloadRadius;
   }

   public static boolean isPreloadMode() {
      return preloadMode;
   }

   public static boolean isPreloadGiveUp() {
      return preloadGiveUp;
   }

   public static boolean isLandingIntent() {
      return intentDescentTicks >= 10 && intentPullUpTicks < 8;
   }

   public static int getModeNoticeTicks() {
      return modeNoticeTicks;
   }

   public static boolean isModeNoticeOn() {
      return modeNoticeOn;
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         long tickStart = System.nanoTime();
         Minecraft mc = Minecraft.getInstance();
         if (mc.isPaused()) {
            if (pauseStartedNs == 0L) {
               pauseStartedNs = tickStart;
            }

            serverTickClockValid = false;
         } else if (pauseStartedNs != 0L) {
            pauseStartedNs = 0L;
            pauseEndedNs = tickStart;
         }

         ServerBridge bridge = ServerBridge.current(mc);
         bridge.sample(mc);
         if (mc.level != null) {
            if (mc.level != lastLevel) {
               resetState();
               lastLevel = mc.level;
               viewDistanceApplied = false;
               levelAgeTicks = 0;
               lastPlayerListViewDistance = -1;
               groundViewResyncTicks = 0;
            }

            if (levelAgeTicks < 100000) {
               levelAgeTicks++;
            }
         }

         recoverFlightRenderDistance(mc);
         enforceFlightRenderDistance(mc);
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null) {
            resetState();
         } else if (!player.isAlive() || player.isSpectator()) {
            releaseFlight(player, bridge);
            resetState();
         } else if (!FxConfig.SPEC.isLoaded() || !FxConfig.chunkSkipEnabled(mc.level) || !ElytraPhysics.wearingUnit(player)) {
            if (!ElytraPhysics.wearingUnit(player)) {
               releaseFlight(player, bridge);
            }
            resetState();
         } else if (!mc.isPaused()) {
            lodHeightBudget = skipWanted ? 28 : 8;
            if ((player.tickCount & 19) == 0) {
               DhCompat.primeLevelWrapper();
            }

            tickSurfaceTp(player, mc, bridge);
            if (surfaceTpPending) {
               return;
            }
            maybeLoadForTerrainContact(player, mc, bridge);
            if (voidEscapeTicks > 0) {
               voidEscapeTicks--;
               if (voidEscapeTicks == 0) {
                  escapeVoidFloor(player, mc, bridge);
               }
            }

            if (!player.isFallFlying()) {
               skipWanted = false;
               skipThisTick = false;
               serverSkipHold = 0;
               serverSlowTicks = 0;
               clientSlowTicks = 0;
            }

            if (!inhibitPackets || !ElytraPhysics.isHoverActive()) {
               hoverCatchUpRequested = false;
            }

            if (landingRetryCooldown > 0) {
               landingRetryCooldown--;
            }

            if (reengageCooldown > 0) {
               reengageCooldown--;
            }

            if (settleGrace > 0) {
               settleGrace--;
            }

            Vec3 motion = player.getDeltaMovement();
            double speed = motion.length();
            double horizontalSpeed = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
            BlockPos feet = player.blockPosition();
            boolean clientChunk = mc.level.hasChunkAt(feet);
            boolean serverChunk = bridge.hasChunk(player, feet);
            if (clientChunk && serverChunk) {
               boolean var69 = false;
            } else {
               boolean var10000 = true;
            }

            boolean insideSolid = clientChunk && isStuckInSolid(player, mc);
            if (insideSolid && !player.isFallFlying()) {
               solidStuckTicks++;
               if (solidStuckTicks >= 20) {
                  if (beginSurfaceTp(player, mc, bridge)) {
                     return;
                  }
               }
            } else {
               solidStuckTicks = 0;
            }

            if (skipWanted && insideSolid) {
               burrowTicks++;
            } else {
               burrowTicks = 0;
            }

            if (burrowTicks >= 10) {
               burrowTicks = 0;
               forceLanding = true;
               MachProbe.event("burrow", "y=" + String.format("%.1f", player.getY()) + " hspeed=" + String.format("%.2f", horizontalSpeed));
            }

            boolean skipping = skipWanted;
            if (skipping && !wasSkipping) {
               settledY = Double.NaN;
               settleGrace = 0;
               inhibitPackets = true;
               groundViewResyncTicks = 0;
               landingSyncDelay = 0;
               landingHoldActive = false;
               resetPreload();
               preloadBudget = 3;
               patchIndex = 0;
               patchCooldown = 0;
               landingApproachSynced = false;
               if (forcedChunkX != Integer.MIN_VALUE) {
                  forcedChunkX = Integer.MIN_VALUE;
                  forcedChunkZ = Integer.MIN_VALUE;
               }

               if (ritualEnabled()) {
                  if (testShrinkServerViewDistance() && canShrinkFlightView()) {
                     applyViewDistance(bridge, 2);
                  } else {
                     MachProbe.event("shrink_deferred", "server busy, view distance kept");
                  }
               }

               LOG.info(
                  "[projectmach] chunk skip on at {} blocks/tick horizontal (total {}, threshold {}, terrainMissing {}, unhealthy {}, serverTickMs={}, serverAgeMs={}, clientTickMs={}, clientRd={}, tracking={}, switches clientShrink={} serverShrink={} dhOverdraw={} directRd={})",
                  new Object[]{
                     String.format("%.1f", horizontalSpeed),
                     String.format("%.1f", speed),
                     String.format("%.1f", threshold),
                     terrainMissing(player, bridge),
                     serverUnhealthy(bridge),
                     lastServerTickMs,
                     lastServerAgeMs,
                     lastClientTickMs,
                     mc.options.renderDistance().get(),
                     bridge.trackingViewDistance(),
                     testShrinkClientRd(),
                     testShrinkServerViewDistance(),
                     testWriteDhOverdraw(),
                     testBypassRenderDistanceRebuild()
                  }
               );
               DhTuning.logDiagnostics();
               MachProbe.event(
                  "chunk_skip",
                  "on hspeed="
                     + String.format("%.2f", horizontalSpeed)
                     + " speed="
                     + String.format("%.2f", speed)
                     + " thresh="
                     + String.format("%.2f", threshold)
                     + " terrainMissing="
                     + terrainMissing(player, bridge)
                     + " unhealthy="
                     + serverUnhealthy(bridge)
                     + " clientRd="
                     + mc.options.renderDistance().get()
                     + " tracking="
                     + bridge.trackingViewDistance()
               );
               fallbackLoad = false;
            }

            if (!skipping && wasSkipping) {
               LOG.info(
                  "[projectmach] chunk skip off at {} blocks/tick horizontal (total {}), threshold {}, clientRd={}, tracking={}",
                  new Object[]{
                     String.format("%.1f", horizontalSpeed),
                     String.format("%.1f", speed),
                     String.format("%.1f", threshold),
                     mc.options.renderDistance().get(),
                     bridge.trackingViewDistance()
                  }
               );
               MachProbe.event("chunk_skip", "off hspeed=" + String.format("%.2f", horizontalSpeed) + " speed=" + String.format("%.2f", speed));
               reengageCooldown = 20;
            }

            wasSkipping = skipping;
            if (inhibitPackets) {
               if (serverSettled()) {
                  if (shrinkSettleTicks < 200) {
                     shrinkSettleTicks++;
                  }
               } else {
                  shrinkSettleTicks = 0;
               }
            } else {
               shrinkSettleTicks = 0;
            }

            if (inhibitPackets && ritualEnabled() && testShrinkServerViewDistance() && shrinkSettleTicks >= 40 && appliedViewDistance != 2) {
               applyViewDistance(bridge, 2);
               MachProbe.event("shrink_deferred_apply", "settleTicks=" + shrinkSettleTicks);
            }

            boolean hovering = ElytraPhysics.isHoverActive();
            if (inhibitPackets && !skipping && !landingHoldActive && catchUpEnabled() && (catchUpCooldown <= 0 || hovering) && hovering) {
               bridge.syncPlayer(player);
               catchUpCooldown = 400;
               inhibitPackets = false;
               hoverCatchUpRequested = false;
               groundViewResyncTicks = 20;
               fallbackLoad = false;
               hoverLoadPending = true;
               terrainLoadGrace = 40;
               MachProbe.event("catch_up", (hovering ? "hover y=" : "slow y=") + String.format("%.1f", player.getY()));
            }

            if (catchUpCooldown > 0) {
               catchUpCooldown--;
            }

            if (bridge.local()) {
               int playerListRd = bridge.viewDistance();
               if (playerListRd >= 2 && playerListRd != lastPlayerListViewDistance) {
                  lastPlayerListViewDistance = playerListRd;
                  if (!inhibitPackets) {
                     groundViewResyncTicks = 5;
                  }
               }

               if (!inhibitPackets && groundViewResyncTicks > 0 && !bridge.syncPending()) {
                  groundViewResyncTicks--;
                  if (groundViewResyncTicks == 0) {
                     reapplyViewDistance(bridge, groundViewDistance());
                     MachProbe.event("view_restore", "ground=" + groundViewDistance() + " playerList=" + lastPlayerListViewDistance);
                  }
               }
            }

            if (modeNoticeTicks > 0) {
               modeNoticeTicks--;
            }

            if (terrainLoadedTicks > 0) {
               terrainLoadedTicks--;
            }

            if (hoverLoadPending) {
               BlockPos hoverFeet = player.blockPosition();
               if (clientChunkUsable(mc, hoverFeet.getX() >> 4, hoverFeet.getZ() >> 4)) {
                  hoverLoadPending = false;
               }
            }

            if (terrainLoadGrace > 0) {
               terrainLoadGrace--;
            }

            int clientChunks = Math.max(2, mc.options.getEffectiveRenderDistance());
            int coveredChunks = Math.max(2, bridge.trackingViewDistance());
            int lodStartChunks = Math.max(2, coveredChunks - 1);
            float overdraw = inhibitPackets ? 0.0F : Math.max(0.05F, Math.min(1.0F, (float)lodStartChunks / clientChunks));
            if (testWriteDhOverdraw()) {
               DhTuning.setOverdraw(overdraw);
               DhTuning.setDitherFade(false);
            } else {
               DhTuning.restoreOverdraw();
               DhTuning.restoreDitherFade();
            }

            if (!player.isFallFlying()) {
               rescuePending = false;
            }

            if (landingHoldActive) {
               boolean clientReady = clientChunkUsable(mc, feet.getX() >> 4, feet.getZ() >> 4);
               if (clientReady || !player.isFallFlying() || hovering || motion.y > 0.0) {
                  landingHoldActive = false;
                  landingHoldTicks = 0;
                  MachProbe.event("catch_release", "y=" + String.format("%.1f", player.getY()));
                  terrainLoadedTicks = 40;
               }
            }

            if (inhibitPackets) {
               boolean ritualLanded = landingHoldActive || landedForLoad(player);
               if (ritualEnabled()) {
                  if (ritualLanded) {
                     int seconds = FxConfig.SPEC.isLoaded() ? (Integer)FxConfig.LANDING_RITUAL_SECONDS.get() : 0;
                     if (postLandingCountdown == 0 && seconds > 0) {
                        postLandingCountdown = seconds * 20;
                        MachProbe.event("landing_countdown", "seconds=" + seconds);
                     }

                     if (postLandingCountdown > 0) {
                        postLandingCountdown--;
                     }

                     if (postLandingCountdown <= 0) {
                        if (!landingAnchorStarted) {
                           landingAnchorStarted = true;
                           landingAnchorTicks = 0;
                           double knownGround = surfaceEstimate(player, mc, bridge, feet);
                           if (insideSolid && !Double.isNaN(knownGround) && player.getY() < knownGround - 2.0) {
                              double liftMargin = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.SAFE_LANDING_MARGIN.get() : 1.0;
                              double from = player.getY();
                              player.setPos(player.getX(), knownGround + liftMargin, player.getZ());
                              player.setDeltaMovement(Vec3.ZERO);
                              player.fallDistance = 0.0F;
                              MachProbe.event(
                                 "landing_anchor_lift",
                                 "from="
                                    + String.format("%.1f", from)
                                    + " to="
                                    + String.format("%.1f", player.getY())
                                    + " surface="
                                    + String.format("%.1f", knownGround)
                              );
                           }

                           landingSurfaceChunkX = player.blockPosition().getX() >> 4;
                           landingSurfaceChunkZ = player.blockPosition().getZ() >> 4;
                           bridge.syncPlayer(player);
                           MachProbe.event("landing_anchor", "request y=" + String.format("%.1f", player.getY()));
                        }

                        landingAnchorTicks++;
                        if (bridge.syncApplied()) {
                           landingAnchorStarted = false;
                           startPostLandingLoad(player, bridge);
                        } else if (landingAnchorTicks > 1200) {
                           MachProbe.event("landing_anchor_timeout", "ticks=" + landingAnchorTicks);
                           landingAnchorStarted = false;
                           startPostLandingLoad(player, bridge);
                        } else if (landingAnchorTicks % 100 == 0) {
                           bridge.syncPlayer(player);
                           MachProbe.event("landing_anchor_wait", "ticks=" + landingAnchorTicks);
                        }
                     }
                  } else {
                     postLandingCountdown = 0;
                     landingAnchorStarted = false;
                  }
               } else if (landedForLoad(player)) {
                  landingSyncDelay++;
                  if (landingSyncDelay >= 40) {
                     bridge.syncPlayer(player);
                     inhibitPackets = false;
                     landingSyncDelay = 0;
                  }
               }
            } else {
               landingSyncDelay = 0;
               if (postLandingCountdown > 0) {
                  postLandingCountdown = 0;
               }
            }

            if (isNether(mc)) {
               double roofFloor = netherRoofFloor(mc);
               if (player.getY() >= roofFloor + 2.0) {
                  roofFloorGrace = 240;
               } else if (roofFloorGrace > 0) {
                  roofFloorGrace--;
               }

               if (roofFloorGrace > 0 && player.getY() < roofFloor - 1.5 && player.getDeltaMovement().y < -4.0) {
                  double from = player.getY();
                  player.setPos(player.getX(), roofFloor + 1.2, player.getZ());
                  player.setDeltaMovement(0.0, 0.0, 0.0);
                  player.fallDistance = 0.0F;
                  ElytraPhysics.endFlight(player, "roof floor");
                  roofFloorGrace = 0;
                  catchUpCooldown = 0;
                  fallbackLoad = false;
                  if (ElytraPhysics.hoverAvailable() && !player.isSpectator()) {
                     ElytraPhysics.requestHover();
                  }

                  LOG.info("[projectmach] chunk skip: caught the aircraft on the nether roof floor from y={}", String.format("%.1f", from));
                  MachProbe.event(
                     "roof_floor",
                     "from=" + String.format("%.1f", from) + " to=" + String.format("%.1f", player.getY()) + " roof=" + String.format("%.1f", roofFloor)
                  );
                  return;
               }
            }

            double floor = mc.level.getMinBuildHeight();
            // Valid low-altitude terrain (including superflat) can start immediately above minY.
            if (player.getY() > floor) {
               voidHold = false;
               voidEscapeTicks = 0;
            }
            boolean voidSeated = isAtVoidFloor(player, mc);
            voidStuckTicks = voidSeated ? voidStuckTicks + 1 : 0;
            if (voidSeated && beginSurfaceTp(player, mc, bridge, 1)) {
               return;
            }

            if (voidStuckTicks >= 60 && !surfaceTpPending && !bridge.canSurfaceRescue()) {
               voidEscapeTicks = Math.max(voidEscapeTicks, 40);
            }

            if (voidSeated && !surfaceTpPending) {
               rescuePending = true;
               rescue(player, mc, bridge);
            }

            if (!surfaceTpPending && player.getY() < floor) {
               rescuePending = true;
               if (rescueCooldown <= 0) {
                  rescue(player, mc, bridge);
               }

               if (!surfaceTpPending && player.getY() < floor) {
                  player.setPos(player.getX(), floor, player.getZ());
                  player.setDeltaMovement(0.0, 0.0, 0.0);
                  player.fallDistance = 0.0F;
                  voidEscapeTicks = Math.max(voidEscapeTicks, 40);
                  if (!voidHold) {
                     voidHold = true;
                     inhibitPackets = false;
                     groundViewResyncTicks = 20;
                     fallbackLoad = true;
                     terrainLoadGrace = 40;
                     ElytraPhysics.endFlight(player, "void floor");
                     if (ElytraPhysics.hoverAvailable() && !player.isSpectator()) {
                        ElytraPhysics.requestHover();
                        MachProbe.event("void_hover", "y=" + String.format("%.1f", floor));
                        LOG.info("[projectmach] chunk skip: caught the aircraft on the void floor in hover");
                     }

                     LOG.info("[projectmach] chunk skip: holding the aircraft above the void at y={}", String.format("%.1f", floor));
                     MachProbe.event("void_hold", "y=" + String.format("%.1f", floor));
                  }
               }
            } else {
               boolean settledRecently = settleGrace > 0 && Double.isFinite(settledY) && player.getY() >= settledY - 2.0;
               boolean fallFlying = player.isFallFlying();
               boolean inFluid = player.isInWater() || player.isInLava();
               boolean ascending = motion.y > 0.3;
               boolean stuckInGround = insideSolid || isAtVoidFloor(player, mc);
               if (inhibitPackets && (landingHoldActive || terrainLoadGrace > 0)) {
                  mc.level.getChunkSource().updateViewCenter(feet.getX() >> 4, feet.getZ() >> 4);
               }

               if (landingHoldActive) {
                  double holdGround = landingGround(player, mc, bridge);
                  if (Double.isNaN(holdGround)) {
                     landingHoldActive = false;
                     landingHoldTicks = 0;
                     postLandingCountdown = 0;
                     landingAnchorStarted = false;
                     inhibitPackets = false;
                     fallbackLoad = false;
                     MachProbe.event("catch_release", "ground unknown");
                  } else {
                     keepLandingHold(player);
                     landingHoldTicks++;
                     if (landingHoldTicks > 100) {
                        landingRetryCooldown = 100;
                        landingHoldActive = false;
                        landingHoldTicks = 0;
                        postLandingCountdown = 0;
                        landingAnchorStarted = false;
                        inhibitPackets = false;
                        MachProbe.event(
                           "catch_timeout",
                           "y=" + String.format("%.1f", player.getY()) + " ground=" + String.format("%.1f", landingGround(player, mc, bridge))
                        );
                        LOG.info("[projectmach] chunk skip: gave up the landing hold after {} s (no terrain arrived)", 5);
                     } else if ((player.tickCount & 9) == 0) {
                        bridge.requestSurface(player, feet.getX(), feet.getZ());
                     }
                  }
               } else if (fallFlying) {
                  if (ritualEnabled()) {
                     ritualFlightMonitor(player, mc, bridge, feet, skipping);
                  } else if (!skipping && nearTerrainContact(player, mc, bridge, feet)) {
                     preloadLandingChunks(player, mc, bridge, feet);
                  }
               } else if (!fallFlying) {
                  resetPreload();
                  resetPrediction();
               }

               if (pushProbePending && pushProbeX != Integer.MIN_VALUE) {
                  int px = pushProbeX;
                  int pz = pushProbeZ;
                  boolean has = mc.level.hasChunkAt(new BlockPos(px << 4, 0, pz << 4));
                  boolean usable = clientChunkUsable(mc, px, pz);
                  LevelChunk pushed = mc.level.getChunkSource().getChunk(px, pz, ChunkStatus.FULL, false);
                  int highest = pushed == null ? -2 : pushed.getHighestFilledSectionIndex();
                  int ddx = px - (player.blockPosition().getX() >> 4);
                  int ddz = pz - (player.blockPosition().getZ() >> 4);
                  MachProbe.event(
                     "push_client",
                     "chunk="
                        + px
                        + ","
                        + pz
                        + " has="
                        + has
                        + " usable="
                        + usable
                        + " highest="
                        + highest
                        + " dChunks="
                        + ddx
                        + ","
                        + ddz
                        + " y="
                        + String.format("%.1f", player.getY())
                  );
                  pushProbePending = false;
               }

               if (postLandingPushTicks > 0) {
                  postLandingPushTicks--;
                  if (landingPushCooldown > 0) {
                     landingPushCooldown--;
                  } else {
                     int pcx = feet.getX() >> 4;
                     int pcz = feet.getZ() >> 4;
                     boolean pushed = false;
                     if (clientChunkUsable(mc, pcx, pcz)) {
                        for (int[] offset : LANDING_PATCH) {
                           int nx = pcx + offset[0];
                           int nz = pcz + offset[1];
                           if (!clientChunkUsable(mc, nx, nz) && bridge.serverChunkReady(player, nx, nz)) {
                              bridge.pushChunk(player, nx, nz);
                              pushed = true;
                              break;
                           }
                        }
                     } else if (bridge.serverChunkReady(player, pcx, pcz)) {
                        bridge.pushChunk(player, pcx, pcz);
                        pushed = true;
                     }

                     if (pushed) {
                        landingPushCooldown = 20;
                     }
                  }
               }

               boolean landing = stuckInGround && !surfaceTpPending && (fallFlying || solidStuckTicks >= 20 || voidSeated);
               if (!landing) {
                  rescuePending = false;
               } else if (!settledRecently) {
                  rescuePending = true;
               }

               if (rescuePending) {
                  if ((fallFlying || stuckInGround) && !inFluid) {
                     try {
                        rescue(player, mc, bridge);
                     } catch (Throwable var47) {
                        rescuePending = false;
                        LOG.warn("[projectmach] chunk skip rescue failed: {}", var47.toString());
                     }
                  } else {
                     rescuePending = false;
                  }
               }

               if (!viewDistanceApplied && bridge.local()) {
                  applyViewDistance(bridge, configuredViewDistance(bridge));
                  viewDistanceApplied = true;
               }

               enforceGroundRenderDistance(mc);
               long tickMs = (System.nanoTime() - tickStart) / 1000000L;
               lastClientTickMs = tickMs;
               if (tickMs >= 40L) {
                  LOG.info(
                     "[projectmach] slow client tick {} ms (skip={} inhibit={} clientRd={} tracking={})",
                     new Object[]{tickMs, skipWanted, inhibitPackets, mc.options.renderDistance().get(), bridge.trackingViewDistance()}
                  );
                  MachProbe.event(
                     "tick_slow",
                     "client " + tickMs + " ms skip=" + skipWanted + " inhibit=" + inhibitPackets + " clientRd=" + mc.options.renderDistance().get()
                  );
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void onServerTick(ServerTickEvent.Post event) {
      {
         try {
            ServerBridge.current(Minecraft.getInstance()).serverTick();
         } catch (Throwable var6) {
         }

         long now = System.nanoTime();
         if (pauseStartedNs != 0L) {
            lastServerTickEndNs = now;
            lastServerTickMs = 0L;
            serverTickClockValid = false;
         } else if (lastServerTickEndNs != 0L && lastServerTickEndNs < pauseEndedNs) {
            lastServerTickEndNs = now;
            lastServerTickMs = 0L;
            serverTickClockValid = false;
            pauseEndedNs = 0L;
         } else {
            if (lastServerTickEndNs != 0L) {
               long ms = (now - lastServerTickEndNs) / 1000000L;
               lastServerTickMs = Math.min(ms, 5000L);
               if (ms >= 60L && now - lastSlowServerLogNs > 3000000000L) {
                  lastSlowServerLogNs = now;
                  LOG.info(
                     "[projectmach] slow server tick {} ms (skip={} inhibit={} tracking={})", new Object[]{ms, skipWanted, inhibitPackets, appliedViewDistance}
                  );
               }
            } else {
               lastServerTickMs = 0L;
            }

            serverTickClockValid = true;
            lastServerTickEndNs = now;
         }
      }
   }

   private static int effectiveServerViewDistance() {
      if (!distantHorizonsLoaded()) {
         return 12;
      } else {
         int configured = FxConfig.SPEC.isLoaded() ? (Integer)FxConfig.SERVER_VIEW_DISTANCE.get() : 6;
         return Math.max(2, configured);
      }
   }

   private static int configuredViewDistance(ServerBridge bridge) {
      int configured = effectiveServerViewDistance();
      return Math.min(configured, Math.max(2, bridge.viewDistance()));
   }

   private static int groundViewDistance() {
      return effectiveServerViewDistance();
   }

   private static void applyViewDistance(ServerBridge bridge, int target) {
      if (bridge.local()) {
         int clamped = Math.max(2, target);
         if (clamped != appliedViewDistance) {
            appliedViewDistance = clamped;
            bridge.setViewDistance(clamped);
            MachProbe.event("view_distance", "applied " + clamped);
         }
      }
   }

   private static void reapplyViewDistance(ServerBridge bridge, int target) {
      if (bridge.local()) {
         int clamped = Math.max(2, target);
         appliedViewDistance = clamped;
         bridge.setViewDistance(clamped);
      }
   }

   private static boolean canShrinkFlightView() {
      return levelAgeTicks < 1200 ? false : shrinkSettleTicks >= 10;
   }

   private static boolean canShrinkClientFlightView() {
      return shrinkSettleTicks < 10 ? false : levelAgeTicks >= 1200 || appliedViewDistance == 2;
   }

   private static boolean serverSettled() {
      ServerBridge bridge = ServerBridge.current(Minecraft.getInstance());
      long peerAge = bridge.observedServerTickAgeMs();
      if (peerAge < 0L) {
         if (!serverTickClockValid) {
            return false;
         } else {
            return lastServerTickMs > 120L ? false : (System.nanoTime() - lastServerTickEndNs) / 1000000L <= 150L;
         }
      } else {
         long peerTick = bridge.observedServerTickMs();
         return peerAge <= 150L && (peerTick < 0L || peerTick <= 120L);
      }
   }

   private static void startPostLandingLoad(LocalPlayer player, ServerBridge bridge) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         mc.level.getChunkSource().updateViewCenter(player.getBlockX() >> 4, player.getBlockZ() >> 4);
      }

      preloadActive = false;
      preloadMarkValid = false;
      releasePreloadTickets(player);
      bridge.alignPlayer(player);
      int landing = isNether(mc) ? Integer.MIN_VALUE : bridge.landingSurface();
      if (landing != Integer.MIN_VALUE && mc.level != null && landing > mc.level.getMinBuildHeight()) {
         double margin = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.SAFE_LANDING_MARGIN.get() : 1.0;
         double target = landing + margin;
         if (player.getY() < target && isStuckInSolid(player, mc)) {
            player.setPos(player.getX(), target, player.getZ());
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0.0F;
            bridge.syncPlayer(player);
         }
      }

      groundViewResyncTicks = appliedViewDistance == 2 ? 40 : 0;
      inhibitPackets = false;
      terrainLoadGrace = 40;
      postLandingPushTicks = 60;
      landingPushCooldown = 0;
      fallbackLoad = true;
      MachProbe.event("landing_load", "y=" + String.format("%.1f", player.getY()));
      if (forcedChunkX != Integer.MIN_VALUE) {
         bridge.unforceChunk(player, forcedChunkX, forcedChunkZ);
         forcedChunkX = Integer.MIN_VALUE;
         forcedChunkZ = Integer.MIN_VALUE;
      }
   }

   private static void escapeVoidFloor(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
      if (!isAtVoidFloor(player, mc)) {
         voidHold = false;
         voidEscapeTicks = 0;
         return;
      }
      if (surfaceTpPending) {
         voidEscapeTicks = Math.max(voidEscapeTicks, 40);
      } else if (beginSurfaceTp(player, mc, bridge, 1)) {
         voidEscapeTicks = 0;
      } else {
         if (ElytraPhysics.hoverAvailable() && !player.isSpectator()) {
            ElytraPhysics.requestHover();
         }

         voidHold = true;
         voidStuckTicks = 0;
         rescueAttempts = 0;
         rescuePending = false;
         inhibitPackets = false;
         groundViewResyncTicks = 20;
         fallbackLoad = false;
         voidEscapeTicks = Math.max(voidEscapeTicks, 40);
         MachProbe.event("void_wait", "y=" + String.format("%.1f", player.getY()));
         LOG.info(
            "[projectmach] chunk skip: no surface rescue on this server, hovering the aircraft above the void at y={} (fly out manually)",
            String.format("%.1f", player.getY())
         );
      }
   }

   private static int clientHeightAt(Minecraft mc, int blockX, int blockZ, double floor) {
      return mc.level != null && mc.level.hasChunk(blockX >> 4, blockZ >> 4)
         ? mc.level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ)
         : (int)floor;
   }

   private static double[] nearestClientGround(LocalPlayer player, Minecraft mc, double floor) {
      BlockPos feet = player.blockPosition();
      int centreX = feet.getX() >> 4;
      int centreZ = feet.getZ() >> 4;

      for (int r = 1; r <= 8; r++) {
         for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
               if (Math.max(Math.abs(dx), Math.abs(dz)) == r && clientChunkUsable(mc, centreX + dx, centreZ + dz)) {
                  int blockX = (centreX + dx << 4) + 8;
                  int blockZ = (centreZ + dz << 4) + 8;
                  int height = mc.level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ);
                  if (height > floor + 1.0) {
                     return new double[]{blockX + 0.5, height + 2.0, blockZ + 0.5};
                  }
               }
            }
         }
      }

      return null;
   }

   private static boolean beginSurfaceTp(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
      return beginSurfaceTp(player, mc, bridge, 0);
   }

   private static boolean beginSurfaceTp(LocalPlayer player, Minecraft mc, ServerBridge bridge, int reason) {
      if (surfaceTpPending) {
         return true;
      } else if (player != null && mc != null && bridge != null && surfaceTpCancelCooldown <= 0) {
         if (!bridge.canSurfaceRescue() || !(reason == 1 ? isAtVoidFloor(player, mc) : isStuckInSolid(player, mc))) {
            return false;
         }
         double targetX = player.getX();
         double targetZ = player.getZ();
         surfaceTpAcked = false;
         if (!bridge.beginSurfaceRescue(player, targetX, player.getY(), targetZ, reason)) {
            return false;
         }
         bridge.setBodyProtected(player, false);
         surfaceTpPending = true;
         surfaceTpStartTick = player.tickCount;
         surfaceTpLastRetick = player.tickCount;
         surfaceTpStartX = player.getX();
         surfaceTpStartY = player.getY();
         surfaceTpStartZ = player.getZ();
         surfaceTpTargetX = targetX;
         surfaceTpTargetZ = targetZ;
         surfaceTpReason = reason;
         ElytraPhysics.endFlight(player, "surface rescue");
         player.setDeltaMovement(Vec3.ZERO);
         player.fallDistance = 0.0F;
         inhibitPackets = true;
         landingHoldActive = false;
         landingHoldTicks = 0;
         postLandingCountdown = 0;
         landingAnchorStarted = false;
         voidHold = false;
         voidStuckTicks = 0;
         voidEscapeTicks = 0;
         rescuePending = false;
         fallbackLoad = true;
         hoverLoadPending = true;
         terrainLoadGrace = 40;
         groundViewResyncTicks = 0;
         MachProbe.event(
            "surface_tp_request",
            "from="
               + String.format("%.1f", player.getX())
               + ","
               + String.format("%.1f", player.getY())
               + ","
               + String.format("%.1f", player.getZ())
               + " toColumn="
               + Math.round(targetX)
               + ","
               + Math.round(targetZ)
               + " reason="
               + reason
         );
         return true;
      } else {
         return false;
      }
   }

   private static void tickSurfaceTp(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
      if (surfaceTpCancelCooldown > 0) {
         surfaceTpCancelCooldown--;
      }

      if (surfaceTpPending) {
         double dist = player.position().distanceTo(new Vec3(surfaceTpStartX, surfaceTpStartY, surfaceTpStartZ));
         if (!surfaceTpAcked && !(dist > 0.5)) {
            if (!bridge.canSurfaceRescue() || player.tickCount - surfaceTpStartTick > 120) {
               cancelSurfaceTp(player);
            } else {
               if (player.tickCount - surfaceTpLastRetick >= 40) {
                  surfaceTpLastRetick = player.tickCount;
                  if (!bridge.beginSurfaceRescue(player, surfaceTpTargetX, surfaceTpStartY, surfaceTpTargetZ, surfaceTpReason)) {
                     cancelSurfaceTp(player);
                     return;
                  }
               }

               player.setPos(surfaceTpStartX, surfaceTpStartY, surfaceTpStartZ);
               player.setDeltaMovement(Vec3.ZERO);
               player.fallDistance = 0.0F;
               fallbackLoad = true;
               hoverLoadPending = true;
               terrainLoadGrace = 40;
            }
         } else {
            surfaceTpAcked = false;
            finishSurfaceTp(player);
         }
      }
   }

   private static void finishSurfaceTp(LocalPlayer player) {
      surfaceTpPending = false;
      solidStuckTicks = 0;
      surfaceTpCancelCooldown = 100;
      forceLanding = false;
      voidHold = false;
      voidStuckTicks = 0;
      voidEscapeTicks = 0;
      rescuePending = false;
      rescueAttempts = 0;
      rescueCooldown = 0;
      landingHoldActive = false;
      landingHoldTicks = 0;
      postLandingCountdown = 0;
      landingAnchorStarted = false;
      inhibitPackets = false;
      fallbackLoad = false;
      hoverLoadPending = false;
      terrainLoadGrace = 40;
      settleGrace = 40;
      settledY = player.getY();
      groundViewResyncTicks = 20;
      MachProbe.event(
         "surface_tp_done",
         "x=" + String.format("%.1f", player.getX()) + " y=" + String.format("%.1f", player.getY()) + " z=" + String.format("%.1f", player.getZ())
      );
      LOG.info("[projectmach] chunk skip: surface tp done at y={}", String.format("%.1f", player.getY()));
   }

   private static void cancelSurfaceTp(LocalPlayer player) {
      surfaceTpPending = false;
      surfaceTpCancelCooldown = 200;
      forceLanding = false;
      fallbackLoad = false;
      hoverLoadPending = false;
      inhibitPackets = false;
      terrainLoadGrace = 40;
      surfaceTpAcked = false;
      MachProbe.event("surface_tp_cancel", "y=" + String.format("%.1f", player.getY()));
   }

   public static void noteServerSurfaceTeleport() {
      surfaceTpAcked = true;
   }

   private static void rescue(LocalPlayer player, Minecraft mc, ServerBridge bridge) {
      if (player != null && !player.isInWater() && !player.isInLava() && (!ElytraPhysics.isHovering(player) || isAtVoidFloor(player, mc))) {
         if (!isStuckInSolid(player, mc) && !isAtVoidFloor(player, mc)) {
            rescuePending = false;
         } else {
            if (!surfaceTpPending) {
               int rescueReason = isAtVoidFloor(player, mc) ? 1 : 0;
               if (!beginSurfaceTp(player, mc, bridge, rescueReason)) {
                  if (rescueCooldown > 0) {
                     rescueCooldown--;
                  } else {
                     rescueCooldown = 5;
                     rescueAttempts++;
                     player.fallDistance = 0.0F;
                     BlockPos feet = player.blockPosition();
                     boolean serverChunk = bridge.hasChunk(player, feet);
                     boolean clientChunk = clientChunkUsable(mc, feet.getX() >> 4, feet.getZ() >> 4);
                     if (!serverChunk || !clientChunk) {
                        bridge.syncPlayer(player);
                     }

                     if (!serverChunk) {
                        bridge.requestChunk(player, feet);
                     }

                     boolean impatient = rescueAttempts > 60;
                     if (!serverChunk || !clientChunk && !impatient) {
                        if (rescueAttempts == 1 || rescueAttempts % 10 == 0) {
                           LOG.info(
                              "[projectmach] chunk skip rescue: waiting for chunk {} {} (attempt {}, server {}, client {})",
                              new Object[]{feet.getX() >> 4, feet.getZ() >> 4, rescueAttempts, serverChunk, clientChunk}
                           );
                           MachProbe.event(
                              "chunk_request",
                              "chunk="
                                 + (feet.getX() >> 4)
                                 + ","
                                 + (feet.getZ() >> 4)
                                 + " attempt="
                                 + rescueAttempts
                                 + " server="
                                 + serverChunk
                                 + " client="
                                 + clientChunk
                           );
                        }
                     } else {
                        double estimate = surfaceEstimate(player, mc, bridge, feet);
                        if (Double.isNaN(estimate)
                           && !isNether(mc)
                           && bridge.landingSurface() != Integer.MIN_VALUE
                           && feet.getX() >> 4 == landingSurfaceChunkX
                           && feet.getZ() >> 4 == landingSurfaceChunkZ) {
                           estimate = bridge.landingSurface();
                        }

                        if (Double.isNaN(estimate)) {
                           if (isStuckInSolid(player, mc)) {
                              BlockState state = player.level().getBlockState(feet);
                              VoxelShape shape = state.getCollisionShape(player.level(), feet);
                              double top = feet.getY() + (shape.isEmpty() ? 1.0 : shape.max(Axis.Y));
                              double from = player.getY();
                              player.setPos(player.getX(), top + 0.15, player.getZ());
                              player.setDeltaMovement(Vec3.ZERO);
                              player.fallDistance = 0.0F;
                              bridge.syncPlayer(player);
                              MachProbe.event(
                                 "chunk_unstick",
                                 "from=" + String.format("%.1f", from) + " to=" + String.format("%.1f", top + 0.15) + " attempts=" + rescueAttempts
                              );
                           }
                        } else {
                           double margin = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.SAFE_LANDING_MARGIN.get() : 1.0;
                           double target = Math.max(estimate + margin, mc.level.getMinBuildHeight() + 1.0);
                           boolean safeTarget = safeTeleportSpot(mc, player.getX(), target, player.getZ());
                           boolean lifted = false;
                           if (player.getY() < target && safeTarget) {
                              lifted = true;
                              double from = player.getY();
                              player.setPos(player.getX(), target, player.getZ());
                              player.setDeltaMovement(Vec3.ZERO);
                              player.fallDistance = 0.0F;
                              bridge.syncPlayer(player);
                              LOG.info(
                                 "[projectmach] chunk skip rescue: lifted onto the surface at y={} after {} attempts",
                                 String.format("%.1f", target),
                                 rescueAttempts
                              );
                              MachProbe.event(
                                 "chunk_lift",
                                 "from="
                                    + String.format("%.1f", from)
                                    + " to="
                                    + String.format("%.1f", target)
                                    + " surface="
                                    + estimate
                                    + " attempts="
                                    + rescueAttempts
                              );
                           } else if (player.getY() < target) {
                              MachProbe.event("chunk_lift_skip", "unsafe surface=" + estimate + " target=" + target + " attempts=" + rescueAttempts);
                           } else {
                              MachProbe.event(
                                 "chunk_settle", "y=" + String.format("%.1f", player.getY()) + " surface=" + estimate + " attempts=" + rescueAttempts
                              );
                           }

                           settledY = player.getY();
                           settleGrace = 40;
                           rescuePending = false;
                           forceLanding = false;
                           if (lifted) {
                              ElytraPhysics.endFlight(player, "landing rescue");
                           } else {
                              MachProbe.event(
                                 "rescue_no_land",
                                 "y="
                                    + String.format("%.1f", player.getY())
                                    + " surface="
                                    + String.format("%.1f", estimate)
                                    + " target="
                                    + String.format("%.1f", target)
                                    + " safe="
                                    + safeTarget
                              );
                           }

                           inhibitPackets = false;
                        }
                     }
                  }
               }
            }
         }
      } else {
         rescuePending = false;
      }
   }

   private static void persistFlightRenderDistance(int value) {
      try {
         Files.writeString(RENDER_DISTANCE_FILE, Integer.toString(value));
      } catch (Exception var2) {
         LOG.warn("[projectmach] could not write the render distance backup", var2);
      }
   }

   private static void clearFlightRenderDistanceBackup() {
      try {
         Files.deleteIfExists(RENDER_DISTANCE_FILE);
      } catch (Exception var1) {
         LOG.warn("[projectmach] could not delete the render distance backup", var1);
      }
   }

   private static void syncRenderDistanceBackup(Minecraft mc) {
      if (FxConfig.SPEC.isLoaded() && mc.options != null) {
         int flightRd = (Integer)FxConfig.FLIGHT_RENDER_DISTANCE.get();
         int current = playerRenderDistance > 0 ? playerRenderDistance : (Integer)mc.options.renderDistance().get();
         if (current > flightRd) {
            try {
               if (Files.exists(RENDER_DISTANCE_FILE) && Integer.parseInt(Files.readString(RENDER_DISTANCE_FILE).trim()) == current) {
                  return;
               }

               Files.writeString(RENDER_DISTANCE_FILE, Integer.toString(current));
            } catch (Exception var4) {
               LOG.warn("[projectmach] could not write the render distance backup", var4);
            }
         }
      }
   }

   @SubscribeEvent
   public void onLevelUnload(Unload event) {
      if (event.getLevel().isClientSide()) {
         Minecraft mc = Minecraft.getInstance();
         if (savedRenderDistance >= 0 && mc.options != null) {
            int restored = savedRenderDistance;
            setClientRenderDistance(mc, restored, "collect (unload)");
            MachProbe.event("render_distance", "restored to " + restored + " (unload)");
            savedRenderDistance = -1;
            persistFlightRenderDistance(restored);
         }

         DhTuning.restoreAll();
      }
   }

   private static void enforceFlightRenderDistance(Minecraft mc) {
      if (FxConfig.SPEC.isLoaded() && mc.options != null) {
         if (!testShrinkClientRd()) {
            if (savedRenderDistance >= 0) {
               int restored = savedRenderDistance;
               setClientRenderDistance(mc, restored, "bisect restore");
               savedRenderDistance = -1;
               persistFlightRenderDistance(restored);
            }
         } else {
            if (!inhibitPackets && savedRenderDistance < 0) {
               syncRenderDistanceBackup(mc);
            }

            if (!distantHorizonsLoaded()) {
               if (savedRenderDistance >= 0) {
                  int restored = savedRenderDistance;
                  setClientRenderDistance(mc, restored, "restore (no DH)");
                  savedRenderDistance = -1;
                  persistFlightRenderDistance(restored);
               }
            } else {
               int flightRd = (Integer)FxConfig.FLIGHT_RENDER_DISTANCE.get();
               if (inhibitPackets) {
                  if (savedRenderDistance < 0) {
                     int playerRd = playerRenderDistance > 0 ? playerRenderDistance : (Integer)mc.options.renderDistance().get();
                     if (playerRd <= flightRd) {
                        return;
                     }

                     savedRenderDistance = playerRd;
                     playerRenderDistance = playerRd;
                     persistFlightRenderDistance(playerRd);
                  }

                  if (!canShrinkClientFlightView()) {
                     return;
                  }

                  if ((Integer)mc.options.renderDistance().get() != flightRd) {
                     setClientRenderDistance(mc, flightRd, "shrink for flight");
                     MachProbe.event("render_distance", "shrunk to " + flightRd + " (was " + savedRenderDistance + ")");
                  }
               } else if (savedRenderDistance >= 0) {
                  if (ServerBridge.current(mc).syncPending()) {
                     return;
                  }

                  int playerValue = savedRenderDistance;
                  playerRenderDistance = playerValue;
                  int target = playerValue;
                  if (distantHorizonsLoaded()) {
                     target = Math.min(playerValue, Math.max(2, groundViewDistance()));
                  }

                  setClientRenderDistance(mc, target, "restore after flight");
                  savedRenderDistance = -1;
                  MachProbe.event("render_distance", "restored to " + target + " (player " + playerValue + ")");
                  persistFlightRenderDistance(playerValue);
               }
            }
         }
      }
   }

   private static void enforceGroundRenderDistance(Minecraft mc) {
      if (distantHorizonsLoaded() && mc.options != null && savedRenderDistance < 0 && !inhibitPackets) {
         if (playerRenderDistance < 0) {
            int player = (Integer)mc.options.renderDistance().get();
            int ground = Math.max(2, groundViewDistance());
            if (player > ground) {
               playerRenderDistance = player;
               if (player > ground) {
                  setClientRenderDistance(mc, ground, "ground clamp");
                  MachProbe.event("render_distance", "clamped to " + ground + " (player " + player + ")");
               }

               persistFlightRenderDistance(player);
            }
         }
      }
   }

   private static boolean distantHorizonsLoaded() {
      return ModList.get().isLoaded("distanthorizons");
   }

   private static void recoverFlightRenderDistance(Minecraft mc) {
      if (!renderDistanceRecovered && mc.options != null) {
         renderDistanceRecovered = true;

         try {
            if (!Files.exists(RENDER_DISTANCE_FILE)) {
               return;
            }

            int value = Integer.parseInt(Files.readString(RENDER_DISTANCE_FILE).trim());
            int flightRd = FxConfig.SPEC.isLoaded() ? (Integer)FxConfig.FLIGHT_RENDER_DISTANCE.get() : 2;
            if (value <= flightRd) {
               Files.deleteIfExists(RENDER_DISTANCE_FILE);
               return;
            }

            if ((Integer)mc.options.renderDistance().get() <= flightRd) {
               setClientRenderDistance(mc, value, "recover after unclean exit");
               MachProbe.event("render_distance", "recovered to " + value + " after an unclean exit");
            }
         } catch (Exception var3) {
            LOG.warn("[projectmach] could not recover the render distance backup", var3);
         }
      }
   }

   @SubscribeEvent
   public void onLoggingOut(LoggingOut event) {
      Minecraft mc = Minecraft.getInstance();
      if (savedRenderDistance >= 0 && mc.options != null) {
         int restored = savedRenderDistance;
         setClientRenderDistance(mc, restored, "collect (logout)");
         MachProbe.event("render_distance", "restored to " + restored + " (logout)");
         savedRenderDistance = -1;
         persistFlightRenderDistance(restored);
      }

      DhTuning.restoreAll();
   }

   public static boolean isPositionStale() {
      return inhibitPackets;
   }

   private static void resetState() {
      skipWanted = false;
      speedGateClosed = false;
      serverSkipHold = 0;
      serverSlowTicks = 0;
      clientSlowTicks = 0;
      landingPushCooldown = 0;
      if (savedRenderDistance >= 0) {
         int restored = savedRenderDistance;
         Minecraft mc = Minecraft.getInstance();
         if (mc.options != null) {
            setClientRenderDistance(mc, restored, "reset state");
         }

         savedRenderDistance = -1;
         persistFlightRenderDistance(restored);
      }

      if (playerRenderDistance > 0) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.options != null && (Integer)mc.options.renderDistance().get() != playerRenderDistance) {
            setClientRenderDistance(mc, playerRenderDistance, "ground clamp released");
            MachProbe.event("render_distance", "restored to " + playerRenderDistance + " (unit removed)");
         }

         persistFlightRenderDistance(playerRenderDistance);
         playerRenderDistance = -1;
      }

      DhTuning.restoreOverdraw();
      DhTuning.restoreDitherFade();
      appliedViewDistance = -1;
      catchUpCooldown = 0;
      hoverCatchUpRequested = false;
      surfaceTpPending = false;
      hoverLoadPending = false;
      solidStuckTicks = 0;
      surfaceTpStartTick = 0;
      surfaceTpLastRetick = 0;
      surfaceTpCancelCooldown = 0;
      surfaceTpAcked = false;
      preloadMarkValid = false;
      intentDescentTicks = 0;
      intentPullUpTicks = 0;
      intentCommitted = false;
      intentLastVy = 0.0;
      preloadActive = false;
      PRELOAD_TICKETED.clear();
      skipOnTicks = 0;
      skipOffTicks = 0;
      skipThisTick = false;
      wasSkipping = false;
      rescuePending = false;
      rescueCooldown = 0;
      rescueAttempts = 0;
      voidHold = false;
      voidStuckTicks = 0;
      voidEscapeTicks = 0;
      roofFloorGrace = 0;
      settledY = Double.NaN;
      settleGrace = 0;
      inhibitPackets = false;
      burrowTicks = 0;
      forceLanding = false;
      reengageCooldown = 0;
      landingRetryCooldown = 0;
      landingSyncDelay = 0;
      landingHoldActive = false;
      landingHoldTicks = 0;
      postLandingCountdown = 0;
      landingAnchorStarted = false;
      landingAnchorTicks = 0;
      groundViewResyncTicks = 0;
      shrinkSettleTicks = 0;
      terrainLoadGrace = 0;
      fallbackLoad = false;
      resetPreload();
      resetPrediction();
      landingSurfaceChunkX = Integer.MIN_VALUE;
      landingSurfaceChunkZ = Integer.MIN_VALUE;
   }

   private static void releaseFlight(LocalPlayer player, ServerBridge bridge) {
      bridge.setBodyProtected(player, false);
      if ((speedGateClosed || inhibitPackets) && !surfaceTpPending && player.isAlive() && !player.isSpectator() && bridge.canReanchor()) {
         bridge.syncPlayer(player);
      }
      speedGateClosed = false;
      inhibitPackets = false;
   }

   public static boolean shouldSuppressMovement() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.player != null) {
         ServerBridge bridge = ServerBridge.current(mc);
         LocalPlayer player = mc.player;
         if (!player.isAlive() || player.isSpectator() || !ElytraPhysics.wearingUnit(player)) {
            releaseFlight(player, bridge);
            return false;
         }
         boolean suppress;
         if (!bridge.canReanchor()) {
            suppress = false;
         } else if (inhibitPackets) {
            suppress = true;
         } else if (bridge.syncPending()) {
            suppress = true;
         } else {
            boolean fast = false;
            if (player != null && player.isFallFlying()) {
               Vec3 motion = player.getDeltaMovement();
               fast = motion.length() > 8.0;
            }

            if (fast) {
               speedGateClosed = true;
               suppress = true;
            } else {
               if (speedGateClosed) {
                  speedGateClosed = false;
                  if (player != null) {
                     bridge.syncPlayer(player);
                  }
               }

               suppress = false;
            }
         }

         bridge.setBodyProtected(player, suppress && player.isFallFlying() && !ElytraPhysics.isHoverActive() && !surfaceTpPending);
         return suppress;
      } else {
         return false;
      }
   }

   public static void onHoverEntered(LocalPlayer player) {
      hoverCatchUpRequested = true;
      if (player != null) {
         ServerBridge bridge = ServerBridge.current(Minecraft.getInstance());
         if (bridge != null) {
            bridge.setBodyProtected(player, false);
         }
      }
   }

   public static boolean isSkipping() {
      return skipWanted || skipThisTick || rescuePending;
   }

   public static boolean isSurfaceTpPending() {
      return surfaceTpPending;
   }

   public static boolean isFallbackLoading() {
      return fallbackLoad && (landingHoldActive || terrainLoadGrace > 0 || postLandingPushTicks > 0) || inhibitPackets;
   }

   public static boolean isRescuePending() {
      return rescuePending;
   }

   public static double threshold() {
      return threshold;
   }
}
