package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.ContrailRenderer;
import dev.local.elytraflightfx.client.ElytraPhysics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LivingEntity.class})
public abstract class LivingEntityWalkAnimMixin {
   @Inject(
      method = {"updateWalkAnimation"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false
   )
   private void projectmach$suppressWalkAnimation(float partialTick, CallbackInfo ci) {
      if ((Object)this instanceof LocalPlayer player) {
         if (ElytraPhysics.ownsLimbAnimation(player)) {
            ci.cancel();
         }
      } else {
         if ((Object)this instanceof Player) {
            float swing = ContrailRenderer.remoteLimbSwing((LivingEntity)(Object)this);
            if (swing >= 0.0F) {
               ((LivingEntity)(Object)this).walkAnimation.update(swing, 0.4F);
               ci.cancel();
            }
         }
      }
   }
}
