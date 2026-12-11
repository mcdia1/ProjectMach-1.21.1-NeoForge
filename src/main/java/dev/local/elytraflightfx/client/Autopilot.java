package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public final class Autopilot {
   private static final double ALT_KP = 0.14;
   private static final double ALT_KD = 0.5;
   private static final double ALT_MAX_RATE = 1.4;
   private static boolean active;
   private static double targetY;
   private static float targetYaw;
   private static boolean bothStrafeDown;
   private static boolean leftWasDown;
   private static boolean rightWasDown;
   private static long gestureBlockUntil;
   private static long lastPilotInputMs;
   private static boolean pilotWarning;
   private static final long DRAG_RELEASE_MS = 350L;
   private static final long WARNING_VOICE_COOLDOWN_MS = 3000L;
   private static long lastWarningVoiceMs;

   private Autopilot() {
   }

   public static boolean isActive() {
      return active;
   }

   public static boolean pilotInputWarning() {
      return pilotWarning;
   }

   public static double targetAltitude() {
      return targetY;
   }

   public static float targetYaw() {
      return targetYaw;
   }

   public static void toggle(LocalPlayer player) {
      if (player != null && player.isFallFlying()) {
         if (active) {
            disengage("pilot");
         } else {
            active = true;
            targetY = player.getY();
            targetYaw = player.getYRot();
            pilotWarning = false;
            lastPilotInputMs = 0L;
            lastWarningVoiceMs = System.currentTimeMillis();
            VoiceCallout.autopilotEngaged();
            MachProbe.event("autopilot", String.format("on alt=%.1f hdg=%.0f", targetY, targetYaw));
         }
      }
   }

   public static void disengage(String reason) {
      if (active) {
         active = false;
         pilotWarning = false;
         MachProbe.event("autopilot", "off " + reason);
      }
   }

   public static void notePilotInput(boolean moving) {
      if (active) {
         long now = System.currentTimeMillis();
         if (moving) {
            lastPilotInputMs = now;
            if (!pilotWarning) {
               pilotWarning = true;
               if (now - lastWarningVoiceMs >= 3000L) {
                  lastWarningVoiceMs = now;
                  VoiceCallout.autopilotWarning();
               }

               MachProbe.event("autopilot", "pilot override attempt");
            }
         } else if (now - lastPilotInputMs > 350L) {
            pilotWarning = false;
         }
      }
   }

   public static void tickGesture(LocalPlayer player) {
      Minecraft mc = Minecraft.getInstance();
      if (player != null && mc.options != null) {
         boolean usable = mc.screen == null && !BorderDash.isLocked() && ElytraPhysics.wearingUnit(player) && player.isFallFlying();
         if (MachBinds.pressed(2) && usable) {
            toggle(player);
            MachProbe.event("gesture", "A/P key");
         }
      }
   }

   public static void tick(LocalPlayer player) {
      if (active) {
         if (pilotWarning && System.currentTimeMillis() - lastPilotInputMs > 350L) {
            pilotWarning = false;
         }

         if (player == null
            || !player.isFallFlying()
            || !ElytraPhysics.wearingUnit(player)
            || player.onGround()
            || player.isInWater()
            || player.isInLava()
            || player.getAbilities().flying
            || BorderDash.isLocked()) {
            disengage("state");
         }
      }
   }

   public static Vec3 apply(LocalPlayer player, Vec3 velocity) {
      if (active && player != null && !BorderDash.isLocked()) {
         double horizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
         double yawRad = Math.toRadians(targetYaw);
         double dirX = -Math.sin(yawRad);
         double dirZ = Math.cos(yawRad);
         double error = targetY - player.getY();
         double vertical = Math.max(-1.4, Math.min(1.4, 0.14 * error - 0.5 * velocity.y));
         return new Vec3(dirX * horizontal, vertical, dirZ * horizontal);
      } else {
         return velocity;
      }
   }
}
