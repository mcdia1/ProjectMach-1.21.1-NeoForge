package dev.local.elytraflightfx.client;

import static dev.local.elytraflightfx.FxConfig.*;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

final class WingVaporEmitter {
   private static final double G_PER_TICK = 9.8 / 400.0;
   private static final double TELEPORT_DISTANCE = 512.0;
   final WingVaporTrail left = new WingVaporTrail();
   final WingVaporTrail right = new WingVaporTrail();
   private LocalPlayer owner;
   private Vec3 position, velocity;
   private Vec3 lastRight;
   private boolean aircraft;
   private long tick;
   private float previousStrength, strength;

   void reset() {
      owner = null;
      position = velocity = lastRight = null;
      tick = 0;
      strength = previousStrength = 0;
      left.clear();
      right.clear();
   }

   boolean owns(LocalPlayer player) {
      return player == owner;
   }

   private static double smooth(double start, double full, double value) {
      double t = Math.clamp((value - start) / Math.max(full - start, 1.0E-6), 0.0, 1.0);
      return t * t * (3.0 - 2.0 * t);
   }

   static double load(Vec3 previous, Vec3 current) {
      if (previous == null || previous.lengthSqr() < 1.0E-8) return 0.0;
      // Project out acceleration along the flight path, including a straight boost.
      return current.cross(previous).length() / (previous.length() * G_PER_TICK);
   }

   private static double omega() {
      double x = RealisticFlight.probeOmega(0);
      double y = RealisticFlight.probeOmega(1);
      double z = RealisticFlight.probeOmega(2);
      return Math.sqrt(x * x + y * y + z * z);
   }

   void update(LocalPlayer player) {
      boolean realistic = EffectAnchor.bodyFrame(player);
      Vec3 current = player.position();
      Vec3 motion = player.getDeltaMovement();
      if (player != owner || realistic != aircraft || position == null
            || position.distanceToSqr(current) > TELEPORT_DISTANCE * TELEPORT_DISTANCE) {
         reset();
         owner = player;
         aircraft = realistic;
      }
      tick++;
      double g = smooth(WING_VAPOR_G_START.get(), WING_VAPOR_G_FULL.get(), load(velocity, motion));
      double spin = realistic ? smooth(WING_VAPOR_OMEGA_START.get(), WING_VAPOR_OMEGA_FULL.get(), omega()) : 0;
      double speed = smooth(WING_VAPOR_MIN_SPEED.get(), WING_VAPOR_FULL_SPEED.get(), motion.length());
      double target = Math.max(g, spin) * speed;
      previousStrength = strength;
      strength += (target - strength) * (target > strength ? WING_VAPOR_RISE_RATE.get() : WING_VAPOR_FALL_RATE.get());
      position = current;
      velocity = motion;

      int lifetime = WING_VAPOR_LIFETIME_TICKS.get();
      int capacity = WING_VAPOR_MAX_POINTS.get();
      left.prepare(capacity, tick - 1 - lifetime);
      right.prepare(capacity, tick - 1 - lifetime);
      Vec3 forward = EffectAnchor.axis(player, motion);
      Vec3 up = EffectAnchor.up(player);
      Vec3 side = realistic ? EffectAnchor.right(player) : vanillaRight(forward);
      lastRight = side;
      Vec3 centre = offset(current, forward, up);
      Vec3 span = side.scale(WING_VAPOR_TIP_HALF_SPAN.get());
      double spacing = WING_VAPOR_SAMPLE_SPACING.get();
      left.sample(centre.subtract(span), tick, strength, spacing, lifetime);
      right.sample(centre.add(span), tick, strength, spacing, lifetime);
   }

   private Vec3 vanillaRight(Vec3 forward) {
      Vec3 horizontal = new Vec3(forward.z, 0, -forward.x);
      if (horizontal.lengthSqr() < 1.0E-6) return lastRight == null ? new Vec3(1, 0, 0) : lastRight;
      Vec3 side = horizontal.normalize();
      return lastRight != null && side.dot(lastRight) < 0 ? side.scale(-1) : side;
   }

   private static Vec3 offset(Vec3 pos, Vec3 forward, Vec3 up) {
      return pos.add(forward.scale(WING_VAPOR_TIP_FORWARD_OFFSET.get())).add(up.scale(WING_VAPOR_TIP_UP_OFFSET.get()));
   }

   double time(float partial) {
      return tick - 1.0 + partial;
   }

   float intensity(float partial) {
      return previousStrength + partial * (strength - previousStrength);
   }

   Vec3 tip(LocalPlayer player, float partial, int sign) {
      Vec3 centre = offset(player.getPosition(partial), EffectAnchor.axis(player, velocity), EffectAnchor.up(player));
      Vec3 side = aircraft ? EffectAnchor.right(player) : lastRight;
      return centre.add(side.scale(sign * WING_VAPOR_TIP_HALF_SPAN.get()));
   }
}
