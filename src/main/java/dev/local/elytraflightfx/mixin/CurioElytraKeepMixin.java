package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.item.MachDriveItem;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LivingEntity.class})
public abstract class CurioElytraKeepMixin {
   @Inject(
      method = {"updateFallFlying"},
      remap = false,
      at = {@At("HEAD")},
      cancellable = true
   )
   private void projectmach$keepGlideWithCurioCore(CallbackInfo ci) {
      if ((Object)this instanceof Player player
         && !player.level().isClientSide()
         && player.isFallFlying()
         && !player.onGround()
         && !player.isPassenger()
         && !player.hasEffect(MobEffects.LEVITATION)) {
         ItemStack curioCore = MachDriveItem.accessoryStack(player);
         if (!curioCore.isEmpty() && !MachDriveItem.dead(curioCore, player)) {
            ci.cancel();
         }
      }
   }
}
