package dev.local.elytraflightfx.survival;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;

public final class SurvivalReports {
   private static final Map<UUID, SurvivalReports.Report> REPORTS = new ConcurrentHashMap<>();
   private static final Map<UUID, Integer> PREVIOUS_STAGE = new ConcurrentHashMap<>();
   private static final Map<UUID, Boolean> PENDING_IGNITION = new ConcurrentHashMap<>();
   private static final Map<UUID, Boolean> PENDING_JUMP = new ConcurrentHashMap<>();
   private static final Map<UUID, Boolean> PENDING_BOOST = new ConcurrentHashMap<>();

   private SurvivalReports() {
   }

   public static void update(
      ServerPlayer player, int stage, boolean flying, boolean hover, double speed, double altitude, boolean thrust, boolean jumpIgnition, boolean boostIgnition
   ) {
      UUID id = player.getUUID();
      int previous = PREVIOUS_STAGE.getOrDefault(id, 0);
      PREVIOUS_STAGE.put(id, stage);
      long now = player.server.overworld().getGameTime();
      boolean ignition = stage == 3 && previous != 3;
      if (ignition) {
         PENDING_IGNITION.put(id, Boolean.TRUE);
      }

      if (jumpIgnition) {
         PENDING_JUMP.put(id, Boolean.TRUE);
      }

      if (boostIgnition) {
         PENDING_BOOST.put(id, Boolean.TRUE);
      }

      REPORTS.put(id, new SurvivalReports.Report(stage, flying, hover, speed, altitude, thrust, now, ignition, jumpIgnition));
   }

   public static SurvivalReports.Report get(ServerPlayer player) {
      SurvivalReports.Report report = REPORTS.get(player.getUUID());
      if (report == null) {
         return null;
      } else {
         long now = player.server.overworld().getGameTime();
         return now - report.tick() > 40L ? null : report;
      }
   }

   public static boolean consumeIgnition(ServerPlayer player) {
      return Boolean.TRUE.equals(PENDING_IGNITION.remove(player.getUUID()));
   }

   public static boolean consumeJump(ServerPlayer player) {
      return Boolean.TRUE.equals(PENDING_JUMP.remove(player.getUUID()));
   }

   public static boolean consumeBoost(ServerPlayer player) {
      return Boolean.TRUE.equals(PENDING_BOOST.remove(player.getUUID()));
   }

   public static void clear(ServerPlayer player) {
      UUID id = player.getUUID();
      REPORTS.remove(id);
      PREVIOUS_STAGE.remove(id);
      PENDING_IGNITION.remove(id);
      PENDING_JUMP.remove(id);
      PENDING_BOOST.remove(id);
   }

   public record Report(
      int stage, boolean flying, boolean hover, double speed, double altitude, boolean thrust, long tick, boolean overdriveIgnition, boolean jumpIgnition
   ) {
   }
}
