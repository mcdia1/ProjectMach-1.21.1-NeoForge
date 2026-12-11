package dev.local.elytraflightfx.survival;

public record SurvivalFeedback(int code, double a, double b, int index, String itemId, boolean success) {
   public static final int RULES_DISABLED = 0;
   public static final int LAND_FIRST = 1;
   public static final int NEED_CORE = 2;
   public static final int MK_CAP = 3;
   public static final int NEED_XP = 4;
   public static final int NEED_MILEAGE = 5;
   public static final int NEED_BRANCH = 6;
   public static final int NEED_MATERIALS = 7;
   public static final int MK_UPGRADED = 8;
   public static final int TRACK_MAXED = 9;
   public static final int TRACK_UPGRADED = 10;
   public static final int CHARGE_OK = 11;
   public static final int CHARGE_FULL = 12;
   public static final int CHARGE_NO_FUEL = 13;
   public static final int UNKNOWN_ACTION = 14;
   public static final int NEED_DRAGON_EGG = 15;

   public static SurvivalFeedback success(int code, double a, double b, int index) {
      return new SurvivalFeedback(code, a, b, index, "", true);
   }

   public static SurvivalFeedback fail(int code) {
      return new SurvivalFeedback(code, 0.0, 0.0, -1, "", false);
   }

   public static SurvivalFeedback fail(int code, double a, double b) {
      return new SurvivalFeedback(code, a, b, -1, "", false);
   }

   public static SurvivalFeedback branch(int track, double required, double have) {
      return new SurvivalFeedback(6, required, have, track, "", false);
   }

   public static SurvivalFeedback materials(String itemId, double required, double have) {
      return new SurvivalFeedback(7, required, have, -1, itemId == null ? "" : itemId, false);
   }

   public static String trackName(int track) {
      return switch (track) {
         case 0 -> "heat cap";
         case 1 -> "cooling";
         case 2 -> "fuel tank";
         default -> "unknown";
      };
   }

   public String english() {
      return switch (this.code) {
         case 0 -> "Survival rules are disabled";
         case 1 -> "Land first";
         case 2 -> "Wear a Mach core first";
         case 3 -> "MK-" + Math.round(this.b) + " is the cap on this server";
         case 4 -> "Need " + Math.round(this.a) + " XP levels, have " + Math.round(this.b);
         case 5 -> String.format("Need %.0f km flown, have %.1f km", this.a, this.b);
         case 6 -> "Requires " + trackName(this.index) + " level " + Math.round(this.a) + ", have " + Math.round(this.b);
         case 7 -> "Missing " + this.itemId + " x" + Math.round(this.a) + " (have " + Math.round(this.b) + ")";
         case 8 -> "Upgraded to MK-" + Math.round(this.b);
         case 9 -> trackName(this.index) + " is already maxed";
         case 10 -> trackName(this.index) + " reached level " + Math.round(this.a);
         case 11 -> String.format("Charged +%.1f endurance from the inventory", this.a);
         case 12 -> "Tank already full";
         case 13 -> "No usable fuel in the inventory";
         default -> "Unknown action";
         case 15 -> "Carry a dragon egg (it is not consumed)";
      };
   }
}
