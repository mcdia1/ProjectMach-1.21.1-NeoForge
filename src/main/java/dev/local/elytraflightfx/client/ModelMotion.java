package dev.local.elytraflightfx.client;

public final class ModelMotion {
   private static final int MAX_SAMPLES = 96;
   private static final float[] PREVIOUS = new float[96];
   private static final long FRESH_NANOS = 150000000L;
   private static int previousLength;
   private static boolean sampled;
   private static float activity;
   private static long sampledNanos;

   public static void sample(float[] boneTransforms, float[] boneQuaternions) {
      float[] source = boneQuaternions;
      if (boneQuaternions == null || boneQuaternions.length == 0) {
         source = boneTransforms;
      }

      if (source != null && source.length != 0) {
         int count = Math.min(source.length, 96);
         float change = 0.0F;
         if (sampled && count == previousLength) {
            for (int i = 0; i < count; i++) {
               change += Math.abs(source[i] - PREVIOUS[i]);
            }

            change /= count;
         } else {
            sampled = true;
         }

         for (int i = 0; i < count; i++) {
            PREVIOUS[i] = source[i];
         }

         previousLength = count;
         activity = activity + (Math.min(1.0F, change * 8.0F) - activity) * 0.35F;
         sampledNanos = System.nanoTime();
      }
   }

   public static float activity() {
      return System.nanoTime() - sampledNanos < 150000000L ? activity : 0.0F;
   }

   private ModelMotion() {
   }
}
