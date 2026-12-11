package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants.Type;
import dev.local.elytraflightfx.FxConfig;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MachProbe {
   private static String toastText = "";
   private static long toastUntilMillis;
   public static final KeyMapping MARK_KEY = new KeyMapping("key.projectmach.probe", Type.KEYSYM, 297, "key.categories.projectmach");
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
   private static final int RING_SIZE = 400;
   private static final int MAX_CONTEXT_ROWS = 150;
   private static final int FLUSH_EVERY = 20;
   private static final long MAX_FILE_BYTES = 33554432L;
   private static final long MARK_COOLDOWN_TICKS = 100L;
   private static final String[] ring = new String[400];
   private static final long[] ringGt = new long[400];
   private static int ringHead;
   private static int ringFill;
   private static BufferedWriter writer;
   private static Path file;
   private static long startMs;
   private static long bytes;
   private static int writes;
   private static int rotation;
   private static boolean failed;
   private static boolean hookInstalled;
   private static int lastSampleTick = Integer.MIN_VALUE;
   private static final Map<String, Long> lastAutoMark = new HashMap<>();
   private static int stallTicks;
   private static int wallTicks;
   private static int divergenceTicks;
   private static int missingSlowTicks;
   private static int stopTicks;
   private static boolean positionSeeded;
   private static double lastX;
   private static double lastY;
   private static double lastZ;
   private static long lastRowWallMs;
   private static long lastGapMs;
   private static long lastStallReportMs;
   private static float lastHealth = -1.0F;
   private static boolean lastDead;
   private static String lastDimension = "";

   public static void toast(String text) {
      toastText = text;
      toastUntilMillis = System.currentTimeMillis() + 2000L;
   }

   public static String currentToast() {
      return System.currentTimeMillis() < toastUntilMillis ? toastText : "";
   }

   public static void registerKey(RegisterKeyMappingsEvent event) {
      event.register(MARK_KEY);
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null && mc.level != null) {
            if (!mc.isPaused()) {
               if (FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.ENABLE_PROBE.get()) {
                  ensureOpen(mc);
                  if (writer != null) {
                     if (ClientKeys.pressed(MARK_KEY)) {
                        mark("manual", player, mc);
                     }

                     detectEvents(player, mc);
                     autoMarks(player, mc);
                     int interval = Math.max(1, (Integer)FxConfig.PROBE_INTERVAL_TICKS.get());
                     boolean interesting = ElytraPhysics.wearingUnit(player) || player.isFallFlying() || DabrBoost.isActive();
                     int effective = interesting ? interval : Math.max(20, interval);
                     if (lastSampleTick == Integer.MIN_VALUE || player.tickCount - lastSampleTick >= effective || player.tickCount < lastSampleTick) {
                        lastSampleTick = player.tickCount;
                        sample(player, mc);
                     }
                  }
               } else {
                  flushQuietly();
               }
            }
         }
      }
   }

   public static void event(String name, String detail) {
      Minecraft mc = Minecraft.getInstance();
      if (writer != null && !failed && mc.level != null) {
         StringBuilder b = new StringBuilder(200);
         b.append("{\"type\":\"e\",\"ms\":").append(System.currentTimeMillis() - startMs);
         b.append(",\"gt\":").append(mc.level.getGameTime());
         b.append(",\"dim\":").append(q(mc.level.dimension().location().toString()));
         b.append(",\"name\":").append(q(name));
         if (detail != null && !detail.isEmpty()) {
            b.append(",\"detail\":").append(q(detail));
         }

         b.append('}');
         write(b.toString());
      }
   }

   private static void detectEvents(LocalPlayer player, Minecraft mc) {
      String dim = player.level().dimension().location().toString();
      if (!dim.equals(lastDimension)) {
         if (!lastDimension.isEmpty()) {
            event("dimension", dim);
         }

         lastDimension = dim;
      }

      boolean dead = player.isDeadOrDying();
      if (dead && !lastDead) {
         event("death", "hp=" + f(player.getHealth()));
      }

      lastDead = dead;
   }

   private static void autoMarks(LocalPlayer player, Minecraft mc) {
      double speed = player.getDeltaMovement().length();
      long gt = mc.level.getGameTime();
      boolean flying = player.isFallFlying() && ElytraPhysics.wearingUnit(player);
      if (!flying || !(speed > 3.0) || !player.horizontalCollision && !player.verticalCollision) {
         stallTicks = 0;
      } else {
         stallTicks++;
      }

      if (stallTicks >= 5) {
         autoMark("collision_stall", gt, player, mc, "speed=" + f(speed));
         stallTicks = 0;
      }

      if (player.isInWall()) {
         wallTicks++;
      } else {
         wallTicks = 0;
      }

      if (wallTicks >= 10) {
         autoMark("in_wall", gt, player, mc, "y=" + f(player.getY()));
         wallTicks = 0;
      }

      if (flying && ElytraPhysics.probeIntendedMove > 4.0 && ElytraPhysics.probeActualMove < ElytraPhysics.probeIntendedMove * 0.25) {
         stopTicks++;
      } else {
         stopTicks = 0;
      }

      if (stopTicks >= 3) {
         autoMark("collision_stop", gt, player, mc, "intended=" + f(ElytraPhysics.probeIntendedMove) + " actual=" + f(ElytraPhysics.probeActualMove));
         stopTicks = 0;
      }

      MinecraftServer server = mc.getSingleplayerServer();
      ServerPlayer serverPlayer = findServerPlayer(server, player);
      if (serverPlayer != null && serverPlayer.position().distanceTo(player.position()) > 8.0) {
         divergenceTicks++;
      } else {
         divergenceTicks = 0;
      }

      if (divergenceTicks >= 10) {
         autoMark("server_divergence", gt, player, mc, "div=" + f(serverPlayer == null ? -1.0 : serverPlayer.position().distanceTo(player.position())));
         divergenceTicks = 0;
      }

      BlockPos feet = player.blockPosition();
      if (player.isFallFlying() && speed < 5.0 && !mc.level.hasChunkAt(feet)) {
         missingSlowTicks++;
      } else {
         missingSlowTicks = 0;
      }

      if (missingSlowTicks >= 10) {
         autoMark("missing_chunk_slow", gt, player, mc, "speed=" + f(speed));
         missingSlowTicks = 0;
      }

      if (positionSeeded) {
         double dx = player.getX() - lastX;
         double dy = player.getY() - lastY;
         double dz = player.getZ() - lastZ;
         double posDelta = Math.sqrt(dx * dx + dy * dy + dz * dz);
         if (posDelta > ElytraPhysics.probeIntendedMove + 3.0) {
            autoMark("position_jump", gt, player, mc, "posDelta=" + f(posDelta) + " intended=" + f(ElytraPhysics.probeIntendedMove));
         }
      }

      lastX = player.getX();
      lastY = player.getY();
      lastZ = player.getZ();
      positionSeeded = true;
      if (lastHealth >= 0.0F && player.getHealth() < lastHealth - 0.5F) {
         autoMark("damage", gt, player, mc, "hp=" + f(player.getHealth()));
      }

      lastHealth = player.getHealth();
   }

   private static void autoMark(String reason, long gt, LocalPlayer player, Minecraft mc, String detail) {
      Long last = lastAutoMark.get(reason);
      if (last == null || gt - last >= 100L) {
         lastAutoMark.put(reason, gt);
         event("auto_mark", reason + (detail != null && !detail.isEmpty() ? " " + detail : ""));
         mark("auto:" + reason, player, mc);
      }
   }

   private static ServerPlayer findServerPlayer(MinecraftServer server, LocalPlayer player) {
      if (server == null) {
         return null;
      } else {
         for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
            if (candidate.getUUID().equals(player.getUUID())) {
               return candidate;
            }
         }

         return null;
      }
   }

   private static void sample(LocalPlayer player, Minecraft mc) {
      String line = "{\"type\":\"s\"," + body(player, mc) + "}";
      write(line);
      long now = System.currentTimeMillis();
      if (lastGapMs > 400L && now - lastStallReportMs > 2000L) {
         lastStallReportMs = now;
         event(
            "stall",
            "gap="
               + lastGapMs
               + " y="
               + f(player.getY())
               + " fps="
               + mc.getFps()
               + " inh="
               + ChunkSkip.shouldSuppressMovement()
               + " hold="
               + ChunkSkip.isLandingHoldActive()
         );
      }

      ring[ringHead] = line;
      ringGt[ringHead] = mc.level.getGameTime();
      ringHead = (ringHead + 1) % 400;
      if (ringFill < 400) {
         ringFill++;
      }
   }

   private static void mark(String reason, LocalPlayer player, Minecraft mc) {
      long gt = mc.level.getGameTime();
      StringBuilder b = new StringBuilder(8192);
      b.append("{\"type\":\"mark\",\"reason\":").append(q(reason)).append(',');
      b.append(body(player, mc));
      int contextTicks = FxConfig.SPEC.isLoaded() ? (Integer)FxConfig.PROBE_CONTEXT_TICKS.get() : 100;
      List<String> rows = new ArrayList<>();

      for (int i = 0; i < ringFill; i++) {
         int idx = (ringHead - ringFill + i + 800) % 400;
         if (ring[idx] != null && ringGt[idx] >= gt - contextTicks) {
            rows.add(ring[idx]);
         }
      }

      if (rows.size() > 150) {
         rows = rows.subList(rows.size() - 150, rows.size());
      }

      b.append(",\"context\":[");

      for (int ix = 0; ix < rows.size(); ix++) {
         if (ix > 0) {
            b.append(',');
         }

         b.append(rows.get(ix));
      }

      b.append("]}");
      write(b.toString());
   }

   private static boolean clientChunkUsable(Minecraft mc, BlockPos pos) {
      if (mc.level == null) {
         return false;
      } else {
         LevelChunk chunk = mc.level.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false);
         return chunk != null && chunk.getHighestFilledSectionIndex() >= 0;
      }
   }

   private static long heapMb() {
      Runtime runtime = Runtime.getRuntime();
      return (runtime.totalMemory() - runtime.freeMemory()) / 1048576L;
   }

   private static String body(LocalPlayer player, Minecraft mc) {
      long nowWall = System.currentTimeMillis();
      lastGapMs = lastRowWallMs == 0L ? 0L : Math.max(0L, nowWall - lastRowWallMs);
      lastRowWallMs = nowWall;
      MinecraftServer server = mc.getSingleplayerServer();
      ServerLevel serverLevel = null;
      ServerPlayer serverPlayer = null;
      if (server != null) {
         serverLevel = server.getLevel(player.level().dimension());
         serverPlayer = findServerPlayer(server, player);
      }

      BlockPos feet = player.blockPosition();
      BlockPos eye = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
      BlockState feetState = player.level().getBlockState(feet);
      BlockState eyeState = player.level().getBlockState(eye);
      int surface = -1;
      ChunkAccess probeChunk = mc.level.getChunkSource().getChunk(feet.getX() >> 4, feet.getZ() >> 4, ChunkStatus.FULL, false);
      if (probeChunk != null) {
         surface = probeChunk.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, feet.getX() & 15, feet.getZ() & 15);
      }

      double speed = player.getDeltaMovement().length();
      StringBuilder b = new StringBuilder(640);
      b.append("\"ms\":").append(System.currentTimeMillis() - startMs);
      b.append(",\"gt\":").append(mc.level.getGameTime());
      b.append(",\"tick\":").append(player.tickCount);
      b.append(",\"dim\":").append(q(player.level().dimension().location().toString()));
      b.append(",\"stage\":").append(DabrBoost.getStage());
      b.append(",\"ceiling\":").append(f(DabrBoost.getStageCeiling(Math.max(1, DabrBoost.getStage()))));
      b.append(",\"unit\":").append(ElytraPhysics.wearingUnit(player));
      b.append(",\"creative\":").append(player.isCreative());
      b.append(",\"flyAbility\":").append(player.getAbilities().flying);
      b.append(",\"flying\":").append(player.isFallFlying());
      b.append(",\"hover\":").append(ElytraPhysics.isHovering(player));
      b.append(",\"speed\":").append(f(speed));
      b.append(",\"mach\":").append(f(speed / 17.15));
      double horizontalSpeed = Math.sqrt(player.getDeltaMovement().x * player.getDeltaMovement().x + player.getDeltaMovement().z * player.getDeltaMovement().z);
      b.append(",\"hspeed\":").append(f(horizontalSpeed));
      b.append(",\"x\":").append(f(player.getX()));
      b.append(",\"y\":").append(f(player.getY()));
      b.append(",\"z\":").append(f(player.getZ()));
      b.append(",\"yr\":").append(f(player.getYRot()));
      b.append(",\"xr\":").append(f(player.getXRot()));
      b.append(",\"cMode\":").append(FlightFeel.probeMode());
      b.append(",\"cRoll\":").append(f(FlightFeel.probeRoll()));
      b.append(",\"cRollT\":").append(f(FlightFeel.probeRollTarget()));
      b.append(",\"cDYaw\":").append(f(FlightFeel.probeLastYawStep));
      b.append(",\"cDPitch\":").append(f(FlightFeel.probeLastPitchStep));
      b.append(",\"cDRoll\":").append(f(FlightFeel.probeLastRollStep));
      Vec3 motion = player.getDeltaMovement();
      double motionLen = motion.length();
      double hdgYaw = motionLen > 1.0E-4 ? Math.toDegrees(Math.atan2(-motion.x, motion.z)) : 0.0;
      double hdgPitch = motionLen > 1.0E-4 ? -Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, motion.y / motionLen)))) : 0.0;
      b.append(",\"cVel\":").append(f(motionLen));
      b.append(",\"cHdgYaw\":").append(f(hdgYaw));
      b.append(",\"cHdgPitch\":").append(f(hdgPitch));
      Vec3 lookVec = player.getLookAngle();
      b.append(",\"cLookX\":").append(f(lookVec.x));
      b.append(",\"cLookY\":").append(f(lookVec.y));
      b.append(",\"cLookZ\":").append(f(lookVec.z));
      b.append(",\"rYaw\":").append(f(RealisticFlight.probeYaw()));
      b.append(",\"rPitch\":").append(f(RealisticFlight.probePitch()));
      b.append(",\"rRoll\":").append(f(RealisticFlight.probeRoll()));
      b.append(",\"rOx\":").append(f(RealisticFlight.probeOmega(0)));
      b.append(",\"rOy\":").append(f(RealisticFlight.probeOmega(1)));
      b.append(",\"rOz\":").append(f(RealisticFlight.probeOmega(2)));
      b.append(",\"rTrv\":").append(RealisticFlight.probeTravelRan());
      b.append(",\"rYin\":").append(f(RealisticFlight.probeYawInput()));
      b.append(",\"rCalls\":").append(RealisticFlight.probeTravelCalls());
      b.append(",\"rAct\":").append(RealisticFlight.probeActiveFlag());
      b.append(",\"rFly\":").append(RealisticFlight.probeFlyingFlag());
      b.append(",\"rWear\":").append(RealisticFlight.probeWearingFlag(player));
      b.append(",\"hp\":").append(f(player.getHealth()));
      b.append(",\"air\":").append(player.getAirSupply());
      b.append(",\"inWater\":").append(player.isInWater());
      b.append(",\"onGround\":").append(player.onGround());
      b.append(",\"fallDist\":").append(f(player.fallDistance));
      b.append(",\"hColl\":").append(player.horizontalCollision);
      b.append(",\"vColl\":").append(player.verticalCollision);
      b.append(",\"inWall\":").append(player.isInWall());
      b.append(",\"feetSolid\":").append(feetState.blocksMotion());
      b.append(",\"eyeSolid\":").append(eyeState.blocksMotion());
      b.append(",\"cChunk\":").append(mc.level.hasChunkAt(feet));
      b.append(",\"sChunk\":").append(serverLevel != null && serverLevel.hasChunkAt(feet));
      b.append(",\"cChunkOk\":").append(clientChunkUsable(mc, feet));
      b.append(",\"sChunkOk\":").append(serverLevel != null && serverLevel.getChunkSource().hasChunk(feet.getX() >> 4, feet.getZ() >> 4));
      b.append(",\"disk\":").append(ServerBridge.current(mc).chunkExistsOnDisk(player, feet.getX() >> 4, feet.getZ() >> 4));
      b.append(",\"cChunks\":").append(mc.level.getChunkSource().getLoadedChunksCount());
      b.append(",\"surface\":").append(surface);
      b.append(",\"hold\":").append(ChunkSkip.isLandingHoldActive());
      b.append(",\"loadCd\":").append(ChunkSkip.getLandingCountdownSeconds());
      b.append(",\"gap\":").append(lastGapMs);
      b.append(",\"heapMb\":").append(heapMb());
      b.append(",\"noPhysBefore\":").append(ElytraPhysics.probeNoPhysicsBefore);
      b.append(",\"noPhysMove\":").append(ElytraPhysics.probeNoPhysicsAtMove);
      b.append(",\"noPhysEnd\":").append(player.noPhysics);
      b.append(",\"intended\":").append(f(ElytraPhysics.probeIntendedMove));
      b.append(",\"actual\":").append(f(ElytraPhysics.probeActualMove));
      b.append(",\"skipState\":").append(ChunkSkip.isSkipping());
      b.append(",\"inhibit\":").append(ChunkSkip.shouldSuppressMovement());
      b.append(",\"skipThresh\":").append(f(ChunkSkip.threshold()));
      b.append(",\"rescue\":").append(ChunkSkip.isRescuePending());
      ServerBridge bridge = ServerBridge.current(mc);
      b.append(",\"sratio\":").append(f(bridge.tickRatio()));
      b.append(",\"viewDist\":").append(bridge.trackingViewDistance());
      if (serverPlayer != null) {
         b.append(",\"sx\":").append(f(serverPlayer.getX()));
         b.append(",\"sy\":").append(f(serverPlayer.getY()));
         b.append(",\"sz\":").append(f(serverPlayer.getZ()));
         b.append(",\"spcx\":").append(serverPlayer.chunkPosition().x);
         b.append(",\"spcz\":").append(serverPlayer.chunkPosition().z);
         b.append(",\"sdiv\":").append(f(serverPlayer.position().distanceTo(player.position())));
         b.append(",\"sfly\":").append(serverPlayer.isFallFlying());
         b.append(",\"shp\":").append(f(serverPlayer.getHealth()));
      }

      if (server != null) {
         b.append(",\"mspt\":").append(f((server.getAverageTickTimeNanos() / 1_000_000.0F)));
         b.append(",\"sTick\":").append(server.getTickCount());
         if (serverLevel != null) {
            b.append(",\"sChunks\":").append(serverLevel.getChunkSource().getLoadedChunksCount());
            b.append(",\"sPending\":").append(serverLevel.getChunkSource().getPendingTasksCount());
         }
      }

      b.append(",\"cfps\":").append(mc.getFps());
      b.append(",\"keys\":").append(keyMask(mc));
      b.append(",\"intensity\":").append(f(ClientFxHandler.getIntensity()));
      b.append(",\"fov\":").append(f(ClientFxHandler.getFovMultiplier()));
      b.append(",\"shake\":").append(f(ClientFxHandler.getShakeAmplitude()));
      b.append(",\"punch\":").append(f(ClientFxHandler.getShakePunch()));
      b.append(",\"punch\":").append(f(ClientFxHandler.getShakePunch()));
      return b.toString();
   }

   private static int keyMask(Minecraft mc) {
      int mask = 0;
      if (mc.options.keyUp.isDown()) {
         mask |= 1;
      }

      if (mc.options.keyLeft.isDown()) {
         mask |= 2;
      }

      if (mc.options.keyDown.isDown()) {
         mask |= 4;
      }

      if (mc.options.keyRight.isDown()) {
         mask |= 8;
      }

      if (mc.options.keyJump.isDown()) {
         mask |= 16;
      }

      if (mc.options.keyShift.isDown()) {
         mask |= 32;
      }

      return mask;
   }

   private static synchronized void ensureOpen(Minecraft mc) {
      if (writer == null && !failed) {
         try {
            Path dir = mc.gameDirectory.toPath().resolve("logs").resolve("mach-probe");
            Files.createDirectories(dir);
            startMs = System.currentTimeMillis();
            file = dir.resolve("mach-" + LocalDateTime.now().format(STAMP) + "-" + ProcessHandle.current().pid() + ".jsonl");
            open();
            installHook();
            LOG.info("[projectmach] probe writing to {}", file);
         } catch (Throwable var2) {
            failed = true;
            LOG.warn("[projectmach] probe could not open its file: {}", var2.toString());
         }
      }
   }

   private static void open() throws IOException {
      writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
      writes = 0;
      bytes = 0L;
      writeHeader();
   }

   private static void writeHeader() {
      Minecraft mc = Minecraft.getInstance();
      MinecraftServer server = mc.getSingleplayerServer();
      String version = ModList.get().getModContainerById("projectmach").map(container -> container.getModInfo().getVersion().toString()).orElse("?");
      StringBuilder b = new StringBuilder(400);
      b.append("{\"type\":\"session\",\"wall\":").append(q(LocalDateTime.now().toString()));
      b.append(",\"file\":").append(q(file.getFileName().toString()));
      b.append(",\"mod\":").append(q(version));
      b.append(",\"java\":").append(q(System.getProperty("java.version", "?")));
      b.append(",\"renderDistance\":").append(mc.options.renderDistance().get());
      if (server != null) {
         b.append(",\"viewDistance\":").append(server.getPlayerList().getViewDistance());
      }

      b.append(",\"dh\":").append(ModList.get().isLoaded("distanthorizons"));
      b.append(",\"config\":{\"interval\":").append(FxConfig.PROBE_INTERVAL_TICKS.get());
      b.append(",\"contextTicks\":").append(FxConfig.PROBE_CONTEXT_TICKS.get());
      b.append(",\"chunkSkip\":").append(FxConfig.chunkSkipEnabled(Minecraft.getInstance().level));
      b.append(",\"chunkSkipSpeed\":").append(f(FxConfig.chunkSkipSpeed(Minecraft.getInstance().level)));
      b.append(",\"serverViewDistance\":").append(FxConfig.SERVER_VIEW_DISTANCE.get());
      b.append(",\"landingRitual\":").append(FxConfig.ENABLE_LANDING_RITUAL.get());
      b.append(",\"landingRitualSeconds\":").append(FxConfig.LANDING_RITUAL_SECONDS.get());
      b.append(",\"safeLanding\":").append(FxConfig.ENABLE_SAFE_LANDING.get());
      b.append("}}");
      write(b.toString());
      flushQuietly();
   }

   private static synchronized void write(String line) {
      if (writer != null && !failed) {
         try {
            writer.write(line);
            writer.newLine();
            bytes = bytes + line.length() + 1L;
            writes++;
            if (writes % 20 == 0) {
               writer.flush();
            }

            if (bytes > 33554432L) {
               rotate();
            }
         } catch (Throwable var2) {
            failed = true;
            LOG.warn("[projectmach] probe write failed: {}", var2.toString());
         }
      }
   }

   private static void rotate() {
      try {
         writer.flush();
         writer.close();
      } catch (Throwable var4) {
      }

      writer = null;
      rotation++;

      try {
         String name = file.getFileName().toString();
         int dot = name.lastIndexOf(46);
         String next = dot > 0 ? name.substring(0, dot) + "-" + rotation + name.substring(dot) : name + "-" + rotation;
         file = file.resolveSibling(next);
         open();
      } catch (Throwable var3) {
         failed = true;
         LOG.warn("[projectmach] probe rotation failed: {}", var3.toString());
      }
   }

   private static synchronized void flushQuietly() {
      if (writer != null) {
         try {
            writer.flush();
         } catch (Throwable var1) {
         }
      }
   }

   private static synchronized void close() {
      if (writer != null) {
         try {
            writer.flush();
            writer.close();
         } catch (Throwable var4) {
         } finally {
            writer = null;
         }
      }
   }

   private static void installHook() {
      if (!hookInstalled) {
         hookInstalled = true;

         try {
            Runtime.getRuntime().addShutdownHook(new Thread(MachProbe::close, "mach-probe-close"));
         } catch (Throwable var1) {
         }
      }
   }

   private static String q(String raw) {
      if (raw == null) {
         return "null";
      } else {
         StringBuilder b = new StringBuilder(raw.length() + 8);
         b.append('"');

         for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            switch (c) {
               case '\t':
                  b.append("\\t");
                  break;
               case '\n':
                  b.append("\\n");
                  break;
               case '\r':
                  b.append("\\r");
                  break;
               case '"':
                  b.append("\\\"");
                  break;
               case '\\':
                  b.append("\\\\");
                  break;
               default:
                  if (c < ' ') {
                     b.append(String.format(Locale.ROOT, "\\u%04x", Integer.valueOf(c)));
                  } else {
                     b.append(c);
                  }
            }
         }

         b.append('"');
         return b.toString();
      }
   }

   private static String f(double value) {
      return !Double.isFinite(value) ? "0" : String.format(Locale.ROOT, "%.3f", value);
   }
}
