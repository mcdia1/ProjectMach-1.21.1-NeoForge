package dev.local.elytraflightfx.survival;

import dev.local.elytraflightfx.item.MachDriveItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class MachCoreData {
   private static final String FUEL = "MachFuel";
   private static final String HEAT = "MachHeat";
   private static final String OFFLINE = "MachOffline";
   private static final String BURST_FUEL = "MachBurstFuel";
   private static final String BURST_HEAT = "MachBurstHeat";
   public static final double UNSET = -1.0;

   private MachCoreData() {
   }

   public static ItemStack wornCore(Player player) {
      return MachDriveItem.wornStack(player);
   }

   public static boolean hasCore(Player player) {
      return !wornCore(player).isEmpty();
   }

   public static double fuel(ItemStack core) {
      CompoundTag tag = core.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
      return tag != null && tag.contains("MachFuel") ? tag.getDouble("MachFuel") : -1.0;
   }

   public static double heat(ItemStack core) {
      CompoundTag tag = core.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
      return tag != null && tag.contains("MachHeat") ? tag.getDouble("MachHeat") : -1.0;
   }

   public static void setFuel(ItemStack core, double endurance) {
      CustomData.update(DataComponents.CUSTOM_DATA, core, tag -> tag.putDouble("MachFuel", Math.max(0.0, endurance)));
   }

   public static void setHeat(ItemStack core, double heat) {
      CustomData.update(DataComponents.CUSTOM_DATA, core, tag -> tag.putDouble("MachHeat", Math.max(0.0, heat)));
   }

   public static boolean offline(ItemStack core) {
      CompoundTag tag = core.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
      return tag != null && tag.getBoolean("MachOffline");
   }

   public static void setOffline(ItemStack core, boolean offline) {
      CustomData.update(DataComponents.CUSTOM_DATA, core, tag -> tag.putBoolean("MachOffline", offline));
   }

   public static double burstFuel(ItemStack core) {
      CompoundTag tag = core.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
      return tag != null && tag.contains("MachBurstFuel") ? tag.getDouble("MachBurstFuel") : 0.0;
   }

   public static double burstHeat(ItemStack core) {
      CompoundTag tag = core.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
      return tag != null && tag.contains("MachBurstHeat") ? tag.getDouble("MachBurstHeat") : 0.0;
   }

   public static void addBurst(ItemStack core, double fuel, double heat) {
      CustomData.update(DataComponents.CUSTOM_DATA, core, tag -> {
         tag.putDouble("MachBurstFuel", burstFuel(core) + Math.max(0.0, fuel));
         tag.putDouble("MachBurstHeat", burstHeat(core) + Math.max(0.0, heat));
      });
   }

   public static void setBurst(ItemStack core, double fuel, double heat) {
      CustomData.update(DataComponents.CUSTOM_DATA, core, tag -> {
         tag.putDouble("MachBurstFuel", Math.max(0.0, fuel));
         tag.putDouble("MachBurstHeat", Math.max(0.0, heat));
      });
   }

   public static void initialise(ItemStack core, Player player) {
      if (fuel(core) == -1.0) {
         setFuel(core, SurvivalRules.tankMax(MachPlayerData.track(player, 2)));
      }

      if (heat(core) == -1.0) {
         setHeat(core, 0.0);
      }
   }

   public static void clearConsumables(ItemStack core) {
      setFuel(core, 0.0);
      setHeat(core, 0.0);
      setBurst(core, 0.0, 0.0);
   }
}
