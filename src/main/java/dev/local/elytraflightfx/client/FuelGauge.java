package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.survival.SurvivalClientState;
import dev.local.elytraflightfx.survival.SurvivalConfig;
import dev.local.elytraflightfx.survival.SurvivalRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FuelGauge {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   public static final double TANK_SECONDS = 3600.0;
   private static final double LIMIT_RATE = 1.0;
   private static final double PUSH_FACTOR = 0.25;
   private static final double CRUISE_FACTOR = 0.1;
   private static final double HOVER_FACTOR = 0.1;
   private static final double OVERDRIVE_FACTOR = 40.0;
   private static final double GROUND_REFUEL_TANK_PER_SECOND = 0.0033333333333333335;
   private static final double LOW_FUEL_SECONDS = 5.0;
   private static final double EMPTY_THRESHOLD = 0.1;
   private static final double MIN_ENGAGE_SECONDS = 10.0;
   private static final double TICKS_PER_SECOND = 20.0;
   private static double fuelSeconds = 3600.0;
   private static double distanceBlocks;
   private static boolean wasFlying;
   private static boolean hadPlayer;
   private static double lastX;
   private static double lastZ;
   private static double lastRate;
   private static boolean emptyAnnounced;

   private FuelGauge() {
   }

   public static void tick() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null) {
         fuelSeconds = 3600.0;
         distanceBlocks = 0.0;
         wasFlying = false;
         hadPlayer = false;
         lastRate = 0.0;
      } else {
         boolean flying = player.isFallFlying();
         boolean hovering = ElytraPhysics.isHovering(player);
         if (player.isCreative()) {
            fuelSeconds = 3600.0;
            lastRate = 0.0;
            distanceBlocks = 0.0;
            wasFlying = flying;
            hadPlayer = false;
            emptyAnnounced = false;
         } else {
            Vec3 pos = player.position();
            if (flying) {
               if (!wasFlying) {
                  distanceBlocks = 0.0;
               }

               if (hadPlayer) {
                  double dx = pos.x - lastX;
                  double dz = pos.z - lastZ;
                  distanceBlocks = distanceBlocks + Math.sqrt(dx * dx + dz * dz);
               }
            } else if (player.onGround()) {
               fuelSeconds = Math.min(3600.0, fuelSeconds + 0.6);
            }

            double rate = burnRatePerSecond(flying, hovering);
            lastRate = rate;
            if (rate > 0.0) {
               fuelSeconds = Math.max(0.0, fuelSeconds - rate / 20.0);
            }

            lastX = pos.x;
            lastZ = pos.z;
            wasFlying = flying;
            hadPlayer = true;
            if (fuelSeconds <= 0.0) {
               if (!emptyAnnounced && rate > 0.0) {
                  emptyAnnounced = true;
                  LOG.info("[projectmach] fuel tank empty - thrust cut, glide only");
               }
            } else {
               emptyAnnounced = false;
            }
         }
      }
   }

   public static double burnRatePerSecond(boolean flying) {
      return burnRatePerSecond(flying, false);
   }

   public static double burnRatePerSecond(boolean flying, boolean hovering) {
      if (Stage3Sequence.getState() == 2) {
         return 40.0;
      } else {
         int stage = DabrBoost.getStage();
         if (stage == 3 || stage == 2) {
            return 1.0;
         } else if (stage == 1) {
            return 0.25;
         } else if (flying) {
            return 0.1;
         } else {
            return hovering ? 0.1 : 0.0;
         }
      }
   }

   public static double percent() {
      return serverDriven() ? SurvivalClientState.fuelPercent() : fuelSeconds / 3600.0 * 100.0;
   }

   public static double distanceKm() {
      return distanceBlocks / 1000.0;
   }

   public static boolean empty() {
      return !serverDriven() ? fuelSeconds <= 0.1 : SurvivalClientState.fuel() <= 0.1 || SurvivalClientState.offline();
   }

   private static boolean serverDriven() {
      return SurvivalClientState.survivalActive() && SurvivalClientState.hasCore();
   }

   public static double refuelSecondsToFull() {
      if (serverDriven()) {
         if (!SurvivalConfig.naturalRefuelEnabled()) {
            return 0.0;
         } else {
            double missing = SurvivalClientState.tank() - SurvivalClientState.fuel();
            if (missing <= 0.05) {
               return 0.0;
            } else {
               double perSecond = 0.03333333333333333;
               return perSecond <= 0.0 ? 0.0 : missing / perSecond;
            }
         }
      } else {
         return fuelSeconds >= 3599.5 ? 0.0 : (3600.0 - fuelSeconds) / 12.0;
      }
   }

   public static boolean canEngage() {
      return !serverDriven() ? fuelSeconds >= 10.0 : SurvivalClientState.fuel() >= 0.5 && !SurvivalClientState.offline();
   }

   public static boolean low() {
      if (serverDriven()) {
         double percent = SurvivalClientState.fuelPercent();
         return percent > 0.0 && percent <= 5.0;
      } else {
         return fuelSeconds > 0.0 && remainingSeconds() <= 5.0;
      }
   }

   public static double remainingSeconds() {
      if (serverDriven()) {
         LocalPlayer player = Minecraft.getInstance().player;
         double speed = player == null ? 0.0 : player.getDeltaMovement().length();
         boolean hover = player != null && ElytraPhysics.isHovering(player);
         int stage = DabrBoost.getStage();
         double costPerMinute = SurvivalRules.fuelPerMinute(speed, hover, stage);
         if (costPerMinute <= 0.0) {
            costPerMinute = Math.max(SurvivalRules.stageFloor(2), speed / 17.15);
         }

         return SurvivalClientState.fuel() / costPerMinute * 60.0;
      } else {
         double rate = lastRate;
         if (rate <= 0.0) {
            rate = 0.1;
         }

         return fuelSeconds / rate;
      }
   }

   public static double heatPercent() {
      return serverDriven() ? SurvivalClientState.heatPercent() : 0.0;
   }

   public static boolean heatCritical() {
      return serverDriven() && (SurvivalClientState.offline() || SurvivalClientState.heatPercent() >= 90.0);
   }

   public static boolean heatWarn() {
      return serverDriven() && SurvivalClientState.heatPercent() >= 70.0;
   }

   public static String heatText() {
      return String.format("%.0f%%", heatPercent());
   }

   public static String percentText() {
      double percent = percent();
      if (percent <= 0.0) {
         return "0%";
      } else {
         return percent < 1.0 ? "<1%" : String.format("%.0f%%", percent);
      }
   }

   public static String timeText() {
      long minutes = (long)(remainingSeconds() / 60.0);
      return minutes >= 60L ? String.format("%dh%02dm", minutes / 60L, minutes % 60L) : minutes + "m";
   }

   public static String distanceText() {
      double km = distanceKm();
      return km < 10.0 ? String.format("%.1fkm", km) : Math.round(km) + "km";
   }
}
