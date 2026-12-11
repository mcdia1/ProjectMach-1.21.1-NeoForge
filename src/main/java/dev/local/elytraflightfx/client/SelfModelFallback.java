package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.local.elytraflightfx.FxConfig;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SelfModelFallback {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static boolean renderingInternally;
   private static float flightPoseRamp;
   private static final Quaternionf lastFlightQuat = new Quaternionf();
   private static boolean hasLastFlightQuat;
   private static long flightPoseHoldUntil;
   private static final int POSE_HOLD_TICKS = 4;
   private static boolean poseBlending;
   private static boolean blendProbeActive;
   private static int blendProbeFrames;
   private static long blendProbeStartNanos;
   private static double blendProbeMaxDtMs;
   private static final float POSE_BLEND_IN_SECONDS = 0.28F;
   private static final float POSE_BLEND_OUT_SECONDS = 0.36F;
   private static long poseBlendLastFrameNanos;
   private static boolean poseBlendLiveActive;
   private static int poseBlendLiveFrames;
   private static boolean takeoverLatched;
   private static boolean logged;
   private static long fxWindowStartNanos;
   private static long fxLastFrameNanos;
   private static long fxLastFlipEventNanos;
   private static long fxLastSpinEventNanos;
   private static int fxWindowsLogged;
   private static int fxFrames;
   private static int fxRenderTicks;
   private static double fxDtSumMs;
   private static double fxDtMaxMs;
   private static double fxVisJumpMax;
   private static double fxViewJumpMax;
   private static double fxPoseJumpMax;
   private static double fxPxJumpMax;
   private static double fxBodyLagMax;
   private static int fxFlipsRealistic;
   private static int fxFlipsFlying;
   private static int fxFlipsLight;
   private static boolean fxStateInit;
   private static boolean fxLastRealistic;
   private static boolean fxLastFlying;
   private static boolean fxLastUsable;
   private static boolean fxPrevValid;
   private static int fxLastViewKey = -1;
   private static final Quaternionf fxPrevVis = new Quaternionf();
   private static final Quaternionf fxPrevView = new Quaternionf();
   private static final Quaternionf fxPrevPose = new Quaternionf();
   private static final Vector3f fxPrevScreen = new Vector3f();

   public static boolean isRenderingLocalModel() {
      return renderingInternally;
   }

   public static float poseBlendProgress() {
      return flightPoseRamp;
   }

   public static boolean isPoseBlending() {
      return poseBlending;
   }

   private static void updateBlendProbe(boolean active, boolean realistic, float deltaFrameSeconds) {
      long now = System.nanoTime();
      double frameMs = deltaFrameSeconds * 1000.0;
      if (active) {
         if (!blendProbeActive) {
            blendProbeActive = true;
            blendProbeFrames = 0;
            blendProbeStartNanos = now;
            blendProbeMaxDtMs = 0.0;
         }

         blendProbeFrames++;
         if (frameMs > blendProbeMaxDtMs) {
            blendProbeMaxDtMs = frameMs;
         }

         if (blendProbeFrames <= 24) {
            MachProbe.event(
               "pose_frame",
               "i=" + blendProbeFrames + " ramp=" + String.format(Locale.ROOT, "%.2f", flightPoseRamp) + " dt=" + String.format(Locale.ROOT, "%.0f", frameMs)
            );
         }
      } else if (blendProbeActive) {
         blendProbeActive = false;
         MachProbe.event(
            "pose_blend",
            "frames="
               + blendProbeFrames
               + " ms="
               + (now - blendProbeStartNanos) / 1000000L
               + " maxDt="
               + String.format(Locale.ROOT, "%.0f", blendProbeMaxDtMs)
               + " realistic="
               + realistic
         );
      }
   }

   private static void logBlendLive(boolean active, float target, float dt, float durationSeconds) {
      if (!active) {
         if (poseBlendLiveActive) {
            poseBlendLiveActive = false;
            poseBlendLiveFrames = 0;
            LOG.info("[projectmach] pose_anim end ramp={}", String.format(Locale.ROOT, "%.2f", flightPoseRamp));
         }
      } else {
         if (!poseBlendLiveActive) {
            poseBlendLiveActive = true;
            poseBlendLiveFrames = 0;
            LOG.info(
               "[projectmach] pose_anim start target={} duration={}s dt={}ms",
               new Object[]{String.format(Locale.ROOT, "%.2f", target), String.format(Locale.ROOT, "%.2f", durationSeconds), Math.round(dt * 1000.0F)}
            );
         }

         if (flightPoseRamp >= 0.999F) {
            poseBlendLiveFrames = 0;
         } else {
            if (++poseBlendLiveFrames % 10 == 0) {
               LOG.info(
                  "[projectmach] pose_anim f={} target={} ramp={}",
                  new Object[]{poseBlendLiveFrames, String.format(Locale.ROOT, "%.2f", target), String.format(Locale.ROOT, "%.2f", flightPoseRamp)}
               );
            }
         }
      }
   }

   private static void advancePoseRamp() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && mc.level != null) {
         long now = System.nanoTime();
         float dt = poseBlendLastFrameNanos == 0L ? 0.016F : Math.min(0.12F, Math.max(0.001F, (float)(now - poseBlendLastFrameNanos) / 1.0E9F));
         poseBlendLastFrameNanos = now;
         boolean realistic = RealisticFlight.isRealisticFlying(player);
         if (realistic) {
            Quaternionf attitude = RealisticFlight.getRenderModelRotation();
            if (attitude != null) {
               lastFlightQuat.set(attitude);
               hasLastFlightQuat = true;
            }
         }

         float target = realistic ? 1.0F : 0.0F;
         boolean blendingIn = target > flightPoseRamp;
         float blendSeconds = blendingIn ? 0.28F : 0.36F;
         float step = dt / blendSeconds;
         flightPoseRamp = blendingIn ? Math.min(target, flightPoseRamp + step) : Math.max(target, flightPoseRamp - step);
         if (flightPoseRamp < 0.002F) {
            flightPoseRamp = 0.0F;
         }

         if (flightPoseRamp == 0.0F && !realistic) {
            hasLastFlightQuat = false;
         }

         poseBlending = flightPoseRamp > 0.002F && (realistic || hasLastFlightQuat);
         updateBlendProbe(poseBlending, realistic, dt);
         logBlendLive(poseBlending, target, dt, blendSeconds);
      }
   }

   public static boolean suppressVanillaRender(Entity entity) {
      if (renderingInternally) {
         return false;
      } else {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player == null || entity != mc.player) {
            return false;
         } else if (mc.options.getCameraType().isFirstPerson()) {
            return false;
         } else if (Stage3Sequence.isBurning()) {
            return true;
         } else {
            return Stage3Sequence.getState() == 1 ? true : shouldTakeOver(mc);
         }
      }
   }

   private static boolean shouldTakeOver(Minecraft mc) {
      LocalPlayer player = mc.player;
      if (player != null && mc.level != null) {
         boolean chunkMissing = !clientChunkUsable(mc, player.blockPosition().getX() >> 4, player.blockPosition().getZ() >> 4);
         boolean culled = !player.shouldRender(
            mc.gameRenderer.getMainCamera().getPosition().x, mc.gameRenderer.getMainCamera().getPosition().y, mc.gameRenderer.getMainCamera().getPosition().z
         );
         boolean flightish = player.isFallFlying() || ElytraPhysics.isHovering(player) || ChunkSkip.isSkipping() || ChunkSkip.shouldSuppressMovement();
         if (flightish || chunkMissing || culled) {
            takeoverLatched = true;
         } else if (player.onGround() && !player.isFallFlying()) {
            takeoverLatched = false;
            flightPoseRamp = 0.0F;
            hasLastFlightQuat = false;
            flightPoseHoldUntil = 0L;
            poseBlending = false;
         }

         return takeoverLatched || chunkMissing || culled;
      } else {
         return false;
      }
   }

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_ENTITIES) {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player != null && mc.level != null && mc.options != null) {
            if (!mc.options.getCameraType().isFirstPerson()) {
               float wire = Stage3Sequence.modelWireProgress(event.getPartialTick().getGameTimeDeltaPartialTick(false));
               boolean disintegrating = wire >= 0.0F;
               if (disintegrating || !Stage3Sequence.modelHidden(event.getPartialTick().getGameTimeDeltaPartialTick(false))) {
                  if (suppressVanillaRender(player)) {
                     Vec3 camera = event.getCamera().getPosition();
                     Vec3 position = player.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false));
                     PoseStack poseStack = event.getPoseStack();
                     BufferSource buffers = mc.renderBuffers().bufferSource();
                     EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
                     int packedLight = packedLight(mc, player.blockPosition());
                     float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
                     double dx = position.x - camera.x;
                     double dy = position.y - camera.y;
                     double dz = position.z - camera.z;
                     fxTrackFrameState(mc, player);
                     Matrix4f baseMatrix = new Matrix4f(event.getModelViewMatrix()).mul(poseStack.last().pose());
                     Quaternionf appliedQuat = null;
                     Quaternionf netQuat = null;
                     float bodyYawSmooth = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
                     fxNoteBodyYaw(bodyYawSmooth, player.yBodyRot);
                     boolean realisticNow = RealisticFlight.isRealisticFlying(player);
                     if (realisticNow) {
                        if (RealisticFlight.isYsmModelHandled()) {
                           appliedQuat = RealisticFlight.getYsmModelRotation(bodyYawSmooth);
                           netQuat = new Quaternionf(appliedQuat).mul(new Quaternionf().rotationY((float)Math.toRadians(180.0F - bodyYawSmooth)));
                        } else {
                           appliedQuat = RealisticFlight.getRenderModelRotation();
                        }

                        if (appliedQuat != null) {
                           lastFlightQuat.set(appliedQuat);
                           hasLastFlightQuat = true;
                           flightPoseHoldUntil = (mc.level == null ? 0L : mc.level.getGameTime()) + 4L;
                        }
                     } else if (hasLastFlightQuat
                        && flightPoseRamp > 0.002F
                        && ElytraPhysics.ownsLimbAnimation(player)
                        && (mc.level == null ? 0L : mc.level.getGameTime()) < flightPoseHoldUntil) {
                        appliedQuat = new Quaternionf(lastFlightQuat);
                     }

                     ModelShakeProbe.beginFrame(mc.level.getGameTime() * 2000L + (long)(partialTick * 1000.0F));
                     MultiBufferSource modelBuffers = buffers;
                     if (disintegrating) {
                        Quaternionf worldToModel = appliedQuat == null ? null : new Quaternionf(appliedQuat).conjugate();
                        Vector3f modelUp = new Vector3f(0.0F, 1.0F, 0.0F);
                        if (appliedQuat != null) {
                           modelUp.rotate(appliedQuat);
                        }

                        SelfModelWire.begin(wire, event.getModelViewMatrix(), worldToModel, modelUp, dx, dy, dz);
                        modelBuffers = SelfModelWire.wrap(buffers);
                     }

                     modelBuffers = ModelShakeProbe.wrap(modelBuffers);
                     renderingInternally = true;

                     try {
                        Quaternionf flightQuat = appliedQuat;
                        if (appliedQuat == null && hasLastFlightQuat && flightPoseRamp > 0.002F) {
                           flightQuat = lastFlightQuat;
                        }

                        Quaternionf hoverQuat = RealisticFlight.isYsmModelHandled()
                           ? new Quaternionf()
                           : new Quaternionf().rotationY((float)Math.toRadians(180.0F - bodyYawSmooth));
                        boolean proneTip = !RealisticFlight.isYsmModelHandled() || RealisticFlight.isYsmPronePose();
                        Quaternionf endQuat = flightQuat;
                        if (flightQuat != null && proneTip) {
                           endQuat = new Quaternionf(flightQuat).mul(Axis.XP.rotationDegrees(-90.0F));
                        }

                        boolean poseVisible = flightQuat != null && flightPoseRamp > 0.002F;
                        Quaternionf poseQuat = poseVisible ? new Quaternionf(hoverQuat).slerp(endQuat, flightPoseRamp) : null;
                        if (player.tickCount % 10 == 0) {
                           MachProbe.event(
                              "model_pass",
                              "vanilla="
                                 + !RealisticFlight.isYsmModelHandled()
                                 + " realistic="
                                 + realisticNow
                                 + " quat="
                                 + (poseQuat != null)
                                 + " ramp="
                                 + String.format(Locale.ROOT, "%.2f", flightPoseRamp)
                                 + " speed="
                                 + String.format(Locale.ROOT, "%.2f", player.getDeltaMovement().length())
                                 + " pose="
                                 + player.getPose()
                                 + " fall="
                                 + player.isFallFlying()
                           );
                        }

                        poseStack.pushPose();
                        if (poseQuat != null) {
                           poseStack.translate(dx, dy, dz);
                           poseStack.mulPose(poseQuat);
                           poseStack.translate(-dx, -dy, -dz);
                        }

                        float savedXRot = player.getXRot();
                        float savedXRotOld = player.xRotO;
                        float savedHeadYaw = player.yHeadRot;
                        float savedHeadYawOld = player.yHeadRotO;
                        float savedBodyYaw = player.yBodyRot;
                        float savedBodyYawOld = player.yBodyRotO;
                        boolean fieldsPatched = false;
                        if (RealisticFlight.isRealisticFlying(player) && FxConfig.SPEC.isLoaded()) {
                           float bodyYawNow = Float.isNaN(bodyYawSmooth)
                              ? Mth.rotLerp(event.getPartialTick().getGameTimeDeltaPartialTick(false), player.yBodyRotO, player.yBodyRot)
                              : bodyYawSmooth;
                           player.yBodyRot = bodyYawNow;
                           player.yBodyRotO = bodyYawNow;
                           if ((Boolean)FxConfig.MANEUVER_HEAD_FREEZE_YAW.get()) {
                              player.yHeadRot = bodyYawNow;
                              player.yHeadRotO = bodyYawNow;
                           }

                           double headLimit = (Double)FxConfig.MANEUVER_HEAD_PITCH_LIMIT.get();
                           if (headLimit < 89.0) {
                              float lim = (float)headLimit;
                              player.setXRot(Mth.clamp(player.getXRot(), -lim, lim));
                              player.xRotO = Mth.clamp(player.xRotO, -lim, lim);
                           }

                           fieldsPatched = true;
                        }

                        try {
                           dispatcher.render(player, dx, dy, dz, player.getViewYRot(partialTick), partialTick, poseStack, modelBuffers, packedLight);
                        } finally {
                           if (fieldsPatched) {
                              player.setXRot(savedXRot);
                              player.xRotO = savedXRotOld;
                              player.yHeadRot = savedHeadYaw;
                              player.yHeadRotO = savedHeadYawOld;
                              player.yBodyRot = savedBodyYaw;
                              player.yBodyRotO = savedBodyYawOld;
                           }
                        }

                        poseStack.popPose();
                        ModelShakeProbe.finishFrame(player, dx, dy, dz);
                        if (poseQuat != null) {
                           fxSample(mc, player, baseMatrix, dx, dy, dz, poseQuat, netQuat);
                        }
                     } finally {
                        renderingInternally = false;
                        SelfModelWire.endCapture();
                     }

                     buffers.endBatch();
                     AfterburnerFx.capturePilotDepth(mc, partialTick);
                     if (disintegrating) {
                        SelfModelWire.draw(partialTick, mc.level == null ? 0.0 : mc.level.getGameTime());
                     }

                     if (!logged) {
                        logged = true;
                        LOG.info("[projectmach] model takeover engaged");
                     }
                  }
               }
            }
         }
      }
   }

   private static int packedLight(Minecraft mc, BlockPos pos) {
      if (clientChunkUsable(mc, pos.getX() >> 4, pos.getZ() >> 4)) {
         return LevelRenderer.getLightColor(mc.level, pos);
      } else {
         int skyDarken = mc.level.getSkyDarken();
         int sky = Math.max(0, 15 - skyDarken * 15 / 11);
         return LightTexture.pack(0, sky);
      }
   }

   private static boolean clientChunkUsable(Minecraft mc, int chunkX, int chunkZ) {
      LevelChunk chunk = mc.level.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
      return chunk != null && chunk.getHighestFilledSectionIndex() >= 0;
   }

   @SubscribeEvent
   public void onRenderTickPre(RenderFrameEvent.Pre event) {
      fxRenderTicks++;
   }

   @SubscribeEvent
   public void onRenderTickPost(RenderFrameEvent.Post event) {
      advancePoseRamp();
   }

   private static void fxTrackFrameState(Minecraft mc, LocalPlayer player) {
      boolean realistic = RealisticFlight.isRealisticFlying(player);
      boolean flying = player.isFallFlying();
      boolean usable = clientChunkUsable(mc, player.blockPosition().getX() >> 4, player.blockPosition().getZ() >> 4);
      if (fxStateInit) {
         if (realistic != fxLastRealistic) {
            fxFlipsRealistic++;
            fxFlipEvent(mc, player, "realistic", realistic);
         }

         if (flying != fxLastFlying) {
            fxFlipsFlying++;
            fxFlipEvent(mc, player, "fallflying", flying);
         }

         if (usable != fxLastUsable) {
            fxFlipsLight++;
         }
      }

      fxStateInit = true;
      fxLastRealistic = realistic;
      fxLastFlying = flying;
      fxLastUsable = usable;
   }

   private static void fxFlipEvent(Minecraft mc, LocalPlayer player, String name, boolean value) {
      long now = System.nanoTime();
      if (now - fxLastFlipEventNanos >= 200000000L) {
         fxLastFlipEventNanos = now;
         MachProbe.event(
            "modelfx_flip",
            name
               + "="
               + value
               + " view="
               + (mc.options == null ? "?" : mc.options.getCameraType())
               + " unit="
               + RealisticFlight.probeWearingFlag(player)
               + " flying="
               + player.isFallFlying()
               + " y="
               + String.format("%.1f", player.getY())
               + " speed="
               + String.format("%.2f", player.getDeltaMovement().length())
               + " onGround="
               + player.onGround()
         );
      }
   }

   private static void fxNoteBodyYaw(float usedBodyYaw, float rawBodyYaw) {
      double lag = Math.abs(Mth.wrapDegrees(usedBodyYaw - rawBodyYaw));
      fxBodyLagMax = Math.max(fxBodyLagMax, lag);
   }

   private static double fxAngle(Quaternionf a, Quaternionf b) {
      float dot = Math.abs(a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w);
      return Math.toDegrees(2.0 * Math.acos(Math.min(1.0, (double)dot)));
   }

   private static void fxSample(Minecraft mc, LocalPlayer player, Matrix4f baseMatrix, double dx, double dy, double dz, Quaternionf poseQ, Quaternionf netQ) {
      long now = System.nanoTime();
      if (fxWindowStartNanos == 0L) {
         fxWindowStartNanos = now;
      }

      double dt = fxLastFrameNanos == 0L ? 0.0 : (now - fxLastFrameNanos) / 1000000.0;
      fxLastFrameNanos = now;
      fxFrames++;
      if (dt > 0.0 && dt < 1000.0) {
         fxDtSumMs += dt;
         fxDtMaxMs = Math.max(fxDtMaxMs, dt);
      }

      Quaternionf viewQ = new Quaternionf();
      new Matrix3f(baseMatrix).getNormalizedRotation(viewQ);
      Quaternionf vis = new Quaternionf(viewQ).mul(netQ == null ? poseQ : netQ);
      Vector4f point = new Vector4f((float)dx, (float)dy, (float)dz, 1.0F);
      baseMatrix.transform(point);
      double depth = -point.z;
      int width = mc.getWindow().getWidth();
      int height = mc.getWindow().getHeight();
      double tanHalf = Math.tan(Math.toRadians(((Integer)mc.options.fov().get()).doubleValue()) * 0.5);
      double aspect = (double)width / Math.max(1, height);
      Vector3f screen;
      if (depth > 0.05 && tanHalf > 0.05) {
         double ndcX = point.x / (depth * tanHalf * aspect);
         double ndcY = point.y / (depth * tanHalf);
         screen = new Vector3f((float)(ndcX * 0.5 * width), (float)(ndcY * 0.5 * height), 0.0F);
      } else {
         screen = new Vector3f(0.0F, 0.0F, -1.0F);
      }

      CameraType camType = mc.options == null ? null : mc.options.getCameraType();
      int viewKey = (CameraController.getMode() + 1) * 10 + (camType == null ? 0 : camType.ordinal());
      if (fxPrevValid && viewKey == fxLastViewKey && screen.z > -0.5F && fxPrevScreen.z > -0.5F) {
         double pxJump = Math.hypot(screen.x - fxPrevScreen.x, screen.y - fxPrevScreen.y);
         double visJump = fxAngle(vis, fxPrevVis);
         double viewJump = fxAngle(viewQ, fxPrevView);
         double poseJump = fxAngle(poseQ, fxPrevPose);
         if (pxJump < 5000.0) {
            fxPxJumpMax = Math.max(fxPxJumpMax, pxJump);
         }

         if (visJump < 180.0) {
            fxVisJumpMax = Math.max(fxVisJumpMax, visJump);
         }

         if (viewJump < 180.0) {
            fxViewJumpMax = Math.max(fxViewJumpMax, viewJump);
         }

         if (poseJump < 180.0) {
            fxPoseJumpMax = Math.max(fxPoseJumpMax, poseJump);
         }

         if (visJump > 2.0 && now - fxLastSpinEventNanos > 100000000L) {
            fxLastSpinEventNanos = now;
            MachProbe.event(
               "modelfx_spin",
               "visJump="
                  + fx(visJump)
                  + " viewJump="
                  + fx(viewJump)
                  + " poseJump="
                  + fx(poseJump)
                  + " px="
                  + fx(pxJump)
                  + " camYaw="
                  + fx(mc.gameRenderer.getMainCamera().getYRot())
                  + " camPitch="
                  + fx(mc.gameRenderer.getMainCamera().getXRot())
                  + " camRoll="
                  + fx(RealisticFlight.getViewRoll())
                  + " playerYaw="
                  + fx(player.getYRot())
                  + " playerPitch="
                  + fx(player.getXRot())
                  + " view="
                  + camType
            );
         }
      }

      fxPrevVis.set(vis);
      fxPrevView.set(viewQ);
      fxPrevPose.set(poseQ);
      fxPrevScreen.set(screen);
      fxPrevValid = true;
      fxLastViewKey = viewKey;
      if (now - fxWindowStartNanos >= 2000000000L && fxWindowsLogged <= 900) {
         fxWindowsLogged++;
         String detail = "frames="
            + fxFrames
            + " ticks="
            + fxRenderTicks
            + " dtAvg="
            + fx(fxDtSumMs / Math.max(1, fxFrames))
            + " dtMax="
            + fx(fxDtMaxMs)
            + " visJump="
            + fx(fxVisJumpMax)
            + " viewJump="
            + fx(fxViewJumpMax)
            + " poseJump="
            + fx(fxPoseJumpMax)
            + " pxJump="
            + fx(fxPxJumpMax)
            + " bodyLag="
            + fx(fxBodyLagMax)
            + " flipsR="
            + fxFlipsRealistic
            + " flipsF="
            + fxFlipsFlying
            + " flipsLight="
            + fxFlipsLight
            + " ysm="
            + (RealisticFlight.isYsmModelHandled() ? 1 : 0)
            + " view="
            + camType;
         MachProbe.event("modelfx", detail);
         if (fxVisJumpMax > 2.0 || fxPxJumpMax > 2.0) {
            MachProbe.event("modelfx_jump", detail);
         }

         fxWindowStartNanos = now;
         fxFrames = 0;
         fxRenderTicks = 0;
         fxDtSumMs = 0.0;
         fxDtMaxMs = 0.0;
         fxVisJumpMax = 0.0;
         fxViewJumpMax = 0.0;
         fxPoseJumpMax = 0.0;
         fxPxJumpMax = 0.0;
         fxBodyLagMax = 0.0;
         fxFlipsRealistic = 0;
         fxFlipsFlying = 0;
         fxFlipsLight = 0;
      }
   }

   private static String fx(double value) {
      return String.format("%.2f", value);
   }
}
