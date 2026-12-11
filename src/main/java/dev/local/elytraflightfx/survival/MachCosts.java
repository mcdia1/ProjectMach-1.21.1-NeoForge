package dev.local.elytraflightfx.survival;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public final class MachCosts {
   public static final List<List<MachCosts.ItemCost>> MK_MATERIALS = new ArrayList<>();
   public static final List<List<List<MachCosts.ItemCost>>> TRACK_MATERIALS = new ArrayList<>();

   public static List<MachCosts.ItemCost> mkBill(int currentMk) {
      return currentMk >= 1 && currentMk < MK_MATERIALS.size() ? MK_MATERIALS.get(currentMk) : List.of();
   }

   public static List<MachCosts.ItemCost> trackBill(int track, int level) {
      return track >= 0 && track < TRACK_MATERIALS.size() && level >= 0 && level < 10 ? TRACK_MATERIALS.get(track).get(level) : List.of();
   }

   private static MachCosts.ItemCost cost(Item item, int count) {
      return new MachCosts.ItemCost(item, count);
   }

   private static List<MachCosts.ItemCost> list(MachCosts.ItemCost... costs) {
      return List.of(costs);
   }

   @SafeVarargs
   private static List<List<MachCosts.ItemCost>> list(List<MachCosts.ItemCost>... rows) {
      List<List<MachCosts.ItemCost>> result = new ArrayList<>();

      for (List<MachCosts.ItemCost> row : rows) {
         result.add(row);
      }

      return result;
   }

   private static List<MachCosts.ItemCost> toList(Map<Item, Integer> map) {
      List<MachCosts.ItemCost> result = new ArrayList<>();
      map.forEach((item, count) -> result.add(new MachCosts.ItemCost(item, count)));
      return result;
   }

   private MachCosts() {
   }

   static {
      List<List<MachCosts.ItemCost>> fresh = new ArrayList<>();
      fresh.add(List.of());
      fresh.add(list(cost(Items.IRON_BLOCK, 4), cost(Items.GOLD_BLOCK, 2)));
      fresh.add(list(cost(Items.DIAMOND_BLOCK, 2), cost(Items.EMERALD_BLOCK, 2), cost(Items.ECHO_SHARD, 2)));
      fresh.add(list(cost(Items.NETHERITE_BLOCK, 1), cost(Items.DRAGON_BREATH, 1), cost(Items.NETHER_STAR, 1)));
      fresh.add(list(cost(Items.DRAGON_HEAD, 1)));
      fresh.add(list(cost(Items.BEACON, 1)));
      MK_MATERIALS.add(List.of());
      Map<Item, Integer> previous = new LinkedHashMap<>();

      for (int mk = 1; mk <= 5; mk++) {
         Map<Item, Integer> current = new LinkedHashMap<>();

         for (MachCosts.ItemCost item : fresh.get(mk)) {
            current.merge(item.item(), item.count(), Integer::sum);
         }

         previous.forEach((itemx, count) -> current.merge(itemx, count * 2, Integer::sum));
         MK_MATERIALS.add(toList(current));
         previous = current;
      }

      TRACK_MATERIALS.add(
         list(
            list(cost(Items.IRON_INGOT, 24), cost(Items.OBSIDIAN, 8)),
            list(cost(Items.IRON_INGOT, 48), cost(Items.OBSIDIAN, 16)),
            list(cost(Items.IRON_INGOT, 64), cost(Items.OBSIDIAN, 32)),
            list(cost(Items.IRON_INGOT, 96), cost(Items.OBSIDIAN, 48)),
            list(cost(Items.IRON_INGOT, 128), cost(Items.OBSIDIAN, 64)),
            list(cost(Items.IRON_BLOCK, 12), cost(Items.CRYING_OBSIDIAN, 2), cost(Items.BLAZE_ROD, 16), cost(Items.NETHERITE_INGOT, 1)),
            list(cost(Items.IRON_BLOCK, 20), cost(Items.CRYING_OBSIDIAN, 3), cost(Items.BLAZE_ROD, 24), cost(Items.NETHERITE_INGOT, 2)),
            list(cost(Items.IRON_BLOCK, 32), cost(Items.CRYING_OBSIDIAN, 4), cost(Items.BLAZE_ROD, 32), cost(Items.NETHERITE_INGOT, 3)),
            list(cost(Items.IRON_BLOCK, 48), cost(Items.CRYING_OBSIDIAN, 6), cost(Items.BLAZE_ROD, 48), cost(Items.NETHERITE_INGOT, 4)),
            list(cost(Items.IRON_BLOCK, 64), cost(Items.CRYING_OBSIDIAN, 8), cost(Items.BLAZE_ROD, 64), cost(Items.NETHERITE_INGOT, 6))
         )
      );
      TRACK_MATERIALS.add(
         list(
            list(cost(Items.COPPER_INGOT, 32), cost(Items.PRISMARINE_SHARD, 8)),
            list(cost(Items.COPPER_INGOT, 64), cost(Items.PRISMARINE_SHARD, 16)),
            list(cost(Items.COPPER_INGOT, 96), cost(Items.PRISMARINE_SHARD, 24)),
            list(cost(Items.COPPER_INGOT, 128), cost(Items.PRISMARINE_SHARD, 32)),
            list(cost(Items.COPPER_INGOT, 160), cost(Items.PRISMARINE_SHARD, 48)),
            list(cost(Items.COPPER_BLOCK, 10), cost(Items.PRISMARINE_SHARD, 8), cost(Items.HEART_OF_THE_SEA, 1)),
            list(cost(Items.COPPER_BLOCK, 16), cost(Items.HEART_OF_THE_SEA, 1), cost(Items.NETHERITE_INGOT, 1)),
            list(cost(Items.COPPER_BLOCK, 24), cost(Items.HEART_OF_THE_SEA, 1), cost(Items.NETHERITE_INGOT, 2)),
            list(cost(Items.COPPER_BLOCK, 32), cost(Items.HEART_OF_THE_SEA, 1), cost(Items.NETHERITE_INGOT, 3)),
            list(cost(Items.COPPER_BLOCK, 48), cost(Items.HEART_OF_THE_SEA, 2), cost(Items.NETHERITE_INGOT, 4))
         )
      );
      TRACK_MATERIALS.add(
         list(
            list(cost(Items.CHEST, 8), cost(Items.GOLD_INGOT, 16)),
            list(cost(Items.CHEST, 16), cost(Items.GOLD_INGOT, 32)),
            list(cost(Items.CHEST, 24), cost(Items.GOLD_INGOT, 48)),
            list(cost(Items.CHEST, 32), cost(Items.GOLD_INGOT, 64)),
            list(cost(Items.CHEST, 48), cost(Items.GOLD_INGOT, 96)),
            list(cost(Items.SHULKER_BOX, 1), cost(Items.GOLD_BLOCK, 8), cost(Items.NETHERITE_INGOT, 1)),
            list(cost(Items.SHULKER_BOX, 1), cost(Items.GOLD_BLOCK, 12), cost(Items.NETHERITE_INGOT, 2)),
            list(cost(Items.SHULKER_BOX, 2), cost(Items.GOLD_BLOCK, 16), cost(Items.NETHERITE_INGOT, 3)),
            list(cost(Items.SHULKER_BOX, 3), cost(Items.GOLD_BLOCK, 24), cost(Items.NETHERITE_INGOT, 4)),
            list(cost(Items.SHULKER_BOX, 4), cost(Items.GOLD_BLOCK, 32), cost(Items.NETHERITE_INGOT, 6))
         )
      );
   }

   public record ItemCost(Item item, int count) {
   }
}
