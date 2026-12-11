package dev.local.elytraflightfx.survival;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class SurvivalRules {
   public static final int TRACK_HEAT = 0;
   public static final int TRACK_COOL = 1;
   public static final int TRACK_FUEL = 2;
   public static final int TRACK_COUNT = 3;
   public static final int MAX_MK = 6;
   public static final int MAX_TRACK_LEVEL = 10;
   public static final double[] MK_MILEAGE_KM = new double[]{0.0, 5.0, 50.0, 375.0, 1875.0, 3750.0};
   public static final int[] MK_XP = new int[]{0, 15, 25, 35, 50, 75};
   public static final int[][] MK_BRANCH_TRACKS = new int[][]{new int[0], new int[0], {1}, {0, 1}, {0, 2}, {0, 1, 2}};
   public static final int[][] MK_BRANCH_LEVELS = new int[][]{new int[0], new int[0], {3}, {5, 5}, {8, 8}, {10, 10, 10}};
   public static final double[] TANK_LEVELS = new double[]{40.0, 43.0, 46.0, 50.0, 55.0, 61.0, 70.0, 82.0, 96.0, 110.0, 120.0};
   public static final double[] HEAT_CAP_LEVELS = new double[]{80.0, 95.0, 115.0, 145.0, 185.0, 240.0, 400.0, 700.0, 1100.0, 1500.0, 2000.0};
   public static final double COOLING_BASE = 0.4;
   public static final double COOLING_PER_LEVEL = 0.04;
   public static final double COOLING_WATER = 10.0;
   public static final double COOLING_POWDER_SNOW = 20.0;
   public static final double COOL_RAIN = 5.0;
   public static final double COOL_SNOW = 8.0;
   public static final double COOL_COLD_BIOME = 1.5;
   public static final double HEAT_NETHER = 1.5;
   public static final double LOW_ALTITUDE_Y = 1000.0;
   public static final double HEAT_LOW_ALTITUDE = 1.25;
   public static final double OFFLINE_RECOVERY_PERCENT = 50.0;
   public static final double HEAT_PER_FUEL = 3.0;
   public static final double COST_HOVER = 0.3;
   public static final double COST_CRUISE = 0.75;
   public static final double COST_PUSH = 0.5;
   public static final double COST_SUPERSONIC = 1.0;
   public static final double OVERDRIVE_FUEL = 30.0;
   public static final double OVERDRIVE_HEAT = 30.0;
   public static final double JUMP_FUEL = 30.0;
   public static final double JUMP_HEAT = 30.0;
   public static final double BOOST_FUEL = 3.0;
   public static final double BOOST_HEAT = 3.0;
   public static final double MACH1_SPEED = 17.15;
   public static final double SUPERSONIC_TOP_SPEED = 85.75;
   public static final double BURST_DRAIN_SECONDS = 2.5;
   public static final double BURST_FUEL_PER_TICK = 0.6;
   public static final double BURST_HEAT_PER_TICK = 0.6;
   public static final double NATURAL_REFUEL_PER_MINUTE = 2.0;
   public static final double ENDURANCE_PER_COAL_BLOCK = 4.53125;
   private static final double TICKS_PER_COAL_BLOCK = 16000.0;

   public static double stageFloor(int stage) {
      return switch (stage) {
         case 1 -> 0.5;
         case 2 -> 1.0;
         case 3 -> 0.0;
         default -> 0.75;
      };
   }

   public static double fuelPerMinute(double speedBpt, boolean hover, int stage) {
      if (hover) {
         return 0.3;
      } else {
         return stage >= 3 ? 0.0 : Math.max(stageFloor(stage), Math.max(0.0, speedBpt) / 17.15);
      }
   }

   public static int inferredStage(double speedBpt) {
      if (speedBpt >= 17.15) {
         return 2;
      } else {
         return speedBpt >= 5.0 ? 1 : 0;
      }
   }

   public static double tankMax(int fuelLevel) {
      return TANK_LEVELS[clampTrack(fuelLevel)];
   }

   public static double heatCap(int heatLevel) {
      return HEAT_CAP_LEVELS[clampTrack(heatLevel)];
   }

   public static double coolingRate(int coolLevel) {
      return 0.4 + 0.04 * clampTrack(coolLevel);
   }

   private static int clampTrack(int level) {
      return Math.max(0, Math.min(10, level));
   }

   public static double fuelValue(ItemStack stack) {
      return stack.isEmpty() ? 0.0 : fuelValue(stack.getItem());
   }

   public static double fuelValue(Item item) {
      double ticks;
      if (item == Items.COAL_BLOCK) {
         ticks = 16000.0;
      } else if (item == Items.LAVA_BUCKET) {
         ticks = 20000.0;
      } else if (item == Items.DRIED_KELP_BLOCK) {
         ticks = 4000.0;
      } else if (item == Items.BLAZE_ROD) {
         ticks = 2400.0;
      } else if (item != Items.COAL && item != Items.CHARCOAL) {
         if (item != Items.BLAZE_POWDER) {
            return 0.0;
         }

         ticks = 1200.0;
      } else {
         ticks = 1600.0;
      }

      return ticks / 16000.0 * 4.53125;
   }

   private SurvivalRules() {
   }
}
