package dev.local.elytraflightfx.client;

import java.util.concurrent.ConcurrentHashMap;

public final class PathHeights {
   private static final long TTL_MS = 3000L;
   private static final ConcurrentHashMap<Long, long[]> CACHE = new ConcurrentHashMap<>();

   private PathHeights() {
   }

   public static void offer(int x, int z, int height) {
      if (height != Integer.MIN_VALUE) {
         CACHE.put(key(x, z), new long[]{height, System.currentTimeMillis()});
         if (CACHE.size() > 8192) {
            CACHE.clear();
         }
      }
   }

   public static int get(int x, int z) {
      long k = key(x, z);
      long[] entry = CACHE.get(k);
      if (entry == null) {
         return Integer.MIN_VALUE;
      } else if (System.currentTimeMillis() - entry[1] > 3000L) {
         CACHE.remove(k);
         return Integer.MIN_VALUE;
      } else {
         return (int)entry[0];
      }
   }

   public static void clear() {
      CACHE.clear();
   }

   private static long key(int x, int z) {
      return (long)x << 32 ^ z & 4294967295L;
   }
}
