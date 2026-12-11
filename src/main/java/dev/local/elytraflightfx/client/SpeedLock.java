package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SpeedLock {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final long DOUBLE_TAP_MS = 280L;
   private static final double ACCEL_PER_TICK = 0.05;
   private static final double OVERSHOOT_DECAY = 0.25;
   private static boolean locked;
   private static double targetSpeed;
   private static boolean forwardWasDown;
   private static long lastTapMs;
   private static boolean committed;
   private static long lockTapMs;
   private static long commitAtMs;
   private static int ignitePulseTicks;

   public static boolean isLocked() {
      return locked && committed;
   }

   public static double lockedKmh() {
      return targetSpeed * 72.0;
   }

   public static int ignitePulseTicks() {
      return ignitePulseTicks;
   }

   public static void reset() {
      locked = false;
      committed = false;
      targetSpeed = 0.0;
      lockTapMs = 0L;
      commitAtMs = 0L;
   }

   public static boolean toggle(Player player) {
      if (locked) {
         reset();
         lastTapMs = 0L;
         LOG.info("[projectmach] speed lock released from the quick menu");
         return false;
      } else if (player != null && player.isFallFlying()) {
         locked = true;
         committed = true;
         targetSpeed = Math.min(player.getDeltaMovement().length(), DabrBoost.getStageCeiling(2));
         ignitePulseTicks = 12;
         lastTapMs = 0L;
         lockTapMs = 0L;
         commitAtMs = 0L;
         LOG.info(
            "[projectmach] speed lock engaged from the quick menu at {}/t ({} km/h)", String.format("%.2f", targetSpeed), String.format("%.0f", lockedKmh())
         );
         return true;
      } else {
         return false;
      }
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.options != null) {
            if (ignitePulseTicks > 0) {
               ignitePulseTicks--;
            }

            if (MachBinds.pressed(3)) {
               toggle(mc.player);
            }

            if (!mc.player.isFallFlying()) {
               reset();
            } else {
               if (mc.player.onGround() || mc.player.isInWater()) {
                  reset();
               }

               if (locked) {
                  applyHold(mc.player);
               }
            }
         } else {
            reset();
         }
      }
   }

   private static double maxAccelPerTick() {
      int stage = DabrBoost.getStage();
      if (stage == 3) {
         return DabrBoost.thrustAccelPerTickSq(2);
      } else if (stage != 0) {
         return DabrBoost.thrustAccelPerTickSq(stage);
      } else {
         return FxConfig.SPEC.isLoaded() ? (Double)FxConfig.CRUISE_ACCEL.get() : 0.05;
      }
   }

   private static void applyHold(Player player) {
      if (FuelGauge.empty()) {
         reset();
      } else {
         Vec3 motion = player.getDeltaMovement();
         double speed = motion.length();
         if (!(speed < 0.05) && !(targetSpeed < 0.05)) {
            double accel = maxAccelPerTick();
            double wanted = speed < targetSpeed ? Math.min(targetSpeed, speed + accel) : Math.max(targetSpeed, speed - accel * 0.25);
            player.setDeltaMovement(motion.scale(wanted / speed));
         }
      }
   }
}
