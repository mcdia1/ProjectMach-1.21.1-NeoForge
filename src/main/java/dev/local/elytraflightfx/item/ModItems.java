package dev.local.elytraflightfx.item;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModItems {
   public static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, "projectmach");
   public static final DeferredHolder<ArmorMaterial, ArmorMaterial> DRIVE_MATERIAL = MATERIALS.register("mach_drive",
      () -> new ArmorMaterial(Map.of(ArmorItem.Type.CHESTPLATE, 10), 12, SoundEvents.ARMOR_EQUIP_ELYTRA,
         () -> Ingredient.of(Items.PHANTOM_MEMBRANE), List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath("projectmach", "mach_drive"))),
         5.0F, 0.0F));
   public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, "projectmach");
   public static final DeferredHolder<Item, Item> MACH_DRIVE = ITEMS.register("mach_drive", () -> new MachDriveItem(new Properties().stacksTo(1)));
   public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "projectmach");
   public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MACH_TAB = TABS.register(
      "main",
      () -> CreativeModeTab.builder()
         .title(Component.translatable("itemGroup.projectmach"))
         .icon(() -> new ItemStack((ItemLike)MACH_DRIVE.get()))
         .displayItems((params, output) -> output.accept((ItemLike)MACH_DRIVE.get()))
         .build()
   );

   private ModItems() {
   }
}
