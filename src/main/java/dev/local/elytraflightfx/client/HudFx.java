package dev.local.elytraflightfx.client;

public final class HudFx {
   private static float offline;
   private static final int OFFLINE_R = 255;
   private static final int OFFLINE_G = 8;
   private static final int OFFLINE_B = 4;

   private HudFx() {
   }

   public static void setOffline(float weight) {
      offline = Math.max(0.0F, Math.min(1.0F, weight));
   }

   public static float offline() {
      return offline;
   }

   private static boolean dead() {
      return offline > 0.001F;
   }

   public static int tint(int argb) {
      return !dead() ? argb : argb & 0xFF000000 | 0xFF0000 | 2048 | 4;
   }

   public static float alpha() {
      return dead() ? offline : 1.0F;
   }

   public static int fill(int argb) {
      if (!dead()) {
         return argb;
      } else {
         int alpha = Math.round((argb >>> 24 & 0xFF) * offline);
         return alpha << 24 | 0xFF0000 | 2048 | 4;
      }
   }
}
