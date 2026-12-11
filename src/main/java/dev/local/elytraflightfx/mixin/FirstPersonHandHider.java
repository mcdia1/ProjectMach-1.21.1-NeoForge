package dev.local.elytraflightfx.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.local.elytraflightfx.client.RealisticFlight;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ItemInHandRenderer.class})
public class FirstPersonHandHider {
   @Inject(
      method = {"renderHandsWithItems"},
      remap = false,
      at = {@At("HEAD")},
      cancellable = true
   )
   private void projectmach$beforeHand(float partialTicks, PoseStack poseStack, BufferSource bufferSource, LocalPlayer player, int light, CallbackInfo ci) {
      if (RealisticFlight.isRealisticFlying(player)) {
         if (RealisticFlight.isHandHidden()) {
            ci.cancel();
         } else {
            player.xBob = player.getXRot();
            player.xBobO = player.xBob;
            player.yBob = player.getYRot();
            player.yBobO = player.yBob;
         }
      }
   }
}
