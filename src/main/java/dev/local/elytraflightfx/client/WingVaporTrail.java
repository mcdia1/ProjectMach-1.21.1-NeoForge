package dev.local.elytraflightfx.client;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.phys.Vec3;

/** Distance-sampled world-space history for one wing. Only the client thread mutates it. */
final class WingVaporTrail {
   static final class Point {
      double x, y, z, time;
      float intensity, seed;
      boolean start;

      void set(double x, double y, double z, double time, float intensity, float seed, boolean start) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.time = time;
         this.intensity = intensity;
         this.seed = seed;
         this.start = start;
      }
   }

   private Point[] points = new Point[0];
   private int first, count;
   private Vec3 last, tangent;
   private double remaining;
   private float lastIntensity, phase;

   int size() {
      return count;
   }

   Point get(int index) {
      return points[(first + index) % points.length];
   }

   void clear() {
      first = count = 0;
      last = tangent = null;
   }

   void prepare(int capacity, double oldest) {
      if (capacity != points.length) {
         clear();
         points = new Point[capacity];
         for (int i = 0; i < capacity; i++) points[i] = new Point();
      }
      while (count > 0 && get(0).time <= oldest) pop();
   }

   private void pop() {
      first = (first + 1) % points.length;
      count--;
      if (count > 0) get(0).start = true;
   }

   // Keep the newest quarter at full resolution. Never remove either end of a break.
   private void makeRoom(double lifetime) {
      int write = 0;
      for (int i = 0; i < count; i++) {
         Point p = get(i);
         if (i % 2 == 1 && i < count * 3 / 4 && !p.start && !get(i + 1).start
               && get(i + 1).time - get(i - 1).time <= 3.0 * lifetime / count) {
            continue;
         }
         if (write != i) get(write).set(p.x, p.y, p.z, p.time, p.intensity, p.seed, p.start);
         write++;
      }
      count = write;
      if (count == points.length) pop();
   }

   private void add(double x, double y, double z, double tick, float strength, boolean start, int lifetime) {
      if (count == points.length) makeRoom(lifetime);
      get(count).set(x, y, z, tick, strength, phase, start || count == 0);
      count++;
   }

   void sample(Vec3 tip, double tick, float strength, double spacing, int lifetime) {
      if (strength < 0.02F) {
         last = tangent = null;
         return;
      }
      if (last == null || count == 0) {
         phase = ThreadLocalRandom.current().nextFloat();
         add(tip.x, tip.y, tip.z, tick, strength, true, lifetime);
         remaining = spacing;
      } else {
         Vec3 delta = tip.subtract(last);
         double length = delta.length();
         if (length > 1.0E-7) {
            // Bounded cubic tangents avoid overshoot when the aircraft reverses or brakes.
            Vec3 start = tangent == null ? delta : tangent.add(delta).scale(0.5);
            if (start.lengthSqr() > length * length) start = start.normalize().scale(length);
            double step = Math.max(spacing, length / (points.length / 2));
            for (double distance = remaining; distance <= length; distance += step) {
               double t = distance / length;
               double curve = t * (1.0 - t) * (1.0 - t);
               add(last.x + delta.x * t + (start.x - delta.x) * curve,
                   last.y + delta.y * t + (start.y - delta.y) * curve,
                   last.z + delta.z * t + (start.z - delta.z) * curve,
                   tick - 1.0 + t, (float)(lastIntensity + (strength - lastIntensity) * t), false, lifetime);
            }
            remaining = remaining > length ? remaining - length : step - (length - remaining) % step;
            remaining = Math.min(remaining, spacing);
            tangent = delta;
         }
      }
      last = tip;
      lastIntensity = strength;
   }

   boolean connected() {
      return last != null && count != 0;
   }
}
