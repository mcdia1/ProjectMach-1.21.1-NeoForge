package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderGuiEvent.Post;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

public final class CameraController {
   private static final int FLYBY_REARM_KEY = 88;
   private static boolean flybyRearmWasDown;
   public static final int OFF = 0;
   public static final int SHOULDER = 1;
   public static final int CHASE = 2;
   public static final int FLYBY = 3;
   private static final String[] NAMES = new String[]{"关闭", "越肩视角", "追逐视角", "飞跃视角"};
   private static int mode = 0;
   private static boolean freeLook;
   private static float freeYaw;
   private static float freePitch;
   private static Vec3 flybyPrevPos;
   private static Vec3 flybyPos;
   private static Vec3 flybyAxis = new Vec3(0.0, 0.0, 1.0);
   private static int flybyTicks;
   private static int flybyMaxTicks = 400;
   private static boolean flybyPassed;
   private static boolean flybyWasBoosting;
   private static int flybyPostBoostTicks;
   private static Vec3 chaseSmoothPos;
   private static Vec3 chaseSmoothLook;
   private static long lastFrameNanos;
   private static float fovSmooth = Float.NaN;
   private static float fovLastApplied = Float.NaN;
   private static long fovLastNanos;
   private static double distanceZoom = 1.0;
   private static int noticeTicks;
   private static String noticeText = "";
   private static boolean editOrbit;
   private static final ResourceLocation CROSSHAIR_SPRITE = ResourceLocation.withDefaultNamespace("hud/crosshair");
   private static double buzzPhaseA;
   private static double buzzPhaseB;
   private static double buzzPhaseC;
   private static long buzzLastNanos;

   public static double distanceZoom() {
      return distanceZoom;
   }

   private static void nudgeDistance(boolean closer) {
      distanceZoom = closer ? Math.max(0.12, distanceZoom / 1.12) : Math.min(12.0, distanceZoom * 1.12);
      showNotice(String.format("相机距离 %.2f×", distanceZoom));
   }

   public static int getMode() {
      return mode;
   }

   public static boolean isActive() {
      return mode != 0;
   }

   public static boolean isFlybyActive() {
      return mode == 3;
   }

   public static String modeName() {
      if (mode != 0) {
         return NAMES[Math.max(0, Math.min(NAMES.length - 1, mode))];
      } else {
         Minecraft mc = Minecraft.getInstance();
         if (mc.options == null) {
            return "第一人称";
         } else {
            return switch (mc.options.getCameraType()) {
               case FIRST_PERSON -> "第一人称";
               case THIRD_PERSON_BACK -> "第三人称背面";
               case THIRD_PERSON_FRONT -> "第三人称正面";
               default -> throw new IncompatibleClassChangeError();
            };
         }
      }
   }

   public static String modeHint() {
      return switch (mode) {
         case 1, 2 -> "按 V 切换视角 · 按住 Alt 自由观看";
         case 3 -> "按 V 切换视角 · X 重新架设镜头";
         default -> "按 V 切换视角";
      };
   }

   public static boolean captureTurn(Entity entity, double yawDelta, double pitchDelta) {
      Minecraft mc = Minecraft.getInstance();
      if (mode != 1 && mode != 2) {
         return false;
      } else if (BorderDash.isLocked()) {
         return false;
      } else if (entity == mc.player && altDown()) {
         freeLook = true;
         freeYaw += (float)(yawDelta * 0.15);
         freePitch = (float)Math.max(-89.0, Math.min(89.0, (double)(freePitch + (float)(pitchDelta * 0.15))));
         return true;
      } else {
         return false;
      }
   }

   public static boolean isOrbitActive() {
      return editOrbit || (mode == 1 || mode == 2) && freeLook && altDown() && !BorderDash.isLocked();
   }

   public static void setEditOrbit(boolean on, float yaw, float pitch) {
      editOrbit = on;
      freeLook = on;
      freeYaw = yaw;
      freePitch = pitch;
   }

   public static void nudgeEditOrbit(float dYaw, float dPitch) {
      freeYaw += dYaw;
      freePitch = (float)Math.max(-89.0, Math.min(89.0, (double)(freePitch + dPitch)));
   }

   public static boolean isFreeLooking() {
      return isOrbitActive();
   }

   private static boolean altDown() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getWindow() == null) {
         return false;
      } else {
         long window = mc.getWindow().getWindow();
         return InputConstants.isKeyDown(window, 342) || InputConstants.isKeyDown(window, 346);
      }
   }

   private static boolean wearingUnit() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null && ElytraPhysics.wearingUnit(mc.player);
   }

   private static boolean cinematicAllowed() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null && mc.player.isFallFlying();
   }

   private static void fallBackFromCinematic() {
      if (mode == 2 || mode == 3) {
         setMode(1);
      }
   }

   public static double[] computeCamera(Camera camera, Entity entity, float partialTicks) {
      if (entity instanceof LocalPlayer player && player == Minecraft.getInstance().player) {
         boolean realistic = RealisticFlight.isRealisticFlying(player);
         if (mode == 0 && !realistic) {
            return null;
         } else {
            if (realistic) {
               RealisticFlight.ensureRenderAttitude();
            }

            if (!wearingUnit()) {
               return null;
            } else {
               Minecraft mc = Minecraft.getInstance();
               if (mc.level == null) {
                  return null;
               } else if (mc.options.getCameraType().isFirstPerson()) {
                  return null;
               } else {
                  Vec3 eye = player.getEyePosition(partialTicks);
                  float frameYaw = player.getViewYRot(partialTicks);
                  float framePitch = player.getViewXRot(partialTicks);
                  Vec3 forward = new Vec3(-Math.sin(Math.toRadians(frameYaw)), 0.0, Math.cos(Math.toRadians(frameYaw)));
                  Vec3 right = new Vec3(Math.cos(Math.toRadians(frameYaw)), 0.0, Math.sin(Math.toRadians(frameYaw)));
                  Vec3 up = new Vec3(0.0, 1.0, 0.0);
                  Vec3 viewBasis = realistic ? RealisticFlight.getAircraftForward() : viewDirection(player, framePitch);
                  Vec3 rightBasis = realistic ? RealisticFlight.getAircraftRight() : right;
                  switch (mode) {
                     case 0: {
                        if (!realistic) {
                           return null;
                        }

                        boolean frontView = mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT;
                        Vec3 pos = frontView
                           ? eye.add(RealisticFlight.getAircraftForward().scale(4.0))
                           : eye.subtract(RealisticFlight.getAircraftForward().scale(4.0));
                        return lookAngles(pos, eye);
                     }
                     case 1: {
                        double distance = config(FxConfig.CAMERA_SHOULDER_DISTANCE, 4.0) * distanceZoom;
                        double side = config(FxConfig.CAMERA_SHOULDER_SIDE, 1.1) * Math.min(2.0, distanceZoom);
                        double height = config(FxConfig.CAMERA_SHOULDER_HEIGHT, 0.7) * distanceZoom;
                        if (isOrbitActive()) {
                           Vec3 dir = freeDirection(player.getYRot(), player.getXRot(), freeYaw, freePitch);
                           Vec3 pos = eye.subtract(dir.scale(distance)).add(up.scale(height));
                           return lookAngles(pos, eye);
                        }

                        Vec3 pos = eye.subtract(viewBasis.scale(distance)).add(rightBasis.scale(side)).add(up.scale(height));
                        return buzz(new double[]{pos.x, pos.y, pos.z, frameYaw, framePitch});
                     }
                     case 2: {
                        if (onFoot(player)) {
                           chaseSmoothPos = null;
                           chaseSmoothLook = null;
                           double walkDistance = Math.max(2.0, config(FxConfig.CAMERA_CHASE_DISTANCE, 4.0) * distanceZoom);
                           return groundCamera(mc, eye, viewBasis, walkDistance, 0.0, rightBasis);
                        } else {
                           Vec3 velocity = player.getDeltaMovement();
                           Vec3 dir = velocity.lengthSqr() > 0.01 ? velocity.normalize() : forward;
                           double distance = (Math.min(config(FxConfig.CAMERA_CHASE_DISTANCE, 4.0), 4.5) + Math.min(1.5, velocity.length() * 0.25))
                              * distanceZoom;
                           double height = Math.min(config(FxConfig.CAMERA_CHASE_HEIGHT, 1.2), 1.6) * distanceZoom;
                           if (isOrbitActive()) {
                              Vec3 freeDir = freeDirection(player.getYRot(), player.getXRot(), freeYaw, freePitch);
                              Vec3 pos = eye.subtract(freeDir.scale(distance)).add(up.scale(height));
                              return lookAngles(pos, eye);
                           } else {
                              Vec3 targetPos = eye.subtract(dir.scale(distance)).add(up.scale(height));
                              Vec3 targetLook = eye.add(dir.scale(6.0)).add(up.scale(0.8));
                              double smooth = Math.max(0.0, Math.min(1.0, config(FxConfig.CAMERA_CHASE_SMOOTH, 0.45)));
                              double dt = frameDelta();
                              double tau = 0.04 + smooth * 0.12;
                              double alpha = smooth >= 0.999 ? 1.0 : 1.0 - Math.exp(-dt / Math.max(0.01, tau));
                              Vec3 targetOffset = targetPos.subtract(eye);
                              Vec3 targetLookOffset = targetLook.subtract(eye);
                              if (chaseSmoothPos != null && chaseSmoothLook != null) {
                                 chaseSmoothPos = chaseSmoothPos.add(targetOffset.subtract(chaseSmoothPos).scale(alpha));
                                 chaseSmoothLook = chaseSmoothLook.add(targetLookOffset.subtract(chaseSmoothLook).scale(alpha));
                              } else {
                                 chaseSmoothPos = targetOffset;
                                 chaseSmoothLook = targetLookOffset;
                              }

                              return lookAngles(eye.add(chaseSmoothPos), eye.add(chaseSmoothLook));
                           }
                        }
                     }
                     case 3: {
                        if (onFoot(player)) {
                           flybyPos = null;
                           flybyPrevPos = null;
                           double walkDistance = Math.max(2.0, 4.2 * distanceZoom);
                           return groundCamera(mc, eye, viewBasis, walkDistance, 0.9 * distanceZoom, rightBasis);
                        }

                        if (flybyPos == null) {
                           beginFlybyFollow(eye, player.getDeltaMovement(), viewDirection(player), right, up);
                        }

                        Vec3 cameraPos = flybyPrevPos == null ? flybyPos : flybyPrevPos.add(flybyPos.subtract(flybyPrevPos).scale(partialTicks));
                        return lookAngles(flybyTerrainSafe(mc, cameraPos), eye);
                     }
                     default:
                        return null;
                  }
               }
            }
         }
      } else {
         return null;
      }
   }

   private static Vec3 freeDirection(float playerYaw, float basePitch, float yawOffset, float pitchOffset) {
      float yaw = (float)Math.toRadians(playerYaw + yawOffset);
      float pitchRad = (float)Math.toRadians(Math.max(-88.0F, Math.min(88.0F, basePitch + pitchOffset)));
      return new Vec3(-Math.sin(yaw) * Math.cos(pitchRad), -Math.sin(pitchRad), Math.cos(yaw) * Math.cos(pitchRad));
   }

   private static Vec3 viewDirection(LocalPlayer player) {
      return viewDirection(player, player.getXRot());
   }

   private static Vec3 viewDirection(LocalPlayer player, float pitchDeg) {
      float yaw = (float)Math.toRadians(player.getYRot());
      float pitch = (float)Math.toRadians(pitchDeg);
      return new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
   }

   private static Vec3 flightAxis(Vec3 velocity, Vec3 fallbackForward) {
      return velocity.lengthSqr() > 0.25 ? velocity.normalize() : fallbackForward;
   }

   private static Vec3 flybyTerrainSafe(Minecraft mc, Vec3 cameraPos) {
      if (mc.level == null) {
         return cameraPos;
      } else {
         int bx = Mth.floor(cameraPos.x);
         int bz = Mth.floor(cameraPos.z);
         BlockPos column = new BlockPos(bx, 0, bz);
         if (!mc.level.hasChunkAt(column)) {
            return cameraPos;
         } else {
            double surface = isNether(mc) ? netherColumnTop(mc, bx, bz, cameraPos.y) : mc.level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
            if (Double.isNaN(surface)) {
               return cameraPos;
            } else {
               double y = cameraPos.y;
               double minY = surface + 1.25;
               if (y < minY) {
                  y = minY;
               }

               for (int i = 0; i < 8; i++) {
                  BlockPos probe = new BlockPos(bx, Mth.floor(y + 0.2), bz);
                  if (!mc.level.getBlockState(probe).blocksMotion()) {
                     break;
                  }

                  y += 0.5;
               }

               return new Vec3(cameraPos.x, y, cameraPos.z);
            }
         }
      }
   }

   private static boolean isNether(Minecraft mc) {
      return mc.level != null && mc.level.dimension() == Level.NETHER;
   }

   private static double netherColumnTop(Minecraft mc, int bx, int bz, double fromY) {
      if (mc.level == null) {
         return Double.NaN;
      } else {
         int minY = mc.level.getMinBuildHeight();
         int maxY = mc.level.getMaxBuildHeight() - 1;
         int start = Math.max(minY, Math.min(maxY, Mth.floor(fromY)));

         for (int y = start; y >= minY; y--) {
            BlockPos pos = new BlockPos(bx, y, bz);
            if (!mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty()) {
               return y + 1.0;
            }
         }

         return Double.NaN;
      }
   }

   private static boolean onFoot(LocalPlayer player) {
      return player.onGround() && !player.isFallFlying();
   }

   private static double[] groundCamera(Minecraft mc, Vec3 eye, Vec3 view, double distance, double side, Vec3 right) {
      Vec3 pos = eye.subtract(view.scale(distance));
      if (side != 0.0) {
         pos = pos.add(right.scale(side));
      }

      return lookAngles(flybyTerrainSafe(mc, pos), eye.add(view.scale(8.0)));
   }

   private static void beginFlybyFollow(Vec3 eye, Vec3 velocity, Vec3 forward, Vec3 right, Vec3 up) {
      Vec3 sideAxis = forward.cross(up);
      if (sideAxis.lengthSqr() < 1.0E-4) {
         sideAxis = right;
      } else {
         sideAxis = sideAxis.normalize();
      }

      double distance = Math.max(16.0, config(FxConfig.CAMERA_FLYBY_DISTANCE, 40.0));
      double side = Math.max(6.0, distance * 0.18);
      double height = Math.max(3.0, distance * 0.1);
      flybyAxis = forward;
      flybyPrevPos = eye.add(forward.scale(distance)).add(sideAxis.scale(side)).add(up.scale(height));
      flybyPos = flybyPrevPos;
      flybyTicks = 0;
      flybyPassed = false;
      flybyWasBoosting = false;
      flybyPostBoostTicks = 0;
      fovSmooth = Float.NaN;
      fovLastNanos = 0L;
      double slow = Math.max(0.5, Math.min(0.999, config(FxConfig.CAMERA_FLYBY_SLOW, 0.97)));
      computeFlybyLifetime(distance, slow);
      MachProbe.event("camera_flyby_follow", String.format("side=%.1f height=%.1f", side, height));
   }

   private static void computeFlybyLifetime(double distance, double slow) {
      double speed = playerSpeed();
      double relativeSpeed = Math.max(0.4, speed * (1.0 - slow));
      double seconds = (distance + 160.0) / (relativeSpeed * 20.0);
      seconds = Math.max(6.0, Math.min(12.0, seconds));
      flybyMaxTicks = (int)(seconds * 20.0);
   }

   private static double playerSpeed() {
      LocalPlayer player = Minecraft.getInstance().player;
      return player == null ? 0.0 : player.getDeltaMovement().length();
   }

   @SubscribeEvent
   public void onComputeFov(ComputeFov event) {
      if (mode == 3) {
         Minecraft pausedCheck = Minecraft.getInstance();
         if (!pausedCheck.isPaused() && pausedCheck.screen == null) {
            LocalPlayer player = pausedCheck.player;
            if (player != null) {
               Vec3 camera = event.getCamera().getPosition();
               Vec3 eye = player.getEyePosition((float)event.getPartialTick());
               double distance = camera.distanceTo(eye);
               if (!(distance < 0.5)) {
                  if (!player.onGround() || player.isFallFlying()) {
                     Vec3 velocity = player.getDeltaMovement();
                     Vec3 axis = flightAxis(velocity, flybyAxis);
                     double axial = axis.dot(camera.subtract(eye));
                     boolean zoomPhase = axial < 18.0;
                     double base = event.getFOV();
                     double target = base;
                     if (zoomPhase) {
                        double fraction = 0.22;
                        double telephoto = Math.toDegrees(2.0 * Math.atan(1.8 / (2.0 * distance * fraction)));
                        target = Math.max(12.0, Math.min(base, telephoto));
                     }

                     long now = System.nanoTime();
                     double dt = fovLastNanos == 0L ? 0.05 : (now - fovLastNanos) / 1.0E9;
                     fovLastNanos = now;
                     dt = Math.max(0.001, Math.min(0.2, dt));
                     if (Float.isNaN(fovSmooth)) {
                        fovSmooth = (float)target;
                     } else {
                        double alpha = 1.0 - Math.exp(-dt / 0.45);
                        fovSmooth = fovSmooth + (float)((target - fovSmooth) * alpha);
                     }

                     float applied = (float)Math.max(12.0, Math.min(base, (double)fovSmooth));
                     event.setFOV(applied);
                     fovLastApplied = applied;
                  }
               }
            }
         } else {
            if (!Float.isNaN(fovLastApplied)) {
               event.setFOV(fovLastApplied);
            }
         }
      }
   }

   @SubscribeEvent
   public void onRenderGui(Post event) {
      if (mode == 1) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.options != null && !mc.options.hideGui && mc.screen == null) {
            if (mc.player.isFallFlying()) {
               boolean hideInFlight = !FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.HIDE_CROSSHAIR_IN_FLIGHT.get();
               if (hideInFlight) {
                  return;
               }
            }

            GuiGraphics hud = event.getGuiGraphics();
            int width = mc.getWindow().getGuiScaledWidth();
            int height = mc.getWindow().getGuiScaledHeight();
            RenderSystem.blendFuncSeparate(SourceFactor.ONE_MINUS_DST_COLOR, DestFactor.ONE_MINUS_SRC_COLOR, SourceFactor.ONE, DestFactor.ZERO);
            hud.blitSprite(CROSSHAIR_SPRITE, (width - 15) / 2, (height - 15) / 2, 15, 15);
            RenderSystem.defaultBlendFunc();
         }
      }
   }

   private static double[] lookAngles(Vec3 pos, Vec3 look) {
      double dx = look.x - pos.x;
      double dy = look.y - pos.y;
      double dz = look.z - pos.z;
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      float yaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
      float pitch = (float)(-Math.toDegrees(Math.atan2(dy, horizontal)));
      return buzz(new double[]{pos.x, pos.y, pos.z, yaw, pitch});
   }

   private static double[] buzz(double[] angles) {
      float amplitude = ClientFxHandler.getShakeAmplitude();
      if (amplitude <= 0.01F) {
         return angles;
      } else {
         long now = System.nanoTime();
         double dt = buzzLastNanos == 0L ? 0.016 : Math.min(0.1, (now - buzzLastNanos) / 1.0E9);
         buzzLastNanos = now;
         double tau = (Math.PI * 2) * dt;
         buzzPhaseA += tau * 23.0;
         buzzPhaseB += tau * 37.0;
         buzzPhaseC += tau * 51.0;
         angles[3] += (Math.sin(buzzPhaseA) * 0.55 + Math.sin(buzzPhaseB) * 0.3 + Math.sin(buzzPhaseC) * 0.15) * amplitude;
         angles[4] += (Math.cos(buzzPhaseB) * 0.55 + Math.cos(buzzPhaseC) * 0.3 + Math.cos(buzzPhaseA * 1.3) * 0.15) * amplitude;
         return angles;
      }
   }

   private static double frameDelta() {
      long now = System.nanoTime();
      double dt = lastFrameNanos == 0L ? 0.05 : (now - lastFrameNanos) / 1.0E9;
      lastFrameNanos = now;
      return Math.max(0.001, Math.min(0.2, dt));
   }

   private static double config(DoubleValue value, double fallback) {
      return FxConfig.SPEC.isLoaded() ? (Double)value.get() : fallback;
   }

   private static void showNotice(String text) {
      noticeTicks = 60;
      noticeText = text;
      MachProbe.event("camera_mode", text);
   }

   public static void setMode(int newMode) {
      mode = newMode;
      chaseSmoothPos = null;
      chaseSmoothLook = null;
      flybyPrevPos = null;
      flybyPos = null;
      flybyTicks = 0;
      flybyPassed = false;
      flybyWasBoosting = false;
      flybyPostBoostTicks = 0;
      fovSmooth = Float.NaN;
      fovLastNanos = 0L;
      freeLook = false;
      freeYaw = 0.0F;
      freePitch = 0.0F;
      showNotice(mode == 0 ? "第一人称" : NAMES[mode]);
      Minecraft mc = Minecraft.getInstance();
      if (mode != 0 && mc.options != null && mc.options.getCameraType().isFirstPerson()) {
         mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
      }
   }

   public static String noticeText() {
      return noticeTicks > 0 ? noticeText : null;
   }

   public static String wheelName() {
      Minecraft mc = Minecraft.getInstance();

      return switch (mode) {
         case 1 -> "SHLD";
         case 2 -> "CHASE";
         case 3 -> "FLYBY";
         default -> mc.options != null && mc.options.getCameraType() == CameraType.FIRST_PERSON ? "1P" : "3P";
      };
   }

   public static String cycleFromWheel() {
      Minecraft mc = Minecraft.getInstance();
      if (wearingUnit() && mc.player != null && mc.level != null) {
         cycleView();
      }

      return wheelName();
   }

   private static void cycleView() {
      Minecraft mc = Minecraft.getInstance();
      if (wearingUnit()) {
         boolean cinematic = cinematicAllowed();
         if (mode == 1) {
            if (cinematic) {
               setMode(2);
            } else {
               setMode(0);
               mc.options.setCameraType(CameraType.FIRST_PERSON);
               showNotice(modeName());
            }
         } else if (mode == 2) {
            if (cinematic) {
               setMode(3);
            } else {
               setMode(0);
               mc.options.setCameraType(CameraType.FIRST_PERSON);
               showNotice(modeName());
            }
         } else if (mode == 3) {
            setMode(0);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            showNotice(modeName());
         } else {
            switch (mc.options.getCameraType()) {
               case FIRST_PERSON:
                  mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                  showNotice(modeName());
                  break;
               case THIRD_PERSON_BACK:
                  mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                  showNotice(modeName());
                  break;
               case THIRD_PERSON_FRONT:
                  setMode(1);
            }
         }
      }
   }

   @SubscribeEvent
   public void onClientTickPre(ClientTickEvent.Pre event) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.options != null) {
         ElytraPhysics.tickUnitPresence(mc.player);
         boolean worn = wearingUnit();
         if (!worn) {
            if (mode != 0) {
               setMode(0);
            }
         } else {
            if (!cinematicAllowed()) {
               fallBackFromCinematic();
            }

            if (ClientKeys.pressed(mc.options.keyTogglePerspective) && mc.player != null && mc.level != null) {
               cycleView();
            }

            if (MachBinds.pressed(4)) {
               nudgeDistance(true);
            }

            if (MachBinds.pressed(5)) {
               nudgeDistance(false);
            }

            boolean flybyDown = InputConstants.isKeyDown(mc.getWindow().getWindow(), 88);
            if (flybyDown && !flybyRearmWasDown && mc.player != null && mc.level != null && mode == 3) {
               flybyPos = null;
               flybyPrevPos = null;
               flybyTicks = 0;
               fovSmooth = Float.NaN;
               fovLastNanos = 0L;
               MachProbe.event("camera_flyby_rearm", "key");
            }

            flybyRearmWasDown = flybyDown;
         }
      }
   }

   @SubscribeEvent
   public void onClientTickPost(ClientTickEvent.Post event) {
      Minecraft mc = Minecraft.getInstance();
      if (mode != 0 && mc.player == null) {
         setMode(0);
      }

      if (noticeTicks > 0) {
         noticeTicks--;
      }

      if (freeLook && !altDown() && !editOrbit) {
         freeLook = false;
         freeYaw = 0.0F;
         freePitch = 0.0F;
      }

      if (mode == 3 && mc.player != null && mc.level != null) {
         LocalPlayer player = mc.player;
         Vec3 eye = player.getEyePosition(1.0F);
         new Vec3(-Math.sin(Math.toRadians(player.getYRot())), 0.0, Math.cos(Math.toRadians(player.getYRot())));
         Vec3 right = new Vec3(Math.cos(Math.toRadians(player.getYRot())), 0.0, Math.sin(Math.toRadians(player.getYRot())));
         Vec3 up = new Vec3(0.0, 1.0, 0.0);
         boolean walking = player.onGround() && !player.isFallFlying();
         if (walking) {
            flybyPos = null;
            flybyPrevPos = null;
         } else if (flybyPos == null) {
            beginFlybyFollow(eye, player.getDeltaMovement(), viewDirection(player), right, up);
         } else {
            flybyPrevPos = flybyPos;
            Vec3 velocity = player.getDeltaMovement();
            double speed = velocity.length();
            double slow = Math.max(0.5, Math.min(0.999, config(FxConfig.CAMERA_FLYBY_SLOW, 0.97)));
            double relative = speed * (1.0 - slow);
            double cruise = !(relative >= 0.4) && !(speed <= 0.4) ? 1.0 - 0.4 / speed : slow;
            boolean boosting = DabrBoost.getIgnitePulseTicks() > 0;
            if (flybyWasBoosting && !boosting) {
               flybyPostBoostTicks = 20;
            }

            flybyWasBoosting = boosting;
            double distanceBefore = flybyPos.distanceTo(eye);
            double cameraFactor;
            if (boosting) {
               cameraFactor = distanceBefore > 80.0 ? 1.0 : 0.5;
            } else {
               cameraFactor = cruise;
            }

            flybyPos = flybyPos.add(velocity.scale(cameraFactor));
            Vec3 safePos = flybyTerrainSafe(mc, flybyPos);
            flybyPos = flybyPos.add(safePos.subtract(flybyPos).scale(0.6));
            flybyTicks++;
            double flybyDistance = flybyPos.distanceTo(eye);
            Vec3 axis = flightAxis(velocity, flybyAxis);
            flybyPassed = axis.dot(eye.subtract(flybyPos)) > 0.0;
            boolean expired = flybyTicks >= flybyMaxTicks;
            boolean receded = !boosting && flybyDistance > 70.0 && flybyTicks > 30;
            boolean emergency = flybyDistance > 400.0;
            if (flybyPostBoostTicks > 0 && !boosting) {
               flybyPostBoostTicks--;
            } else if (!boosting && (expired || receded || emergency)) {
               MachProbe.event(
                  "camera_flyby_state",
                  String.format("ticks=%d max=%d dist=%.1f passed=%s boost=%s", flybyTicks, flybyMaxTicks, flybyDistance, flybyPassed, boosting)
               );
               beginFlybyFollow(eye, velocity, viewDirection(player), right, up);
            }
         }
      }

      if (mode != 0 && mc.options != null && mc.options.getCameraType().isFirstPerson()) {
         mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
      }
   }
}
