package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.item.MachDriveItem;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ElytraPhysics {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static boolean engagedLogged;
   public static volatile boolean probeNoPhysicsBefore;
   public static volatile boolean probeNoPhysicsAtMove;
   public static volatile double probeIntendedMove;
   public static volatile double probeActualMove;
   private static boolean hoverActive;
   private static final double WATER_HOVER_SPEED = 0.5555555555555556;
   private static final double LAVA_HOVER_SPEED = 0.4166666666666667;
   private static final double HOVER_SPEED_DEFAULT = 1.04;
   private static final double HOVER_SPRINT_MULTIPLIER = 1.6;
   private static final double HOVER_INERTIA = 0.3;
   private static boolean wasWearingUnit;
   private static boolean wasInWater;
   private static boolean wasInLava;
   private static int lastJumpPressTick = -1;
   private static int cruiseLaunchGrace;
   private static int cruiseLaunchReasserts;
   private static int strayGlideTicks;
   private static boolean wasDrawingBow;
   private static final Set<Integer> seenArrows = new HashSet<>();
   private static int glideReasserts;
   private static final int GLIDE_REASSERT_LIMIT = 200;
   private static final double REASSERT_MIN_SPEED = 1.5;

   public static boolean wearingUnit(LocalPlayer player) {
      return player != null && MachDriveItem.isWorn(player);
   }

   public static void tickHoverState(LocalPlayer player) {
      if (player != null && wearingUnit(player)) {
         tickAimProbe(player);
         tickArrowProbe(player);
         ShoulderAim.tick(player);
         if (player.isFallFlying()) {
            glideReasserts = 0;
         }

         if (player.isFallFlying() || hoverActive) {
            ServerBridge bridge = ServerBridge.current(Minecraft.getInstance());
            if (bridge != null) {
               bridge.syncRotation(player);
            }
         }

         if (player.isSpectator()) {
            hoverActive = false;
            wasInWater = false;
            wasInLava = false;
            lastJumpPressTick = -1;
            Autopilot.disengage("spectator");
            if (player.isFallFlying()) {
               stopGlideBilateral(player);
            }
         } else if (SurvivalGate.offline()) {
            if (hoverActive) {
               hoverActive = false;
               MachProbe.event("hover", "core offline");
            }

            lastJumpPressTick = -1;
            Autopilot.disengage("core offline");
            if (player.isFallFlying()) {
               stopGlideBilateral(player);
               MachProbe.event("flight_end", "core offline");
            }
         } else {
            boolean dry = FuelGauge.empty();
            if (dry && hoverActive) {
               hoverActive = false;
               MachProbe.event("hover", "fuel out");
            }

            boolean inLava = player.isInLava();
            boolean lavaEntry = inLava && !wasInLava;
            wasInLava = inLava;
            if (inLava && (lavaEntry && (player.isFallFlying() || hoverActive) || player.isFallFlying())) {
               Autopilot.disengage("lava");
               endFlight(player, "lava contact");
               Vec3 motion = player.getDeltaMovement();
               player.setDeltaMovement(motion.x * 0.3, Math.max(-0.3, motion.y * 0.3), motion.z * 0.3);
               lastJumpPressTick = -1;
            }

            boolean inWater = player.isInWater();
            boolean waterEntry = inWater && !wasInWater;
            wasInWater = inWater;
            if (!waterEntry || !player.isFallFlying() && !hoverActive) {
               if (inWater && player.isFallFlying()) {
                  endFlight(player, "water landing");
                  lastJumpPressTick = -1;
               } else {
                  Autopilot.tickGesture(player);
                  Autopilot.tick(player);
                  boolean touchingDown = player.verticalCollisionBelow || player.onGround() && !player.isInWater() && !player.isInLava();
                  if (touchingDown && cruiseLaunchGrace <= 0 && (player.isFallFlying() || hoverActive)) {
                     endFlight(player, "ground contact");
                  }

                  if (cruiseLaunchGrace > 0) {
                     cruiseLaunchGrace--;
                     if (!player.isFallFlying() && !hoverActive && cruiseLaunchReasserts > 0 && !player.onGround() && !player.isInWater() && !player.isInLava()) {
                        cruiseLaunchReasserts--;
                        player.startFallFlying();

                        try {
                           player.connection.send(new ServerboundPlayerCommandPacket(player, Action.START_FALL_FLYING));
                        } catch (Throwable var11) {
                        }

                        MachProbe.event("cruise_launch_reassert", "");
                        LOG.info("[projectmach] cruise launch re-asserted after a flag sync");
                     }
                  }

                  if (hoverActive && player.isFallFlying()) {
                     if (++strayGlideTicks >= 2) {
                        strayGlideTicks = 0;
                        stopGlideBilateral(player);
                        MachProbe.event("hover", "stray glide flag cleared");
                        LOG.info("[projectmach] hover: cleared a stray glide flag (flag sync while hovering)");
                     }
                  } else {
                     strayGlideTicks = 0;
                  }

                  Minecraft mc = Minecraft.getInstance();
                  if (ClientKeys.pressed(mc.options.keyJump)) {
                     if (!BorderDash.isLocked()) {
                        int tick = player.tickCount;
                        int window = cfgInt(FxConfig.MANEUVER_HOVER_DOUBLE_TAP_TICKS, 6);
                        if (lastJumpPressTick >= 0 && tick - lastJumpPressTick <= window) {
                           lastJumpPressTick = -1;
                           if (player.isFallFlying()) {
                              if (DabrBoost.getStage() < 2) {
                                 stopGlideBilateral(player);
                                 hoverActive = true;
                                 ChunkSkip.onHoverEntered(player);
                                 MachProbe.event("hover", "back from stage=" + DabrBoost.getStage());
                                 LOG.info("[projectmach] hover: switched back from subsonic stage {}", DabrBoost.getStage());
                              } else {
                                 MachProbe.event("hover", "blocked stage=" + DabrBoost.getStage());
                                 LOG.info("[projectmach] hover ignored - only stages below supersonic hand back (stage {})", DabrBoost.getStage());
                              }
                           } else if (hoverActive) {
                              hoverActive = false;
                              MachProbe.event("hover", "off - ground mode");
                              LOG.info("[projectmach] hover: released to the ground state");
                           } else if (dry) {
                              MachProbe.event("hover", "no fuel");
                           } else {
                              hoverActive = true;
                              ChunkSkip.onHoverEntered(player);
                              if (player.onGround()) {
                                 Vec3 motion = player.getDeltaMovement();
                                 player.setDeltaMovement(motion.x, 0.42, motion.z);
                              }

                              MachProbe.event("hover", "on");
                           }
                        } else {
                           lastJumpPressTick = tick;
                        }
                     }
                  }
               }
            } else {
               Autopilot.disengage("water");
               endFlight(player, "water landing");
               Vec3 motion = player.getDeltaMovement();
               player.setDeltaMovement(motion.x * 0.25, Math.min(0.0, motion.y * 0.25), motion.z * 0.25);
               lastJumpPressTick = -1;
            }
         }
      } else {
         hoverActive = false;
         wasInWater = false;
         wasInLava = false;
         lastJumpPressTick = -1;
         Autopilot.disengage("no unit");
      }
   }

   public static boolean isHovering(LocalPlayer player) {
      return player != null
         && wearingUnit(player)
         && hoverActive
         && !FuelGauge.empty()
         && (!player.onGround() || player.isInWater() || player.isInLava())
         && !player.isFallFlying()
         && !player.getAbilities().flying;
   }

   public static boolean ownsLimbAnimation(LocalPlayer player) {
      return player != null && wearingUnit(player) ? isHovering(player) || player.isFallFlying() || cruiseLaunchGrace > 0 && !player.onGround() : false;
   }

   public static boolean isHoverActive() {
      return hoverActive;
   }

   public static boolean suppressSneak(LocalPlayer player) {
      return player != null && !player.isSpectator() && wearingUnit(player) ? hoverActive || player.isFallFlying() : false;
   }

   public static void tickUnitPresence(LocalPlayer player) {
      if (player == null) {
         wasWearingUnit = false;
         resetFlightInput();
      } else {
         boolean worn = wearingUnit(player);
         if (wasWearingUnit && !worn) {
            boolean gliding = player.isFallFlying();
            endFlight(player, "unit removed");
            if (gliding) {
               player.setDeltaMovement(player.getDeltaMovement().scale(0.5));
            }
         }

         wasWearingUnit = worn;
      }
   }

   public static void suppressCreativeFlight(LocalPlayer player) {
      if (player != null && !player.isSpectator() && wearingUnit(player)) {
         if (player.getAbilities().flying) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
         }
      }
   }

   public static boolean hoverAvailable() {
      return !SurvivalGate.offline() && !FuelGauge.empty();
   }

   public static void requestHover() {
      if (hoverAvailable()) {
         hoverActive = true;
      }
   }

   public static void noteCruiseLaunch() {
      cruiseLaunchGrace = 12;
      cruiseLaunchReasserts = 2;
      strayGlideTicks = 0;
   }

   public static void stopGlideBilateral(LocalPlayer player) {
      player.stopFallFlying();
      ServerBridge bridge = ServerBridge.current(Minecraft.getInstance());
      if (bridge != null) {
         bridge.clearServerGlide(player);
      }
   }

   public static boolean reassertFlight(LocalPlayer player) {
      if (player == null
         || !wearingUnit(player)
         || player.isSpectator()
         || player.onGround()
         || player.isInWater()
         || player.isInLava()
         || SurvivalGate.offline()
         || hoverActive
         || player.getDeltaMovement().length() < 1.5) {
         glideReasserts = 0;
         return false;
      } else if (glideReasserts >= 200) {
         glideReasserts = 0;
         return false;
      } else {
         boolean first = glideReasserts++ == 0;
         player.startFallFlying();

         try {
            player.connection.send(new ServerboundPlayerCommandPacket(player, Action.START_FALL_FLYING));
         } catch (Throwable var3) {
         }

         if (first) {
            MachProbe.event("glide_reassert", "stage=" + DabrBoost.getStage());
            LOG.info("[projectmach] glide re-asserted after a stale flag sync (stage {})", DabrBoost.getStage());
         }

         return true;
      }
   }

   public static void clearHover() {
      hoverActive = false;
      lastJumpPressTick = -1;
   }

   private static void resetFlightInput() {
      hoverActive = false;
      lastJumpPressTick = -1;
      cruiseLaunchGrace = 0;
      cruiseLaunchReasserts = 0;
      strayGlideTicks = 0;
      glideReasserts = 0;
   }

   public static void endFlight(LocalPlayer player, String reason) {
      if (player != null) {
         boolean wasFlying = player.isFallFlying();
         boolean wasHovering = hoverActive;
         resetFlightInput();
         Autopilot.disengage("flight end");
         if (wasFlying) {
            stopGlideBilateral(player);
         }

         if (wasFlying || wasHovering) {
            MachProbe.event("flight_end", reason + (wasHovering ? " hover" : " cruise"));
         }
      }
   }

   public static boolean enabled(LocalPlayer player) {
      if (player == null || !wearingUnit(player) || player.isSpectator()) {
         return false;
      } else if (SurvivalGate.offline()) {
         return false;
      } else if (!player.isFallFlying() && FuelGauge.empty()) {
         return false;
      } else if ((player.isInWater() || player.isInLava()) && !hoverActive) {
         return false;
      } else {
         if (!player.isFallFlying()) {
            boolean grounded = player.onGround() && !player.isInWater() && !player.isInLava();
            if (player.getAbilities().flying || !hoverActive || grounded) {
               return false;
            }
         }

         if (!engagedLogged) {
            engagedLogged = true;
            LOG.info("[projectmach] own flight physics engaged (vanilla elytra branch replaced)");
            MachProbe.event("physics", "engaged");
         }

         return true;
      }
   }

   public static void travel(LocalPlayer player) {
      if (player.isFallFlying() && RealisticFlight.isActive(player)) {
         RealisticFlight.travel(player);
      } else if (!player.isFallFlying()) {
         travelHover(player);
      } else {
         Vec3 motion = player.getDeltaMovement();
         double speed = motion.length();
         if (!Double.isFinite(speed)) {
            player.setDeltaMovement(Vec3.ZERO);
            motion = Vec3.ZERO;
            speed = 0.0;
         }

         Vec3 heading = speed > 0.05 ? motion.scale(1.0 / speed) : player.getLookAngle();
         if (speed < 0.05) {
            speed = 0.05;
         }

         int stage = DabrBoost.getStage();
         double ceiling = DabrBoost.getStageCeiling(stage);
         double k = DabrBoost.dragCoefficient();
         double gravity = cfg(FxConfig.GRAVITY_MS, 9.81) * 0.0025;
         double pitchUp = -Math.sin(Math.toRadians(player.getXRot()));
         boolean countingDown = stage == 3 && Stage3Sequence.getState() == 1;
         double throttle = Throttle.value();
         boolean throttled = !FuelGauge.empty() && stage != 0 && !countingDown && throttle > 0.005;
         double gravityAlong = -gravity * pitchUp;
         if (DabrBoost.isOverdriveBurning()) {
            speed += DabrBoost.overdriveAccelPerTick();
         } else {
            double thrustAccel = throttled ? (stage == 0 ? DabrBoost.cruiseAccel() : DabrBoost.thrustAccelPerTickSq(stage)) * throttle : 0.0;
            double drag = k * speed * speed;
            if (stage != 0 && speed > ceiling) {
               drag = Math.min(drag, DabrBoost.overloadFallbackPerTick());
            }

            if (throttled) {
               DabrBoost.noteThrottleHeld();
            } else if (DabrBoost.coastDelayActive()) {
               drag = 0.0;
            }

            speed = Math.max(0.0, speed + thrustAccel - drag + gravityAlong);
         }

         if (stage == 2 && speed > ceiling) {
            speed = Math.max(ceiling, speed - DabrBoost.overloadFallbackPerTick());
         }

         if (stage != 3) {
            double limit = cfg(FxConfig.ABSOLUTE_SPEED_LIMIT, 200.0);
            if (stage == 0) {
               limit = Math.min(limit, DabrBoost.cruiseMax());
            } else {
               double slack = stage == 1 && !SurvivalGate.supersonicAllowed() ? 1.0 : 1.05;
               limit = Math.min(limit, ceiling * slack);
            }

            speed = Math.min(speed, limit);
         }

         Vec3 look = player.getLookAngle();
         double dot = Math.max(-1.0, Math.min(1.0, heading.dot(look)));
         double turned = Math.acos(dot);
         if (cfgBool(FxConfig.ENABLE_TURN_ASSIST, true)) {
            double cost = cfg(FxConfig.TURN_SPEED_COST, 0.18) * (turned / Math.PI);
            speed *= 1.0 - Math.max(0.0, Math.min(0.9, cost));
         }

         if (FlightFeel.isManeuverMode()) {
            double maxTurn = 0.05;
            if (turned > maxTurn) {
               Vec3 axis = heading.cross(look);
               heading = axis.lengthSqr() < 1.0E-8 ? look : rotateAround(heading, axis.normalize(), maxTurn).normalize();
            } else {
               heading = look;
            }
         } else {
            heading = look;
         }

         probe(player, stage, speed, heading, look, turned);
         Vec3 next = heading.scale(speed);
         double glideSpeed = cfg(FxConfig.STALL_SPEED, 0.5);
         if (speed < glideSpeed) {
            double deficit = (glideSpeed - speed) / glideSpeed;
            double sink = Math.max(0.0, Math.min(1.0, deficit)) * cfg(FxConfig.STALL_SINK, 0.2);
            next = next.add(0.0, -sink, 0.0);
         }

         double horizontalSpeed = Math.sqrt(next.x * next.x + next.z * next.z);
         probeNoPhysicsBefore = player.noPhysics;
         boolean skipCollision = ChunkSkip.shouldSkipCollision(player, horizontalSpeed);
         if (!skipCollision) {
            next = ChunkSkip.landingFlare(player, next);
         }

         next = Autopilot.apply(player, next);
         probeNoPhysicsAtMove = skipCollision;
         probeIntendedMove = next.length();
         player.setDeltaMovement(next);
         moveFlight(player, next, skipCollision);
         probeActualMove = player.getDeltaMovement().length();
         if (player.onGround()) {
            stopGlideBilateral(player);
         }
      }
   }

   private static Vec3 rotateAround(Vec3 vector, Vec3 axis, double angleRad) {
      double cos = Math.cos(angleRad);
      double sin = Math.sin(angleRad);
      return vector.scale(cos).add(axis.cross(vector).scale(sin)).add(axis.scale(axis.dot(vector) * (1.0 - cos)));
   }

   private static void travelHover(LocalPlayer player) {
      Minecraft mc = Minecraft.getInstance();
      double speed = cfg(FxConfig.HOVER_SPEED, 1.04);
      if (!player.isInWater() && !player.isInLava() && mc.options != null && mc.options.keySprint.isDown()) {
         speed *= 1.6;
      }

      if (player.isInWater()) {
         speed = Math.min(speed, 0.5555555555555556);
      }

      if (player.isInLava()) {
         speed = Math.min(speed, 0.4166666666666667);
      }

      double forward = (mc.options.keyUp.isDown() ? 1.0 : 0.0) - (mc.options.keyDown.isDown() ? 1.0 : 0.0);
      double strafe = (mc.options.keyLeft.isDown() ? 1.0 : 0.0) - (mc.options.keyRight.isDown() ? 1.0 : 0.0);
      double vertical = (mc.options.keyJump.isDown() ? 1.0 : 0.0) - (mc.options.keyShift.isDown() ? 1.0 : 0.0);
      double yaw = Math.toRadians(player.getYRot());
      double sin = Math.sin(yaw);
      double cos = Math.cos(yaw);
      Vec3 target = new Vec3((strafe * cos - forward * sin) * speed, vertical * speed, (forward * cos + strafe * sin) * speed);
      if (target.lengthSqr() > speed * speed) {
         target = target.normalize().scale(speed);
      }

      Vec3 current = player.getDeltaMovement();
      Vec3 velocity = current.lerp(target, 0.3);
      if (current.length() <= speed && velocity.lengthSqr() > speed * speed) {
         velocity = velocity.normalize().scale(speed);
      }

      if (velocity.lengthSqr() < 1.0E-6) {
         velocity = Vec3.ZERO;
      }

      player.setDeltaMovement(velocity);
      probeNoPhysicsBefore = player.noPhysics;
      probeNoPhysicsAtMove = false;
      probeIntendedMove = velocity.length();
      moveFlight(player, velocity, false);
      probeActualMove = player.getDeltaMovement().length();
   }

   static void moveFlight(LocalPlayer player, Vec3 velocity, boolean skipCollision) {
      boolean previous = player.noPhysics;
      try {
         player.noPhysics = skipCollision;
         player.move(MoverType.SELF, velocity);
      } finally {
         player.noPhysics = previous;
      }
   }

   private static void probe(LocalPlayer player, int stage, double speed, Vec3 heading, Vec3 look, double angle) {
      if (FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.ENABLE_DEBUG.get()) {
         if (player.tickCount % 10 == 0) {
            LOG.info(
               "[projectmach] flight: stage={} speed={}/t mach={} pitch={} heading=({},{},{}) look=({},{},{}) angle={}",
               new Object[]{
                  stage,
                  f(speed),
                  f(speed / 17.15),
                  f(player.getXRot()),
                  f(heading.x),
                  f(heading.y),
                  f(heading.z),
                  f(look.x),
                  f(look.y),
                  f(look.z),
                  f(Math.toDegrees(angle))
               }
            );
         }
      }
   }

   private static String f(double v) {
      return String.format(Locale.ROOT, "%.3f", v);
   }

   private static void tickAimProbe(LocalPlayer player) {
      boolean drawingBow = player.isUsingItem() && player.getUseItem().is(Items.BOW);
      if (wasDrawingBow && !drawingBow) {
         try {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = mc.getSingleplayerServer();
            ServerPlayer sp = server == null ? null : server.getPlayerList().getPlayer(player.getUUID());
            if (sp == null) {
               MachProbe.event("aim_release", "no integrated server player");
            } else {
               MachProbe.event(
                  "aim_release",
                  String.format(
                     Locale.ROOT,
                     "client yaw=%.2f pitch=%.2f pos=(%.2f,%.2f,%.2f) | server yaw=%.2f pitch=%.2f pos=(%.2f,%.2f,%.2f) | stale=%s hover=%s glide=%s",
                     player.getYRot(),
                     player.getXRot(),
                     player.getX(),
                     player.getY(),
                     player.getZ(),
                     sp.getYRot(),
                     sp.getXRot(),
                     sp.getX(),
                     sp.getY(),
                     sp.getZ(),
                     ChunkSkip.isPositionStale(),
                     isHovering(player),
                     player.isFallFlying()
                  )
               );
            }
         } catch (Throwable var5) {
            MachProbe.event("aim_release", "probe failed: " + var5);
         }
      }

      wasDrawingBow = drawingBow;
   }

   private static void tickArrowProbe(LocalPlayer player) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         seenArrows.clear();
      } else {
         try {
            for (AbstractArrow arrow : mc.level.getEntitiesOfClass(AbstractArrow.class, player.getBoundingBox().inflate(24.0), arrowx -> arrowx.getOwner() == player)) {
               if (seenArrows.add(arrow.getId())) {
                  Vec3 pos = arrow.position();
                  Vec3 velocity = arrow.getDeltaMovement();
                  MachProbe.event(
                     "arrow_spawn",
                     String.format(
                        Locale.ROOT,
                        "pos=(%.2f,%.2f,%.2f) eye=(%.2f,%.2f,%.2f) vel=(%.2f,%.2f,%.2f) | player pitch=%.2f yaw=%.2f",
                        pos.x,
                        pos.y,
                        pos.z,
                        player.getX(),
                        player.getEyeY(),
                        player.getZ(),
                        velocity.x,
                        velocity.y,
                        velocity.z,
                        player.getXRot(),
                        player.getYRot()
                     )
                  );
               }
            }

            if (seenArrows.size() > 128) {
               seenArrows.clear();
            }
         } catch (Throwable var7) {
         }
      }
   }

   private static boolean thrustHeld() {
      return Throttle.engaged();
   }

   private static double cfg(DoubleValue value, double fallback) {
      return FxConfig.SPEC.isLoaded() ? (Double)value.get() : fallback;
   }

   private static boolean cfgBool(BooleanValue value, boolean fallback) {
      return FxConfig.SPEC.isLoaded() ? (Boolean)value.get() : fallback;
   }

   private static int cfgInt(IntValue value, int fallback) {
      return FxConfig.SPEC.isLoaded() ? (Integer)value.get() : fallback;
   }

   private ElytraPhysics() {
   }
}
