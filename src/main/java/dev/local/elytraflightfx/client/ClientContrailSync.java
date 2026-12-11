package dev.local.elytraflightfx.client;

import java.util.UUID;

public final class ClientContrailSync {
   public static void accept(int senderId, float[] points, float[] ages, int count) {
      ContrailRenderer.acceptRemoteSamples(senderId, points, ages, count);
   }

   public static void acceptHead(
      int senderId,
      UUID playerId,
      double x,
      double y,
      double z,
      float yaw,
      float pitch,
      float qx,
      float qy,
      float qz,
      float qw,
      int flags,
      int fxFlags,
      int stage,
      float throttle,
      float plume,
      float reveal,
      float countdownProgress,
      float odElapsed,
      float odScale,
      float odCamDist
   ) {
      ContrailRenderer.applyRemoteHead(
         senderId,
         playerId,
         x,
         y,
         z,
         yaw,
         pitch,
         qx,
         qy,
         qz,
         qw,
         flags,
         fxFlags,
         stage,
         throttle,
         plume,
         reveal,
         countdownProgress,
         odElapsed,
         odScale,
         odCamDist
      );
   }

   public static void acceptAudioCue(int senderId, int kind, double x, double y, double z) {
      RemoteAudioCue.play(kind, x, y, z);
   }

   public static void acceptSonicBoom(int senderId, double x, double y, double z, float speed) {
      RemoteSonicBoom.accept(senderId, x, y, z, speed);
   }

   public static void acceptFxEvent(int senderId, int type, double x, double y, double z, float ax, float ay, float az, float a, float b, float c) {
      RemoteFxRenderer.acceptFxEvent(senderId, type, x, y, z, ax, ay, az, a, b, c);
   }

   public static void acceptPeerReply(int seq, int op, int status, int i1, int i2, int i3) {
      PeerServerBridge.acceptReply(seq, op, status, i1, i2, i3);
   }

   public static void acceptPathHeights(int[] xs, int[] zs, int[] hs) {
      if (xs != null && zs != null && hs != null) {
         int count = Math.min(Math.min(xs.length, zs.length), hs.length);

         for (int i = 0; i < count; i++) {
            PathHeights.offer(xs[i], zs[i], hs[i]);
         }
      }
   }

   private ClientContrailSync() {
   }
}
