package dev.local.elytraflightfx.item;

import dev.local.elytraflightfx.compat.CuriosCompat;
import dev.local.elytraflightfx.survival.MachCoreData;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;

public class MachDriveItem extends ArmorItem {

   public MachDriveItem(Properties properties) {
      super(ModItems.DRIVE_MATERIAL, Type.CHESTPLATE, properties);
   }

   public static ItemStack wornStack(Player player) {
      if (player == null) {
         return ItemStack.EMPTY;
      } else {
         ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
         return chest.getItem() instanceof MachDriveItem ? chest : CuriosCompat.wornStack(player);
      }
   }

   public static boolean isWorn(Player player) {
      return !wornStack(player).isEmpty();
   }

   public static boolean dead(ItemStack stack, LivingEntity entity) {
      return !(entity instanceof Player player && (player.isCreative() || player.isSpectator())) ? MachCoreData.offline(stack) : false;
   }

   public static ItemStack accessoryStack(Player player) {
      return CuriosCompat.wornStack(player);
   }

   public boolean canElytraFly(ItemStack stack, LivingEntity entity) {
      return !dead(stack, entity);
   }

   @Override
   public net.minecraft.resources.ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) {
      return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("projectmach", "textures/models/armor/mach_drive_layer_1.png");
   }

   public boolean elytraFlightTick(ItemStack stack, LivingEntity entity, int flightTicks) {
      return !dead(stack, entity);
   }

   public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      tooltip.add(Component.translatable("item.projectmach.mach_drive.desc").withStyle(ChatFormatting.GRAY));
      if (CuriosCompat.available()) {
         tooltip.add(Component.translatable("item.projectmach.mach_drive.curio").withStyle(ChatFormatting.AQUA));
         tooltip.add(Component.translatable("item.projectmach.mach_drive.curio_stats").withStyle(ChatFormatting.BLUE));
      }
   }
}
