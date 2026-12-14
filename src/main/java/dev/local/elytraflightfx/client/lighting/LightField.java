package dev.local.elytraflightfx.client.lighting;

import java.util.Arrays;
import net.minecraft.world.phys.Vec3;

/** One pilot. Store positions in doubles until the final camera-independent, shell-relative subtraction. */
public final class LightField {
   public static final int CAPACITY = 8;
   public record Source(long id, Vec3 position, float radius, float power, float r, float g, float b) {}
   @FunctionalInterface public interface Visibility { float test(Vec3 origin, Source light); }
   public static final class Slot {
      public Source light;
      public Vec3 position;
      public float red, green, blue;
      public float left, right, power, target, targetLeft, targetRight;
   }
   public final Slot[] slots = new Slot[CAPACITY];
   private final Source[] best = new Source[CAPACITY];
   private final double[] score = new double[CAPACITY];
   private int limit;
   public Vec3 gradient = Vec3.ZERO;
   public float sky, block, sun;
   private Vec3 goalGradient = Vec3.ZERO;
   private float goalSky, goalBlock, goalSun;
   private boolean fresh = true;
   private long last;

   public LightField() { Arrays.setAll(slots,i -> new Slot()); }

   public void begin(int count, float block, float sky, float sun, Vec3 gradient) {
      limit = Math.clamp(count,1,CAPACITY);
      Arrays.fill(best,null);
      Arrays.fill(score,0);
      goalSky = sky;
      goalBlock = block;
      goalSun = sun;
      goalGradient = gradient;
   }

   public static double attenuation(double distance, double radius) {
      double t = Math.max(0,1-distance/radius);
      return t*t/(1+0.1*distance+0.03*distance*distance);
   }

   public void consider(Source s, Vec3 origin) {
      double d2 = origin.distanceToSqr(s.position);
      if (d2 >= s.radius*s.radius) return;
      double value = s.power*attenuation(Math.sqrt(d2),s.radius);
      for (Slot old : slots) if (old.light != null && old.light.id == s.id) { value *= 1.12; break; }
      int index = limit;
      while (index > 0 && value > score[index-1]) index--;
      if (index == limit) return;
      for (int i=limit-1;i>index;i--) {
         best[i]=best[i-1];
         score[i]=score[i-1];
      }
      best[index]=s;
      score[index]=value;
   }

   public void resolve(Vec3 left, Vec3 right, Visibility visibility, boolean trace) {
      for (Slot slot : slots) slot.target=0;
      // Keep stable IDs in their own slots even when two lights exchange rank.
      for (int i=0; i<limit; i++) {
         Source s=best[i];
         if (s == null) break;
         for (Slot slot : slots) if (slot.light!=null && slot.light.id==s.id) {
            update(slot,s,left,right,visibility,trace);
            best[i]=null;
            break;
         }
      }
      for (int i=0; i<limit; i++) if (best[i]!=null) {
         Slot pick=null;
         for (Slot slot : slots) if (slot.target==0 && (pick==null || slot.power<pick.power)) pick=slot;
         if (pick!=null) {
            pick.power=0;
            pick.light=null;
            update(pick,best[i],left,right,visibility,true);
         }
      }
      if (fresh) advance(System.nanoTime(),0.15);
   }

   private static void update(Slot slot, Source light, Vec3 left, Vec3 right, Visibility visibility, boolean trace) {
      if (trace) {
         slot.targetLeft = visibility.test(left,light);
         slot.targetRight = visibility.test(right,light);
      }
      if (slot.light == null) {
         slot.position=light.position;
         slot.red=light.r;
         slot.green=light.g;
         slot.blue=light.b;
         slot.left=slot.targetLeft;
         slot.right=slot.targetRight;
      }
      slot.light=light;
      slot.target=light.power;
   }

   public void advance(long now, double tau) {
      float alpha=fresh ? 1 : (float)(-Math.expm1(-Math.max(0,now-last)*1e-9/tau));
      last=now;
      fresh=false;
      sky += (goalSky-sky)*alpha;
      block += (goalBlock-block)*alpha;
      sun += (goalSun-sun)*alpha;
      gradient=gradient.add(goalGradient.subtract(gradient).scale(alpha));
      for (Slot slot : slots) {
         if (slot.light==null) continue;
         // A held lamp can move or change colour without changing its owner and hand ID.
         Vec3 point=slot.light.position;
         if (point!=slot.position) {
            double d2=point.distanceToSqr(slot.position);
            slot.position=(d2<1e-8 || d2>16) ? point : slot.position.add(point.subtract(slot.position).scale(alpha));
         }
         slot.red+=(slot.light.r-slot.red)*alpha;
         slot.green+=(slot.light.g-slot.green)*alpha;
         slot.blue+=(slot.light.b-slot.blue)*alpha;
         slot.power+=(slot.target-slot.power)*alpha;
         slot.left+=(slot.targetLeft-slot.left)*alpha;
         slot.right+=(slot.targetRight-slot.right)*alpha;
         if (slot.target==0 && slot.power<0.001F) { slot.light=null; slot.power=0; }
      }
   }
}
