package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3d;

/** One triangle strip with degenerate joins between disconnected runs and opposite wings. */
final class WingVaporRibbon {
   private final WingVaporTrail.Point lead = new WingVaporTrail.Point();
   private final Vector3d side = new Vector3d();
   private final Vector3d previousSide = new Vector3d();
   private final Vector3d eye = new Vector3d();
   private final Vector3d edge = new Vector3d();
   private final Vector3d lastEdge = new Vector3d();
   private VertexConsumer buffer;
   private WingVaporLayers layers;
   private Vec3 camera;
   private double now, lifetime, initial, growth, distance;
   private int lastSeed, lastAlpha;
   private float lastAge;
   private boolean started;
   private double pixelScale, pixelOffset;

   void projection(Matrix4f projection, int viewportHeight) {
      double focalLength = Math.max(1.0, Math.abs(projection.m11()) * viewportHeight * 0.5);
      pixelScale = Math.abs(projection.m23()) / focalLength;
      pixelOffset = Math.abs(projection.m33()) / focalLength;
   }

   void begin(VertexConsumer buffer, Vec3 camera, double now, double lifetime, double initial, double growth, double distance) {
      layers = null;
      this.buffer = buffer;
      this.camera = camera;
      this.now = now;
      this.lifetime = lifetime;
      this.initial = initial;
      this.growth = growth;
      this.distance = distance;
      started = false;
   }

   void useLayers(WingVaporLayers layers) { this.layers = layers; }

   void append(WingVaporTrail trail, Vec3 tip, float strength) {
      int visible = trail.size();
      while (visible > 0 && trail.get(visible - 1).time > now) visible--;
      if (visible == 0) return;
      WingVaporTrail.Point end = trail.get(visible - 1);
      boolean sameRun = visible == trail.size() || !trail.get(visible).start;
      boolean attach = sameRun && tip != null && tip.distanceToSqr(end.x, end.y, end.z) > 1.0E-8;
      if (attach) lead.set(tip.x, tip.y, tip.z, now, strength, end.seed, false);

      WingVaporTrail.Point previous = null;
      WingVaporTrail.Point point = null;
      for (int i = 0; i < visible + (attach ? 1 : 0); i++) {
         WingVaporTrail.Point next = i < visible ? trail.get(i) : lead;
         boolean inRange = now - next.time < lifetime && camera.distanceToSqr(next.x, next.y, next.z) < distance * distance;
         if (!inRange || next.start) {
            if (previous != null) pair(previous, point, null);
            previous = point = null;
         }
         if (inRange) {
            if (point != null) pair(previous, point, next);
            previous = point;
            point = next;
         }
      }
      if (previous != null) pair(previous, point, null);
   }

   private void pair(WingVaporTrail.Point previous, WingVaporTrail.Point p, WingVaporTrail.Point next) {
      WingVaporTrail.Point from = previous == null ? p : previous;
      WingVaporTrail.Point to = next == null ? p : next;
      eye.set(p.x - camera.x, p.y - camera.y, p.z - camera.z);
      double range = eye.length();
      // Shared centred tangents give both triangles the same two vertices at each bend.
      side.set(to.x - from.x, to.y - from.y, to.z - from.z).cross(eye);
      if (side.lengthSquared() < 1.0E-14) {
         if (previous != null) side.set(previousSide);
         else if (Math.abs(eye.y) < range * 0.9) side.set(-eye.z, 0, eye.x);
         else side.set(1, 0, 0);
      }
      side.normalize();
      if (previous != null && side.dot(previousSide) < 0) side.negate();
      previousSide.set(side);

      float age = (float)Math.clamp((now - p.time) / lifetime, 0.0, 1.0);
      double width = initial + growth * Math.pow(age, 0.7);
      double visibility = Math.clamp((distance - range) / (distance * 0.12), 0.0, 1.0);
      // Cover at least one pixel on distant curves while preserving integrated opacity.
      double rasterWidth = Math.max(width, 0.8 * (pixelScale * range + pixelOffset));
      int alpha = (int)Math.round(255.0 * p.intensity * visibility * width / rasterWidth);
      if (layers != null) {
         layers.pair(previous == null, eye, side, rasterWidth, age, p.seed, alpha);
         return;
      }
      int seed = Math.round(255.0F * p.seed);
      edge.set(eye).fma(-rasterWidth, side);
      if (previous == null && started) {
         vertex(lastEdge, 1, lastAge, lastSeed, lastAlpha);
         vertex(edge, -1, age, seed, alpha);
      }
      vertex(edge, -1, age, seed, alpha);
      lastEdge.set(eye).fma(rasterWidth, side);
      vertex(lastEdge, 1, age, seed, alpha);
      lastAge = age;
      lastAlpha = alpha;
      lastSeed = seed;
      started = true;
   }

   private void vertex(Vector3d pos, float across, float age, int seed, int alpha) {
      buffer.addVertex((float)pos.x, (float)pos.y, (float)pos.z).setUv(across, age).setColor(seed, 255, 255, alpha);
   }
}
