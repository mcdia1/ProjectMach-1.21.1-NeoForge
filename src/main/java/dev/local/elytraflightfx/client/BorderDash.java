package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BorderDash {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final double BORDER_MARGIN = 2000.0;
   private static final double ACCEL_MARGIN = 1.45;
   private static final double BORDER_HIT_RANGE = 64.0;
   private static boolean active;
   private static boolean armed;
   private static float lockedYaw;
   private static double lockedY;
   private static double startX;
   private static double startZ;
   private static double dirX;
   private static double dirZ;
   private static double runLength;
   private static double accelPerTick;
   private static int leapStarts;

   public static boolean enabled() {
      return FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.BORDER_DASH.get();
   }

   public static boolean isActive() {
      return active;
   }

   public static float lockedYaw() {
      return lockedYaw;
   }

   public static double lockedY() {
      return lockedY;
   }

   public static double remainingBlocks() {
      return !active ? 0.0 : Math.max(0.0, runLength - travelledBlocks());
   }

   public static double progress01() {
      return active && !(runLength <= 1.0E-4) ? Math.max(0.0, Math.min(1.0, travelledBlocks() / runLength)) : 0.0;
   }

   public static double etaSeconds() {
      if (!active) {
         return -1.0;
      } else {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (player == null) {
            return -1.0;
         } else {
            Vec3 motion = player.getDeltaMovement();
            double horizontalPerSecond = Math.sqrt(motion.x * motion.x + motion.z * motion.z) * 20.0;
            return horizontalPerSecond < 1.0 ? -1.0 : remainingBlocks() / horizontalPerSecond;
         }
      }
   }

   private static double travelledBlocks() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      return player == null ? 0.0 : Math.hypot(player.getX() - startX, player.getZ() - startZ);
   }

   public static double accelOverride() {
      return active ? accelPerTick : -1.0;
   }

   public static boolean isLocked() {
      return armed || active;
   }

   public static int leapStarts() {
      return leapStarts;
   }

   public static void arm(LocalPlayer player) {
      armed = false;
      if (enabled() && SurvivalGate.jumpAllowed() && player != null && player.isFallFlying()) {
         float yaw = player.getYRot();
         double distance = distanceToBorder(player, yaw);
         if (Double.isFinite(distance) && !(distance < 4000.0)) {
            lockedYaw = yaw;
            lockedY = player.getY();
            armed = true;
            LOG.info(
               "[borderdash] armed during charge: yaw {} y {} border {} blocks away",
               new Object[]{String.format("%.1f", lockedYaw), String.format("%.1f", lockedY), String.format("%.0f", distance)}
            );
         } else {
            LOG.info("[borderdash] charge is a normal overdrive: border only {} blocks away", String.format("%.0f", distance));
         }
      }
   }

   private static void disarm(String reason) {
      if (armed) {
         armed = false;
         LOG.info("[borderdash] charge lock released: {}", reason);
         MachProbe.event("borderdash", "disarm " + reason);
      }
   }

   private static double distanceToBorder(LocalPlayer player, float yaw) {
      double yawRad = Math.toRadians(yaw);
      double dx = -Math.sin(yawRad);
      double dz = Math.cos(yawRad);
      WorldBorder border = player.level().getWorldBorder();
      double toX = dx > 1.0E-6
         ? (border.getMaxX() - player.getX()) / dx
         : (dx < -1.0E-6 ? (border.getMinX() - player.getX()) / dx : Double.MAX_VALUE);
      double toZ = dz > 1.0E-6
         ? (border.getMaxZ() - player.getZ()) / dz
         : (dz < -1.0E-6 ? (border.getMinZ() - player.getZ()) / dz : Double.MAX_VALUE);
      return Math.min(toX, toZ);
   }

   public static void begin(LocalPlayer player, int burnTicksLeft) {
      if (enabled() && SurvivalGate.jumpAllowed() && player != null && burnTicksLeft > 0) {
         if (!armed) {
            lockedYaw = player.getYRot();
         }

         armed = false;
         lockedY = player.getY();
         startX = player.getX();
         startZ = player.getZ();
         double yawRad = Math.toRadians(lockedYaw);
         dirX = -Math.sin(yawRad);
         dirZ = Math.cos(yawRad);
         double distance = distanceToBorder(player, lockedYaw);
         if (Double.isFinite(distance) && !(distance < 4000.0)) {
            runLength = distance - 2000.0;
            double seconds = burnTicksLeft / 20.0;
            double v0 = player.getDeltaMovement().length() * 20.0;
            double solveLength = runLength * 1.45;
            double accelPerSecond = 2.0 * (solveLength - v0 * seconds) / (seconds * seconds);
            if (!(accelPerSecond > 0.0)) {
               LOG.info("[borderdash] not started: the burn is already long enough");
            } else {
               accelPerTick = accelPerSecond / 400.0;
               double finalSpeed = v0 + accelPerSecond * seconds;
               active = true;
               leapStarts++;
               LOG.info(
                  "[borderdash] start: yaw {} y {} distance {} blocks in {} s (margin x{}) -> accel {} km/h per s, final {} blocks/tick",
                  new Object[]{
                     String.format("%.1f", lockedYaw),
                     String.format("%.1f", lockedY),
                     String.format("%.0f", runLength),
                     String.format("%.1f", seconds),
                     String.format("%.2f", 1.45),
                     String.format("%.0f", accelPerSecond * 3.6),
                     String.format("%.0f", finalSpeed / 20.0)
                  }
               );
               MachProbe.event("borderdash", "start distance=" + String.format("%.0f", runLength));
               VoiceCallout.warpJump();
            }
         } else {
            LOG.info("[borderdash] not started: border is only {} blocks away", String.format("%.0f", distance));
         }
      } else {
         armed = false;
      }
   }

   private static void tickChargeLock() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && player.isFallFlying() && DabrBoost.getStage() == 3 && Stage3Sequence.getState() == 1) {
         player.setYRot(lockedYaw);
         player.setXRot(0.0F);
         player.setYHeadRot(lockedYaw);
         Vec3 motion = player.getDeltaMovement();
         player.setDeltaMovement(motion.x, 0.0, motion.z);
         if (Math.abs(player.getY() - lockedY) > 0.01) {
            player.setPos(player.getX(), lockedY, player.getZ());
         }
      } else {
         disarm("charge ended");
      }
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         if (!active) {
            if (armed) {
               tickChargeLock();
            }
         } else {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player != null && player.isFallFlying() && DabrBoost.getStage() == 3) {
               double speed = player.getDeltaMovement().length();
               if (!(speed < 0.001)) {
                  player.setYRot(lockedYaw);
                  player.setXRot(0.0F);
                  player.setYHeadRot(lockedYaw);
                  player.setDeltaMovement(dirX * speed, 0.0, dirZ * speed);
                  if (Math.abs(player.getY() - lockedY) > 0.05) {
                     player.setPos(player.getX(), lockedY, player.getZ());
                  }

                  WorldBorder border = player.level().getWorldBorder();
                  double x = player.getX();
                  double z = player.getZ();
                  boolean atBorder = x <= border.getMinX() + 64.0
                     || x >= border.getMaxX() - 64.0
                     || z <= border.getMinZ() + 64.0
                     || z >= border.getMaxZ() - 64.0;
                  if (atBorder) {
                     double cx = Math.min(border.getMaxX() - 8.0, Math.max(border.getMinX() + 8.0, x));
                     double cz = Math.min(border.getMaxZ() - 8.0, Math.max(border.getMinZ() + 8.0, z));
                     player.setPos(cx, lockedY, cz);
                     player.setDeltaMovement(Vec3.ZERO);
                     ElytraPhysics.stopGlideBilateral(player);
                     ElytraPhysics.requestHover();
                     finish("border reached - hover", false);
                     VoiceCallout.boundaryReached();
                  } else {
                     double travelled = Math.hypot(player.getX() - startX, player.getZ() - startZ);
                     if (travelled >= runLength) {
                        finish("reached " + String.format("%.0f", travelled) + " blocks", true);
                     }
                  }
               }
            } else {
               finish("stage ended", false);
            }
         }
      }
   }

   public static void finish(String reason, boolean clampSpeed) {
      if (!active) {
         armed = false;
      } else {
         active = false;
         armed = false;
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         double travelled = player == null ? 0.0 : Math.hypot(player.getX() - startX, player.getZ() - startZ);
         if (clampSpeed && player != null) {
            double ceiling = DabrBoost.getStageCeiling(2);
            double speed = player.getDeltaMovement().length();
            if (speed > ceiling && speed > 0.001) {
               player.setDeltaMovement(dirX * ceiling, 0.0, dirZ * ceiling);
            }
         }

         LOG.info("[borderdash] stop: {} (travelled {} blocks)", reason, String.format("%.0f", travelled));
         MachProbe.event("borderdash", "stop " + reason + " travelled=" + String.format("%.0f", travelled));
      }
   }
}
