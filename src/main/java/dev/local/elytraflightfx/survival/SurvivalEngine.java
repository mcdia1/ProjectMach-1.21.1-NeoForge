package dev.local.elytraflightfx.survival;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.registries.BuiltInRegistries;

public final class SurvivalEngine {
   private SurvivalEngine() {
   }

   public static void tick(ServerPlayer player) {
      if (SurvivalConfig.survivalEnabled() && !player.isCreative() && !player.isSpectator()) {
         ItemStack core = MachCoreData.wornCore(player);
         if (core.isEmpty()) {
            MachPlayerData.clearLastPos(player);
         } else {
            MachCoreData.initialise(core, player);
            boolean logFlight = MachPlayerData.logEnabled(player);
            int heatLevel = MachPlayerData.track(player, 0);
            int coolLevel = MachPlayerData.track(player, 1);
            int fuelLevel = MachPlayerData.track(player, 2);
            double tank = SurvivalRules.tankMax(fuelLevel);
            double cap = SurvivalRules.heatCap(heatLevel);
            double fuel = MachCoreData.fuel(core);
            double heat = MachCoreData.heat(core);
            boolean offline = MachCoreData.offline(core);
            double fuelBefore = fuel;
            SurvivalReports.Report report = SurvivalReports.get(player);
            boolean flying = report != null ? report.flying() : player.isFallFlying();
            boolean hovering = report != null && report.hover();
            boolean engineWorking = report != null && report.thrust() && !offline && fuel > 0.0;
            int reportedStage = report != null ? report.stage() : -1;
            double reportSpeed = report != null ? report.speed() : player.getDeltaMovement().length();
            if (!flying && !hovering) {
               MachPlayerData.resetSession(player);
               if (SurvivalConfig.naturalRefuelEnabled() && player.onGround()) {
                  fuel = Math.min(tank, fuel + 0.0016666666666666668);
               }

               MachPlayerData.clearLastPos(player);
            } else {
               int stage = reportedStage >= 0 ? reportedStage : SurvivalRules.inferredStage(reportSpeed);
               boolean throttled = hovering || engineWorking;
               double burnSpeed = throttled ? reportSpeed : 0.0;
               double costPerMinute = SurvivalRules.fuelPerMinute(burnSpeed, hovering, stage);
               double perTick = 8.333333333333334E-4;
               fuel = Math.max(0.0, fuel - costPerMinute * perTick * SurvivalConfig.fuelRateMultiplier());
               double machFactor = Math.max(1.0, burnSpeed / 17.15);
               heat = Math.min(cap, heat + costPerMinute * perTick * SurvivalConfig.heatRateMultiplier() * 3.0 * machFactor * heatEnvironment(player));
               if (flying && report != null && SurvivalReports.consumeJump(player)) {
                  SurvivalReports.consumeIgnition(player);
                  MachCoreData.addBurst(core, 30.0, 30.0);
                  if (logFlight) {
                     MachPlayerData.count(player, MachPlayerData.Counter.BORDER_JUMP);
                  }
               } else if (flying && report != null && SurvivalReports.consumeIgnition(player)) {
                  MachCoreData.addBurst(core, 30.0, 30.0);
                  if (logFlight) {
                     MachPlayerData.count(player, MachPlayerData.Counter.OVERDRIVE);
                  }
               }

               if (flying && report != null && SurvivalReports.consumeBoost(player)) {
                  MachCoreData.addBurst(core, 3.0, 3.0);
               }

               if (logFlight) {
                  MachPlayerData.addFlightTick(player);
                  if (MachPlayerData.sessionTicks(player) == 0L) {
                     MachPlayerData.count(player, MachPlayerData.Counter.FLIGHT);
                  }

                  MachPlayerData.addSessionTick(player);
                  MachPlayerData.addStageTick(player, displayStage(flying, hovering, reportedStage, player));
                  double reportKmh = reportSpeed * 20.0 * 3.6;
                  MachPlayerData.recordSpeed(player, reportKmh);
                  MachPlayerData.recordAltitude(player, report != null ? report.altitude() : player.getY());
                  if (report != null) {
                     MachPlayerData.addMileageKm(player, Math.max(0.0, reportSpeed) / 1000.0);
                  } else {
                     sampleMileage(player);
                  }
               }
            }

            if (!engineWorking) {
               heat = Math.max(0.0, heat - idleCoolingPerTick(player, coolLevel));
            }

            double burstFuel = MachCoreData.burstFuel(core);
            double burstHeat = MachCoreData.burstHeat(core);
            if (burstFuel > 0.0 || burstHeat > 0.0) {
               double fuelStep = Math.min(burstFuel, 0.6);
               double heatStep = Math.min(burstHeat, 0.6);
               fuel = Math.max(0.0, fuel - fuelStep);
               heat = Math.min(cap, heat + heatStep);
               MachCoreData.setBurst(core, burstFuel - fuelStep, burstHeat - heatStep);
            }

            if (!offline && heat >= cap - 1.0E-6) {
               offline = true;
               if (logFlight) {
                  MachPlayerData.count(player, MachPlayerData.Counter.OVERHEAT);
               }
            } else if (offline && heat <= 0.5 * cap) {
               offline = false;
            }

            MachPlayerData.addFuelBurned(player, Math.max(0.0, fuelBefore - fuel));
            MachCoreData.setFuel(core, fuel);
            MachCoreData.setHeat(core, heat);
            MachCoreData.setOffline(core, offline);
         }
      }
   }

   private static boolean airborne(ServerPlayer player) {
      SurvivalReports.Report report = SurvivalReports.get(player);
      return report == null ? player.isFallFlying() : report.flying() || report.hover();
   }

   private static boolean hasDragonEgg(ServerPlayer player) {
      for (ItemStack stack : player.getInventory().items) {
         if (!stack.isEmpty() && stack.is(Items.DRAGON_EGG)) {
            return true;
         }
      }

      for (ItemStack stackx : player.getInventory().offhand) {
         if (!stackx.isEmpty() && stackx.is(Items.DRAGON_EGG)) {
            return true;
         }
      }

      return false;
   }

   private static int displayStage(boolean flying, boolean hovering, int reportedStage, ServerPlayer player) {
      if (hovering) {
         return 0;
      } else if (!flying) {
         return 1;
      } else if (reportedStage >= 4) {
         return 5;
      } else {
         return reportedStage >= 0 ? Math.min(4, reportedStage + 1) : Math.min(4, SurvivalRules.inferredStage(player.getDeltaMovement().length()) + 1);
      }
   }

   private static double heatEnvironment(ServerPlayer player) {
      double environment = 1.0;
      if (player.level().dimension() == Level.NETHER) {
         environment *= 1.5;
      }

      if (player.getY() < 1000.0) {
         environment *= 1.25;
      }

      return environment;
   }

   private static double idleCoolingPerTick(ServerPlayer player, int coolLevel) {
      double environment = 1.0;
      if (player.isInWater()) {
         environment *= 10.0;
      } else if (inPowderSnow(player)) {
         environment *= 20.0;
      }

      boolean cold = coldBiome(player);
      BlockPos pos = player.blockPosition();
      if (player.level().isRaining() && player.level().canSeeSky(pos)) {
         environment *= cold ? 8.0 : 5.0;
      }

      if (cold) {
         environment *= 1.5;
      }

      double rate = SurvivalRules.coolingRate(coolLevel) * SurvivalConfig.coolingMultiplier();
      return rate * environment / 20.0;
   }

   private static boolean coldBiome(ServerPlayer player) {
      return ((Biome)player.level().getBiome(player.blockPosition()).value()).getBaseTemperature() < 0.15F;
   }

   private static boolean inPowderSnow(ServerPlayer player) {
      BlockPos pos = player.blockPosition();
      return player.level().getBlockState(pos).is(Blocks.POWDER_SNOW) || player.level().getBlockState(pos.above()).is(Blocks.POWDER_SNOW);
   }

   private static void sampleMileage(ServerPlayer player) {
      double x = player.getX();
      double z = player.getZ();
      String dimension = player.level().dimension().location().toString();
      if (MachPlayerData.hasLastPos(player) && dimension.equals(MachPlayerData.lastDimension(player))) {
         double dx = x - MachPlayerData.lastX(player);
         double dz = z - MachPlayerData.lastZ(player);
         double distance = Math.sqrt(dx * dx + dz * dz);
         if (distance > 0.0 && distance < 256.0) {
            MachPlayerData.addMileageKm(player, distance / 1000.0);
         }
      }

      MachPlayerData.setLastPos(player, x, z, dimension);
   }

   public static SurvivalFeedback chargeFromInventory(ServerPlayer player) {
      ItemStack core = MachCoreData.wornCore(player);
      if (core.isEmpty()) {
         return SurvivalFeedback.fail(2);
      } else if (airborne(player)) {
         return SurvivalFeedback.fail(1);
      } else {
         MachCoreData.initialise(core, player);
         double tank = SurvivalRules.tankMax(MachPlayerData.track(player, 2));
         double fuel = Math.max(0.0, MachCoreData.fuel(core));
         double needed = tank - fuel;
         if (needed <= 1.0E-6) {
            return SurvivalFeedback.fail(12);
         } else {
            double gained = 0.0;

            for (ItemStack stack : player.getInventory().items) {
               if (gained >= needed) {
                  break;
               }

               gained += drain(stack, needed - gained);
            }

            for (ItemStack stack : player.getInventory().offhand) {
               if (gained >= needed) {
                  break;
               }

               gained += drain(stack, needed - gained);
            }

            if (gained <= 0.0) {
               return SurvivalFeedback.fail(13);
            } else {
               MachCoreData.setFuel(core, Math.min(tank, fuel + gained));
               MachPlayerData.addFuelCharged(player, gained);
               return SurvivalFeedback.success(11, gained, 0.0, -1);
            }
         }
      }
   }

   private static double drain(ItemStack stack, double remaining) {
      if (stack.isEmpty()) {
         return 0.0;
      } else {
         double value = SurvivalRules.fuelValue(stack);
         if (value <= 0.0) {
            return 0.0;
         } else {
            int used = (int)Math.min((double)stack.getCount(), Math.ceil(remaining / value));
            stack.shrink(used);
            return used * value;
         }
      }
   }

   public static SurvivalEngine.UpgradeResult upgradeMk(ServerPlayer player) {
      if (!SurvivalConfig.survivalEnabled() || player.isCreative()) {
         return new SurvivalEngine.UpgradeResult(false, SurvivalFeedback.fail(0));
      } else if (airborne(player)) {
         return new SurvivalEngine.UpgradeResult(false, SurvivalFeedback.fail(1));
      } else if (!MachCoreData.hasCore(player)) {
         return new SurvivalEngine.UpgradeResult(false, SurvivalFeedback.fail(2));
      } else {
         int current = MachPlayerData.mk(player);
         int cap = Math.min(6, SurvivalConfig.maxMkLevel());
         if (current >= cap) {
            return new SurvivalEngine.UpgradeResult(false, SurvivalFeedback.fail(3, 0.0, cap));
         } else if (current >= 5 && !hasDragonEgg(player)) {
            return new SurvivalEngine.UpgradeResult(false, SurvivalFeedback.fail(15));
         } else {
            int xpCost = (int)Math.max(0L, Math.round(SurvivalRules.MK_XP[current] * SurvivalConfig.xpCostMultiplier()));
            if (player.experienceLevel < xpCost) {
               return new SurvivalEngine.UpgradeResult(false, SurvivalFeedback.fail(4, xpCost, player.experienceLevel));
            } else {
               double mileage = MachPlayerData.mileageKm(player);
               double requiredMileage = SurvivalRules.MK_MILEAGE_KM[current];
               if (SurvivalConfig.requireMileage() && mileage < requiredMileage) {
                  return new SurvivalEngine.UpgradeResult(false, SurvivalFeedback.fail(5, requiredMileage, mileage));
               } else {
                  if (SurvivalConfig.requireBranchLevels()) {
                     int[] tracks = SurvivalRules.MK_BRANCH_TRACKS[current];
                     int[] levels = SurvivalRules.MK_BRANCH_LEVELS[current];

                     for (int i = 0; i < tracks.length; i++) {
                        int have = MachPlayerData.track(player, tracks[i]);
                        if (have < levels[i]) {
                           return new SurvivalEngine.UpgradeResult(false, SurvivalFeedback.branch(tracks[i], levels[i], have));
                        }
                     }
                  }

                  List<MachCosts.ItemCost> bill = MachCosts.mkBill(current);

                  for (MachCosts.ItemCost cost : bill) {
                     if (count(player, cost.item()) < cost.count()) {
                        return new SurvivalEngine.UpgradeResult(
                           false, SurvivalFeedback.materials(BuiltInRegistries.ITEM.getKey(cost.item()).toString(), cost.count(), count(player, cost.item()))
                        );
                     }
                  }

                  player.giveExperienceLevels(-xpCost);

                  for (MachCosts.ItemCost costx : bill) {
                     consume(player, costx.item(), costx.count());
                  }

                  MachPlayerData.setMk(player, current + 1);
                  if (MachPlayerData.logEnabled(player)) {
                     MachPlayerData.count(player, MachPlayerData.Counter.UPGRADE);
                  }

                  return new SurvivalEngine.UpgradeResult(true, SurvivalFeedback.success(8, 0.0, current + 1, -1));
               }
            }
         }
      }
   }

   public static SurvivalEngine.UpgradeResult upgradeTrack(ServerPlayer player, int track) {
      if (!SurvivalConfig.survivalEnabled() || player.isCreative()) {
         return new SurvivalEngine.UpgradeResult(false, SurvivalFeedback.fail(0));
      } else if (airborne(player)) {
         return new SurvivalEngine.UpgradeResult(false, SurvivalFeedback.fail(1));
      } else if (!MachCoreData.hasCore(player)) {
         return new SurvivalEngine.UpgradeResult(false, SurvivalFeedback.fail(2));
      } else {
         int level = MachPlayerData.track(player, track);
         if (level >= 10) {
            return new SurvivalEngine.UpgradeResult(false, new SurvivalFeedback(9, 0.0, 0.0, track, "", false));
         } else {
            List<MachCosts.ItemCost> bill = MachCosts.trackBill(track, level);

            for (MachCosts.ItemCost cost : bill) {
               if (count(player, cost.item()) < cost.count()) {
                  return new SurvivalEngine.UpgradeResult(
                     false, SurvivalFeedback.materials(BuiltInRegistries.ITEM.getKey(cost.item()).toString(), cost.count(), count(player, cost.item()))
                  );
               }
            }

            for (MachCosts.ItemCost costx : bill) {
               consume(player, costx.item(), costx.count());
            }

            MachPlayerData.setTrack(player, track, level + 1);
            if (MachPlayerData.logEnabled(player)) {
               MachPlayerData.count(player, MachPlayerData.Counter.UPGRADE);
            }

            return new SurvivalEngine.UpgradeResult(true, SurvivalFeedback.success(10, level + 1, 0.0, track));
         }
      }
   }

   public static int count(ServerPlayer player, Item item) {
      int count = 0;

      for (ItemStack stack : player.getInventory().items) {
         if (!stack.isEmpty() && stack.is(item)) {
            count += stack.getCount();
         }
      }

      for (ItemStack stackx : player.getInventory().offhand) {
         if (!stackx.isEmpty() && stackx.is(item)) {
            count += stackx.getCount();
         }
      }

      return count;
   }

   private static void consume(ServerPlayer player, Item item, int amount) {
      int left = amount;

      for (ItemStack stack : player.getInventory().items) {
         if (left <= 0) {
            return;
         }

         if (!stack.isEmpty() && stack.is(item)) {
            int take = Math.min(left, stack.getCount());
            stack.shrink(take);
            left -= take;
         }
      }

      for (ItemStack stack : player.getInventory().offhand) {
         if (left <= 0) {
            return;
         }

         if (!stack.isEmpty() && stack.is(item)) {
            int take = Math.min(left, stack.getCount());
            stack.shrink(take);
            left -= take;
         }
      }
   }

   public static String trackName(int track) {
      return switch (track) {
         case 0 -> "heat cap";
         case 1 -> "cooling";
         case 2 -> "fuel tank";
         default -> "unknown";
      };
   }

   public static Component message(String text) {
      return Component.literal("Project MACH | " + text);
   }

   public record UpgradeResult(boolean success, SurvivalFeedback feedback) {
   }
}
