package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.survival.SurvivalClientState;

public final class SurvivalGate {
   private SurvivalGate() {
   }

   public static boolean active() {
      return SurvivalClientState.survivalActive();
   }

   public static boolean offline() {
      return active() && SurvivalClientState.offline();
   }

   public static int mk() {
      return SurvivalClientState.mk();
   }

   public static boolean stageAllowed(int stage) {
      if (!active()) {
         return true;
      } else if (offline()) {
         return false;
      } else {
         return switch (stage) {
            case 1 -> mk() >= 3;
            case 2 -> mk() >= 4;
            case 3 -> mk() >= 5;
            default -> true;
         };
      }
   }

   public static boolean canCruise() {
      return !active() || mk() >= 2 && !offline();
   }

   public static boolean supersonicAllowed() {
      return stageAllowed(2);
   }

   public static int maxAllowedStage() {
      if (!active()) {
         return 3;
      } else if (offline()) {
         return -1;
      } else {
         return switch (mk()) {
            case 1 -> 0;
            case 2 -> 0;
            case 3 -> 1;
            case 4 -> 2;
            default -> 3;
         };
      }
   }

   public static boolean jumpAllowed() {
      return !active() || mk() >= 6 && !offline();
   }
}
