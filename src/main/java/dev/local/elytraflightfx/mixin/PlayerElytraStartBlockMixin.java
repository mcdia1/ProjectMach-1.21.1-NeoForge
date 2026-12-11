package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.ElytraPhysics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Player.class})
public abstract class PlayerElytraStartBlockMixin {
   @Inject(
      method = {"tryToStartFallFlying"},
      remap = false,
      at = {@At("HEAD")},
      cancellable = true
   )
   private void projectmach$blockJumpIntoGlide(CallbackInfoReturnable<Boolean> cir) {
      if ((Object)this instanceof LocalPlayer player && ElytraPhysics.wearingUnit(player)) {
         cir.setReturnValue(false);
      }
   }
}
