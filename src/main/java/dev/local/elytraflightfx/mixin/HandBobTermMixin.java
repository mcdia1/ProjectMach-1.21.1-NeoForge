package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.RealisticFlight;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin({ItemInHandRenderer.class})
public class HandBobTermMixin {
   @Redirect(
      method = {"renderHandsWithItems"},
      remap = false,
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/player/LocalPlayer;getViewXRot(F)F",
         remap = false
      )
   )
   private float projectmach$noPitchBob(LocalPlayer player, float partialTicks) {
      return RealisticFlight.isRealisticFlying(player) ? 0.0F : player.getViewXRot(partialTicks);
   }

   @Redirect(
      method = {"renderHandsWithItems"},
      remap = false,
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/player/LocalPlayer;getViewYRot(F)F",
         remap = false
      )
   )
   private float projectmach$noYawBob(LocalPlayer player, float partialTicks) {
      return RealisticFlight.isRealisticFlying(player) ? 0.0F : player.getViewYRot(partialTicks);
   }
}
