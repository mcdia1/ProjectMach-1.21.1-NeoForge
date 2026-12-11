package dev.local.elytraflightfx.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.local.elytraflightfx.item.MachDriveItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({HumanoidArmorLayer.class})
public abstract class HumanoidArmorLayerMixin {
   @Inject(
      method = {"renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false
   )
   private void projectmach$hideDriveCoreArmour(
      PoseStack poseStack, MultiBufferSource buffers, LivingEntity entity, EquipmentSlot slot, int light, HumanoidModel<?> model,
      float limbSwing, float limbAmount, float partialTick, float age, float headYaw, float headPitch, CallbackInfo ci
   ) {
      if (entity != null && entity.getItemBySlot(slot).getItem() instanceof MachDriveItem) {
         ci.cancel();
      }
   }
}
