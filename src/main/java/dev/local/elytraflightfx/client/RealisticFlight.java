package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants.Type;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class RealisticFlight {
   private static final float MAX_PITCH_RATE = 0.09F;
   private static final float MAX_YAW_RATE = 0.032F;
   private static final float MAX_ROLL_RATE = 0.15F;
   private static final float STICK_SENSITIVITY = 0.22F;
   private static final float STICK_CENTER_RATE = 0.012F;
   private static final float RATE_RESPONSE = 0.32F;
   private static final float RATE_DAMPING = 0.96F;
   private static final float ROLL_DEADZONE = 0.45F;
   private static final float PITCH_DEADZONE = 0.4F;
   private static final float ROLL_SENSITIVITY = 1.0F;
   private static final float CROSS_DEADZONE_BAND = 0.1F;
   private static final float CROSS_DEADZONE_MUTE = 0.96F;
   private static final float STICK_CURVE = 1.35F;
   private static final float STICK_ATTACK = 0.5F;
   private static final float STICK_RELEASE = 0.22F;
   private static final double VELOCITY_ALIGN = 0.2;
   private static final double BRAKE_STEER_SCALE = 0.7;
   private static final double BRAKE_DECAY = 0.95;
   private static final double BRAKE_LINEAR = 0.05;
   private static final float PITCH_SIGN = 1.0F;
   private static final float YAW_SIGN = 1.0F;
   private static final float ROLL_SIGN = 1.0F;
   private static final Quaternionf ATTITUDE = new Quaternionf();
   private static final Quaternionf PREV_ATTITUDE = new Quaternionf();
   private static final Vector3f OMEGA = new Vector3f();
   private static final Quaternionf HOLD_ATTITUDE = new Quaternionf();
   private static boolean wasActive;
   private static int lastTravelTick = Integer.MIN_VALUE;
   private static int travelCalls;
   private static double lastGuardX = Double.NaN;
   private static double lastGuardY;
   private static double lastGuardZ;
   private static int probeActive;
   private static int probeFlying;
   private static float probeYawInput;
   private static float stickPitch;
   private static float stickRoll;
   private static float pendingPitch;
   private static float pendingYaw;
   private static float camYawDeg;
   private static float camPitchDeg;
   private static float camRollDeg;
   private static float rollContinuous;
   private static float lastRawRoll;
   private static float playerYawCont;
   private static float playerPitchCont;
   private static float lastFlipRawYaw;
   private static boolean playerFlipped;
   private static boolean hasPlayerAngles;
   private static float prevTickYaw;
   private static float prevTickPitch;
   private static boolean flippedEuler;
   private static boolean hasRawYaw;
   private static float lastRawYaw;
   private static float renderYawDeg;
   private static float renderPitchDeg;
   private static float renderRollDeg;
   private static float frozenBodyYaw = Float.NaN;
   public static final KeyMapping HIDE_HAND_KEY = new KeyMapping("key.projectmach.hide_hand", Type.KEYSYM, 298, "key.categories.projectmach");
   private static boolean handHidden;
   private static int handFlipHideTicks;
   private static boolean rollOff;
   private static float lastCameraRollDeg;
   private static float lastCamFrameYaw;
   private static float lastCamFramePitch;
   private static float lastCamFrameRoll;
   private static float previousPolePitch;
   private static boolean poleInitialised;
   private static float frontPreviousPolePitch;
   private static boolean frontPoleInitialised;
   private static long lastCameraJitterEventNanos;
   private static final Quaternionf RENDER_ATTITUDE = new Quaternionf();
   private static boolean renderAttitudeInit;
   private static boolean renderAttitudeAdvanced;
   private static long lastCameraFrameNanos;
   private static float prevYawDeg;
   private static float prevPitchDeg;
   private static float prevRollDeg;
   private static float lastViewRollDeg;

   public static void toggleControlMode(LocalPlayer player) {
      MachProbe.toast("AIM 模式已移除，只保留机动飞行");
   }

   public static void registerKey(RegisterKeyMappingsEvent event) {
      event.register(HIDE_HAND_KEY);
   }

   public static boolean isRollDisabled() {
      return rollOff;
   }

   public static boolean isHandFlipHidden() {
      return handFlipHideTicks > 0;
   }

   public static boolean isHandHidden() {
      if (!isRealisticFlying(Minecraft.getInstance().player)) {
         return false;
      } else {
         boolean configHide = !FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.HIDE_HAND_FIRST_PERSON.get();
         return configHide != handHidden;
      }
   }

   private static boolean realisticMode() {
      return true;
   }

   public static boolean isActive(LocalPlayer player) {
      return player != null && FxConfig.SPEC.isLoaded() ? ElytraPhysics.wearingUnit(player) && player.isFallFlying() : false;
   }

   public static boolean isRealisticFlying(Entity entity) {
      LocalPlayer player;
      return entity instanceof LocalPlayer && isActive(player = (LocalPlayer)entity);
   }

   public static boolean captureTurn(Entity entity, double yawDelta, double pitchDelta) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player;
      if (!(entity instanceof LocalPlayer) || (player = (LocalPlayer)entity) != mc.player || !isActive(player)) {
         return false;
      } else if (BorderDash.isLocked()) {
         return true;
      } else {
         if (Autopilot.isActive()) {
            Autopilot.notePilotInput(Math.abs(yawDelta) + Math.abs(pitchDelta) > 0.35);
         }

         pendingYaw += (float)(yawDelta * 0.15);
         pendingPitch += (float)(pitchDelta * 0.15);
         return true;
      }
   }

   @SubscribeEvent
   public void onClientTickPre(ClientTickEvent.Pre event) {
      prevYawDeg = camYawDeg;
      prevPitchDeg = camPitchDeg;
      prevRollDeg = camRollDeg;
      PREV_ATTITUDE.set(ATTITUDE);
   }

   @SubscribeEvent
   public void onClientTickPost(ClientTickEvent.Post event) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null) {
         reset();
      } else {
         if (FxConfig.SPEC.isLoaded() && FxConfig.FLIGHT_CONTROL_MODE.get() != FxConfig.FlightControlMode.REALISTIC) {
            FxConfig.setValue(FxConfig.FLIGHT_CONTROL_MODE, FxConfig.FlightControlMode.REALISTIC);
            FxConfig.saveClient();
            MachProbe.event("flight_mode", "AIM removed - config migrated to REALISTIC");
         }

         ElytraPhysics.suppressCreativeFlight(player);
         if (ClientKeys.pressed(HIDE_HAND_KEY)) {
            handHidden = !handHidden;
            MachProbe.toast(isHandHidden() ? "F9 手隐藏：开" : "F9 手隐藏：关");
         }

         boolean active = isActive(player);
         if (handFlipHideTicks > 0) {
            handFlipHideTicks--;
         }

         if (!active) {
            flippedEuler = false;
            renderAttitudeInit = false;
            hasRawYaw = false;
            lastRawYaw = 0.0F;
            wasActive = false;
            pendingPitch = 0.0F;
            pendingYaw = 0.0F;
            OMEGA.set(0.0F, 0.0F, 0.0F);
            if (!Float.isNaN(frozenBodyYaw)) {
               frozenBodyYaw = Float.NaN;
               player.yBodyRot = player.getYRot();
               player.yBodyRotO = player.yBodyRot;
            }
         } else {
            if (!wasActive) {
               beginFromPlayer(player);
               wasActive = true;
            }

            if (Float.isNaN(frozenBodyYaw)) {
               frozenBodyYaw = player.yBodyRot;
            }

            player.yBodyRot = frozenBodyYaw;
            player.yBodyRotO = frozenBodyYaw;
         }
      }
   }

   public static void travel(LocalPlayer player) {
      travelCalls++;
      probeActive = isActive(player) ? 1 : 0;
      probeFlying = player.isFallFlying() ? 1 : 0;
      if (realisticMode()) {
         if (!wasActive) {
            beginFromPlayer(player);
            wasActive = true;
         }

         tickAttitude(player);
         lastTravelTick = player.tickCount;
         applyThrust(player);
      }
   }

   private static void beginFromPlayer(LocalPlayer player) {
      ATTITUDE.rotationYXZ((float)Math.toRadians(-player.getYRot()), (float)Math.toRadians(player.getXRot()), 0.0F);
      OMEGA.set(0.0F, 0.0F, 0.0F);
      stickPitch = 0.0F;
      stickRoll = 0.0F;
      camYawDeg = player.getYRot();
      camPitchDeg = player.getXRot();
      camRollDeg = 0.0F;
      renderYawDeg = camYawDeg;
      renderPitchDeg = camPitchDeg;
      renderRollDeg = 0.0F;
      prevYawDeg = camYawDeg;
      prevPitchDeg = camPitchDeg;
      prevRollDeg = camRollDeg;
      PREV_ATTITUDE.set(ATTITUDE);
      poleInitialised = false;
      frontPoleInitialised = false;
      playerYawCont = player.getYRot();
      playerPitchCont = player.getXRot();
      playerFlipped = false;
      hasPlayerAngles = false;
      handFlipHideTicks = 0;
      renderAttitudeInit = false;
      lastCameraFrameNanos = 0L;
      lastGuardX = Double.NaN;
   }

   private static void tickAttitude(LocalPlayer player) {
      float fade = 0.0F;
      Minecraft mc = Minecraft.getInstance();
      float yawInput = 0.0F;
      if (mc.options.keyLeft.isDown()) {
         yawInput++;
      }

      if (mc.options.keyRight.isDown()) {
         yawInput--;
      }

      float dx = pendingYaw;
      float dy = pendingPitch;
      pendingYaw = 0.0F;
      pendingPitch = 0.0F;
      boolean warpLock = BorderDash.isLocked();
      boolean apLock = !warpLock && Autopilot.isActive();
      if (warpLock || apLock) {
         yawInput = 0.0F;
         dx = 0.0F;
         dy = 0.0F;
         if (warpLock) {
            OMEGA.set(0.0F, 0.0F, 0.0F);
         } else {
            OMEGA.mul(0.35F);
         }
      }

      float rollDeadzone = cfgFloat(FxConfig.MANEUVER_ROLL_DEADZONE, 0.45F);
      float pitchDeadzone = cfgFloat(FxConfig.MANEUVER_PITCH_DEADZONE, 0.4F);
      dx = deadzone(dx, rollDeadzone);
      dy = deadzone(dy, pitchDeadzone);
      float stickSensitivity = cfgFloat(FxConfig.MANEUVER_STICK_SENSITIVITY, 0.22F);
      float rollSensitivity = cfgFloat(FxConfig.MANEUVER_ROLL_SENSITIVITY, 1.0F);
      float curveExponent = cfgFloat(FxConfig.MANEUVER_STICK_CURVE, 1.35F);
      float targetStickRoll = clamp(curve(dx * stickSensitivity * rollSensitivity, curveExponent), -1.0F, 1.0F);
      float targetStickPitch = clamp(curve(dy * stickSensitivity, curveExponent), -1.0F, 1.0F);
      float absRoll = Math.abs(targetStickRoll);
      float sum = absRoll + Math.abs(targetStickPitch);
      float crossBand = cfgFloat(FxConfig.MANEUVER_CROSS_BAND, 0.1F);
      float crossMute = cfgFloat(FxConfig.MANEUVER_CROSS_MUTE, 0.96F);
      if (sum > 1.0E-4F && crossBand > 1.0E-4F) {
         float rollShare = absRoll / sum;
         float high = 0.5F + crossBand;
         float low = 0.5F - crossBand;
         if (rollShare > high) {
            fade = (rollShare - high) / crossBand;
            targetStickPitch *= 1.0F - Math.min(1.0F, fade) * crossMute;
         } else if (rollShare < low) {
            fade = (low - rollShare) / crossBand;
            targetStickRoll *= 1.0F - Math.min(1.0F, fade) * crossMute;
         }
      }

      if (cfgBool(FxConfig.MANEUVER_AXIS_EXCLUSIVE, false)) {
         if (Math.abs(targetStickRoll) >= Math.abs(targetStickPitch)) {
            targetStickPitch = 0.0F;
         } else {
            targetStickRoll = 0.0F;
         }
      }

      float stickAttack = cfgFloat(FxConfig.MANEUVER_STICK_ATTACK, 0.5F);
      float stickRelease = cfgFloat(FxConfig.MANEUVER_STICK_RELEASE, 0.22F);
      stickRoll = stickRoll + (targetStickRoll - stickRoll) * (Math.abs(targetStickRoll) > Math.abs(stickRoll) ? stickAttack : stickRelease);
      stickPitch = stickPitch + (targetStickPitch - stickPitch) * (Math.abs(targetStickPitch) > Math.abs(stickPitch) ? stickAttack : stickRelease);
      probeYawInput = yawInput;
      float maxPitchRate = cfgFloat(FxConfig.MANEUVER_PITCH_RATE, 0.09F);
      float maxYawRate = cfgFloat(FxConfig.MANEUVER_YAW_RATE, 0.032F);
      float maxRollRate = cfgFloat(FxConfig.MANEUVER_ROLL_RATE, 0.15F);
      float targetPitch = stickPitch * maxPitchRate;
      float targetYaw = yawInput * maxYawRate;
      float targetRoll = stickRoll * maxRollRate;
      float rateResponse = cfgFloat(FxConfig.MANEUVER_RATE_RESPONSE, 0.32F);
      float rateDamping = cfgFloat(FxConfig.MANEUVER_RATE_DAMPING, 0.96F);
      OMEGA.x = OMEGA.x + (targetPitch - OMEGA.x) * rateResponse;
      OMEGA.y = OMEGA.y + (targetYaw - OMEGA.y) * rateResponse;
      OMEGA.z = OMEGA.z + (targetRoll - OMEGA.z) * rateResponse;
      if (targetPitch == 0.0F) {
         OMEGA.x *= rateDamping;
      }

      if (targetYaw == 0.0F) {
         OMEGA.y *= rateDamping;
      }

      if (targetRoll == 0.0F) {
         OMEGA.z *= rateDamping;
      }

      Quaternionf delta = new Quaternionf().rotationXYZ(OMEGA.x, OMEGA.y, OMEGA.z);
      ATTITUDE.mul(delta).normalize();
      if (warpLock) {
         ATTITUDE.rotationYXZ((float)Math.toRadians(-BorderDash.lockedYaw()), 0.0F, 0.0F);
      } else if (apLock) {
         HOLD_ATTITUDE.rotationYXZ((float)Math.toRadians(-Autopilot.targetYaw()), 0.0F, 0.0F);
         ATTITUDE.slerp(HOLD_ATTITUDE, 0.35F).normalize();
      }

      Vector3f forward = ATTITUDE.transform(new Vector3f(0.0F, 0.0F, 1.0F)).normalize();
      Vector3f right = ATTITUDE.transform(new Vector3f(1.0F, 0.0F, 0.0F)).normalize();
      Vector3f up = ATTITUDE.transform(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
      float rawYaw = wrapDegrees((float)Math.toDegrees(Math.atan2(forward.x, -forward.z)) - 180.0F);
      float rawPitch = (float)Math.toDegrees(-Math.asin(Math.max(-1.0F, Math.min(1.0F, forward.y))));
      float rawRoll = (float)Math.toDegrees(Math.atan2(right.y, up.y));
      camYawDeg = rawYaw;
      camPitchDeg = rawPitch;
      camRollDeg = rawRoll;
      float newPitch = Math.max(-89.9F, Math.min(89.9F, rawPitch));
      if (!hasPlayerAngles) {
         prevTickYaw = rawYaw;
         prevTickPitch = newPitch;
      }

      hasPlayerAngles = true;
      player.setYRot(rawYaw);
      player.setXRot(newPitch);
      player.yRotO = prevTickYaw;
      player.xRotO = prevTickPitch;
      prevTickYaw = rawYaw;
      prevTickPitch = newPitch;
   }

   private static void applyThrust(LocalPlayer player) {
      Vector3f forward = ATTITUDE.transform(new Vector3f(0.0F, 0.0F, 1.0F)).normalize();
      Vec3 bodyForward = new Vec3(forward.x, forward.y, forward.z);
      int stage = DabrBoost.getStage();
      boolean countingDown = stage == 3 && Stage3Sequence.getState() == 1;
      double throttle = Throttle.value();
      double thrust = 0.0;
      boolean engineLive = !FuelGauge.empty() && throttle > 0.005;
      if (engineLive && stage != 0 && !countingDown) {
         thrust = DabrBoost.thrustAccelPerTickSq(stage) * throttle;
      } else if (engineLive) {
         thrust = (FxConfig.SPEC.isLoaded() ? (Double)FxConfig.CRUISE_ACCEL.get() : 0.025) * throttle;
      }

      double gravity = (FxConfig.SPEC.isLoaded() ? (Double)FxConfig.GRAVITY_MS.get() : 9.81) * 0.0025;
      Vec3 velocity = player.getDeltaMovement();
      boolean braking = Minecraft.getInstance().options.keyDown.isDown() && Throttle.atZero();
      double brakeDecay = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.MANEUVER_BRAKE_DECAY.get() : 0.95;
      double brakeLinear = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.MANEUVER_BRAKE_LINEAR.get() : 0.05;
      if (braking) {
         double brakeSpeed = velocity.length();
         double speedBrake = Math.min(0.06, Math.max(0.0, brakeSpeed) * 0.002);
         double braked = Math.max(0.0, brakeSpeed * (brakeDecay - speedBrake) - brakeLinear);
         velocity = brakeSpeed > 1.0E-4 ? velocity.scale(braked / brakeSpeed) : Vec3.ZERO;
         double steerSpeed = velocity.length();
         if (steerSpeed > 0.05) {
            double brakeAlign = (FxConfig.SPEC.isLoaded() ? (Double)FxConfig.MANEUVER_VELOCITY_ALIGN.get() : 0.2) * 0.7;
            Vec3 aligned = bodyForward.scale(steerSpeed);
            velocity = velocity.add(aligned.subtract(velocity).scale(brakeAlign));
         }

         if (braked < 0.05) {
            ElytraPhysics.stopGlideBilateral(player);
            ElytraPhysics.requestHover();
            player.setDeltaMovement(Vec3.ZERO);
            return;
         }
      } else {
         boolean boosting = DabrBoost.isOverdriveBurning();
         double accel = boosting ? DabrBoost.overdriveAccelPerTick() : thrust;
         double gravityTerm = boosting ? 0.0 : -gravity;
         double alignSpeed = (velocity = velocity.add(bodyForward.scale(accel)).add(0.0, gravityTerm, 0.0)).length();
         if (alignSpeed > 0.05) {
            double velocityAlign = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.MANEUVER_VELOCITY_ALIGN.get() : 0.2;
            Vec3 aligned = bodyForward.scale(alignSpeed);
            velocity = velocity.add(aligned.subtract(velocity).scale(velocityAlign));
         }
      }

      double speed;
      if (!DabrBoost.isOverdriveBurning() && (speed = velocity.length()) > 1.0E-4) {
         double drag = DabrBoost.dragCoefficient() * speed;
         double keep = Math.max(0.0, 1.0 - drag);
         if (stage != 0 && speed > DabrBoost.getStageCeiling(stage)) {
            keep = Math.max(keep, Math.max(0.0, 1.0 - DabrBoost.overloadFallbackPerTick() / speed));
         }

         if (thrust > 0.0) {
            DabrBoost.noteThrottleHeld();
         } else if (DabrBoost.coastDelayActive()) {
            keep = 1.0;
         }

         velocity = velocity.scale(keep);
      }

      if (stage == 2) {
         double ceiling = DabrBoost.getStageCeiling(stage);
         double now = velocity.length();
         if (now > ceiling) {
            double next = Math.max(ceiling, now - DabrBoost.overloadFallbackPerTick());
            velocity = velocity.scale(next / now);
         }
      }

      speed = velocity.length();
      if (stage != 3) {
         double limit = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.ABSOLUTE_SPEED_LIMIT.get() : 140.0;
         if (stage != 0) {
            limit = Math.max(limit, DabrBoost.getStageCeiling(stage) * 1.6);
         }

         if (speed > limit && speed > 0.05) {
            velocity = velocity.scale(limit / speed);
         }
      }

      speed = velocity.length();
      if (stage == 0 && !DabrBoost.isOverdriveBurning()) {
         double cruise = DabrBoost.cruiseMax();
         if (speed > cruise) {
            velocity = velocity.scale(cruise / speed);
         }
      } else if (stage == 1 && !SurvivalGate.supersonicAllowed()) {
         double cap = DabrBoost.getStageCeiling(1);
         if (speed > cap) {
            velocity = velocity.scale(cap / speed);
         }
      }

      boolean skipCollision;
      if (!(skipCollision = ChunkSkip.shouldSkipCollision(player, Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z)))) {
         velocity = ChunkSkip.landingFlare(player, velocity);
      }

      velocity = Autopilot.apply(player, velocity);
      player.noPhysics = skipCollision;
      player.setDeltaMovement(velocity);
      player.move(MoverType.SELF, velocity);
      double gx = player.getX();
      double gy = player.getY();
      double gz = player.getZ();
      double step;
      if (!Double.isNaN(lastGuardX)
         && (step = Math.sqrt((gx - lastGuardX) * (gx - lastGuardX) + (gy - lastGuardY) * (gy - lastGuardY) + (gz - lastGuardZ) * (gz - lastGuardZ)))
            > Math.max(6.0, velocity.length() * 3.0 + 2.0)) {
         player.xo = gx;
         player.yo = gy;
         player.zo = gz;
         MachProbe.event("teleport_guard", "step=" + String.format("%.1f", step) + " speed=" + String.format("%.1f", velocity.length()));
      }

      lastGuardX = gx;
      lastGuardY = gy;
      lastGuardZ = gz;
      if (player.onGround()) {
         ElytraPhysics.stopGlideBilateral(player);
      }
   }

   public static Quaternionf getCameraRotation() {
      float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
      Quaternionf interpolated = new Quaternionf(PREV_ATTITUDE).slerp(ATTITUDE, Math.max(0.0F, Math.min(1.0F, partial)));
      return interpolated.mul(new Quaternionf().rotationY((float) Math.PI));
   }

   public static Quaternionf getModelRotation() {
      Quaternionf q = new Quaternionf(ATTITUDE);
      q.mul(new Quaternionf().rotationY((float) Math.PI));
      return q;
   }

   public static Quaternionf getModelRotation(float partialTicks) {
      float t = Math.max(0.0F, Math.min(1.0F, partialTicks));
      Quaternionf q = new Quaternionf(PREV_ATTITUDE).slerp(ATTITUDE, t);
      q.mul(new Quaternionf().rotationY((float) Math.PI));
      return q;
   }

   public static Quaternionf getRenderModelRotation() {
      Quaternionf q = new Quaternionf(RENDER_ATTITUDE);
      q.mul(new Quaternionf().rotationY((float) Math.PI));
      return q;
   }

   public static Quaternionf getRenderAttitude() {
      return new Quaternionf(RENDER_ATTITUDE);
   }

   public static Quaternionf getYsmModelRotation(float bodyYaw) {
      Quaternionf q = new Quaternionf(RENDER_ATTITUDE);
      q.mul(new Quaternionf().rotationY((float)Math.toRadians(bodyYaw)));
      return q;
   }

   public static boolean isYsmModelHandled() {
      return ysmModelFlip();
   }

   public static boolean isYsmPronePose() {
      return isYsmAnimMuted() && cfgBool(FxConfig.MANEUVER_YSM_PRONE, true);
   }

   public static boolean isYsmAnimMuted() {
      return isYsmModelHandled() && cfgBool(FxConfig.MANEUVER_YSM_MUTE_ANIM, false) && isRealisticFlying(Minecraft.getInstance().player);
   }

   public static boolean isYsmGlideVarsNeutralized() {
      return isYsmModelHandled() && cfgBool(FxConfig.MANEUVER_YSM_NEUTRAL_GLIDE, true) ? isRealisticFlying(Minecraft.getInstance().player) : false;
   }

   private static boolean ysmModelFlip() {
      return cfgBool(FxConfig.MANEUVER_YSM_MODEL_FLIP, true)
         && (ModList.get().isLoaded("yes_steve_model") || ModList.get().isLoaded("ysm"))
         && YsmModelCompat.renders(Minecraft.getInstance().player);
   }

   public static float getCamYaw(float partialTicks) {
      float t = Math.max(0.0F, Math.min(1.0F, partialTicks));
      return prevYawDeg + wrapDegrees(camYawDeg - prevYawDeg) * t;
   }

   public static float getCamPitch(float partialTicks) {
      float t = Math.max(0.0F, Math.min(1.0F, partialTicks));
      return prevPitchDeg + (camPitchDeg - prevPitchDeg) * t;
   }

   public static int probeTravelRan() {
      LocalPlayer player = Minecraft.getInstance().player;
      return player != null && player.tickCount == lastTravelTick ? 1 : 0;
   }

   public static float probeYawInput() {
      return probeYawInput;
   }

   public static float probeYaw() {
      return camYawDeg;
   }

   public static float probePitch() {
      return camPitchDeg;
   }

   public static float probeRoll() {
      return camRollDeg;
   }

   public static float probeOmega(int axis) {
      return axis == 0 ? OMEGA.x : (axis == 1 ? OMEGA.y : OMEGA.z);
   }

   public static void ensureRenderAttitude() {
      if (!renderAttitudeAdvanced) {
         renderAttitudeAdvanced = true;
         advanceRenderAttitude();
      }
   }

   private static void advanceRenderAttitude() {
      long now = System.nanoTime();
      float dt = lastCameraFrameNanos == 0L ? 0.016F : (float)(now - lastCameraFrameNanos) / 1.0E9F;
      lastCameraFrameNanos = now;
      dt = Math.max(0.001F, Math.min(0.1F, dt));
      float smoothing = cfgFloat(FxConfig.MANEUVER_CAMERA_SMOOTHING, 16.0F);
      float alpha = 1.0F - (float)Math.exp(-smoothing * dt);
      float partial = Math.max(0.0F, Math.min(1.0F, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)));
      Quaternionf target = new Quaternionf(PREV_ATTITUDE).slerp(ATTITUDE, partial);
      if (!renderAttitudeInit) {
         RENDER_ATTITUDE.set(target);
         renderAttitudeInit = true;
      }

      RENDER_ATTITUDE.slerp(target, alpha);
   }

   @SubscribeEvent
   public void onRenderTick(RenderFrameEvent.Pre event) {
      {
         renderAttitudeAdvanced = false;
      }
   }

   public static float[] smoothedCameraAngles() {
      ensureRenderAttitude();
      Vector3f forward = RENDER_ATTITUDE.transform(new Vector3f(0.0F, 0.0F, 1.0F)).normalize();
      Vector3f right = RENDER_ATTITUDE.transform(new Vector3f(1.0F, 0.0F, 0.0F)).normalize();
      Vector3f up = RENDER_ATTITUDE.transform(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
      float[] angles = continuousAngles(RENDER_ATTITUDE, false);
      float yaw = angles[0];
      float pitch = angles[1];
      float roll = angles[2];
      renderYawDeg = yaw;
      renderPitchDeg = pitch;
      renderRollDeg = roll;
      lastCameraRollDeg = roll;
      float yawDelta = Math.abs(wrapDegrees(yaw - lastCamFrameYaw));
      float pitchDelta = Math.abs(pitch - lastCamFramePitch);
      float rollDelta = Math.abs(wrapDegrees(roll - lastCamFrameRoll));
      if ((yawDelta > 3.0F || pitchDelta > 3.0F || rollDelta > 3.0F) && System.nanoTime() - lastCameraJitterEventNanos > 400000000L) {
         lastCameraJitterEventNanos = System.nanoTime();
         MachProbe.event(
            "cam_jitter",
            "dy="
               + String.format("%.1f", yawDelta)
               + " dp="
               + String.format("%.1f", pitchDelta)
               + " dr="
               + String.format("%.1f", rollDelta)
               + " pitch="
               + String.format("%.1f", pitch)
               + " roll="
               + String.format("%.1f", roll)
               + " fy="
               + String.format("%.3f", forward.y)
         );
      }

      lastCamFrameYaw = yaw;
      lastCamFramePitch = pitch;
      lastCamFrameRoll = roll;
      return new float[]{yaw, pitch, roll};
   }

   public static float[] frontCameraAngles() {
      Quaternionf flipped = new Quaternionf(RENDER_ATTITUDE).mul(new Quaternionf().rotationY((float) Math.PI));
      return continuousAngles(flipped, true);
   }

   private static float[] continuousAngles(Quaternionf attitude, boolean front) {
      Vector3f forward = attitude.transform(new Vector3f(0.0F, 0.0F, 1.0F)).normalize();
      Vector3f right = attitude.transform(new Vector3f(1.0F, 0.0F, 0.0F)).normalize();
      Vector3f up = attitude.transform(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
      float yaw = wrapDegrees((float)Math.toDegrees(Math.atan2(forward.x, -forward.z)) - 180.0F);
      float pitch = (float)Math.toDegrees(-Math.asin(Math.max(-1.0F, Math.min(1.0F, forward.y))));
      float roll = wrapDegrees((float)Math.toDegrees(Math.atan2(right.y, up.y)));
      boolean initialised = front ? frontPoleInitialised : poleInitialised;
      float previous = front ? frontPreviousPolePitch : previousPolePitch;
      float beyond = pitch >= 0.0F ? 180.0F - pitch : -180.0F - pitch;
      if (initialised && Math.abs(wrapDegrees(beyond - previous)) < Math.abs(wrapDegrees(pitch - previous))) {
         yaw = wrapDegrees(yaw + 180.0F);
         pitch = beyond;
         roll = wrapDegrees(roll + 180.0F);
      }

      if (front) {
         frontPreviousPolePitch = pitch;
         frontPoleInitialised = true;
      } else {
         previousPolePitch = pitch;
         poleInitialised = true;
      }

      return new float[]{yaw, pitch, roll};
   }

   public static float getAppliedCameraRoll() {
      return isRollDisabled() ? 0.0F : lastCameraRollDeg * cameraRollGain();
   }

   public static void noteViewRoll(float roll) {
      lastViewRollDeg = roll;
   }

   public static float getViewRoll() {
      return lastViewRollDeg;
   }

   public static float getRenderRoll() {
      return lastCameraRollDeg;
   }

   public static Vec3 getAircraftForward() {
      Vector3f v = RENDER_ATTITUDE.transform(new Vector3f(0.0F, 0.0F, 1.0F)).normalize();
      return new Vec3(v.x, v.y, v.z);
   }

   public static Vec3 getAircraftUp() {
      Vector3f v = RENDER_ATTITUDE.transform(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
      return new Vec3(v.x, v.y, v.z);
   }

   public static Vec3 getAircraftRight() {
      Vector3f v = RENDER_ATTITUDE.transform(new Vector3f(1.0F, 0.0F, 0.0F)).normalize();
      return new Vec3(v.x, v.y, v.z);
   }

   public static float getCamRoll() {
      return camRollDeg;
   }

   public static float getCamRoll(float partialTicks) {
      float t = Math.max(0.0F, Math.min(1.0F, partialTicks));
      float delta = wrapDegrees(camRollDeg - prevRollDeg);
      return prevRollDeg + delta * t;
   }

   public static int probeTravelCalls() {
      return travelCalls;
   }

   public static int probeActiveFlag() {
      return probeActive;
   }

   public static int probeFlyingFlag() {
      return probeFlying;
   }

   public static int probeWearingFlag(LocalPlayer player) {
      return player != null && ElytraPhysics.wearingUnit(player) ? 1 : 0;
   }

   public static float getStickPitch() {
      return stickPitch;
   }

   public static float getStickRoll() {
      return stickRoll;
   }

   private static float wrapDegrees(float angle) {
      while (angle > 180.0F) {
         angle -= 360.0F;
      }

      while (angle < -180.0F) {
         angle += 360.0F;
      }

      return angle;
   }

   private static float deadzone(float value, float threshold) {
      float magnitude = Math.abs(value);
      return magnitude <= threshold ? 0.0F : Math.signum(value) * (magnitude - threshold);
   }

   private static float cfgFloat(DoubleValue value, float fallback) {
      return FxConfig.SPEC.isLoaded() ? ((Double)value.get()).floatValue() : fallback;
   }

   private static int cfgInt(IntValue value, int fallback) {
      return FxConfig.SPEC.isLoaded() ? (Integer)value.get() : fallback;
   }

   public static boolean cfgBool(BooleanValue value, boolean fallback) {
      return FxConfig.SPEC.isLoaded() ? (Boolean)value.get() : fallback;
   }

   public static float cameraRollGain() {
      return cfgFloat(FxConfig.MANEUVER_CAMERA_ROLL_GAIN, 1.0F);
   }

   private static float curve(float value, float exponent) {
      float magnitude = Math.min(1.0F, Math.abs(value));
      return Math.signum(value) * (float)Math.pow(magnitude, exponent);
   }

   private static float clamp(float value, float min, float max) {
      return Math.max(min, Math.min(max, value));
   }

   private static void reset() {
      ATTITUDE.identity();
      OMEGA.set(0.0F, 0.0F, 0.0F);
      pendingPitch = 0.0F;
      pendingYaw = 0.0F;
      camYawDeg = 0.0F;
      camPitchDeg = 0.0F;
      camRollDeg = 0.0F;
      prevYawDeg = 0.0F;
      prevPitchDeg = 0.0F;
      prevRollDeg = 0.0F;
      renderYawDeg = 0.0F;
      renderPitchDeg = 0.0F;
      renderRollDeg = 0.0F;
      lastCameraFrameNanos = 0L;
      poleInitialised = false;
      frontPoleInitialised = false;
      wasActive = false;
      frozenBodyYaw = Float.NaN;
   }
}
