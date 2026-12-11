package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.bus.api.SubscribeEvent;

public final class FlightFeel {
   private static final double ROLL_SIGN = 1.0;
   private static final double PITCH_SIGN = 1.0;
   private static final double YAW_SIGN = 1.0;
   private static final double BANK_TURN_SIGN = 1.0;
   private static final double MAX_PITCH_RATE = 2.4;
   private static final double MAX_YAW_RATE = 2.2;
   private static final double MAX_ROLL_RATE = 15.0;
   private static final double RESPONSE = 0.32;
   private static final double ROLL_GAIN = 1.35;
   private static final double BANK_TURN_GAIN = 0.85;
   private static final float MAX_PITCH = 85.0F;
   private static double pendingPitch;
   private static double pendingYaw;
   private static double appliedPitchRate;
   private static double appliedYawRate;
   private static float roll;
   private static float rollTarget;
   private static float prevRoll;
   public static volatile double probeLastYawStep;
   public static volatile double probeLastPitchStep;
   public static volatile double probeLastRollStep;
   public static volatile double probeYawRate;
   public static volatile double probePitchRate;

   private static boolean maneuverMode() {
      return !FxConfig.SPEC.isLoaded() || FxConfig.FLIGHT_CONTROL_MODE.get() == FxConfig.FlightControlMode.REALISTIC;
   }

   public static boolean isManeuverMode() {
      return maneuverMode();
   }

   public static String modeName() {
      return maneuverMode() ? "拟真" : "指向";
   }

   public static boolean captureTurn(Entity entity, double yawDelta, double pitchDelta) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null || entity != player) {
         return false;
      } else if (!maneuverMode() && feelEnabled(player)) {
         pendingYaw = pendingYaw + yawDelta * 0.15 * aimSensitivity();
         pendingPitch = pendingPitch + pitchDelta * 0.15 * aimSensitivity();
         return true;
      } else {
         pendingPitch = 0.0;
         pendingYaw = 0.0;
         return false;
      }
   }

   private static boolean feelEnabled(LocalPlayer player) {
      if (!FxConfig.SPEC.isLoaded() || !(Boolean)FxConfig.ENABLE_FLIGHT_FEEL.get()) {
         return false;
      } else {
         return !ElytraPhysics.wearingUnit(player) ? false : player.isFallFlying();
      }
   }

   public static boolean isManeuverFlying(Entity entity) {
      return maneuverMode() && entity instanceof LocalPlayer player && feelEnabled(player);
   }

   public static boolean isAimMode() {
      return !maneuverMode();
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player == null) {
            reset();
         } else {
            prevRoll = roll;
            if (!feelEnabled(player)) {
               pendingPitch = 0.0;
               pendingYaw = 0.0;
               appliedPitchRate *= 0.6;
               appliedYawRate *= 0.6;
               rollTarget *= 0.85F;
               roll *= 0.85F;
               probeLastYawStep = 0.0;
               probeLastPitchStep = 0.0;
               probeLastRollStep = 0.0;
            } else {
               if (!maneuverMode()) {
                  tickAimIdle();
               }

               probeYawRate = appliedYawRate;
               probePitchRate = appliedPitchRate;
            }
         }
      }
   }

   @SubscribeEvent
   public void onRenderTick(RenderFrameEvent.Pre event) {
      {
         if (pendingYaw != 0.0 || pendingPitch != 0.0) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player != null && !maneuverMode() && feelEnabled(player)) {
               applyAimStep(player);
            } else {
               pendingYaw = 0.0;
               pendingPitch = 0.0;
            }
         }
      }
   }

   private static void applyAimStep(LocalPlayer player) {
      float yawStep = (float)pendingYaw;
      float pitchStep = (float)pendingPitch;
      pendingYaw = 0.0;
      pendingPitch = 0.0;
      float newPitch = Math.max(-85.0F, Math.min(85.0F, player.getXRot() + pitchStep));
      pitchStep = newPitch - player.getXRot();
      player.setYRot(player.getYRot() + yawStep);
      player.setXRot(newPitch);
      player.yRotO += yawStep;
      player.xRotO += pitchStep;
      player.yHeadRot += yawStep;
      player.yHeadRotO += yawStep;
      probeLastYawStep = yawStep;
      probeLastPitchStep = pitchStep;
      probeLastRollStep = 0.0;
      appliedYawRate = 0.0;
      appliedPitchRate = 0.0;
   }

   private static void tickAimIdle() {
      rollTarget *= 0.7F;
      roll *= 0.7F;
   }

   private static double aimSensitivity() {
      return !FxConfig.SPEC.isLoaded() ? 1.0 : (Double)FxConfig.AIM_TURN_SENSITIVITY.get();
   }

   private static void tickManeuver(LocalPlayer player) {
      float rollStep = (float)(pendingYaw * 1.35 * 1.0);
      pendingYaw = 0.0;
      if (rollStep > 15.0) {
         rollStep = 15.0F;
      } else if (rollStep < -15.0) {
         rollStep = -15.0F;
      }

      roll += rollStep;
      rollTarget = roll;
      probeLastRollStep = rollStep;
      double wantedPitchRate = Math.max(-2.4, Math.min(2.4, pendingPitch * 0.32 * 2.0));
      appliedPitchRate = appliedPitchRate + (wantedPitchRate - appliedPitchRate) * 0.32;
      double pitchStep = Math.max(-Math.abs(pendingPitch), Math.min(Math.abs(pendingPitch), appliedPitchRate));
      pendingPitch -= pitchStep;
      if (Math.abs(pendingPitch) < 1.0E-4) {
         pendingPitch = 0.0;
      }

      double yawInput = 0.0;
      if (player.input.leftImpulse > 0.0F) {
         yawInput++;
      }

      if (player.input.leftImpulse < 0.0F) {
         yawInput--;
      }

      double wantedYawRate = yawInput * 2.2;
      appliedYawRate = appliedYawRate + (wantedYawRate - appliedYawRate) * 0.32;
      double bankTurn = 0.85 * Math.sin(Math.toRadians(roll)) * (pitchStep / 2.4);
      double yawStep = appliedYawRate + bankTurn;
      float newPitch = (float)(player.getXRot() + 1.0 * pitchStep);
      newPitch = Math.max(-85.0F, Math.min(85.0F, newPitch));
      player.setXRot(newPitch);
      player.setYRot((float)(player.getYRot() + 1.0 * yawStep));
      probeLastYawStep = yawStep;
      probeLastPitchStep = pitchStep;
   }

   public static float getCameraRoll() {
      return roll;
   }

   public static float getCameraRoll(float partialTicks) {
      return prevRoll + (roll - prevRoll) * Math.max(0.0F, Math.min(1.0F, partialTicks));
   }

   public static boolean isRolling() {
      return Math.abs(roll) > 0.01F;
   }

   public static double probeRoll() {
      return roll;
   }

   public static double probeRollTarget() {
      return rollTarget;
   }

   public static int probeMode() {
      return maneuverMode() ? 2 : 0;
   }

   private static void reset() {
      pendingPitch = 0.0;
      pendingYaw = 0.0;
      appliedPitchRate = 0.0;
      appliedYawRate = 0.0;
      roll = 0.0F;
      rollTarget = 0.0F;
      prevRoll = 0.0F;
      probeLastYawStep = 0.0;
      probeLastPitchStep = 0.0;
      probeLastRollStep = 0.0;
   }
}
