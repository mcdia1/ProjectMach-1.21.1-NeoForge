package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.ElytraFlightFx;
import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.survival.SurvivalClientState;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.ElytraOnPlayerSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DabrBoost {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   public static final int OFF = 0;
   public static final int STAGE1 = 1;
   public static final int STAGE2 = 2;
   public static final int STAGE3 = 3;
   private static volatile int stage = 0;
   private static volatile int ignitePulseTicks;
   private static final long DOUBLE_PRESS_MS = 300L;
   private static long lastBoostPressMs;
   private static long lastThrottleTick = -2305843009213693952L;
   private static double stageTarget;
   private static int underFloorTicks;
   private static int stage3TicksLeft;
   private static final int BURNOUT_DECEL_TICKS = 100;
   private static int burnoutDecelTicks;
   private static double burnoutDecelFrom;
   private static int cooldownTicks;
   private static boolean brakeWasDown;
   private static boolean supersonicBoostPending;
   public static final int DENY_NONE = 0;
   public static final int DENY_FUEL = 1;
   public static final int DENY_HEAT = 2;
   private static final int DENY_PULSE_TICKS = 24;
   private static volatile int denyPulseTicks;
   private static volatile int denyReason;
   private static int readyFlashTicks;
   private static final int COOLDOWN_TICKS = 400;
   private static final double MACH1_SPEED = 17.15;
   private static final double STAGE2_FALLBACK_SPEED = 16.292499999999997;
   private static final int CANCEL_COOLDOWN_TICKS = 100;
   private static final int DEFAULT_COOLDOWN_TICKS = 1200;
   private static final double STAGE3_ARM_MACH = 4.75;
   private static final double SUBSONIC_CEILING = 16.9785;
   private static final double AIR_DENSITY = 1.225;

   private static Path telemetryPath() {
      return Minecraft.getInstance().gameDirectory.toPath().resolve("logs").resolve("elytra-telemetry.csv");
   }

   public static double mach1Speed() {
      return 17.15;
   }

   public static double overdriveArmSpeed() {
      return 81.46249999999999;
   }

   public static boolean consumeSupersonicBoost() {
      boolean pending = supersonicBoostPending;
      supersonicBoostPending = false;
      return pending;
   }

   public static boolean hasSupersonicBoost() {
      return supersonicBoostPending;
   }

   public static int getDenyPulseTicks() {
      return denyPulseTicks;
   }

   public static int getDenyReason() {
      return denyReason;
   }

   public static int denyPulseLength() {
      return 24;
   }

   public static boolean affordable(double fuelCost, double heatCost) {
      if (!SurvivalClientState.survivalActive() || !SurvivalClientState.hasCore()) {
         return true;
      } else if (SurvivalClientState.offline()) {
         return false;
      } else {
         double margin = 1.0;
         return SurvivalClientState.fuel() < fuelCost + margin ? false : SurvivalClientState.heat() + heatCost + margin < SurvivalClientState.cap();
      }
   }

   public static boolean canAffordOverdrive() {
      return affordable(30.0, 30.0);
   }

   public static boolean overdriveAvailable() {
      return SurvivalGate.stageAllowed(3) && cooldownTicks <= 0 && canAffordOverdrive();
   }

   public static boolean canAffordBurst(double fuelCost, double heatCost) {
      if (affordable(fuelCost, heatCost)) {
         return true;
      } else if (SurvivalClientState.survivalActive() && SurvivalClientState.hasCore() && !SurvivalClientState.offline()) {
         boolean fuelShort = SurvivalClientState.fuel() < fuelCost + 1.0;
         refuse(fuelShort ? 1 : 2);
         return false;
      } else {
         return false;
      }
   }

   private static void refuse(int reason) {
      denyReason = reason;
      denyPulseTicks = 24;
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && (!FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.ENABLE_SOUND.get())) {
         float gain = FxConfig.SPEC.isLoaded() ? (float)((Double)FxConfig.MASTER_VOLUME.get()).doubleValue() : 1.0F;
         mc.getSoundManager().play(SimpleSoundInstance.forUI((SoundEvent)ElytraFlightFx.UI_DENY.get(), 1.0F, gain));
      }

      LOG.info(
         "[projectmach] supersonic boost refused ({}): fuel {} / tank {}, heat {} / cap {}",
         new Object[]{
            reason == 1 ? "fuel" : "heat",
            String.format("%.1f", SurvivalClientState.fuel()),
            String.format("%.0f", SurvivalClientState.tank()),
            String.format("%.1f", SurvivalClientState.heat()),
            String.format("%.0f", SurvivalClientState.cap())
         }
      );
   }

   public static boolean isActive() {
      return stage != 0;
   }

   public static int getCooldownTicks() {
      return cooldownTicks;
   }

   public static int getReadyFlashTicks() {
      return readyFlashTicks;
   }

   public static boolean isOverdriveReady() {
      return cooldownTicks <= 0;
   }

   public static int getStage() {
      return stage;
   }

   public static int getIgnitePulseTicks() {
      return ignitePulseTicks;
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         if (ignitePulseTicks > 0) {
            ignitePulseTicks--;
         }

         if (readyFlashTicks > 0) {
            readyFlashTicks--;
         }

         if (denyPulseTicks > 0) {
            denyPulseTicks--;
         }

         if (cooldownTicks > 0) {
            cooldownTicks--;
            if (cooldownTicks == 0) {
               readyFlashTicks = 60;
               ClientFxHandler.playCooldownReady();
               LOG.info("[projectmach] overdrive cooldown finished");
            }
         }

         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         FuelGauge.tick();
         if (player != null && player.isSpectator()) {
            if (stage != 0) {
               leave("spectator");
            }

            ElytraPhysics.clearHover();
         } else {
            if (player != null && FuelGauge.empty() && stage != 0) {
               leave("out of fuel");
            }

            boolean brakeNow = mc.options != null && mc.options.keyDown.isDown() && Throttle.atZero();
            if (brakeNow && !brakeWasDown && player != null && stage == 3) {
               cancelStage3(player);
            }

            brakeWasDown = brakeNow;
            ElytraPhysics.tickHoverState(player);
            if (MachBinds.pressed(1)) {
               if (!ElytraPhysics.wearingUnit(player)) {
                  LOG.info("[projectmach] overdrive ignored - no Mach Drive Unit equipped");
               } else if (player.onGround() && !player.isFallFlying()) {
                  LOG.info("[projectmach] boost ignored on the ground - double jump to hover first");
               } else if (!player.isFallFlying()) {
                  launchIntoCruise(player);
               } else if (stage == 0) {
                  enter(1, player);
               } else if (stage == 1) {
                  if (!SurvivalGate.supersonicAllowed()) {
                     LOG.info("[projectmach] supersonic boost ignored - SUPERSONIC stage not licensed");
                  } else if (canAffordBurst(3.0, 3.0)) {
                     enter(2, player);
                  }
               } else if (stage == 2) {
                  double speed = player.getDeltaMovement().length();
                  double armSpeed = overdriveArmSpeed();
                  if (speed < armSpeed) {
                     LOG.info(
                        "[projectmach] overdrive needs the red band to arm (speed {} < {})", String.format("%.2f", speed), String.format("%.2f", armSpeed)
                     );
                  } else if (cooldownTicks > 0) {
                     LOG.info("[projectmach] overdrive cooling down ({} ticks left)", cooldownTicks);
                  } else if (!overdriveAvailable()) {
                     LOG.info(
                        "[projectmach] overdrive not ready - fuel or heat headroom short (fuel {}, heat {} / cap {})",
                        new Object[]{
                           String.format("%.1f", SurvivalClientState.fuel()),
                           String.format("%.1f", SurvivalClientState.heat()),
                           String.format("%.0f", SurvivalClientState.cap())
                        }
                     );
                  } else if (System.currentTimeMillis() - lastBoostPressMs <= 300L) {
                     lastBoostPressMs = 0L;
                     enter(3, player);
                  } else {
                     lastBoostPressMs = System.currentTimeMillis();
                     LOG.info("[projectmach] overdrive armed - double tap the boost key to fire");
                  }
               } else if (stage == 3) {
                  LOG.info("[projectmach] overdrive is irreversible - the burn cannot be cancelled");
               } else {
                  LOG.info("[projectmach] overdrive already at max stage");
               }
            }

            if (stage != 0) {
               this.tickActive(player);
            }

            clampAbsoluteSpeed(player);
            FxConfig.tickMigration();
            if (player != null && mc.level != null) {
               double ceiling = stage == 0 ? cruiseMax() : getStageCeiling(stage);
               recordTelemetry(mc.level.getGameTime(), stage, player.getDeltaMovement(), ceiling);
            }
         }
      }
   }

   private static void clampAbsoluteSpeed(LocalPlayer player) {
      if (player != null && player.isFallFlying()) {
         Vec3 motion = player.getDeltaMovement();
         double speed = motion.length();
         if (!Double.isFinite(speed)) {
            player.setDeltaMovement(Vec3.ZERO);
         } else {
            double limit = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.ABSOLUTE_SPEED_LIMIT.get() : 140.0;
            if (stage != 3) {
               if (stage != 0) {
                  double ceiling = getStageCeiling(stage);
                  double slack = stage == 1 && !SurvivalGate.supersonicAllowed() ? 1.0 : 1.05;
                  limit = Math.min(limit, ceiling * slack);
                  if (burnoutDecelTicks > 0 && burnoutDecelFrom > limit) {
                     double k = burnoutDecelTicks / 100.0;
                     limit = Math.max(limit, limit + (burnoutDecelFrom - limit) * k);
                  }
               } else {
                  limit = Math.min(limit, cruiseMax());
               }

               if (speed > limit && speed > 0.05) {
                  player.setDeltaMovement(motion.scale(limit / speed));
               }
            }
         }
      }
   }

   public static double cruiseAccel() {
      return FxConfig.SPEC.isLoaded() ? (Double)FxConfig.CRUISE_ACCEL.get() : 0.0175;
   }

   public static double cruiseMax() {
      return FxConfig.SPEC.isLoaded() ? (Double)FxConfig.CRUISE_MAX.get() : 4.4444;
   }

   public static boolean isThrustHeld() {
      return Throttle.engaged();
   }

   private static void recordTelemetry(long tick, int stage, Vec3 motion, double ceiling) {
      if (FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.TELEMETRY_LOG.get()) {
         try {
            Path path = telemetryPath();
            boolean fresh = !Files.exists(path);
            StringBuilder sb = new StringBuilder();
            if (fresh) {
               sb.append("tick,stage,speed,thrust,ceiling,vx,vy,vz\n");
            }

            sb.append(
               String.format(
                  Locale.ROOT,
                  "%d,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f%n",
                  tick,
                  stage,
                  motion.length(),
                  Throttle.value(),
                  ceiling,
                  motion.x,
                  motion.y,
                  motion.z
               )
            );
            Files.writeString(path, sb.toString(), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
         } catch (Throwable var9) {
         }
      }
   }

   private static void launchIntoCruise(LocalPlayer player) {
      if (player == null || player.onGround() || player.isSpectator()) {
         LOG.info("[projectmach] launch ignored - jump and press jump again to hover first");
      } else if (player.isInWater() || player.isInLava()) {
         LOG.info("[projectmach] cruise launch ignored - in fluid ({})", player.isInWater() ? "water" : "lava");
      } else if (!FuelGauge.canEngage()) {
         LOG.info("[projectmach] cruise launch ignored - not enough fuel ({})", FuelGauge.percentText());
      } else if (!SurvivalGate.canCruise()) {
         LOG.info("[projectmach] cruise launch ignored - survival licence (needs MK-II)");
      } else {
         double launch = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.CRUISE_LAUNCH_SPEED.get() : 3.0;
         player.setDeltaMovement(player.getLookAngle().scale(launch));
         player.startFallFlying();

         try {
            player.connection.send(new ServerboundPlayerCommandPacket(player, Action.START_FALL_FLYING));
         } catch (Throwable var4) {
         }

         ElytraPhysics.clearHover();
         ElytraPhysics.noteCruiseLaunch();
         MachProbe.event("cruise_launch", "v=" + String.format("%.2f", launch));
         LOG.info("[projectmach] launched into cruise at {} blocks/tick", String.format("%.2f", launch));
      }
   }

   private void tickActive(LocalPlayer player) {
      if (player == null) {
         leave("stopped gliding");
      } else if (!player.isFallFlying()) {
         if (!ElytraPhysics.reassertFlight(player)) {
            leave("stopped gliding");
         }
      } else if (!ElytraPhysics.wearingUnit(player)) {
         leave("Mach Drive Unit removed");
      } else if (SurvivalGate.offline()) {
         dropToLicenceStage(player);
      } else if (!SurvivalGate.stageAllowed(stage)) {
         dropToLicenceStage(player);
      } else if (stage == 0 && player.isFallFlying() && !SurvivalGate.canCruise()) {
         dropToLicenceStage(player);
      } else {
         if (stage == 3) {
            Stage3Sequence.tick();
            Stage3Sequence.maybeLayerStage2Wind(stage3TicksLeft);
            if (stage3TicksLeft <= 0) {
               revertToStage2();
            } else {
               stage3TicksLeft--;
            }
         }

         double min = stageMin(stage);
         double max = stageMax(stage);
         double speed = player.getDeltaMovement().length();
         double throttle = Throttle.value();
         boolean thrusting = throttle > 0.005;
         boolean countingDown = stage == 3 && Stage3Sequence.getState() == 1;
         Vec3 motion = player.getDeltaMovement();
         if (stageTarget > max) {
            stageTarget = Math.max(max, stageTarget - stage3Unwind());
         } else if (thrusting && !countingDown) {
            stageTarget = Math.min(max, Math.max(stageTarget, min) + thrustAccelPerTickSq(stage) * throttle);
         }

         if (!thrusting && !countingDown) {
            stageTarget = Math.min(stageTarget, speed);
         }

         motion = player.getDeltaMovement();
         speed = motion.length();
         if (stage == 1 && speed >= 17.15 && !countingDown) {
            LOG.info("[projectmach] stage 1 broke Mach 1 - handing over to stage 2 (no ignition)");
            enter(2, player, true);
         } else {
            double floor = stage == 2 ? Math.max(min * 0.9, 16.292499999999997) : min * 0.9;
            if (stage != 3 && !countingDown && speed < floor) {
               underFloorTicks++;
               if (underFloorTicks > 10) {
                  if (stage == 2) {
                     LOG.info("[projectmach] stage 2 fell below {} - handing back to stage 1", String.format("%.2f", floor));
                     enter(1, player, true);
                  } else {
                     leave("slowed below " + String.format("%.2f", min));
                  }
               }
            } else {
               underFloorTicks = 0;
            }
         }
      }
   }

   private static void enter(int newStage, LocalPlayer player) {
      enter(newStage, player, false);
   }

   private static void enter(int newStage, LocalPlayer player, boolean silent) {
      if (!FuelGauge.canEngage()) {
         LOG.info("[projectmach] boost unavailable - not enough fuel ({})", FuelGauge.percentText());
      } else if (!SurvivalGate.stageAllowed(newStage)) {
         LOG.info("[projectmach] stage {} blocked by survival licence", newStage);
      } else {
         int previousStage = stage;
         stage = newStage;
         if (!silent && newStage == 2 && previousStage == 1) {
            supersonicBoostPending = true;
         }

         underFloorTicks = 0;
         stage3TicksLeft = newStage == 3 ? stage3Duration() : 0;
         double min = stageMin(newStage);
         double max = stageMax(newStage);
         double speed = player.getDeltaMovement().length();
         if (silent) {
            stageTarget = speed;
         } else if (newStage == 3) {
            stageTarget = speed;
         } else if (newStage == 2) {
            double kick = Math.min(max, 18.865);
            stageTarget = Math.max(speed, kick);
            if (stageTarget > speed) {
               push(player, stageTarget - speed);
            }
         } else if (newStage == 1) {
            stageTarget = Math.max(speed, Math.min(max, 6.9444));
            if (stageTarget > speed) {
               push(player, stageTarget - speed);
            }
         } else {
            stageTarget = Math.max(speed, min);
         }

         if (!silent) {
            if (newStage != 3) {
               ignitePulseTicks = 15;
            }

            if (newStage == 2) {
               if (AfterburnerFx.jetpackVisualsEnabled()) {
                  AfterburnerFx.onBoostKeyPress();
                  ClientFxHandler.suppressMachCrossing(50);
               } else {
                  ClientFxHandler.triggerBoom(newStage);
               }
            } else {
               ClientFxHandler.triggerBoom(newStage);
            }

            if (newStage == 3) {
               BorderDash.arm(player);
               Stage3Sequence.begin();
            }

            ElytraSoundMute.silenceCurrent();
         }

         LOG.info(
            "[projectmach] overdrive stage {}{} (speed {} -> {}, ceiling {})",
            new Object[]{
               newStage, silent ? " (silent hand over)" : "", String.format("%.2f", speed), String.format("%.2f", stageTarget), String.format("%.1f", max)
            }
         );
         MachProbe.event("stage", "stage=" + newStage + (silent ? " silent" : ""));
      }
   }

   static void kickStage3() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && stage == 3) {
         double min = stageMin(3);
         double max = stageMax(3);
         double speed = player.getDeltaMovement().length();
         double ignition = Math.min(max, 35.15749999999999);
         stageTarget = Math.max(speed, ignition);
         if (stageTarget > speed) {
            push(player, stageTarget - speed);
         }

         underFloorTicks = 0;
         ignitePulseTicks = 15;
         LOG.info("[projectmach] stage 3 kick: {} -> {}", String.format("%.2f", speed), String.format("%.2f", stageTarget));
         BorderDash.begin(player, stage3TicksLeft);
      }
   }

   private static void clampToStageSpeed(int targetStage) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null) {
         Vec3 motion = player.getDeltaMovement();
         double speed = motion.length();
         double ceiling = stageMax(targetStage);
         if (speed > ceiling) {
            stageTarget = ceiling;
         }
      }
   }

   private static void cancelStage3(LocalPlayer player) {
      if (stage == 3) {
         LOG.info("[projectmach] stage 3 cancelled by the pilot at {}/t", String.format("%.2f", player.getDeltaMovement().length()));
         BorderDash.finish("overdrive cancelled", false);
         stage = 2;
         stage3TicksLeft = 0;
         underFloorTicks = 0;
         Stage3Sequence.stop();
         cooldownTicks = configuredCooldown();
         VoiceCallout.overdriveCancelled();
      }
   }

   public static boolean burnoutDecelActive() {
      if (burnoutDecelTicks > 0) {
         burnoutDecelTicks--;
      }

      return burnoutDecelTicks > 0;
   }

   public static float burnoutDecelProgress() {
      return 1.0F - Math.max(0, burnoutDecelTicks) / 100.0F;
   }

   private static void revertToStage2() {
      LocalPlayer glider = Minecraft.getInstance().player;
      burnoutDecelFrom = glider == null ? 0.0 : glider.getDeltaMovement().length();
      burnoutDecelTicks = 100;
      stage = 2;
      cooldownTicks = configuredCooldown();
      stage3TicksLeft = 0;
      underFloorTicks = 0;
      WindLoopSound carried = Stage3Sequence.revertToStage2();
      if (carried != null) {
         ClientFxHandler.adoptWindLoop(carried);
      }

      LocalPlayer burnedOut = Minecraft.getInstance().player;
      BorderDash.finish("overdrive burned out", false);
      MachProbe.event("od_end", "burnout ticks=" + stage3Duration() + " cooldown=" + cooldownTicks);
      LOG.info(
         "[projectmach] stage 3 burned out at speed {} - back to stage 2, unwinding target {} to {}",
         new Object[]{
            burnedOut == null ? "?" : String.format("%.2f", burnedOut.getDeltaMovement().length()),
            String.format("%.2f", stageTarget),
            String.format("%.2f", stageMax(2))
         }
      );
   }

   private static int configuredCooldown() {
      return FxConfig.SPEC.isLoaded() ? Math.max(0, (Integer)FxConfig.STAGE3_COOLDOWN.get()) : 1200;
   }

   private static int configuredCancelCooldown() {
      return FxConfig.SPEC.isLoaded() ? (Integer)FxConfig.STAGE3_CANCEL_COOLDOWN.get() : 100;
   }

   public static int stage3TicksLeftNow() {
      return stage3TicksLeft;
   }

   public static int stage3WindowTicks() {
      return stage3Duration();
   }

   private static int stage3Duration() {
      int fallback = 525;
      return FxConfig.SPEC.isLoaded() ? (Integer)FxConfig.STAGE3_DURATION.get() : fallback;
   }

   private static void dropToLicenceStage(LocalPlayer player) {
      if (SurvivalGate.offline()) {
         leave("core offline");
         ElytraPhysics.endFlight(player, "core offline");
      } else {
         int allowed = SurvivalGate.maxAllowedStage();
         if (allowed >= 1) {
            if (stage > allowed) {
               enter(allowed, player, true);
               LOG.info("[projectmach] flight clamped to stage {} by survival licence", allowed);
            }
         } else if (SurvivalGate.canCruise()) {
            leave("survival licence");
         } else {
            leave("survival licence");
            ElytraPhysics.stopGlideBilateral(player);
            ElytraPhysics.requestHover();
            LOG.info("[projectmach] licence fallback: gliding ended, back to hover");
         }
      }
   }

   private static void leave(String reason) {
      int previous = stage;
      if (previous == 3) {
         cooldownTicks = configuredCooldown();
         clampToStageSpeed(1);
      }

      stage = 0;
      stage3TicksLeft = 0;
      Stage3Sequence.stop();
      BorderDash.finish("overdrive off", false);
      LOG.info("[projectmach] overdrive OFF from stage {} ({})", previous, reason);
      MachProbe.event("stage", "stage=0 from=" + previous + " " + reason);
      playVanillaElytraSound();
   }

   private static void playVanillaElytraSound() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.player.isFallFlying() && stage == 0) {
         try {
            mc.getSoundManager().play(new ElytraOnPlayerSoundInstance(mc.player));
         } catch (Throwable var2) {
         }
      }
   }

   private static void push(LocalPlayer player, double add) {
      Vec3 velocity = player.getDeltaMovement();
      double speed = velocity.length();
      Vec3 direction = speed > 0.05 ? player.getDeltaMovement().scale(1.0 / speed) : player.getLookAngle();
      player.setDeltaMovement(velocity.add(direction.scale(add)));
   }

   private static double stageMin(int s) {
      boolean loaded = FxConfig.SPEC.isLoaded();
      if (s == 3) {
         return loaded ? (Double)FxConfig.STAGE3_MIN.get() : 18.0;
      } else if (s == 2) {
         return loaded ? (Double)FxConfig.STAGE2_MIN.get() : 10.0;
      } else {
         return loaded ? (Double)FxConfig.STAGE1_MIN.get() : 5.0;
      }
   }

   public static double getStageCeiling(int s) {
      double ceiling = stageMax(s);
      if (s == 1 && !SurvivalGate.supersonicAllowed()) {
         ceiling = Math.min(ceiling, 16.9785);
      }

      return ceiling;
   }

   private static double mass() {
      return FxConfig.SPEC.isLoaded() ? (Double)FxConfig.MASS_KG.get() : 45.0;
   }

   public static double dragCoefficient() {
      double cda = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.DRAG_AREA_M2.get() : 0.006;
      return 0.6125 * cda / mass();
   }

   public static double thrustForStage(int s) {
      if (!FxConfig.SPEC.isLoaded()) {
         return s == 3 ? 3974.0 : (s == 2 ? 972.0 : 508.0);
      } else if (s == 3) {
         return (Double)FxConfig.THRUST_OVERDRIVE_N.get();
      } else {
         return s == 2 ? (Double)FxConfig.THRUST_MAX_N.get() : (Double)FxConfig.THRUST_PUSH_N.get();
      }
   }

   public static double thrustAccelPerTickSq(int s) {
      return thrustForStage(s) / mass() * 0.0025;
   }

   private static double stageMax(int s) {
      double k = dragCoefficient();
      if (k < 1.0E-9) {
         return 60.0;
      } else {
         double derived = Math.sqrt(thrustAccelPerTickSq(s) / k);
         return s == 1 ? Math.min(derived, 17.5) : derived;
      }
   }

   public static void noteThrottleHeld() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         lastThrottleTick = mc.level.getGameTime();
      }
   }

   public static boolean coastDelayActive() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return false;
      } else {
         int delay = FxConfig.SPEC.isLoaded() ? (Integer)FxConfig.DRAG_DELAY_TICKS.get() : 40;
         return mc.level.getGameTime() - lastThrottleTick <= delay;
      }
   }

   private static double stage3Unwind() {
      return FxConfig.SPEC.isLoaded() ? (Double)FxConfig.STAGE3_UNWIND.get() : 0.22;
   }

   public static double overdriveAccelPerTick() {
      double dash = BorderDash.accelOverride();
      if (dash > 0.0) {
         return dash;
      } else {
         double kmhPerSecond = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.STAGE3_ACCEL_KMH_PER_SEC.get() : 500.0;
         return kmhPerSecond / 20.0 / 72.0;
      }
   }

   public static double overloadFallbackPerTick() {
      double kmhPerSecond = FxConfig.SPEC.isLoaded() ? (Double)FxConfig.STAGE3_FALLBACK_KMH_PER_SEC.get() : 720.0;
      return kmhPerSecond / 20.0 / 72.0;
   }

   public static boolean isOverdriveBurning() {
      return stage == 3 && Stage3Sequence.getState() == 2;
   }
}
