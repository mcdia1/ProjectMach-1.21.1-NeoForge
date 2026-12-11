package dev.local.elytraflightfx.client;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.network.ContrailNetwork;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ContrailRenderer {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final Random ORB_RANDOM = new Random();
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("projectmach", "textures/effect/contrail_puff.png");
   private static final int MAX_POINTS = 8000;
   private static final double SAMPLE_SPACING = 2.0;
   private static final double MIN_SPEED = 1.2;
   private static final double TELEPORT_DIST = 512.0;
   private static final double MAX_INTERPOLATE_DIST = 64.0;
   private static final double MAX_INTERPOLATE_TICKS = 6.0;
   private static final double HEAD_FADE_BLOCKS = 30.0;
   private static final double TAIL_FADE_START = 0.5;
   private static final double MAX_TRAIL_BLOCKS = 15000.0;
   private static final double CORE_BASE = 2.0;
   private static final double FLUFF_BASE = 2.8;
   private static final double GROWTH = 0.16;
   private static final double GROW_POW = 0.62;
   private static final float CORE_ALPHA = 0.55F;
   private static final float FLUFF_ALPHA = 0.2F;
   private static final int PUFFS_NEAR = 4;
   private static final double MIN_HALF_PIXEL = 1.15;
   private static final int MAX_PUFFS = 6000;
   private static final float FAR_EXTENDED = 100000.0F;
   private static final float NEAR_EXTENDED = 0.05F;
   private static final double[] PX = new double[8000];
   private static final double[] PY = new double[8000];
   private static final double[] PZ = new double[8000];
   private static final double[] BIRTH = new double[8000];
   private static final double[] CUM = new double[8000];
   private static final int[] SEED = new int[8000];
   private static int head;
   private static int count;
   private static int seedCounter = 324508639;
   private static double cumulative;
   private static long tick;
   private static long lastProbeTick = -100L;
   private static int lastProbePoints;
   private static int lastProbeQuads;
   private static double lastProbeLength;
   private static double lastProbeDrawMs;
   private static int lastProbeOccluded;
   private static int lastProbeRemotePoints;
   private static int lastProbeDhQueries;
   private static int lastProbeDhOccluded;
   private static int dhQueryBudget;
   private static final int REMOTE_POINTS = 8000;
   private static final int MAX_REMOTE_TRAILS = 8;
   private static final Map<Integer, ContrailRenderer.RemoteTrail> REMOTE_TRAILS = new HashMap<>();
   private static final float[] NET_PENDING = new float[6144];
   private static final float[] NET_PENDING_BIRTH = new float[2048];
   private static final float[] NET_AGES = new float[2048];
   private static int netPendingCount;
   private static final double REMOTE_RENDER_DELAY_TICKS = 1.5;
   private static final long MODEL_DELAY_MS = 75L;
   private static final float REMOTE_POSE_BLEND_IN_SECONDS = 0.28F;
   private static final float REMOTE_POSE_BLEND_OUT_SECONDS = 0.36F;
   private static final long REMOTE_ATTITUDE_HOLD_MS = 400L;
   private static final double BODY_YAW_MIN_STEP = 0.05;
   private static final long BODY_YAW_MOVE_HOLD_MS = 250L;
   private static final float BODY_YAW_EASE_PER_TICK = 0.3F;
   private static final float BODY_YAW_MAX_LEAD = 50.0F;
   private static long lastDrivenFrameNanos;
   private static final long MAP_POSE_DELAY_MS = 160L;
   private static boolean netCapturing;
   private static double netLastX;
   private static double netLastY;
   private static double netLastZ;
   private static boolean netHasLast;
   private static final Set<Integer> headLoggedIds = new HashSet<>();
   private static long lastHeadSentMs;
   private static long syncLogLastMs;
   private static final long SYNC_PID = ProcessHandle.current().pid();
   private static volatile long lastClientTickMs = System.currentTimeMillis();
   private static volatile long lastHangDumpMs;
   private static final Map<Integer, ContrailRenderer.Driven> DRIVEN = new HashMap<>();
   private static int occlusionHold;
   private static int occlusionTick;
   private static double frameRightX;
   private static double frameRightY;
   private static double frameRightZ;
   private static double frameUpX;
   private static double frameUpY;
   private static double frameUpZ;
   private static final float[] PUFF_X = new float[6000];
   private static final float[] PUFF_Y = new float[6000];
   private static final float[] PUFF_Z = new float[6000];
   private static final float[] PUFF_HALF = new float[6000];
   private static final float[] PUFF_ROT = new float[6000];
   private static final float[] PUFF_ALPHA = new float[6000];
   private static final long[] PUFF_SORT = new long[6000];
   private static int puffCount;
   private static final float[] RAW = new float[252000];
   private static final int RAW_FLOATS_PER_VERTEX = 7;
   private static int rawVertexCount;
   private static final Matrix4f CAPTURE_VIEW = new Matrix4f();
   private static final Matrix4f CAPTURE_PROJECTION = new Matrix4f();
   private static final float[] VIEW_FLOATS = new float[16];
   private static final float[] PROJECTION_FLOATS = new float[16];
   private static float brightness = 1.0F;
   private static double depthAlpha = 1.0;
   private static double depthBeta;
   private static int frameWidth;
   private static int frameHeight;
   private static boolean frameOccludeTerrain;
   private static int program = -1;
   private static int vao = -1;
   private static int vbo = -1;
   private static int uTexture = -1;
   private static int uBrightness = -1;
   private static int uDebug = -1;
   private static int uDepth = -1;
   private static int uScreen = -1;
   private static int uUseDepth = -1;
   private static ByteBuffer readPixelBuffer;
   private static int depthFbo = -1;
   private static int depthTex = -1;
   private static int depthW = -1;
   private static int depthH = -1;
   private static boolean gpuDepthActive;
   private static int depthCheckCountdown;
   private static int allOneStreak;
   private static int diagnosticCountdown;
   private static boolean depthKnownGood;
   private static long depthSyncLogMs;
   private static int depthSourceFbo = -1;
   private static boolean depthSourceIris;
   private static FloatBuffer depthPixelBuffer;
   private static int textureId = -1;
   private static boolean rawBroken;
   private static int lastDrawnVertices;
   private static int lastGlError;
   private static boolean loggedFirstDraw;
   private static boolean irisLookedUp;
   private static Method irisShaderPackInUse;
   private static Object irisApiInstance;
   private static final String VERTEX_SOURCE = "#version 150\n\n// Clip space is baked on the CPU (double precision, and it removes any matrix uniform upload as a\n// failure point). The GPU only does the perspective divide.\nin vec4  aClip;\nin vec2  aUv;\nin float aAlpha;\n\nout vec2  vUv;\nout float vAlpha;\n\nvoid main() {\n    vUv = aUv;\n    vAlpha = aAlpha;\n    gl_Position = aClip;\n}\n";
   private static final String FRAGMENT_SOURCE = "#version 150\n\nuniform sampler2D uTex;\nuniform sampler2D uDepth;\nuniform vec2  uScreen;\nuniform float uBrightness;\nuniform int uDebug;\nuniform int uUseDepth;\n\nin vec2  vUv;\nin float vAlpha;\n\nout vec4 fragColor;\n\nvoid main() {\n    if (uDebug == 1) {\n        fragColor = vec4(1.0, 0.0, 1.0, 1.0);\n        return;\n    }\n    if (uUseDepth == 1) {\n        // Copy of the scene depth: real occlusion for trees, walls, caves, everything.\n        float scene = texture(uDepth, gl_FragCoord.xy / uScreen).r;\n        if (gl_FragCoord.z > scene + 0.00001) {\n            discard;\n        }\n    }\n    vec4 cloud = texture(uTex, vUv);\n    fragColor = vec4(cloud.rgb * uBrightness, cloud.a * vAlpha);\n}\n";
   private static final String[] FLIGHT_BANDS_AIR = new String[]{"near", "low", "mid"};
   private static final double[] FLIGHT_BAND_METERS_AIR = new double[]{300.0, 900.0, 2000.0};
   private static final String[] FLIGHT_BANDS_SUPER = new String[]{"near", "low", "mid", "far", "vfar"};
   private static final double[] FLIGHT_BAND_METERS_SUPER = new double[]{300.0, 900.0, 2500.0, 5500.0, 10000.0};
   private static final String[] FLIGHT_BANDS_OD = new String[]{"near", "low", "mid", "far", "vfar", "vfar2"};
   private static final double[] FLIGHT_BAND_METERS_OD = new double[]{300.0, 900.0, 2500.0, 5500.0, 10000.0, 20000.0};
   private static final double[] FLIGHT_CLASS_MACH = new double[]{0.3, 1.2, 2.2};
   private static final double[] FLIGHT_CLASS_GAIN = new double[]{1.0, 1.0, 1.0};
   private static final double FLIGHT_GAIN_CRUISE = 0.4;
   private static final double FLIGHT_GAIN_PUSH = 0.6;
   private static final double FLIGHT_GAIN_MAX = 1.0;
   private static final double FLIGHT_GAIN_OD = 1.0;
   public static final double THIRD_PERSON_MASTER_VOLUME = 0.5;
   private static final long REMOTE_ACTIVE_MS = 500L;
   private static final double OD_WIND_START_SECONDS = 4.0;
   private static final double FLIGHT_AIR_RANGE = 150.0;
   private static final double FLIGHT_SUPER_RANGE = 10000.0;
   private static final double FLIGHT_OD_RANGE = 20000.0;
   private static final double FLIGHT_MAX_RANGE = 50000.0;
   private static boolean trackedPoseLogged;
   private static boolean renderingDrivenInternally;
   private static ContrailRenderer.Driven poseProbeDriven;
   private static boolean poseProbeHooked;
   static long lastRemoteFxLogMs;
   private static long lastRemotePoseLogMs;
   private static final double[] OCCLUSION_DISTANCES = new double[]{
      1.0,
      2.0,
      3.0,
      4.0,
      5.0,
      6.0,
      7.0,
      8.0,
      9.0,
      10.0,
      12.0,
      14.0,
      16.0,
      18.0,
      20.0,
      24.0,
      28.0,
      32.0,
      40.0,
      48.0,
      56.0,
      64.0,
      72.0,
      80.0,
      88.0,
      96.0,
      112.0,
      128.0,
      144.0,
      160.0,
      176.0,
      192.0,
      208.0,
      224.0,
      256.0,
      288.0,
      320.0,
      352.0,
      384.0,
      416.0,
      448.0,
      480.0,
      512.0,
      576.0,
      640.0,
      704.0,
      768.0,
      896.0,
      1024.0,
      1280.0,
      1536.0,
      1792.0,
      2048.0,
      2560.0,
      3072.0,
      3584.0,
      4096.0,
      5120.0,
      6144.0
   };
   private static final MutableBlockPos OCCLUSION_POS = new MutableBlockPos();
   private static final double[] SCRATCH_A = new double[4];
   private static final double[] SCRATCH_B = new double[4];
   private static long effectDepthCacheUntilNanos;
   private static long effectDepthLogMs;
   private static int fxDepthFbo = -1;
   private static int fxDepthTex = -1;
   private static int fxDepthW;
   private static int fxDepthH;
   private static int fxScreenW;
   private static int fxScreenH;
   private static boolean fxDepthValid;
   private static boolean fxDepthKnownGood;
   private static int fxDepthCountdown;
   private static long fxDepthLogMs;

   private static void syncLog(String message) {
      try {
         String side = Minecraft.getInstance().getSingleplayerServer() != null ? "HOST" : "GUEST";
         String line = "[" + System.currentTimeMillis() + "] pid=" + SYNC_PID + " " + side + " " + message + System.lineSeparator();
         Files.writeString(Paths.get("logs", "projectmach-sync.log"), line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
      } catch (Throwable var3) {
      }
   }

   public static void logSync(String message) {
      syncLog(message);
   }

   private static void writeHangDump(long stalledMs) {
      try {
         StringBuilder out = new StringBuilder(65536);
         out.append("=== projectmach hang dump ").append(LocalDateTime.now()).append(" stalled_ms=").append(stalledMs).append(" ===\n");
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            out.append("player=")
               .append(mc.player.getX())
               .append(',')
               .append(mc.player.getY())
               .append(',')
               .append(mc.player.getZ())
               .append(" level=")
               .append(mc.level == null ? "null" : "ok")
               .append(" screen=")
               .append(mc.screen == null ? "none" : mc.screen.getClass().getName())
               .append('\n');
         }

         for (Entry<Thread, StackTraceElement[]> entry : Thread.getAllStackTraces().entrySet()) {
            Thread thread = entry.getKey();
            out.append('\n')
               .append('"')
               .append(thread.getName())
               .append("\" id=")
               .append(thread.getId())
               .append(" state=")
               .append(thread.getState())
               .append('\n');

            for (StackTraceElement frame : entry.getValue()) {
               out.append("    at ").append(frame).append('\n');
            }
         }

         Files.writeString(
            Paths.get("logs", "projectmach-hang.txt"), out.toString(), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND
         );
      } catch (Throwable var11) {
      }
   }

   public static void reset() {
      head = 0;
      count = 0;
      cumulative = 0.0;
      lastProbePoints = 0;
      lastProbeQuads = 0;
      lastProbeLength = 0.0;
      lastProbeDrawMs = 0.0;
      lastProbeOccluded = 0;
      lastProbeRemotePoints = 0;
      lastProbeDhQueries = 0;
      lastProbeDhOccluded = 0;
      rawVertexCount = 0;
      REMOTE_TRAILS.clear();
      DRIVEN.clear();
      RemoteHeadSync.clear();
      ChargeOrbRenderer.resetRemoteAll();
      RemoteFlightLoop.stopAll();
      headLoggedIds.clear();
      netPendingCount = 0;
      netHasLast = false;
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         tick++;
         lastClientTickMs = System.currentTimeMillis();
         Minecraft mc = Minecraft.getInstance();
         if (mc.player == null) {
            reset();
         } else {
            sendHeadIfDue(mc);
            if (tick % 2L == 0L) {
               flushNetwork();
            }

            if (tick % 200L == 0L && mc.getConnection() != null && mc.level != null) {
               syncLog(
                  "state online="
                     + mc.getConnection().getOnlinePlayers().size()
                     + " levelPlayers="
                     + mc.level.players().size()
                     + " unit="
                     + (ElytraPhysics.wearingUnit(mc.player) ? 1 : 0)
                     + " fall="
                     + (mc.player.isFallFlying() ? 1 : 0)
                     + " y="
                     + String.format("%.0f", mc.player.getY())
                     + " driven="
                     + DRIVEN.size()
               );
            }

            tickRemoteChargeOrbs();
            tickRemotePoseStates();
            tickRemoteFlightSounds();
            pruneDriven();
         }
      }
   }

   private static void tickRemoteFlightSounds() {
      if (DRIVEN.isEmpty()) {
         RemoteFlightLoop.stopAll();
      } else {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            double globalVolume = cfgVolume(FxConfig.REMOTE_FLIGHT_VOLUME) * cfgVolume(FxConfig.REMOTE_MASTER_VOLUME) * 0.5;
            double airVolume = cfgVolume(FxConfig.REMOTE_AIR_VOLUME);
            double superVolume = cfgVolume(FxConfig.REMOTE_SUPER_VOLUME);
            double odVolume = cfgVolume(FxConfig.REMOTE_OD_VOLUME);
            long nowMs = System.currentTimeMillis();
            Set<Integer> live = new HashSet<>();
            StringBuilder probe = new StringBuilder();

            for (ContrailRenderer.Driven driven : DRIVEN.values()) {
               live.add(driven.id);
               double[] pose = driven.renderPose(nowMs);
               double distance = -1.0;
               double mach = 0.0;
               boolean overdrive = false;
               Map<String, Float> targets = new HashMap<>();
               double doppler = 1.0;
               boolean fallFlying = (driven.flags & 2) != 0;
               boolean hovering = (driven.flags & 4) != 0;
               if (RemoteHeadSync.isFresh(driven.id) && mc.player != null && nowMs - driven.lastMs <= 500L && fallFlying) {
                  double dx = pose[0] - mc.player.getX();
                  double dy = pose[1] - mc.player.getY();
                  double dz = pose[2] - mc.player.getZ();
                  distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                  double speed = Math.sqrt(driven.fxVelX * driven.fxVelX + driven.fxVelY * driven.fxVelY + driven.fxVelZ * driven.fxVelZ);
                  mach = speed / 343.0;
                  overdrive = (driven.fxFlags & 4) != 0;
                  double closing = distance > 0.001 ? -(driven.fxVelX * dx + driven.fxVelY * dy + driven.fxVelZ * dz) / distance : 0.0;
                  doppler = Math.max(0.92, Math.min(1.08, 1.0 + closing / 343.0 * 0.12));
                  if (distance <= 50000.0) {
                     int stage = Math.max(0, driven.fxStage);
                     boolean odClass = stage >= 3 && driven.fxOdElapsed >= 4.0;
                     double stageGain = odClass ? 1.0 : (stage >= 2 ? 1.0 : (stage == 1 ? 0.6 : 0.4));
                     String cls = odClass ? "od" : (stage >= 1 ? "super" : "air");
                     double classRange;
                     String[] bands;
                     double[] centres;
                     double classUserVolume;
                     switch (cls) {
                        case "air":
                           classRange = 150.0;
                           bands = FLIGHT_BANDS_AIR;
                           centres = FLIGHT_BAND_METERS_AIR;
                           classUserVolume = airVolume;
                           break;
                        case "super":
                           classRange = 10000.0;
                           bands = FLIGHT_BANDS_SUPER;
                           centres = FLIGHT_BAND_METERS_SUPER;
                           classUserVolume = superVolume;
                           break;
                        default:
                           classRange = 20000.0;
                           bands = FLIGHT_BANDS_OD;
                           centres = FLIGHT_BAND_METERS_OD;
                           classUserVolume = odVolume;
                     }

                     if (distance <= classRange * 1.25) {
                        double reference = "air".equals(cls) ? 20.0 : 800.0;
                        double falloff = physicalFalloff(distance, reference, classRange, odClass ? 0.65 : 1.0);
                        if (odClass) {
                           falloff *= 4.0;
                        }

                        double level = globalVolume * classUserVolume * stageGain * falloff;
                        double[] bandWeights = weights(centres, distance);

                        for (int b = 0; b < bands.length; b++) {
                           if (!(bandWeights[b] <= 0.02)) {
                              double gain = level * bandWeights[b];
                              targets.put(cls + ":" + bands[b], (float)gain);
                           }
                        }
                     }

                     targets = keepLoudest(targets, 2);
                  }
               }

               if (targets.size() > 0) {
                  RemoteFlightLoop.apply(driven.id, targets, pose[0], pose[1], pose[2], (float)doppler);
               } else {
                  RemoteFlightLoop.apply(driven.id, targets, pose[0], pose[1], pose[2], (float)doppler);
               }

               if (probe.length() < 220) {
                  probe.append(" id=")
                     .append(driven.id)
                     .append(" d=")
                     .append(String.format(Locale.ROOT, "%.0f", distance))
                     .append(" m=")
                     .append(String.format(Locale.ROOT, "%.2f", mach))
                     .append(overdrive ? " od" : "")
                     .append(fallFlying ? " fly" : (hovering ? " hov" : " gnd"))
                     .append(" t=")
                     .append(targets.keySet());
               }
            }

            RemoteFlightLoop.prune(live);
            if (FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.SOUND_PROBE.get() && tick % 20L == 0L) {
               syncLog("sound_probe driven=" + DRIVEN.size() + " " + RemoteFlightLoop.debugSummary() + probe);
            }
         }
      }
   }

   private static void tickRemotePoseStates() {
      long now = System.currentTimeMillis();

      for (ContrailRenderer.Driven driven : DRIVEN.values()) {
         if (RemoteHeadSync.isFresh(driven.id) && now - driven.lastMs <= 500L && !driven.entity.isRemoved()) {
            applyRemotePoseState(driven);
         }
      }
   }

   private static void applyRemotePoseState(ContrailRenderer.Driven driven) {
      boolean fallFlying = (driven.flags & 2) != 0;
      boolean hovering = !fallFlying && (driven.flags & 4) != 0;
      driven.entity.setOnGround(!fallFlying && !hovering);
      EntitySharedFlags.setFallFlying(driven.entity, fallFlying);
   }

   public static boolean isRemoteHovering(Entity entity) {
      if (entity != null && !DRIVEN.isEmpty()) {
         ContrailRenderer.Driven driven = DRIVEN.get(entity.getId());
         return driven != null && driven.entity == entity && (driven.flags & 4) != 0 && System.currentTimeMillis() - driven.lastMs <= 500L;
      } else {
         return false;
      }
   }

   public static boolean isRemoteUnitWorn(Entity entity) {
      if (entity != null && !DRIVEN.isEmpty()) {
         ContrailRenderer.Driven driven = DRIVEN.get(entity.getId());
         return driven != null && driven.entity == entity && (driven.fxFlags & 1) != 0 && System.currentTimeMillis() - driven.lastMs <= 500L;
      } else {
         return false;
      }
   }

   public static float remoteLimbSwing(Entity entity) {
      if (entity != null && !DRIVEN.isEmpty()) {
         ContrailRenderer.Driven driven = DRIVEN.get(entity.getId());
         if (driven != null && driven.entity == entity && System.currentTimeMillis() - driven.lastMs <= 500L) {
            boolean fallFlying = (driven.flags & 2) != 0;
            if (fallFlying) {
               return 0.0F;
            } else {
               boolean hovering = (driven.flags & 4) != 0;
               double horizontal = Math.sqrt((double)driven.fxVelX * driven.fxVelX + (double)driven.fxVelZ * driven.fxVelZ) / 20.0;
               float swing = (float)Math.min(1.0, horizontal * 4.0);
               return hovering ? swing * 0.65F : swing;
            }
         } else {
            return -1.0F;
         }
      } else {
         return -1.0F;
      }
   }

   private static double cfgVolume(DoubleValue value) {
      return FxConfig.SPEC.isLoaded() ? Math.max(0.0, Math.min(4.0, (Double)value.get())) : 1.0;
   }

   private static Map<String, Float> keepLoudest(Map<String, Float> targets, int keep) {
      if (targets.size() <= keep) {
         return targets;
      } else {
         List<Entry<String, Float>> list = new ArrayList<>(targets.entrySet());
         list.sort((a, b) -> Float.compare(b.getValue(), a.getValue()));
         Map<String, Float> out = new HashMap<>();

         for (int i = 0; i < keep; i++) {
            out.put(list.get(i).getKey(), list.get(i).getValue());
         }

         return out;
      }
   }

   private static double[] weights(double[] centres, double value) {
      double[] out = new double[centres.length];
      if (value <= centres[0]) {
         out[0] = 1.0;
         return out;
      } else {
         for (int i = 0; i < centres.length - 1; i++) {
            if (value <= centres[i + 1]) {
               double t = (value - centres[i]) / (centres[i + 1] - centres[i]);
               out[i] = 1.0 - t;
               out[i + 1] = t;
               return out;
            }
         }

         out[centres.length - 1] = 1.0;
         return out;
      }
   }

   private static void tickRemotePassSounds() {
      if (!DRIVEN.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            double machOne = 343.0;
            double sonicMaxDistance = 10000.0;
            long nowMs = System.currentTimeMillis();

            for (ContrailRenderer.Driven driven : DRIVEN.values()) {
               if (!RemoteHeadSync.isFresh(driven.id)) {
                  driven.passSeen = false;
                  driven.passLastClosing = 0.0;
               } else {
                  double[] pose = driven.renderPose(nowMs);
                  double dx = pose[0] - mc.player.getX();
                  double dy = pose[1] - mc.player.getY();
                  double dz = pose[2] - mc.player.getZ();
                  double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                  double speed = Math.sqrt(driven.fxVelX * driven.fxVelX + driven.fxVelY * driven.fxVelY + driven.fxVelZ * driven.fxVelZ);
                  boolean supersonic = speed >= 343.0 && speed <= 2500.0;
                  boolean overdrive = (driven.fxFlags & 4) != 0;
                  if (!overdrive && supersonic && !(distance > 10000.0) && !(distance < 0.001)) {
                     double closing = -(driven.fxVelX * dx + driven.fxVelY * dy + driven.fxVelZ * dz) / distance;
                     long nowBoom = System.currentTimeMillis();
                     boolean boomAllowed = nowBoom - driven.lastBoomMs > 10000L;
                     if (!driven.passSeen) {
                        boolean firstSeen = RemotePassSound.isImmediate(distance, closing);
                        boolean atPass = driven.passLastClosing > 0.0 && closing <= 0.0;
                        if (firstSeen || atPass) {
                           if (boomAllowed) {
                              RemotePassSound.playPass(pose[0], pose[1], pose[2], distance);
                              driven.lastBoomMs = nowBoom;
                           }

                           driven.passSeen = true;
                        }
                     }

                     driven.passLastClosing = closing;
                  } else {
                     driven.passSeen = false;
                     driven.passLastClosing = 0.0;
                  }
               }
            }
         }
      }
   }

   private static void tickRemoteChargeOrbs() {
      if (!DRIVEN.isEmpty()) {
         for (ContrailRenderer.Driven driven : DRIVEN.values()) {
            float progress = driven.fxCountdownProgress;
            if (!(progress < 0.0F) && !(progress >= 1.0F) && RemoteHeadSync.isFresh(driven.id)) {
               if (driven.chargeOrbCooldown > 0) {
                  driven.chargeOrbCooldown--;
               }

               if (driven.chargeOrbCooldown <= 0) {
                  float remaining = 1.0F - progress;
                  int gap = Math.max(1, Math.round(14.0F * remaining * remaining * remaining + 1.0F));
                  float duration = 0.1F + 0.42F * remaining;
                  float baseRadius = FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.CHARGE_ORB_RADIUS.get()).floatValue() : 9.0F;
                  float variance = FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.CHARGE_ORB_VARIANCE.get()).floatValue() : 4.5F;
                  float radius = baseRadius + ORB_RANDOM.nextFloat() * variance;
                  ChargeOrbRenderer.spawnRemote(driven.id, duration, radius, 0.55F + 0.35F * progress);
                  driven.chargeOrbCooldown = gap;
               }
            } else {
               driven.chargeOrbCooldown = 0;
               ChargeOrbRenderer.resetRemote(driven.id);
            }
         }
      }
   }

   private static void sendHeadIfDue(Minecraft mc) {
      if (mc.getConnection() != null && mc.level != null && mc.player != null && mc.getConnection().getOnlinePlayers().size() > 1) {
         LocalPlayer player = mc.player;
         if (ElytraPhysics.wearingUnit(player) || player.isFallFlying()) {
            long now = System.currentTimeMillis();
            if (now - lastHeadSentMs >= 10L) {
               if (lastHeadSentMs > 0L && now - lastHeadSentMs > 1500L) {
                  syncLog("tx RESUME gapMs=" + (now - lastHeadSentMs) + " y=" + String.format("%.0f", player.getY()));
               }

               lastHeadSentMs = now;
               int flags = 0;
               Quaternionf attitude = new Quaternionf();
               if (RealisticFlight.isRealisticFlying(player)) {
                  attitude = RealisticFlight.getRenderAttitude();
                  flags |= 1;
               }

               if (player.isFallFlying()) {
                  flags |= 2;
               }

               if (ElytraPhysics.isHovering(player)) {
                  flags |= 4;
               }

               int fxFlags = 0;
               if (ElytraPhysics.wearingUnit(player)) {
                  fxFlags |= 1;
               }

               int stage = Math.max(0, Math.min(15, DabrBoost.getStage()));
               if (stage >= 1) {
                  fxFlags |= 2;
               }

               if (Stage3Sequence.isBurning()) {
                  fxFlags |= 4;
               }

               if (stage == 3 && Stage3Sequence.getState() == 1) {
                  fxFlags |= 8;
               }

               if (AfterburnerFx.jetpackVisualsEnabled()) {
                  fxFlags |= 16;
               }

               float throttle = (float)Throttle.value();
               float plume = AfterburnerFx.plumeStrength();
               float reveal = AfterburnerFx.revealStrength();
               float countdownProgress = Stage3Sequence.getState() == 1
                  ? 1.0F - (float)Stage3Sequence.countdownTicksLeft() / Stage3Sequence.totalCountdownTicks()
                  : -1.0F;
               float odElapsed = stage >= 3 ? (DabrBoost.stage3WindowTicks() - DabrBoost.stage3TicksLeftNow()) / 20.0F : -1.0F;
               float odScale = OdMeteorFx.currentScale();
               float odCamDist = OdMeteorFx.currentCamDistance();
               ContrailNetwork.sendHead(
                  player.getUUID(),
                  player.getX(),
                  player.getY(),
                  player.getZ(),
                  player.getYRot(),
                  player.getXRot(),
                  attitude.x,
                  attitude.y,
                  attitude.z,
                  attitude.w,
                  flags,
                  fxFlags,
                  stage,
                  throttle,
                  plume,
                  reveal,
                  countdownProgress,
                  odElapsed,
                  odScale,
                  odCamDist
               );
               if (System.currentTimeMillis() - syncLogLastMs > 1000L) {
                  syncLogLastMs = System.currentTimeMillis();
                  syncLog(
                     "tx players="
                        + mc.level.players().size()
                        + " y="
                        + String.format("%.0f", player.getY())
                        + " x="
                        + String.format("%.0f", player.getX())
                        + " z="
                        + String.format("%.0f", player.getZ())
                        + " fall="
                        + (player.isFallFlying() ? 1 : 0)
                        + " realistic="
                        + ((flags & 1) != 0 ? 1 : 0)
                        + " hover="
                        + ((flags & 4) != 0 ? 1 : 0)
                        + " quat="
                        + String.format(Locale.ROOT, "%.2f,%.2f,%.2f,%.2f", attitude.x, attitude.y, attitude.z, attitude.w)
                  );
                  MachProbe.event(
                     "head_tx", "flags=" + flags + " quat=" + String.format(Locale.ROOT, "%.2f,%.2f,%.2f,%.2f", attitude.x, attitude.y, attitude.z, attitude.w)
                  );
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void onLevelUnload(Unload event) {
      if (event.getLevel().isClientSide()) {
         reset();
      }
   }

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (!ControlPanelScreen.isOpen()) {
         if (event.getStage() == Stage.AFTER_ENTITIES) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null || mc.level == null || !FxConfig.SPEC.isLoaded()) {
               reset();
            } else if (!(Boolean)FxConfig.ENABLE_CONTRAIL.get()) {
               if (count > 0) {
                  reset();
               }
            } else {
               float partialTicks = event.getPartialTick().getGameTimeDeltaPartialTick(false);
               double nowTicks = (double)mc.level.getGameTime() + partialTicks;
               boolean emitting = shouldEmit(player) && !RawMeteorRenderer.odMeteorActive();
               if (emitting) {
                  netCapturing = true;
                  appendSamples(player, partialTicks, nowTicks);
                  netCapturing = false;
                  if (netPendingCount >= 600) {
                     flushNetwork();
                  }
               }

               prune(nowTicks);
               if (count < 1 && REMOTE_TRAILS.isEmpty() && DRIVEN.isEmpty()) {
                  rawVertexCount = 0;
                  probeIfDue(mc, emitting);
               } else {
                  buildFrame(mc, event, player, partialTicks, nowTicks, emitting);
                  renderDrivenModels(mc, event);
                  probeIfDue(mc, emitting);
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void onRenderLevelStageLate(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_LEVEL) {
         int vertices = rawVertexCount;
         rawVertexCount = 0;
         if (vertices > 0) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
               RenderSystem.assertOnRenderThread();
               long start = System.nanoTime();
               drawRaw(mc, vertices);
               lastProbeDrawMs = lastProbeDrawMs + (System.nanoTime() - start) / 1000000.0;
               probeIfDue(mc, false);
            }
         }
      }
   }

   private static boolean shouldEmit(LocalPlayer player) {
      if (ElytraPhysics.wearingUnit(player) && player.isFallFlying()) {
         if (player.getDeltaMovement().length() < 1.2) {
            return false;
         } else {
            double altitude = radarAltitude(player);
            return altitude >= (Double)FxConfig.CONTRAIL_MIN_ALTITUDE.get() && altitude <= (Double)FxConfig.CONTRAIL_MAX_ALTITUDE.get();
         }
      } else {
         return false;
      }
   }

   private static double radarAltitude(LocalPlayer player) {
      return ChunkSkip.radarAltitude(player);
   }

   private static Vec3 samplePoint(LocalPlayer player, float partialTicks) {
      Vec3 up = EffectAnchor.up(player);
      return player.getPosition(partialTicks).add(up.scale(0.45)).add(EffectOffsets.worldOffset(player, "contrail"));
   }

   private static void appendSamples(LocalPlayer player, float partialTicks, double nowTicks) {
      Vec3 headPos = samplePoint(player, partialTicks);
      if (count == 0) {
         appendPoint(headPos.x, headPos.y, headPos.z, nowTicks);
      } else {
         int newest = (head - 1 + 8000) % 8000;
         double dx = headPos.x - PX[newest];
         double dy = headPos.y - PY[newest];
         double dz = headPos.z - PZ[newest];
         double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
         if (dist > 512.0) {
            reset();
            appendPoint(headPos.x, headPos.y, headPos.z, nowTicks);
         } else if (!(dist < 2.0)) {
            if (nowTicks - BIRTH[newest] > 6.0) {
               appendPoint(headPos.x, headPos.y, headPos.z, nowTicks);
            } else if (dist > 64.0) {
               appendPoint(headPos.x, headPos.y, headPos.z, nowTicks);
            } else {
               int steps = (int)(dist / 2.0);
               if (steps > 0) {
                  double lastBirth = BIRTH[newest];

                  for (int i = 1; i <= steps; i++) {
                     double f = i * 2.0 / dist;
                     double x = PX[newest] + dx * f;
                     double y = PY[newest] + dy * f;
                     double z = PZ[newest] + dz * f;
                     appendPoint(x, y, z, lastBirth + (nowTicks - lastBirth) * f);
                  }
               }
            }
         }
      }
   }

   private static void appendPoint(double x, double y, double z, double birth) {
      int newest = (head - 1 + 8000) % 8000;
      double step = 0.0;
      if (count > 0) {
         double dx = x - PX[newest];
         double dy = y - PY[newest];
         double dz = z - PZ[newest];
         step = Math.sqrt(dx * dx + dy * dy + dz * dz);
      }

      if (count == 8000) {
         count = 7999;
      }

      cumulative += step;
      if (netCapturing && netPendingCount < NET_PENDING.length / 3) {
         boolean fresh = !netHasLast || (x - netLastX) * (x - netLastX) + (y - netLastY) * (y - netLastY) + (z - netLastZ) * (z - netLastZ) > 0.25;
         if (fresh) {
            int base = netPendingCount * 3;
            NET_PENDING[base] = (float)x;
            NET_PENDING[base + 1] = (float)y;
            NET_PENDING[base + 2] = (float)z;
            NET_PENDING_BIRTH[netPendingCount] = (float)birth;
            netPendingCount++;
            netLastX = x;
            netLastY = y;
            netLastZ = z;
            netHasLast = true;
         }
      }

      PX[head] = x;
      PY[head] = y;
      PZ[head] = z;
      BIRTH[head] = birth;
      CUM[head] = cumulative;
      seedCounter += -1640531527;
      SEED[head] = seedCounter;
      head = (head + 1) % 8000;
      count++;
   }

   private static double lifetimeSeconds() {
      return FxConfig.SPEC.isLoaded() ? (Double)FxConfig.CONTRAIL_LIFETIME_SECONDS.get() : 180.0;
   }

   private static void prune(double nowTicks) {
      for (double lifetimeTicks = Math.max(20.0, lifetimeSeconds() * 20.0); count > 0; count--) {
         int oldest = (head - count + 8000) % 8000;
         int newest = (head - 1 + 8000) % 8000;
         boolean tooOld = nowTicks - BIRTH[oldest] > lifetimeTicks;
         boolean tooLong = CUM[newest] - CUM[oldest] > 15000.0;
         if (!tooOld && !tooLong) {
            break;
         }
      }
   }

   private static int oldestIndex() {
      return (head - count + 8000) % 8000;
   }

   private static void buildFrame(Minecraft mc, RenderLevelStageEvent event, LocalPlayer player, float partialTicks, double nowTicks, boolean emitting) {
      long start = System.nanoTime();
      double lifetime = Math.max(1.0, lifetimeSeconds());
      double widthScale = (Double)FxConfig.CONTRAIL_WIDTH_SCALE.get();
      double startGap = Math.max(0.0, (Double)FxConfig.CONTRAIL_START_GAP.get());
      int oldest = 0;
      int newest = 0;
      double headCum = 0.0;
      if (count > 0) {
         oldest = oldestIndex();
         newest = (head - 1 + 8000) % 8000;
         headCum = CUM[newest];
         if (emitting) {
            Vec3 hp = samplePoint(player, partialTicks);
            double dx = hp.x - PX[newest];
            double dy = hp.y - PY[newest];
            double dz = hp.z - PZ[newest];
            headCum += Math.sqrt(dx * dx + dy * dy + dz * dz);
         }

         lastProbeLength = headCum - CUM[oldest];
         lastProbePoints = count;
      } else {
         lastProbeLength = 0.0;
         lastProbePoints = 0;
      }

      Vec3 camera = event.getCamera().getPosition();
      double camX = camera.x;
      double camY = camera.y;
      double camZ = camera.z;
      Vector3f look = event.getCamera().getLookVector();
      Quaternionf camRot = new Quaternionf(event.getCamera().rotation());
      Vector3f right = camRot.transform(new Vector3f(1.0F, 0.0F, 0.0F));
      Vector3f up = camRot.transform(new Vector3f(0.0F, 1.0F, 0.0F));
      frameRightX = right.x;
      frameRightY = right.y;
      frameRightZ = right.z;
      frameUpX = up.x;
      frameUpY = up.y;
      frameUpZ = up.z;
      CAPTURE_VIEW.set(event.getModelViewMatrix()).mul(event.getPoseStack().last().pose());
      Matrix4f levelProjection = RenderSystem.getProjectionMatrix();
      CAPTURE_PROJECTION.set(levelProjection);
      updateDepthRemap(mc);
      CAPTURE_VIEW.get(VIEW_FLOATS);
      CAPTURE_PROJECTION.get(PROJECTION_FLOATS);
      brightness = 0.3F + 0.7F * Math.max(0.0F, Math.min(1.0F, mc.level.getSkyDarken(partialTicks)));
      double tanHalfFov = 1.0 / Math.max(0.05, (double)levelProjection.m11());
      double pxPerBlockScale = mc.getWindow().getHeight() * 0.5 / tanHalfFov;
      frameWidth = mc.getWindow().getWidth();
      frameHeight = mc.getWindow().getHeight();
      frameOccludeTerrain = !gpuDepthActive && isGroundViewer(mc, camX, camY, camZ);
      puffCount = 0;
      lastProbeOccluded = 0;
      lastProbeDhQueries = 0;
      lastProbeDhOccluded = 0;
      dhQueryBudget = 1200;
      occlusionHold = 0;
      occlusionTick = 0;
      if (count > 1) {
         emitTrailPuffs(mc, mc.level, camX, camY, camZ, nowTicks, lifetime, startGap, widthScale, PX, PY, PZ, BIRTH, CUM, SEED, 8000, oldest, count, headCum);
      }

      pruneRemoteTrails(nowTicks);
      double remoteNow = nowTicks - 1.5;
      int remotePoints = 0;

      for (ContrailRenderer.RemoteTrail remote : REMOTE_TRAILS.values()) {
         if (remote.count >= 2 && puffCount < 6000) {
            remotePoints += remote.count;
            double remoteHeadCum = remote.headCumAt(remoteNow);
            if (!(remoteHeadCum < 0.0)) {
               int remoteOldest = (remote.head - remote.count + 8000) % 8000;
               emitTrailPuffs(
                  mc,
                  mc.level,
                  camX,
                  camY,
                  camZ,
                  remoteNow,
                  lifetime,
                  startGap,
                  widthScale,
                  remote.px,
                  remote.py,
                  remote.pz,
                  remote.birth,
                  remote.cum,
                  remote.seed,
                  8000,
                  remoteOldest,
                  remote.count,
                  remoteHeadCum
               );
            }
         }
      }

      lastProbeRemotePoints = remotePoints;

      for (int i = 0; i < puffCount; i++) {
         double dx = PUFF_X[i] - camX;
         double dy = PUFF_Y[i] - camY;
         double dz = PUFF_Z[i] - camZ;
         float dist2 = (float)Math.min(Float.MAX_VALUE, dx * dx + dy * dy + dz * dz);
         PUFF_SORT[i] = (long)Float.floatToIntBits(dist2) << 32 | i & 4294967295L;
      }

      Arrays.sort(PUFF_SORT, 0, puffCount);
      int write = 0;
      int quads = 0;

      for (int s = puffCount - 1; s >= 0 && write + 42 <= RAW.length; s--) {
         int i = (int)(PUFF_SORT[s] & 4294967295L);
         double relX = PUFF_X[i] - camX;
         double relY = PUFF_Y[i] - camY;
         double relZ = PUFF_Z[i] - camZ;
         double zView = relX * look.x + relY * look.y + relZ * look.z;
         if (!(zView < 0.75)) {
            mul4(VIEW_FLOATS, relX, relY, relZ, 1.0, SCRATCH_A);
            mul4(PROJECTION_FLOATS, SCRATCH_A[0], SCRATCH_A[1], SCRATCH_A[2], SCRATCH_A[3], SCRATCH_B);
            if (!(SCRATCH_B[3] <= 0.1)) {
               double ndcX = SCRATCH_B[0] / SCRATCH_B[3];
               double ndcY = SCRATCH_B[1] / SCRATCH_B[3];
               double screenX = (ndcX * 0.5 + 0.5) * frameWidth;
               double screenY = (0.5 - ndcY * 0.5) * frameHeight;
               if (!(ndcX < -1.35) && !(ndcX > 1.35) && !(ndcY < -1.35) && !(ndcY > 1.35)) {
                  double half = PUFF_HALF[i];
                  double minHalf = 1.15 * zView / pxPerBlockScale;
                  if (half < minHalf) {
                     half = minHalf;
                  }

                  int a = (int)(Math.min(1.0, (double)PUFF_ALPHA[i]) * 255.0);
                  if (a > 1) {
                     double cos = Math.cos(PUFF_ROT[i]);
                     double sin = Math.sin(PUFF_ROT[i]);
                     double ax = frameRightX * cos + frameUpX * sin;
                     double ay = frameRightY * cos + frameUpY * sin;
                     double az = frameRightZ * cos + frameUpZ * sin;
                     double bx = -frameRightX * sin + frameUpX * cos;
                     double by = -frameRightY * sin + frameUpY * cos;
                     double bz = -frameRightZ * sin + frameUpZ * cos;
                     double axs = ax * half;
                     double ays = ay * half;
                     double azs = az * half;
                     double bxs = bx * half;
                     double bys = by * half;
                     double bzs = bz * half;
                     double c0x = relX - axs - bxs;
                     double c0y = relY - ays - bys;
                     double c0z = relZ - azs - bzs;
                     double c1x = relX + axs - bxs;
                     double c1y = relY + ays - bys;
                     double c1z = relZ + azs - bzs;
                     double c2x = relX + axs + bxs;
                     double c2y = relY + ays + bys;
                     double c2z = relZ + azs + bzs;
                     double c3x = relX - axs + bxs;
                     double c3y = relY - ays + bys;
                     double c3z = relZ - azs + bzs;
                     float af = a / 255.0F;
                     write = pushRawVertex(write, c0x, c0y, c0z, 0.0F, 1.0F, af);
                     write = pushRawVertex(write, c1x, c1y, c1z, 1.0F, 1.0F, af);
                     write = pushRawVertex(write, c2x, c2y, c2z, 1.0F, 0.0F, af);
                     write = pushRawVertex(write, c0x, c0y, c0z, 0.0F, 1.0F, af);
                     write = pushRawVertex(write, c2x, c2y, c2z, 1.0F, 0.0F, af);
                     write = pushRawVertex(write, c3x, c3y, c3z, 0.0F, 0.0F, af);
                     quads++;
                  }
               }
            }
         }
      }

      rawVertexCount = write / 7;
      lastProbeQuads = quads;
      lastProbeDrawMs = (System.nanoTime() - start) / 1000000.0;
   }

   private static void emitTrailPuffs(
      Minecraft mc,
      Level level,
      double camX,
      double camY,
      double camZ,
      double nowTicks,
      double lifetime,
      double startGap,
      double widthScale,
      double[] sx,
      double[] sy,
      double[] sz,
      double[] sBirth,
      double[] sCum,
      int[] sSeed,
      int ringSize,
      int oldest,
      int trailCount,
      double headCum
   ) {
      for (int k = 0; k < trailCount && puffCount < 6000; k++) {
         int idx = (oldest + k) % ringSize;
         double behind = headCum - sCum[idx];
         if (!(behind < startGap)) {
            double ageSec = Math.max(0.0, (nowTicks - sBirth[idx]) / 20.0);
            double ageNorm = ageSec / lifetime;
            if (!(ageNorm >= 1.0)) {
               double headFade = smoothstep(0.0, 30.0, behind - startGap);
               double tailFade = 1.0 - smoothstep(0.5, 1.0, ageNorm);
               double envelope = headFade * tailFade;
               if (!(envelope < 0.004)) {
                  double px = sx[idx];
                  double py = sy[idx];
                  double pz = sz[idx];
                  double dcx = px - camX;
                  double dcy = py - camY;
                  double dcz = pz - camZ;
                  double camDistSq = dcx * dcx + dcy * dcy + dcz * dcz;
                  int step;
                  int keep;
                  if (camDistSq < 1440000.0) {
                     step = 1;
                     keep = 4;
                  } else if (camDistSq < 1.225E7) {
                     step = 2;
                     keep = 2;
                  } else if (camDistSq < 8.1E7) {
                     step = 4;
                     keep = 1;
                  } else if (camDistSq < 4.0E8) {
                     step = 8;
                     keep = 1;
                  } else {
                     step = 24;
                     keep = 1;
                  }

                  if (step <= 1 || (int)Math.round(behind / 2.0) % step == 0) {
                     if (frameOccludeTerrain) {
                        int occlusionMask = camDistSq < 2250000.0 ? 1 : (camDistSq < 1.6E7 ? 3 : 7);
                        if ((occlusionTick & occlusionMask) == 0 && terrainOccluded(level, camX, camY, camZ, px, py - 2.5, pz)) {
                           occlusionHold = Math.max(step, occlusionMask + 1);
                        }

                        occlusionTick++;
                        if (occlusionHold > 0) {
                           occlusionHold--;
                           lastProbeOccluded++;
                           continue;
                        }
                     }

                     int prev = k > 0 ? (idx - 1 + ringSize) % ringSize : idx;
                     int next = k < trailCount - 1 ? (idx + 1) % ringSize : idx;
                     if (prev == idx) {
                        prev = next;
                     }

                     if (next == idx) {
                        next = prev;
                     }

                     double tx = sx[next] - sx[prev];
                     double ty = sy[next] - sy[prev];
                     double tz = sz[next] - sz[prev];
                     double tlen = Math.sqrt(tx * tx + ty * ty + tz * tz);
                     if (!(tlen < 1.0E-5)) {
                        tx /= tlen;
                        ty /= tlen;
                        tz /= tlen;
                        double sideX = -tz;
                        double sideY = 0.0;
                        double sideZ = tx;
                        double slen = Math.sqrt(sideX * sideX + tx * tx);
                        if (slen < 1.0E-4) {
                           sideX = 0.0;
                           sideY = tz;
                           sideZ = -ty;
                           slen = Math.sqrt(tz * tz + sideZ * sideZ);
                           if (slen < 1.0E-5) {
                              continue;
                           }
                        }

                        sideX /= slen;
                        sideY /= slen;
                        sideZ /= slen;
                        double vx = sideY * tz - sideZ * ty;
                        double vy = sideZ * tx - sideX * tz;
                        double vz = sideX * ty - sideY * tx;
                        double vlen = Math.sqrt(vx * vx + vy * vy + vz * vz);
                        if (!(vlen < 1.0E-5)) {
                           vx /= vlen;
                           vy /= vlen;
                           vz /= vlen;
                           double spread = 0.22 + 0.5 * Math.pow(Math.min(ageSec, 45.0) / 45.0, 0.6);
                           int seed = sSeed[idx];
                           double coreHalf = sizeAt(2.0, ageSec) * (0.85 + 0.3 * hash(seed, 1)) * widthScale;
                           double coreAlpha = 0.55F * envelope * (0.85 + 0.15 * hash(seed, 2));
                           addPuff(px, py, pz, (float)coreHalf, hash(seed, 3) * Math.PI * 2.0, (float)coreAlpha, camX, camY, camZ);

                           for (int j = 1; j < keep; j++) {
                              double ang = hash(seed, 10 + j) * Math.PI * 2.0;
                              double off = coreHalf * (0.2 + 0.55 * spread) * (0.6 + 0.8 * hash(seed, 20 + j));
                              double cx = px + (sideX * Math.cos(ang) + vx * Math.sin(ang)) * off;
                              double cy = py + (sideY * Math.cos(ang) + vy * Math.sin(ang)) * off;
                              double cz = pz + (sideZ * Math.cos(ang) + vz * Math.sin(ang)) * off;
                              float half = (float)(sizeAt(2.8, ageSec) * (0.7 + 0.55 * hash(seed, 30 + j)) * widthScale);
                              float alpha = (float)(0.2F * envelope * (0.55 + 0.7 * hash(seed, 40 + j)));
                              addPuff(cx, cy, cz, half, hash(seed, 50 + j) * Math.PI * 2.0, alpha, camX, camY, camZ);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public static void applyRemoteHead(
      int senderId,
      UUID playerId,
      double x,
      double y,
      double z,
      float yaw,
      float pitch,
      float qx,
      float qy,
      float qz,
      float qw,
      int flags,
      int fxFlags,
      int stage,
      float throttle,
      float plume,
      float reveal,
      float countdownProgress,
      float odElapsed,
      float odScale,
      float odCamDist
   ) {
      try {
         applyRemoteHeadInternal(
            senderId,
            playerId,
            x,
            y,
            z,
            yaw,
            pitch,
            qx,
            qy,
            qz,
            qw,
            flags,
            fxFlags,
            stage,
            throttle,
            plume,
            reveal,
            countdownProgress,
            odElapsed,
            odScale,
            odCamDist
         );
      } catch (Throwable var25) {
         syncLog("rx ERROR sender=" + senderId + " " + var25.getClass().getSimpleName() + ": " + var25.getMessage());
      }
   }

   private static void applyRemoteHeadInternal(
      int senderId,
      UUID playerId,
      double x,
      double y,
      double z,
      float yaw,
      float pitch,
      float qx,
      float qy,
      float qz,
      float qw,
      int flags,
      int fxFlags,
      int stage,
      float throttle,
      float plume,
      float reveal,
      float countdownProgress,
      float odElapsed,
      float odScale,
      float odCamDist
   ) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null && mc.player != null && senderId != mc.player.getId() && !playerId.equals(mc.player.getUUID())) {
         if (System.currentTimeMillis() - syncLogLastMs > 1000L) {
            syncLogLastMs = System.currentTimeMillis();
            syncLog(
               "rx sender="
                  + senderId
                  + " uuid="
                  + playerId
                  + " driven="
                  + DRIVEN.size()
                  + " x="
                  + String.format("%.0f", x)
                  + " y="
                  + String.format("%.0f", y)
                  + " z="
                  + String.format("%.0f", z)
                  + " own="
                  + (mc.player == null ? -1 : mc.player.getId())
            );
         }

         ContrailRenderer.Driven driven = DRIVEN.get(senderId);
         if (driven != null && driven.isGhost) {
            Entity current = mc.level.getEntity(senderId);
            if (current != null && current != driven.entity) {
               DRIVEN.remove(senderId);
               driven = null;
            }
         }

         if (driven != null && !driven.isGhost) {
            Entity current = mc.level.getEntity(senderId);
            if (current != driven.entity) {
               driven = null;
            }
         }

         if (driven == null) {
            Entity real = mc.level.getEntity(senderId);
            if (real != null) {
               driven = new ContrailRenderer.Driven(real, senderId, false, playerId);
               DRIVEN.put(senderId, driven);
               if (headLoggedIds.add(senderId)) {
                  LOG.info("[projectmach] contrail sync driving real entity {}", senderId);
                  syncLog("drive REAL sender=" + senderId + " uuid=" + playerId + " entity=" + senderId);
               }
            } else {
               GameProfile profile = null;
               if (mc.getConnection() != null) {
                  PlayerInfo info = mc.getConnection().getPlayerInfo(playerId);
                  if (info != null) {
                     profile = info.getProfile();
                  }
               }

               if (profile == null) {
                  profile = new GameProfile(playerId, "ProjectMACH");
               }

               RemotePlayer ghost;
               try {
                  ghost = new RemotePlayer(mc.level, profile);
               } catch (Throwable var38) {
                  LOG.error("[projectmach] contrail ghost spawn failed", var38);
                  return;
               }

               ghost.setId(senderId);
               ghost.setNoGravity(true);
               ghost.setPos(x, y, z);
               ghost.xo = x;
               ghost.yo = y;
               ghost.zo = z;
               ghost.setYRot(yaw);
               ghost.xRotO = pitch;
               ghost.setXRot(pitch);
               boolean fallFlying = (flags & 2) != 0;
               EntitySharedFlags.setFallFlying(ghost, fallFlying);
               ghost.yBodyRot = yaw;
               ghost.yBodyRotO = yaw;
               ghost.yHeadRot = yaw;
               ghost.yHeadRotO = yaw;
               mc.level.addEntity(ghost);
               RemoteHeadSync.mark(senderId);
               driven = new ContrailRenderer.Driven(ghost, senderId, true, playerId);
               DRIVEN.put(senderId, driven);
               if (headLoggedIds.add(senderId)) {
                  LOG.info("[projectmach] contrail sync driving ghost {}", senderId);
                  syncLog("drive GHOST sender=" + senderId + " uuid=" + playerId + " id=" + ghost.getId() + " name=" + profile.getName());
               }
            }
         }

         Entity entity = driven.entity;
         long nowMs = System.currentTimeMillis();
         driven.pushPose(x, y, z, nowMs);
         if (driven.hasMotion) {
            driven.prevX = driven.curX;
            driven.prevY = driven.curY;
            driven.prevZ = driven.curZ;
            driven.prevYaw = driven.curYaw;
            driven.prevMs = driven.curMs;
         } else {
            driven.prevX = x;
            driven.prevY = y;
            driven.prevZ = z;
            driven.prevYaw = yaw;
            driven.prevMs = nowMs;
            driven.hasMotion = true;
         }

         if (driven.hasMotion && driven.prevMs > 0L && nowMs > driven.prevMs + 20L) {
            double dt = (nowMs - driven.prevMs) / 1000.0;
            if (dt < 1.5) {
               double vx = (x - driven.prevX) / dt;
               double vy = (y - driven.prevY) / dt;
               double vz = (z - driven.prevZ) / dt;
               if (vx * vx + vy * vy + vz * vz > 9000000.0) {
                  driven.fxVelX = 0.0F;
                  driven.fxVelY = 0.0F;
                  driven.fxVelZ = 0.0F;
               } else {
                  float k = (float)Math.min(0.6, dt * 8.0);
                  driven.fxVelX = driven.fxVelX + ((float)vx * k - driven.fxVelX * k);
                  driven.fxVelY = driven.fxVelY + ((float)vy * k - driven.fxVelY * k);
                  driven.fxVelZ = driven.fxVelZ + ((float)vz * k - driven.fxVelZ * k);
               }
            }
         }

         driven.curX = x;
         driven.curY = y;
         driven.curZ = z;
         driven.curYaw = yaw;
         driven.curMs = nowMs;
         if (driven.hasMotion && driven.prevMs > 0L) {
            double dt = (nowMs - driven.prevMs) / 1000.0;
            double stepX = x - driven.prevX;
            double stepZ = z - driven.prevZ;
            double step = Math.sqrt(stepX * stepX + stepZ * stepZ);
            if (dt > 0.0 && step > 0.05 && step / dt < 3000.0) {
               driven.moveDirYaw = (float)(Math.toDegrees(Math.atan2(stepZ, stepX)) - 90.0);
               driven.moveDirMs = nowMs;
            }
         }

         entity.xo = entity.getX();
         entity.yo = entity.getY();
         entity.zo = entity.getZ();
         entity.yRotO = entity.getYRot();
         entity.xRotO = entity.getXRot();
         entity.setPos(x, y, z);
         entity.setYRot(yaw);
         entity.setXRot(pitch);
         EntitySharedFlags.setFallFlying(entity, (flags & 2) != 0);
         driven.flags = flags;
         if ((flags & 1) != 0) {
            Quaternionf attitude = new Quaternionf(qx, qy, qz, qw);
            if (attitude.lengthSquared() > 1.0E-6F) {
               attitude.normalize();
               if (driven.hasAttitude) {
                  driven.prevAttitude.set(driven.curAttitude);
                  driven.prevAttitudeMs = driven.curAttitudeMs;
               } else {
                  driven.prevAttitude.set(attitude);
                  driven.prevAttitudeMs = System.currentTimeMillis();
                  driven.hasAttitude = true;
               }

               driven.curAttitude.set(attitude);
               driven.curAttitudeMs = System.currentTimeMillis();
            }
         }

         driven.attitudeFlag = (flags & 1) != 0;
         driven.attitudeFreshMs = System.currentTimeMillis();
         driven.fxFlags = fxFlags;
         driven.fxStage = stage;
         driven.fxThrottle = throttle;
         driven.fxPlume = plume;
         driven.fxReveal = reveal;
         driven.fxCountdownProgress = countdownProgress;
         driven.fxOdElapsed = odElapsed >= 0.0F ? odElapsed : -1.0F;
         driven.fxOdScale = odScale;
         driven.fxOdCamDist = odCamDist;
         if (odElapsed >= 0.0F || (fxFlags & 4) != 0) {
            driven.trackOdPath(x, y + 0.35, z);
         }

         driven.fxFreshMs = driven.attitudeFreshMs;
         entity.noCulling = true;
         RemoteHeadSync.mark(senderId);
         driven.lastMs = System.currentTimeMillis();
      }
   }

   public static List<UUID> drivenPlayerIds() {
      if (DRIVEN.isEmpty()) {
         return Collections.emptyList();
      } else {
         List<UUID> ids = new ArrayList<>(DRIVEN.size());

         for (ContrailRenderer.Driven driven : DRIVEN.values()) {
            if (driven.playerId != null && RemoteHeadSync.isFresh(driven.id) && !driven.entity.isRemoved()) {
               ids.add(driven.playerId);
            }
         }

         return ids;
      }
   }

   public static double[] smoothedPose(UUID playerId, long nowMs) {
      if (playerId != null && !DRIVEN.isEmpty()) {
         for (ContrailRenderer.Driven driven : DRIVEN.values()) {
            if (driven.playerId != null && driven.playerId.equals(playerId) && RemoteHeadSync.isFresh(driven.id) && !driven.entity.isRemoved()) {
               double[] pose = driven.poseAt(nowMs - 160L);
               if (pose != null) {
                  return pose;
               }

               return new double[]{driven.entity.getX(), driven.entity.getY(), driven.entity.getZ()};
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public static double[] trackedPose(UUID playerId) {
      if (playerId != null && !DRIVEN.isEmpty()) {
         for (ContrailRenderer.Driven driven : DRIVEN.values()) {
            if (driven.playerId != null && driven.playerId.equals(playerId) && RemoteHeadSync.isFresh(driven.id) && !driven.entity.isRemoved()) {
               if (!trackedPoseLogged) {
                  trackedPoseLogged = true;
                  syncLog("tracked pose override active for " + playerId);
               }

               return new double[]{driven.entity.getX(), driven.entity.getY(), driven.entity.getZ()};
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private static void pruneDriven() {
      Minecraft mc = Minecraft.getInstance();
      if (!DRIVEN.isEmpty() && mc.level != null) {
         long now = System.currentTimeMillis();
         Iterator<Entry<Integer, ContrailRenderer.Driven>> iterator = DRIVEN.entrySet().iterator();

         while (iterator.hasNext()) {
            ContrailRenderer.Driven driven = iterator.next().getValue();
            if (now - driven.lastMs > 5000L) {
               if (driven.isGhost) {
                  mc.level.removeEntity(driven.id, RemovalReason.DISCARDED);
               }

               iterator.remove();
            }
         }
      }
   }

   public static boolean isDrivingGhost() {
      if (DRIVEN.isEmpty()) {
         return false;
      } else {
         for (ContrailRenderer.Driven driven : DRIVEN.values()) {
            if (driven.isGhost && RemoteHeadSync.isFresh(driven.id)) {
               return true;
            }
         }

         return false;
      }
   }

   public static boolean suppressVanillaRender(Entity entity) {
      if (!renderingDrivenInternally && entity != null) {
         for (ContrailRenderer.Driven driven : DRIVEN.values()) {
            if (driven.entity == entity && RemoteHeadSync.isFresh(driven.id)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean shouldReplaceRemotePose(Entity entity) {
      if (renderingDrivenInternally && entity != null && !DRIVEN.isEmpty()) {
         ContrailRenderer.Driven driven = DRIVEN.get(entity.getId());
         return driven != null && driven.entity == entity && driven.poseRamp > 0.002F;
      } else {
         return false;
      }
   }

   public static boolean noteRemotePoseHook(Entity entity) {
      if (poseProbeDriven != null && entity != null && entity == poseProbeDriven.entity) {
         poseProbeHooked = true;
         return true;
      } else {
         return false;
      }
   }

   public static float remoteOdCamDist(int ownerId) {
      ContrailRenderer.Driven driven = DRIVEN.get(ownerId);
      if (driven == null) {
         return 5.0F;
      } else {
         return driven.fxOdCamDist > 1.0E-4F ? driven.fxOdCamDist : 5.0F;
      }
   }

   public static Vec3 remoteChargeAnchor(int ownerId, float partialTicks) {
      ContrailRenderer.Driven driven = DRIVEN.get(ownerId);
      if (driven != null && !driven.entity.isRemoved() && RemoteHeadSync.isFresh(ownerId)) {
         long nowMs = System.currentTimeMillis();
         double[] pose = driven.renderPose(nowMs);
         Quaternionf attitude = driven.renderAttitude(nowMs);
         double fx;
         double fy;
         double fz;
         if (attitude != null) {
            Vector3f forward = attitude.transform(new Vector3f(0.0F, 0.0F, 1.0F)).normalize();
            fx = forward.x;
            fy = forward.y;
            fz = forward.z;
         } else {
            double yaw = Math.toRadians(pose[3]);
            fx = -Math.sin(yaw);
            fy = 0.0;
            fz = Math.cos(yaw);
         }

         return new Vec3(pose[0] + fx, pose[1] + fy, pose[2] + fz);
      } else {
         return null;
      }
   }

   public static void collectRemoteFx(List<ContrailRenderer.RemoteFxState> out, float frameDtSeconds) {
      out.clear();
      if (!DRIVEN.isEmpty() && Minecraft.getInstance().level != null) {
         long nowMs = System.currentTimeMillis();

         for (ContrailRenderer.Driven driven : DRIVEN.values()) {
            if (RemoteHeadSync.isFresh(driven.id) && !driven.entity.isRemoved() && nowMs - driven.fxFreshMs <= 1000L) {
               ContrailRenderer.RemoteFxState state = new ContrailRenderer.RemoteFxState();
               state.entityId = driven.id;
               double[] pose = driven.renderPose(nowMs);
               state.x = pose[0];
               state.y = pose[1];
               state.z = pose[2];
               state.yaw = (float)pose[3];
               Quaternionf attitude = driven.renderAttitude(nowMs);
               if (attitude != null) {
                  state.attitude.set(attitude);
                  state.hasAttitude = true;
               }

               state.fxFlags = driven.fxFlags;
               state.stage = driven.fxStage;
               state.throttle = driven.fxThrottle;
               float ease = 1.0F - (float)Math.exp(-Math.max(0.001F, frameDtSeconds) * 22.0F);
               driven.renderPlume = driven.renderPlume + (driven.fxPlume - driven.renderPlume) * ease;
               driven.renderReveal = driven.renderReveal + (driven.fxReveal - driven.renderReveal) * ease;
               driven.renderThrottle = driven.renderThrottle + (driven.fxThrottle - driven.renderThrottle) * ease;
               state.rawPlume = driven.fxPlume;
               state.rawReveal = driven.fxReveal;
               state.plume = driven.renderPlume;
               state.reveal = driven.renderReveal;
               state.throttle = driven.renderThrottle;
               state.countdownProgress = driven.fxCountdownProgress;
               state.odElapsed = driven.fxOdElapsed;
               state.odScale = driven.fxOdScale;
               state.odCamDist = driven.fxOdCamDist;
               state.odRamp = driven.sampleOdRamp(frameDtSeconds);
               state.velX = driven.fxVelX;
               state.velY = driven.fxVelY;
               state.velZ = driven.fxVelZ;
               state.speed = Math.sqrt(state.velX * state.velX + state.velY * state.velY + state.velZ * state.velZ);
               state.odPath = driven.odPath;
               out.add(state);
            }
         }
      }
   }

   static void logRemoteFx(String text) {
      long now = System.currentTimeMillis();
      if (now - lastRemoteFxLogMs >= 1000L) {
         lastRemoteFxLogMs = now;
         syncLog(text);
         MachProbe.event("remote_fx", text);
      }
   }

   private static void renderDrivenModels(Minecraft mc, RenderLevelStageEvent event) {
      if (!DRIVEN.isEmpty() && mc.level != null) {
         Vec3 camera = event.getCamera().getPosition();
         float partialTicks = event.getPartialTick().getGameTimeDeltaPartialTick(false);
         MultiBufferSource buffers = mc.renderBuffers().bufferSource();
         Matrix4f pose = event.getPoseStack().last().pose();
         Matrix3f normal = event.getPoseStack().last().normal();
         EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
         renderingDrivenInternally = true;

         try {
            long nowMs = System.currentTimeMillis();
            long frameNanos = System.nanoTime();
            float frameDt = lastDrivenFrameNanos == 0L ? 0.016F : Math.min(0.12F, Math.max(0.001F, (float)(frameNanos - lastDrivenFrameNanos) / 1.0E9F));
            lastDrivenFrameNanos = frameNanos;

            for (ContrailRenderer.Driven driven : DRIVEN.values()) {
               if (RemoteHeadSync.isFresh(driven.id) && !driven.entity.isRemoved()) {
                  boolean hostModelHidden = (driven.fxFlags & 4) != 0 || driven.fxCountdownProgress >= 1.0F;
                  if (!hostModelHidden) {
                     double smoothX = driven.entity.getX();
                     double smoothY = driven.entity.getY();
                     double smoothZ = driven.entity.getZ();
                     float smoothYaw = driven.entity.getViewYRot(partialTicks);
                     if (driven.hasMotion) {
                        double t;
                        if (driven.curMs <= driven.prevMs) {
                           t = 1.0;
                        } else {
                           t = (double)(nowMs - 75L - driven.prevMs) / (driven.curMs - driven.prevMs);
                        }

                        if (t < 0.0) {
                           t = 0.0;
                        } else if (t > 1.0) {
                           t = 1.0;
                        }

                        smoothX = driven.prevX + (driven.curX - driven.prevX) * t;
                        smoothY = driven.prevY + (driven.curY - driven.prevY) * t;
                        smoothZ = driven.prevZ + (driven.curZ - driven.prevZ) * t;
                        float deltaYaw = (driven.curYaw - driven.prevYaw + 540.0F) % 360.0F - 180.0F;
                        smoothYaw = driven.prevYaw + deltaYaw * (float)t;
                     }

                     double dx = smoothX - camera.x;
                     double dy = smoothY - camera.y;
                     double dz = smoothZ - camera.z;
                     int packedLight = dispatcher.getPackedLightCoords(driven.entity, partialTicks);
                     Quaternionf poseQuat = driven.sampleAttitude(smoothYaw, frameDt);
                     boolean replacePose = poseQuat != null;
                     Entity entity = driven.entity;
                     float savedYBodyRot = 0.0F;
                     float savedYBodyRotO = 0.0F;
                     float savedYHeadRot = 0.0F;
                     float savedYHeadRotO = 0.0F;
                     float savedXRot = 0.0F;
                     float savedXRotO = 0.0F;
                     if (replacePose) {
                        EntityRenderer<?> renderer = dispatcher.getRenderer(entity);
                        if (!(renderer instanceof PlayerRenderer)) {
                           poseQuat = null;
                           replacePose = false;
                        }
                     }

                     float bodyYaw = driven.updateBodyYaw(smoothYaw, frameDt);
                     if (replacePose) {
                        bodyYaw = smoothYaw;
                     }

                     event.getPoseStack().pushPose();
                     LivingEntity livingModel = null;

                     try {
                        if (entity instanceof LivingEntity living) {
                           livingModel = living;
                           savedYBodyRot = living.yBodyRot;
                           savedYBodyRotO = living.yBodyRotO;
                           savedYHeadRot = living.yHeadRot;
                           savedYHeadRotO = living.yHeadRotO;
                           savedXRot = living.getXRot();
                           savedXRotO = living.xRotO;
                           living.yBodyRot = bodyYaw;
                           living.yBodyRotO = bodyYaw;
                           living.yHeadRot = smoothYaw;
                           living.yHeadRotO = smoothYaw;
                        }

                        if (replacePose) {
                           event.getPoseStack().translate(dx, dy, dz);
                           event.getPoseStack().mulPose(poseQuat);
                           event.getPoseStack().translate(-dx, -dy, -dz);
                           if (livingModel != null) {
                              float headLimit = FxConfig.SPEC.isLoaded() ? ((Double)FxConfig.MANEUVER_HEAD_PITCH_LIMIT.get()).floatValue() : 25.0F;
                              if (headLimit < 89.0F) {
                                 livingModel.setXRot(Mth.clamp(livingModel.getXRot(), -headLimit, headLimit));
                                 livingModel.xRotO = Mth.clamp(livingModel.xRotO, -headLimit, headLimit);
                              }
                           }
                        }

                        applyRemotePoseState(driven);
                        poseProbeDriven = driven;
                        poseProbeHooked = false;
                        dispatcher.render(entity, dx, dy, dz, smoothYaw, partialTicks, event.getPoseStack(), buffers, packedLight);
                     } finally {
                        if (livingModel != null) {
                           livingModel.yBodyRot = savedYBodyRot;
                           livingModel.yBodyRotO = savedYBodyRotO;
                           livingModel.yHeadRot = savedYHeadRot;
                           livingModel.yHeadRotO = savedYHeadRotO;
                           livingModel.setXRot(savedXRot);
                           livingModel.xRotO = savedXRotO;
                        }

                        event.getPoseStack().popPose();
                        driven.customPosePath = !poseProbeHooked;
                        poseProbeDriven = null;
                     }

                     posePerFrameProbe(driven, smoothYaw, bodyYaw, poseQuat, replacePose);
                  }
               }
            }
         } catch (Throwable var51) {
            syncLog("render driven ERROR " + var51.getClass().getSimpleName() + ": " + var51.getMessage());
         } finally {
            renderingDrivenInternally = false;
         }
      }
   }

   private static void posePerFrameProbe(ContrailRenderer.Driven driven, float smoothYaw, float bodyYaw, Quaternionf poseQuat, boolean replacePose) {
      long now = System.currentTimeMillis();
      if (now - lastRemotePoseLogMs >= 1000L) {
         lastRemotePoseLogMs = now;
         String quat = poseQuat == null ? "none" : String.format(Locale.ROOT, "%.2f,%.2f,%.2f,%.2f", poseQuat.x, poseQuat.y, poseQuat.z, poseQuat.w);
         String text = "remote_pose sender="
            + driven.id
            + " src="
            + (driven.isGhost ? "GHOST" : "REAL")
            + " path="
            + (driven.customPosePath ? "CUSTOM" : "VANILLA")
            + " ramp="
            + String.format(Locale.ROOT, "%.2f", driven.poseRamp)
            + " replace="
            + replacePose
            + " att="
            + driven.hasAttitude
            + " flag="
            + driven.attitudeFlag
            + " fly="
            + ((driven.flags & 2) != 0)
            + " hover="
            + ((driven.flags & 4) != 0)
            + " ground="
            + driven.entity.onGround()
            + " yaw="
            + String.format(Locale.ROOT, "%.1f", smoothYaw)
            + " body="
            + String.format(Locale.ROOT, "%.1f", bodyYaw)
            + " lead="
            + String.format(Locale.ROOT, "%.1f", Mth.wrapDegrees(smoothYaw - bodyYaw))
            + " hspeed="
            + String.format(Locale.ROOT, "%.2f", Math.sqrt((double)driven.fxVelX * driven.fxVelX + (double)driven.fxVelZ * driven.fxVelZ))
            + " quat="
            + quat;
         syncLog(text);
         MachProbe.event("remote_pose", text);
      }
   }

   private static void flushNetwork() {
      if (netPendingCount > 0) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.getConnection() != null && mc.player != null) {
            float newestBirth = NET_PENDING_BIRTH[netPendingCount - 1];

            for (int i = 0; i < netPendingCount; i++) {
               NET_AGES[i] = Math.max(0.0F, newestBirth - NET_PENDING_BIRTH[i]);
            }

            ContrailNetwork.sendSamples(NET_PENDING, NET_AGES, netPendingCount);
            netPendingCount = 0;
         } else {
            netPendingCount = 0;
            netHasLast = false;
         }
      }
   }

   public static void acceptRemoteSamples(int senderId, float[] points, float[] ages, int count) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && count > 0) {
         if (senderId != mc.player.getId() && FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.ENABLE_CONTRAIL.get()) {
            ContrailRenderer.RemoteTrail trail = REMOTE_TRAILS.get(senderId);
            if (trail == null) {
               if (REMOTE_TRAILS.size() >= 8) {
                  evictOldestRemote();
               }

               trail = new ContrailRenderer.RemoteTrail();
               REMOTE_TRAILS.put(senderId, trail);
            }

            double now = mc.level.getGameTime();

            for (int i = 0; i < count; i++) {
               double ageTicks = ages != null && i < ages.length ? ages[i] : 0.0;
               trail.append(points[i * 3], points[i * 3 + 1], points[i * 3 + 2], now - ageTicks);
            }

            trail.lastPacketTick = tick;
         }
      }
   }

   private static void evictOldestRemote() {
      Integer oldest = null;
      long oldestTick = Long.MAX_VALUE;

      for (Entry<Integer, ContrailRenderer.RemoteTrail> entry : REMOTE_TRAILS.entrySet()) {
         if (entry.getValue().lastPacketTick < oldestTick) {
            oldestTick = entry.getValue().lastPacketTick;
            oldest = entry.getKey();
         }
      }

      if (oldest != null) {
         REMOTE_TRAILS.remove(oldest);
      }
   }

   private static void pruneRemoteTrails(double nowTicks) {
      double lifetimeTicks = Math.max(20.0, lifetimeSeconds() * 20.0);
      Iterator<Entry<Integer, ContrailRenderer.RemoteTrail>> iterator = REMOTE_TRAILS.entrySet().iterator();

      while (iterator.hasNext()) {
         ContrailRenderer.RemoteTrail trail = iterator.next().getValue();
         trail.prune(nowTicks, lifetimeTicks);
         if (trail.count == 0 || tick - trail.lastPacketTick > (long)lifetimeTicks + 200L) {
            iterator.remove();
         }
      }
   }

   private static boolean isGroundViewer(Minecraft mc, double camX, double camY, double camZ) {
      if (mc.level == null) {
         return false;
      } else {
         BlockPos pos = BlockPos.containing(camX, camY, camZ);
         if (!mc.level.hasChunkAt(pos)) {
            return false;
         } else {
            int ground = mc.level.getHeight(Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
            return camY - ground < 1000.0;
         }
      }
   }

   private static boolean terrainOccluded(Level level, double camX, double camY, double camZ, double targetX, double targetY, double targetZ) {
      double dx = targetX - camX;
      double dy = targetY - camY;
      double dz = targetZ - camZ;
      double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (dist < 8.0) {
         return false;
      } else {
         double scale = 1.0 / dist;

         for (double along : OCCLUSION_DISTANCES) {
            if (along >= dist) {
               break;
            }

            double t = along * scale;
            double x = camX + dx * t;
            double y = camY + dy * t;
            double z = camZ + dz * t;
            OCCLUSION_POS.set(x, y, z);
            boolean loaded = level.hasChunkAt(OCCLUSION_POS);
            double height;
            double margin;
            if (loaded) {
               height = level.getHeight(Types.MOTION_BLOCKING, OCCLUSION_POS.getX(), OCCLUSION_POS.getZ());
               margin = 1.0;
            } else {
               if (dhQueryBudget <= 0) {
                  continue;
               }

               dhQueryBudget--;
               height = DhCompat.lodSurfaceHeightAt(OCCLUSION_POS.getX(), OCCLUSION_POS.getZ());
               lastProbeDhQueries++;
               margin = 2.0;
            }

            if (!Double.isNaN(height) && y < height + margin) {
               if (!loaded) {
                  lastProbeDhOccluded++;
               }

               return true;
            }
         }

         return false;
      }
   }

   private static void updateDepthRemap(Minecraft mc) {
      double near = 0.05F;
      double farScene = Math.max(1.0, mc.options.getEffectiveRenderDistance() * 16.0 * 4.0);
      double farWanted = 100000.0;
      double a = (farScene + near) / (near - farScene);
      double b = 2.0 * farScene * near / (near - farScene);
      double aWanted = (farWanted + near) / (near - farWanted);
      double bWanted = 2.0 * farWanted * near / (near - farWanted);
      depthAlpha = bWanted / b;
      depthBeta = depthAlpha * a - aWanted;
   }

   private static void addPuff(double x, double y, double z, float half, double rotation, float alpha, double camX, double camY, double camZ) {
      if (puffCount < 6000 && !(alpha <= 0.004F) && !(half <= 1.0E-4F)) {
         PUFF_X[puffCount] = (float)x;
         PUFF_Y[puffCount] = (float)y;
         PUFF_Z[puffCount] = (float)z;
         PUFF_HALF[puffCount] = half;
         PUFF_ROT[puffCount] = (float)rotation;
         PUFF_ALPHA[puffCount] = alpha;
         puffCount++;
      }
   }

   private static void mul4(float[] m, double x, double y, double z, double w, double[] out) {
      out[0] = m[0] * x + m[4] * y + m[8] * z + m[12] * w;
      out[1] = m[1] * x + m[5] * y + m[9] * z + m[13] * w;
      out[2] = m[2] * x + m[6] * y + m[10] * z + m[14] * w;
      out[3] = m[3] * x + m[7] * y + m[11] * z + m[15] * w;
   }

   private static int pushRawVertex(int write, double wx, double wy, double wz, float u, float v, float alpha) {
      mul4(VIEW_FLOATS, wx, wy, wz, 1.0, SCRATCH_A);
      mul4(PROJECTION_FLOATS, SCRATCH_A[0], SCRATCH_A[1], SCRATCH_A[2], SCRATCH_A[3], SCRATCH_B);
      double clipZ = depthAlpha * SCRATCH_B[2] + depthBeta * SCRATCH_B[3];
      RAW[write++] = (float)SCRATCH_B[0];
      RAW[write++] = (float)SCRATCH_B[1];
      RAW[write++] = (float)clipZ;
      RAW[write++] = (float)SCRATCH_B[3];
      RAW[write++] = u;
      RAW[write++] = v;
      RAW[write++] = alpha;
      return write;
   }

   private static void drawRaw(Minecraft mc, int vertices) {
      if (ensureProgram()) {
         int previousProgram = GL11.glGetInteger(35725);
         int previousVao = GL11.glGetInteger(34229);
         int previousTexture = GL11.glGetInteger(32873);
         int previousActiveTexture = GL11.glGetInteger(34016);
         boolean depthWasEnabled = GL11.glIsEnabled(2929);
         boolean blendWasEnabled = GL11.glIsEnabled(3042);
         boolean cullWasEnabled = GL11.glIsEnabled(2884);
         boolean depthMask = GL11.glGetBoolean(2930);

         try {
            int fbWidth = Math.max(1, mc.getWindow().getWidth());
            int fbHeight = Math.max(1, mc.getWindow().getHeight());
            updateGpuDepth(mc, fbWidth, fbHeight);
            textureId = mc.getTextureManager().getTexture(TEXTURE).getId();
            GL11.glDisable(2929);
            GL11.glDepthMask(false);
            GL11.glEnable(3042);
            GL11.glBlendFunc(770, 771);
            GL11.glDisable(2884);
            GL20.glUseProgram(program);
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(34962, vbo);
            GL15.glBufferData(34962, RAW, 35048);
            GL20.glUniform1f(uBrightness, brightness);
            GL20.glUniform1i(uDebug, 0);
            GL13.glActiveTexture(33984);
            GL11.glBindTexture(3553, textureId);
            GL20.glUniform1i(uTexture, 0);
            GL13.glActiveTexture(33985);
            GL11.glBindTexture(3553, gpuDepthActive ? depthTex : 0);
            GL20.glUniform1i(uDepth, 1);
            GL20.glUniform2f(uScreen, fbWidth, fbHeight);
            GL20.glUniform1i(uUseDepth, gpuDepthActive ? 1 : 0);
            GL11.glDrawArrays(4, 0, vertices);
            lastDrawnVertices = vertices;
            lastGlError = GL11.glGetError();
            if (!loggedFirstDraw) {
               loggedFirstDraw = true;
               selfTestMarker(mc, vertices);
            }
         } finally {
            GL13.glActiveTexture(33985);
            GL11.glBindTexture(3553, 0);
            GL20.glUseProgram(previousProgram);
            GL30.glBindVertexArray(previousVao);
            GL13.glActiveTexture(previousActiveTexture);
            GL11.glBindTexture(3553, previousTexture);
            GL11.glDepthMask(depthMask);
            if (depthWasEnabled) {
               GL11.glEnable(2929);
            } else {
               GL11.glDisable(2929);
            }

            if (blendWasEnabled) {
               GL11.glEnable(3042);
            } else {
               GL11.glDisable(3042);
            }

            if (cullWasEnabled) {
               GL11.glEnable(2884);
            } else {
               GL11.glDisable(2884);
            }

            RenderSystem.setShader(() -> null);
         }
      }
   }

   public static int requestSceneDepth(Minecraft mc) {
      if (mc != null && mc.level != null) {
         int width = mc.getWindow().getWidth();
         int height = mc.getWindow().getHeight();
         if (width > 0 && height > 0) {
            try {
               updateGpuDepth(mc, width, height);
            } catch (Throwable var4) {
               return -1;
            }

            return gpuDepthActive ? depthTex : -1;
         } else {
            return -1;
         }
      } else {
         return -1;
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public void onCaptureEffectDepth(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_ENTITIES) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && mc.player != null) {
            try {
               int width = Math.max(1, mc.getWindow().getWidth());
               int height = Math.max(1, mc.getWindow().getHeight());
               updateGpuDepth(mc, width, height);
               effectDepthCacheUntilNanos = System.nanoTime() + 40000000L;
            } catch (Throwable var6) {
            }

            if (System.currentTimeMillis() - effectDepthLogMs > 5000L) {
               effectDepthLogMs = System.currentTimeMillis();
               String grid = "";

               try {
                  if (depthSourceFbo >= 0) {
                     grid = " vals="
                        + gridString(readDepthValues(depthSourceFbo, Math.max(1, mc.getWindow().getWidth()), Math.max(1, mc.getWindow().getHeight())));
                  }
               } catch (Throwable var5) {
               }

               syncLog(
                  "effect_depth active="
                     + (gpuDepthActive ? 1 : 0)
                     + " src="
                     + depthSourceFbo
                     + " size="
                     + depthW
                     + "x"
                     + depthH
                     + " iris="
                     + (irisShaderPackInUse() ? 1 : 0)
                     + grid
               );
            }
         }
      }
   }

   public static boolean effectDepthActive() {
      return gpuDepthActive;
   }

   public static int requestEffectSceneDepth(Minecraft mc) {
      long now = System.nanoTime();
      if (now < effectDepthCacheUntilNanos) {
         return gpuDepthActive ? depthTex : -1;
      } else {
         int texture = requestSceneDepth(mc);
         effectDepthCacheUntilNanos = System.nanoTime() + 2000000L;
         return texture;
      }
   }

   public static int effectDepthWidth() {
      return Math.max(1, depthW);
   }

   public static int effectDepthHeight() {
      return Math.max(1, depthH);
   }

   public static boolean lineOfSightBlocked(Minecraft mc, Vec3 from, Vec3 to) {
      if (mc != null && mc.level != null && mc.player != null && from != null && to != null) {
         Vec3 delta = to.subtract(from);
         double length = delta.length();
         if (length < 0.25) {
            return false;
         } else {
            Vec3 end = to.subtract(delta.scale(Math.min(2.0, length * 0.1) / length));
            HitResult hit = mc.level.clip(new ClipContext(from, end, Block.COLLIDER, Fluid.NONE, mc.player));
            return hit.getType() != Type.MISS;
         }
      } else {
         return false;
      }
   }

   private static void destroyFxDepthTarget() {
      if (fxDepthFbo != -1) {
         GL30.glDeleteFramebuffers(fxDepthFbo);
         fxDepthFbo = -1;
      }

      if (fxDepthTex != -1) {
         GL11.glDeleteTextures(fxDepthTex);
         fxDepthTex = -1;
      }

      fxDepthValid = false;
      fxDepthKnownGood = false;
      fxDepthW = 0;
      fxDepthH = 0;
   }

   private static boolean ensureFxDepthTarget(int width, int height) {
      if (fxDepthFbo != -1 && fxDepthW == width && fxDepthH == height) {
         return true;
      } else {
         destroyFxDepthTarget();
         fxDepthW = width;
         fxDepthH = height;
         fxDepthTex = GL11.glGenTextures();
         GL11.glBindTexture(3553, fxDepthTex);
         GL11.glTexImage2D(3553, 0, 33190, width, height, 0, 6402, 5126, (ByteBuffer)null);
         GL11.glTexParameteri(3553, 10241, 9728);
         GL11.glTexParameteri(3553, 10240, 9728);
         GL11.glTexParameteri(3553, 10242, 33071);
         GL11.glTexParameteri(3553, 10243, 33071);
         GL11.glTexParameteri(3553, 34892, 0);
         GL11.glBindTexture(3553, 0);
         fxDepthFbo = GL30.glGenFramebuffers();
         GL30.glBindFramebuffer(36160, fxDepthFbo);
         GL30.glFramebufferTexture2D(36160, 36096, 3553, fxDepthTex, 0);
         GL11.glDrawBuffer(0);
         GL11.glReadBuffer(0);
         int status = GL30.glCheckFramebufferStatus(36160);
         GL30.glBindFramebuffer(36160, 0);
         if (status != 36053) {
            LOG.error("[projectmach] effect depth target incomplete: {}", status);
            destroyFxDepthTarget();
            return false;
         } else {
            fxDepthCountdown = 0;
            return true;
         }
      }
   }

   private static float[] readDepthGrid(int framebuffer, int width, int height) {
      float[] values = new float[25];
      int previousRead = GL11.glGetInteger(36010);

      try {
         GL30.glBindFramebuffer(36008, framebuffer);
         int index = 0;

         for (int row = 0; row < 5; row++) {
            int y = Math.max(0, Math.min(height - 1, (int)((row + 0.5) * height / 5.0)));

            for (int column = 0; column < 5; column++) {
               int x = Math.max(0, Math.min(width - 1, (int)((column + 0.5) * width / 5.0)));
               depthPixelBuffer.clear();
               GL11.glReadPixels(x, y, 1, 1, 6402, 5126, depthPixelBuffer);
               values[index++] = depthPixelBuffer.get(0);
            }
         }
      } catch (Throwable var13) {
         Arrays.fill(values, 1.0F);
      } finally {
         GL30.glBindFramebuffer(36008, previousRead);
      }

      return values;
   }

   public static void captureOcclusionDepth(Minecraft mc) {
      if (mc != null && mc.level != null && mc.player != null) {
         try {
            int[] viewport = new int[4];
            GL11.glGetIntegerv(2978, viewport);
            int width = viewport[2] > 0 ? viewport[2] : mc.getWindow().getWidth();
            int height = viewport[3] > 0 ? viewport[3] : mc.getWindow().getHeight();
            if (width <= 0 || height <= 0) {
               return;
            }

            int drawFbo = GL11.glGetInteger(36006);
            if (drawFbo < 0) {
               fxDepthValid = false;
               return;
            }

            if (!ensureFxDepthTarget(width, height)) {
               return;
            }

            fxScreenW = width;
            fxScreenH = height;
            if (--fxDepthCountdown <= 0) {
               fxDepthCountdown = fxDepthValid ? 120 : 20;
               float[] values = readDepthGrid(drawFbo, width, height);
               int real = 0;
               boolean broken = false;

               for (float value : values) {
                  if (value < 0.9F) {
                     broken = true;
                  } else if (value < 0.99999F) {
                     real++;
                  }
               }

               boolean wasValid = fxDepthValid;
               if (broken) {
                  fxDepthValid = false;
                  fxDepthKnownGood = false;
               } else if (real >= 2) {
                  boolean pilot = depthHoldsPilot(mc, drawFbo, width, height);
                  fxDepthValid = pilot;
                  fxDepthKnownGood = pilot;
               } else if (!fxDepthKnownGood) {
                  fxDepthValid = false;
               }

               long now = System.currentTimeMillis();
               if ((wasValid != fxDepthValid || real >= 2) && now - fxDepthLogMs > 15000L) {
                  fxDepthLogMs = now;
                  LOG.info(
                     "[projectmach] effect depth draw={} {}x{} valid={} pilot={} real={} vals={}",
                     new Object[]{drawFbo, width, height, fxDepthValid ? 1 : 0, depthHoldsPilot(mc, drawFbo, width, height) ? 1 : 0, real, gridString(values)}
                  );
               }
            }

            if (!fxDepthValid) {
               return;
            }

            int previousRead = GL11.glGetInteger(36010);
            int previousDraw = GL11.glGetInteger(36006);

            try {
               GL30.glBindFramebuffer(36008, drawFbo);
               GL30.glBindFramebuffer(36009, fxDepthFbo);
               GL30.glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, 256, 9728);
               if (GL11.glGetError() != 0) {
                  fxDepthValid = false;
                  fxDepthKnownGood = false;
               }
            } finally {
               GL30.glBindFramebuffer(36008, previousRead);
               GL30.glBindFramebuffer(36009, previousDraw);
            }
         } catch (Throwable var16) {
            fxDepthValid = false;
            fxDepthKnownGood = false;
         }
      }
   }

   private static boolean depthHoldsPilot(Minecraft mc, int framebuffer, int width, int height) {
      try {
         Camera camera = mc.gameRenderer.getMainCamera();
         Vec3 camPos = camera.getPosition();
         Vec3 eye = mc.player.getEyePosition(1.0F);
         double bodyDistance = camPos.distanceTo(eye);
         if (!(bodyDistance < 0.5) && !(bodyDistance > 64.0)) {
            Matrix4f projection = RenderSystem.getProjectionMatrix();
            float m22 = projection.m22();
            float m32 = projection.m32();
            if (!(Math.abs(m22) < 1.0E-4F) && !(Math.abs(m32) < 1.0E-6F)) {
               int hits = 0;
               int previousRead = GL11.glGetInteger(36010);

               try {
                  GL30.glBindFramebuffer(36008, framebuffer);

                  for (int row = -1; row <= 1; row++) {
                     for (int column = -1; column <= 1; column++) {
                        int x = Math.max(0, Math.min(width - 1, width / 2 + column * width / 12));
                        int y = Math.max(0, Math.min(height - 1, height / 2 + row * height / 12));
                        depthPixelBuffer.clear();
                        GL11.glReadPixels(x, y, 1, 1, 6402, 5126, depthPixelBuffer);
                        float sample = depthPixelBuffer.get(0);
                        if (!(sample >= 0.99999F)) {
                           float zNdc = sample * 2.0F - 1.0F;
                           float denominator = zNdc + m22;
                           if (!(Math.abs(denominator) < 1.0E-6F)) {
                              double distance = m32 / denominator;
                              if (Math.abs(distance - bodyDistance) < 2.5) {
                                 hits++;
                              }
                           }
                        }
                     }
                  }
               } finally {
                  GL30.glBindFramebuffer(36008, previousRead);
               }

               return hits >= 2;
            } else {
               return false;
            }
         } else {
            return false;
         }
      } catch (Throwable var27) {
         return false;
      }
   }

   public static int occlusionDepthTexture() {
      return fxDepthValid ? fxDepthTex : -1;
   }

   public static int occlusionScreenWidth() {
      return fxScreenW > 0 ? fxScreenW : 1;
   }

   public static int occlusionScreenHeight() {
      return fxScreenH > 0 ? fxScreenH : 1;
   }

   private static void updateGpuDepth(Minecraft mc, int width, int height) {
      boolean shaderPack = irisShaderPackInUse();
      if (shaderPack != depthSourceIris) {
         depthSourceIris = shaderPack;
         depthSourceFbo = -1;
         depthCheckCountdown = 0;
         allOneStreak = 0;
         depthKnownGood = false;
      }

      int mainFbo = -1;

      try {
         mainFbo = mc.getMainRenderTarget().frameBufferId;
      } catch (Throwable var25) {
         mainFbo = -1;
      }

      if (depthFbo == -1 || depthW != width || depthH != height) {
         destroyDepthTarget();
         depthW = width;
         depthH = height;
         depthTex = GL11.glGenTextures();
         GL11.glBindTexture(3553, depthTex);
         GL11.glTexImage2D(3553, 0, 33190, width, height, 0, 6402, 5126, (ByteBuffer)null);
         GL11.glTexParameteri(3553, 10241, 9728);
         GL11.glTexParameteri(3553, 10240, 9728);
         GL11.glTexParameteri(3553, 10242, 33071);
         GL11.glTexParameteri(3553, 10243, 33071);
         GL11.glTexParameteri(3553, 34892, 0);
         GL11.glBindTexture(3553, 0);
         depthFbo = GL30.glGenFramebuffers();
         GL30.glBindFramebuffer(36160, depthFbo);
         GL30.glFramebufferTexture2D(36160, 36096, 3553, depthTex, 0);
         GL11.glDrawBuffer(0);
         GL11.glReadBuffer(0);
         int status = GL30.glCheckFramebufferStatus(36160);
         GL30.glBindFramebuffer(36160, 0);
         if (status != 36053) {
            LOG.error("[projectmach] contrail depth target incomplete: {}", status);
            destroyDepthTarget();
            return;
         }

         depthCheckCountdown = 0;
      }

      int previousRead = GL11.glGetInteger(36010);
      int previousDraw = GL11.glGetInteger(36006);
      if (--depthCheckCountdown <= 0) {
         depthCheckCountdown = gpuDepthActive ? 120 : 40;
         int[] candidates = new int[]{previousDraw, mainFbo};
         int chosen = -1;
         boolean seenReal = false;
         boolean seenImplausible = false;
         boolean allOne = true;
         StringBuilder diag = new StringBuilder();

         for (int i = 0; i < candidates.length; i++) {
            int candidate = candidates[i];
            if (candidate >= 0 && (i != 1 || candidate != candidates[0])) {
               float[] values = readDepthValues(candidate, width, height);
               int real = 0;
               boolean broken = false;

               for (float value : values) {
                  if (value < 0.9F) {
                     broken = true;
                  } else if (value < 0.99999F) {
                     real++;
                  }
               }

               if (diag.length() > 0) {
                  diag.append(' ');
               }

               diag.append(candidate).append(':').append(gridString(values));
               if (!broken) {
                  allOne &= real == 0;
                  if (real > 0) {
                     seenReal = true;
                     if (chosen < 0) {
                        chosen = candidate;
                     }
                  }
               } else {
                  seenImplausible = true;
               }
            }
         }

         diagnosticCountdown = (diagnosticCountdown + 1) % 600;
         if ((diagnosticCountdown == 0 || chosen != depthSourceFbo) && (seenReal || seenImplausible || diag.length() > 0)) {
            LOG.info(
               "[projectmach] contrail depth diag iris={} draw={} main={} candidates=[{}] chosen={}",
               new Object[]{shaderPack ? 1 : 0, previousDraw, mainFbo, diag, chosen}
            );
         }

         if (System.currentTimeMillis() - depthSyncLogMs > 10000L) {
            depthSyncLogMs = System.currentTimeMillis();
            syncLog(
               "depth diag iris="
                  + (shaderPack ? 1 : 0)
                  + " draw="
                  + previousDraw
                  + " main="
                  + mainFbo
                  + " chosen="
                  + chosen
                  + " dg="
                  + (gpuDepthActive ? 1 : 0)
                  + " vals="
                  + diag
            );
         }

         if (chosen >= 0) {
            depthSourceFbo = chosen;
            gpuDepthActive = true;
            depthKnownGood = true;
            allOneStreak = 0;
         } else if (!allOne || seenImplausible) {
            depthSourceFbo = -1;
            gpuDepthActive = false;
            depthKnownGood = false;
         } else if (depthKnownGood && depthSourceFbo >= 0) {
            allOneStreak = 0;
         } else {
            allOneStreak = Math.min(8, allOneStreak + 1);
            if (allOneStreak >= 3) {
               depthSourceFbo = -1;
               gpuDepthActive = false;
            }
         }
      }

      int sourceFbo = depthSourceFbo >= 0 ? depthSourceFbo : previousDraw;

      try {
         GL30.glBindFramebuffer(36008, sourceFbo);
         GL30.glBindFramebuffer(36009, depthFbo);
         GL30.glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, 256, 9728);
         int blitError = GL11.glGetError();
         if (blitError != 0) {
            gpuDepthActive = false;
            depthSourceFbo = -1;
         }
      } finally {
         GL30.glBindFramebuffer(36008, previousRead);
         GL30.glBindFramebuffer(36009, previousDraw);
      }
   }

   private static float[] readDepthValues(int framebuffer, int width, int height) {
      float[] values = new float[9];
      int previousRead = GL11.glGetInteger(36010);

      try {
         GL30.glBindFramebuffer(36008, framebuffer);
         int[] xs = new int[]{width / 2, width / 4, 3 * width / 4, width / 2, width / 8, 7 * width / 8, width / 8, width / 4, 3 * width / 4};
         int[] ys = new int[]{height / 2, height / 2, height / 2, height / 4, height / 4, height / 4, height / 8, height / 8, height / 8};

         for (int i = 0; i < values.length; i++) {
            depthPixelBuffer.clear();
            GL11.glReadPixels(xs[i], ys[i], 1, 1, 6402, 5126, depthPixelBuffer);
            values[i] = depthPixelBuffer.get(0);
         }
      } finally {
         GL30.glBindFramebuffer(36008, previousRead);
      }

      return values;
   }

   private static String gridString(float[] values) {
      StringBuilder out = new StringBuilder();

      for (int i = 0; i < values.length; i++) {
         if (i > 0) {
            out.append('/');
         }

         out.append(String.format("%.4f", values[i]));
      }

      return out.toString();
   }

   private static void destroyDepthTarget() {
      if (depthFbo != -1) {
         GL30.glDeleteFramebuffers(depthFbo);
         depthFbo = -1;
      }

      if (depthTex != -1) {
         GL11.glDeleteTextures(depthTex);
         depthTex = -1;
      }

      depthW = -1;
      depthH = -1;
      depthSourceFbo = -1;
      gpuDepthActive = false;
   }

   private static void selfTestMarker(Minecraft mc, int mainVertices) {
      try {
         float[] marker = new float[]{
            -0.9F,
            0.7F,
            0.0F,
            1.0F,
            0.0F,
            1.0F,
            1.0F,
            -0.7F,
            0.7F,
            0.0F,
            1.0F,
            1.0F,
            1.0F,
            1.0F,
            -0.7F,
            0.9F,
            0.0F,
            1.0F,
            1.0F,
            0.0F,
            1.0F,
            -0.9F,
            0.7F,
            0.0F,
            1.0F,
            0.0F,
            1.0F,
            1.0F,
            -0.7F,
            0.9F,
            0.0F,
            1.0F,
            1.0F,
            0.0F,
            1.0F,
            -0.9F,
            0.9F,
            0.0F,
            1.0F,
            0.0F,
            0.0F,
            1.0F
         };
         GL15.glBufferData(34962, marker, 35048);
         GL20.glUniform1i(uDebug, 1);
         GL11.glDrawArrays(4, 0, 6);
         GL20.glUniform1i(uDebug, 0);
         int w = mc.getWindow().getWidth();
         int h = mc.getWindow().getHeight();
         int px = Math.max(0, Math.min(w - 1, (int)(0.1 * w)));
         int py = Math.max(0, Math.min(h - 1, (int)(0.9 * h)));
         readPixelBuffer.clear();
         GL11.glReadPixels(px, py, 1, 1, 6408, 5121, readPixelBuffer);
         int r = readPixelBuffer.get(0) & 255;
         int g = readPixelBuffer.get(1) & 255;
         int b = readPixelBuffer.get(2) & 255;
         int a = readPixelBuffer.get(3) & 255;
         lastGlError = GL11.glGetError();
         float ndcZ = RAW[3] != 0.0F ? RAW[2] / RAW[3] : 0.0F;
         String depthSample = readDepthProbe(mc, w, h);
         LOG.info(
            "[projectmach] contrail raw first draw verts={} cam={} iris={} err={} selftest=({},{},{},{}) ndcZ={} depth={}",
            new Object[]{
               mainVertices, mc.options.getCameraType().name(), irisShaderPackInUse() ? 1 : 0, lastGlError, r, g, b, a, String.format("%.5f", ndcZ), depthSample
            }
         );
      } catch (Throwable var13) {
         LOG.error("[projectmach] contrail raw self test failed", var13);
         lastGlError = -1;
      }
   }

   private static String readDepthProbe(Minecraft mc, int w, int h) {
      try {
         FloatBuffer buffer = BufferUtils.createFloatBuffer(3);
         int[] xs = new int[]{w / 2, w / 2, w / 4};
         int[] ys = new int[]{h / 2, Math.max(1, h / 8), Math.max(1, h / 4)};
         StringBuilder out = new StringBuilder();

         for (int i = 0; i < xs.length; i++) {
            buffer.clear();
            GL11.glReadPixels(xs[i], ys[i], 1, 1, 6402, 5126, buffer);
            if (i > 0) {
               out.append('/');
            }

            out.append(String.format("%.5f", buffer.get(0)));
         }

         return out.toString();
      } catch (Throwable var8) {
         return "err";
      }
   }

   private static boolean ensureProgram() {
      if (program != -1) {
         return true;
      } else if (rawBroken) {
         return false;
      } else {
         try {
            int vertex = compile(
               35633,
               "#version 150\n\n// Clip space is baked on the CPU (double precision, and it removes any matrix uniform upload as a\n// failure point). The GPU only does the perspective divide.\nin vec4  aClip;\nin vec2  aUv;\nin float aAlpha;\n\nout vec2  vUv;\nout float vAlpha;\n\nvoid main() {\n    vUv = aUv;\n    vAlpha = aAlpha;\n    gl_Position = aClip;\n}\n"
            );
            int fragment = compile(
               35632,
               "#version 150\n\nuniform sampler2D uTex;\nuniform sampler2D uDepth;\nuniform vec2  uScreen;\nuniform float uBrightness;\nuniform int uDebug;\nuniform int uUseDepth;\n\nin vec2  vUv;\nin float vAlpha;\n\nout vec4 fragColor;\n\nvoid main() {\n    if (uDebug == 1) {\n        fragColor = vec4(1.0, 0.0, 1.0, 1.0);\n        return;\n    }\n    if (uUseDepth == 1) {\n        // Copy of the scene depth: real occlusion for trees, walls, caves, everything.\n        float scene = texture(uDepth, gl_FragCoord.xy / uScreen).r;\n        if (gl_FragCoord.z > scene + 0.00001) {\n            discard;\n        }\n    }\n    vec4 cloud = texture(uTex, vUv);\n    fragColor = vec4(cloud.rgb * uBrightness, cloud.a * vAlpha);\n}\n"
            );
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glBindAttribLocation(program, 0, "aClip");
            GL20.glBindAttribLocation(program, 1, "aUv");
            GL20.glBindAttribLocation(program, 2, "aAlpha");
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, 35714) == 0) {
               throw new IllegalStateException("link failed: " + GL20.glGetProgramInfoLog(program));
            } else {
               GL20.glDeleteShader(vertex);
               GL20.glDeleteShader(fragment);
               uTexture = GL20.glGetUniformLocation(program, "uTex");
               uBrightness = GL20.glGetUniformLocation(program, "uBrightness");
               uDebug = GL20.glGetUniformLocation(program, "uDebug");
               uDepth = GL20.glGetUniformLocation(program, "uDepth");
               uScreen = GL20.glGetUniformLocation(program, "uScreen");
               uUseDepth = GL20.glGetUniformLocation(program, "uUseDepth");
               readPixelBuffer = BufferUtils.createByteBuffer(4);
               depthPixelBuffer = BufferUtils.createFloatBuffer(4);
               vao = GL30.glGenVertexArrays();
               vbo = GL15.glGenBuffers();
               GL30.glBindVertexArray(vao);
               GL15.glBindBuffer(34962, vbo);
               int stride = 28;
               GL20.glVertexAttribPointer(0, 4, 5126, false, stride, 0L);
               GL20.glEnableVertexAttribArray(0);
               GL20.glVertexAttribPointer(1, 2, 5126, false, stride, 16L);
               GL20.glEnableVertexAttribArray(1);
               GL20.glVertexAttribPointer(2, 1, 5126, false, stride, 24L);
               GL20.glEnableVertexAttribArray(2);
               GL30.glBindVertexArray(0);
               textureId = Minecraft.getInstance().getTextureManager().getTexture(TEXTURE).getId();
               LOG.info("[projectmach] contrail raw shader compiled (program {}, texture {})", program, textureId);
               return true;
            }
         } catch (Throwable var3) {
            rawBroken = true;
            LOG.error("[projectmach] contrail raw shader failed", var3);
            return false;
         }
      }
   }

   private static int compile(int type, String source) {
      int shader = GL20.glCreateShader(type);
      GL20.glShaderSource(shader, source);
      GL20.glCompileShader(shader);
      if (GL20.glGetShaderi(shader, 35713) == 0) {
         throw new IllegalStateException("compile failed: " + GL20.glGetShaderInfoLog(shader));
      } else {
         return shader;
      }
   }

   private static double sizeAt(double base, double ageSec) {
      return base * Math.pow(1.0 + 0.16 * ageSec, 0.62);
   }

   private static double physicalFalloff(double distance, double reference, double range, double exponent) {
      if (distance <= reference) {
         return 1.0;
      } else {
         double spread = reference / distance;
         double nearness = Math.max(0.0, Math.min(1.0, 1.0 - distance / range));
         double edge = smoothstep(0.0, 0.25, nearness);
         return Math.pow(spread, exponent) * edge;
      }
   }

   private static double smoothstep(double edge0, double edge1, double x) {
      double t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
      return t * t * (3.0 - 2.0 * t);
   }

   private static float hash(int seed, int salt) {
      int h = seed * -1640531535 + salt * -2048144777;
      h ^= h >>> 15;
      h *= 739982445;
      h ^= h >>> 12;
      h *= 695872825;
      h ^= h >>> 15;
      return (h & 16777215) / 1.6777216E7F;
   }

   private static boolean irisShaderPackInUse() {
      if (!irisLookedUp) {
         irisLookedUp = true;

         try {
            Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object api = apiClass.getMethod("getInstance").invoke(null);
            Method method = apiClass.getMethod("isShaderPackInUse");
            irisApiInstance = api;
            irisShaderPackInUse = method;
         } catch (Throwable var4) {
            irisApiInstance = null;
            irisShaderPackInUse = null;
         }
      }

      if (irisApiInstance != null && irisShaderPackInUse != null) {
         try {
            return Boolean.TRUE.equals(irisShaderPackInUse.invoke(irisApiInstance));
         } catch (Throwable var3) {
            return false;
         }
      } else {
         return false;
      }
   }

   private static void probeIfDue(Minecraft mc, boolean emitting) {
      if (lastProbeTick < 0L || tick - lastProbeTick >= 100L) {
         lastProbeTick = tick;
         LocalPlayer player = mc.player;
         String ralt = player == null ? "-" : String.format("%.0f", radarAltitude(player));
         String groundHeight = "-";
         if (player != null) {
            BlockPos camPos = BlockPos.containing(player.getX(), player.getY(), player.getZ());
            if (mc.level != null && mc.level.hasChunkAt(camPos)) {
               groundHeight = Integer.toString(mc.level.getHeight(Types.MOTION_BLOCKING, camPos.getX(), camPos.getZ()));
            }
         }

         MachProbe.event(
            "contrail",
            "points="
               + count
               + " length="
               + String.format("%.0f", lastProbeLength)
               + " quads="
               + lastProbeQuads
               + " drawMs="
               + String.format("%.2f", lastProbeDrawMs)
               + " emit="
               + (emitting ? 1 : 0)
               + " life="
               + String.format("%.0f", lifetimeSeconds())
               + " gap="
               + String.format("%.0f", FxConfig.CONTRAIL_START_GAP.get())
               + " minAlt="
               + String.format("%.0f", FxConfig.CONTRAIL_MIN_ALTITUDE.get())
               + " occlOn="
               + (frameOccludeTerrain ? 1 : 0)
               + " dg="
               + (gpuDepthActive ? 1 : 0)
               + " occl="
               + lastProbeOccluded
               + " rt="
               + lastProbeRemotePoints
               + " dh="
               + (DhCompat.isAvailable() ? 1 : 0)
               + " dhq="
               + lastProbeDhQueries
               + " dho="
               + lastProbeDhOccluded
               + " gy="
               + (player == null ? "-" : String.format("%.0f", player.getY()))
               + " gh="
               + groundHeight
               + " ralt="
               + ralt
               + " iris="
               + (irisShaderPackInUse() ? 1 : 0)
               + " cam="
               + mc.options.getCameraType().name()
               + " drawn="
               + lastDrawnVertices
               + " err="
               + lastGlError
               + " fps="
               + mc.getFps()
         );
      }
   }

   static {
      Thread watchdog = new Thread(() -> {
         while (true) {
            try {
               Thread.sleep(2000L);
            } catch (InterruptedException var2) {
               return;
            }

            long now = System.currentTimeMillis();
            if (now - lastClientTickMs >= 8000L && now - lastHangDumpMs >= 60000L) {
               lastHangDumpMs = now;
               writeHangDump(now - lastClientTickMs);
            }
         }
      }, "projectmach-hang-watchdog");
      watchdog.setDaemon(true);
      watchdog.start();
   }

   private static final class Driven {
      final Entity entity;
      final int id;
      final boolean isGhost;
      final UUID playerId;
      long lastMs;
      double prevX;
      double prevY;
      double prevZ;
      double curX;
      double curY;
      double curZ;
      float prevYaw;
      float curYaw;
      long prevMs;
      long curMs;
      boolean hasMotion;
      final Quaternionf prevAttitude = new Quaternionf();
      final Quaternionf curAttitude = new Quaternionf();
      long prevAttitudeMs;
      long curAttitudeMs;
      boolean hasAttitude;
      boolean attitudeFlag;
      long attitudeFreshMs;
      float poseRamp;
      boolean customPosePath;
      int fxFlags;
      int flags;
      int fxStage;
      float fxThrottle;
      float fxPlume;
      float fxReveal;
      float fxCountdownProgress;
      float fxOdElapsed;
      float fxOdScale;
      float fxOdCamDist;
      float odRamp;
      final ArrayList<Vec3> odPath = new ArrayList<>();
      int chargeOrbCooldown;
      boolean passSeen;
      double passLastClosing;
      long lastBoomMs;
      float fxVelX;
      float fxVelY;
      float fxVelZ;
      float bodyYaw;
      boolean bodyYawReady;
      float moveDirYaw;
      long moveDirMs;
      float renderPlume;
      float renderReveal;
      float renderThrottle;
      long fxFreshMs;
      static final int POSE_HISTORY = 8;
      final long[] poseMs = new long[8];
      final double[] poseX = new double[8];
      final double[] poseY = new double[8];
      final double[] poseZ = new double[8];
      int poseHead;
      int poseCount;

      Driven(Entity entity, int id, boolean isGhost, UUID playerId) {
         this.entity = entity;
         this.id = id;
         this.isGhost = isGhost;
         this.playerId = playerId;
         this.lastMs = System.currentTimeMillis();
      }

      void pushPose(double x, double y, double z, long nowMs) {
         this.poseMs[this.poseHead] = nowMs;
         this.poseX[this.poseHead] = x;
         this.poseY[this.poseHead] = y;
         this.poseZ[this.poseHead] = z;
         this.poseHead = (this.poseHead + 1) % 8;
         if (this.poseCount < 8) {
            this.poseCount++;
         }
      }

      Quaternionf sampleAttitude(float bodyYaw, float frameDtSeconds) {
         long now = System.currentTimeMillis();
         boolean fresh = this.attitudeFlag && this.hasAttitude && now - this.attitudeFreshMs <= 400L;
         float target = fresh ? 1.0F : 0.0F;
         float step = frameDtSeconds / (target > this.poseRamp ? 0.28F : 0.36F);
         if (this.poseRamp < target) {
            this.poseRamp = Math.min(target, this.poseRamp + step);
         } else if (this.poseRamp > target) {
            this.poseRamp = Math.max(target, this.poseRamp - step);
         }

         if (this.poseRamp <= 0.002F) {
            this.poseRamp = 0.0F;
            return null;
         } else {
            float yawRad = (float)Math.toRadians(180.0 - bodyYaw);
            Quaternionf hover = this.customPosePath ? new Quaternionf() : new Quaternionf().rotationY(yawRad);
            Quaternionf flight = new Quaternionf();
            if (this.hasAttitude) {
               double t;
               if (this.curAttitudeMs <= this.prevAttitudeMs) {
                  t = 1.0;
               } else {
                  t = (double)(now - 75L - this.prevAttitudeMs) / (this.curAttitudeMs - this.prevAttitudeMs);
               }

               t = Math.max(0.0, Math.min(1.0, t));
               flight.set(this.prevAttitude).slerp(this.curAttitude, (float)t);
               flight.normalize();
            } else {
               flight.set(hover);
            }

            if (this.customPosePath) {
               flight.mul(new Quaternionf().rotationY((float)Math.toRadians(bodyYaw)));
            } else {
               flight.mul(new Quaternionf().rotationY((float) Math.PI));
               flight.mul(new Quaternionf().rotationX((float)Math.toRadians(-90.0)));
            }

            flight.normalize();
            return hover.slerp(flight, this.poseRamp);
         }
      }

      double[] renderPose(long nowMs) {
         double x = this.entity.getX();
         double y = this.entity.getY();
         double z = this.entity.getZ();
         float yaw = this.entity.getViewYRot(0.0F);
         if (this.hasMotion) {
            double t;
            if (this.curMs <= this.prevMs) {
               t = 1.0;
            } else {
               t = (double)(nowMs - 75L - this.prevMs) / (this.curMs - this.prevMs);
            }

            t = Math.max(0.0, Math.min(1.0, t));
            x = this.prevX + (this.curX - this.prevX) * t;
            y = this.prevY + (this.curY - this.prevY) * t;
            z = this.prevZ + (this.curZ - this.prevZ) * t;
            float deltaYaw = (this.curYaw - this.prevYaw + 540.0F) % 360.0F - 180.0F;
            yaw = this.prevYaw + deltaYaw * (float)t;
         }

         return new double[]{x, y, z, yaw};
      }

      float updateBodyYaw(float viewYaw, float frameDtSeconds) {
         if (!this.bodyYawReady) {
            this.bodyYaw = viewYaw;
            this.bodyYawReady = true;
         }

         float target = this.bodyYaw;
         long now = System.currentTimeMillis();
         if (this.moveDirMs > 0L && now - this.moveDirMs <= 250L) {
            float facing = this.moveDirYaw;
            float viewToMove = Mth.wrapDegrees(viewYaw - facing);
            float abs = Math.abs(viewToMove);
            if (abs > 95.0F && abs < 265.0F) {
               facing -= 180.0F;
            }

            target = facing;
         }

         float ticks = Mth.clamp(frameDtSeconds * 20.0F, 0.0F, 3.0F);
         float alpha = 1.0F - (float)Math.pow(0.7F, ticks);
         this.bodyYaw = this.bodyYaw + Mth.wrapDegrees(target - this.bodyYaw) * alpha;
         float headBody = Mth.wrapDegrees(viewYaw - this.bodyYaw);
         if (headBody > 50.0F) {
            this.bodyYaw += headBody - 50.0F;
         } else if (headBody < -50.0F) {
            this.bodyYaw += headBody + 50.0F;
         }

         this.bodyYaw = Mth.wrapDegrees(this.bodyYaw);
         return this.bodyYaw;
      }

      Quaternionf renderAttitude(long nowMs) {
         if (!this.hasAttitude) {
            return null;
         } else {
            double t;
            if (this.curAttitudeMs <= this.prevAttitudeMs) {
               t = 1.0;
            } else {
               t = (double)(nowMs - 75L - this.prevAttitudeMs) / (this.curAttitudeMs - this.prevAttitudeMs);
            }

            t = Math.max(0.0, Math.min(1.0, t));
            Quaternionf attitude = new Quaternionf(this.prevAttitude).slerp(this.curAttitude, (float)t);
            attitude.normalize();
            return attitude;
         }
      }

      float sampleOdRamp(float dt) {
         boolean burning = (this.fxFlags & 4) != 0;
         if (burning) {
            this.odRamp = Math.min(1.0F, this.odRamp + dt / 0.7F);
         } else {
            this.odRamp = Math.max(0.0F, this.odRamp - dt / 0.9F);
         }

         if (this.odRamp <= 0.004F) {
            this.odRamp = 0.0F;
            this.odPath.clear();
            this.fxOdElapsed = -1.0F;
         }

         return this.odRamp;
      }

      void trackOdPath(double x, double y, double z) {
         Vec3 point = new Vec3(x, y, z);
         if (!this.odPath.isEmpty()) {
            Vec3 last = this.odPath.get(this.odPath.size() - 1);
            double step = last.distanceTo(point);
            if (step > 512.0) {
               this.odPath.clear();
            } else if (step < 1.0) {
               return;
            }
         }

         this.odPath.add(point);
         double keep = 1400.0;
         double acc = 0.0;
         int cut = -1;

         for (int i = this.odPath.size() - 1; i > 0; i--) {
            acc += this.odPath.get(i).distanceTo(this.odPath.get(i - 1));
            if (acc > keep) {
               cut = i;
               break;
            }
         }

         if (cut > 0) {
            this.odPath.subList(0, cut).clear();
         }

         if (this.odPath.size() > 800) {
            this.odPath.subList(0, this.odPath.size() - 800).clear();
         }
      }

      double[] poseAt(double timeMs) {
         if (this.poseCount <= 0) {
            return null;
         } else {
            int newest = (this.poseHead - 1 + 8) % 8;
            int oldest = (this.poseHead - this.poseCount + 8) % 8;
            if (this.poseCount == 1 || timeMs >= this.poseMs[newest]) {
               return new double[]{this.poseX[newest], this.poseY[newest], this.poseZ[newest]};
            } else if (timeMs <= this.poseMs[oldest]) {
               return new double[]{this.poseX[oldest], this.poseY[oldest], this.poseZ[oldest]};
            } else {
               int segment = 0;

               for (int k = 0; k < this.poseCount - 1; k++) {
                  int a = (this.poseHead - this.poseCount + k + 8) % 8;
                  int b = (a + 1) % 8;
                  if (this.poseMs[a] <= timeMs && timeMs <= this.poseMs[b]) {
                     segment = k;
                     break;
                  }
               }

               int k2 = segment + 1;
               int k0 = Math.max(0, segment - 1);
               int k3 = Math.min(this.poseCount - 1, k2 + 1);
               double t0 = this.chronoMs(k0);
               double t1 = this.chronoMs(segment);
               double t2 = this.chronoMs(k2);
               double t3 = this.chronoMs(k3);
               double span = t2 - t1;
               if (span <= 0.0) {
                  return new double[]{this.chronoX(segment), this.chronoY(segment), this.chronoZ(segment)};
               } else {
                  double u = (timeMs - t1) / span;
                  if (u < 0.0) {
                     u = 0.0;
                  } else if (u > 1.0) {
                     u = 1.0;
                  }

                  double u2 = u * u;
                  double u3 = u2 * u;
                  double h00 = 2.0 * u3 - 3.0 * u2 + 1.0;
                  double h10 = u3 - 2.0 * u2 + u;
                  double h01 = -2.0 * u3 + 3.0 * u2;
                  double h11 = u3 - u2;
                  double g0 = t2 - t0;
                  double g1 = t3 - t1;
                  return new double[]{
                     this.hermite(this.chronoX(k0), this.chronoX(segment), this.chronoX(k2), this.chronoX(k3), t0, t1, t2, t3, g0, g1, span, h00, h10, h01, h11),
                     this.hermite(this.chronoY(k0), this.chronoY(segment), this.chronoY(k2), this.chronoY(k3), t0, t1, t2, t3, g0, g1, span, h00, h10, h01, h11),
                     this.hermite(this.chronoZ(k0), this.chronoZ(segment), this.chronoZ(k2), this.chronoZ(k3), t0, t1, t2, t3, g0, g1, span, h00, h10, h01, h11)
                  };
               }
            }
         }
      }

      private double hermite(
         double p0,
         double p1,
         double p2,
         double p3,
         double t0,
         double t1,
         double t2,
         double t3,
         double g0,
         double g1,
         double span,
         double h00,
         double h10,
         double h01,
         double h11
      ) {
         double m1 = g0 > 1.0E-6 ? (p2 - p0) / g0 * span : p2 - p1;
         double m2 = g1 > 1.0E-6 ? (p3 - p1) / g1 * span : p2 - p1;
         return h00 * p1 + h10 * m1 + h01 * p2 + h11 * m2;
      }

      private int chronoIndex(int k) {
         return (this.poseHead - this.poseCount + k + 8) % 8;
      }

      private double chronoMs(int k) {
         return this.poseMs[this.chronoIndex(k)];
      }

      private double chronoX(int k) {
         return this.poseX[this.chronoIndex(k)];
      }

      private double chronoY(int k) {
         return this.poseY[this.chronoIndex(k)];
      }

      private double chronoZ(int k) {
         return this.poseZ[this.chronoIndex(k)];
      }
   }

   public static final class RemoteFxState {
      public int entityId;
      public double x;
      public double y;
      public double z;
      public float yaw;
      public final Quaternionf attitude = new Quaternionf();
      public boolean hasAttitude;
      public int fxFlags;
      public int stage;
      public float throttle;
      public float plume;
      public float reveal;
      public double velX;
      public double velY;
      public double velZ;
      public double speed;
      public float rawPlume;
      public float rawReveal;
      public float countdownProgress;
      public float odElapsed;
      public float odScale;
      public float odCamDist;
      public float odRamp;
      public List<Vec3> odPath;
   }

   private static final class RemoteTrail {
      final double[] px = new double[8000];
      final double[] py = new double[8000];
      final double[] pz = new double[8000];
      final double[] birth = new double[8000];
      final double[] cum = new double[8000];
      final int[] seed = new int[8000];
      int head;
      int count;
      double cumulative;
      int seedCounter = 1013904242;
      long lastPacketTick;

      void append(double x, double y, double z, double birthTick) {
         double step = 0.0;
         if (this.count > 0) {
            int newest = (this.head - 1 + 8000) % 8000;
            double dx = x - this.px[newest];
            double dy = y - this.py[newest];
            double dz = z - this.pz[newest];
            step = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (step > 512.0) {
               this.head = 0;
               this.count = 0;
               this.cumulative = 0.0;
               step = 0.0;
            } else if (step < 0.25) {
               return;
            }
         }

         if (this.count == 8000) {
            this.count = 7999;
         }

         this.cumulative += step;
         this.px[this.head] = x;
         this.py[this.head] = y;
         this.pz[this.head] = z;
         this.birth[this.head] = birthTick;
         this.cum[this.head] = this.cumulative;
         this.seedCounter += -1640531527;
         this.seed[this.head] = this.seedCounter;
         this.head = (this.head + 1) % 8000;
         this.count++;
      }

      double headCumAt(double timeTicks) {
         if (this.count < 1) {
            return -1.0;
         } else {
            int newest = (this.head - 1 + 8000) % 8000;
            if (this.birth[newest] <= timeTicks) {
               return this.cum[newest];
            } else {
               int idx = newest;

               for (int walked = 0; walked < this.count && this.birth[idx] > timeTicks; walked++) {
                  idx = (idx - 1 + 8000) % 8000;
               }

               if (this.birth[idx] > timeTicks) {
                  return -1.0;
               } else {
                  int next = (idx + 1) % 8000;
                  double span = this.birth[next] - this.birth[idx];
                  double segment = this.cum[next] - this.cum[idx];
                  if (!(span <= 1.0E-6) && !(segment <= 0.0)) {
                     double f = (timeTicks - this.birth[idx]) / span;
                     if (f < 0.0) {
                        f = 0.0;
                     } else if (f > 1.0) {
                        f = 1.0;
                     }

                     return this.cum[idx] + segment * f;
                  } else {
                     return this.cum[idx];
                  }
               }
            }
         }
      }

      void prune(double nowTicks, double lifetimeTicks) {
         while (this.count > 0) {
            int oldest = (this.head - this.count + 8000) % 8000;
            int newest = (this.head - 1 + 8000) % 8000;
            boolean tooOld = nowTicks - this.birth[oldest] > lifetimeTicks;
            boolean tooLong = this.cum[newest] - this.cum[oldest] > 15000.0;
            if (tooOld || tooLong) {
               this.count--;
               continue;
            }
            break;
         }
      }
   }
}
