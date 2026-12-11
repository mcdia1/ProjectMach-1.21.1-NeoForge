package dev.local.elytraflightfx.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.local.elytraflightfx.client.DabrBoost;
import dev.local.elytraflightfx.client.RealisticFlight;
import dev.local.elytraflightfx.client.RemoteFxRenderer;
import dev.local.elytraflightfx.client.Stage3Sequence;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GameRenderer.class})
public class HandBobMixin {
   @Inject(
      method = {"bobView"},
      remap = false,
      at = {@At("HEAD")},
      cancellable = true
   )
   private void projectmach$noViewBob(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
      if (modCameraFxActive()) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"bobHurt"},
      remap = false,
      at = {@At("HEAD")},
      cancellable = true
   )
   private void projectmach$noHurtBob(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
      if (modCameraFxActive()) {
         ci.cancel();
      }
   }

   private static boolean modCameraFxActive() {
      Minecraft mc = Minecraft.getInstance();
      if (RealisticFlight.isRealisticFlying(mc.player)) {
         return true;
      } else {
         return DabrBoost.getStage() < 3 && Stage3Sequence.getState() == 0 ? RemoteFxRenderer.remoteEffectsRecent() : true;
      }
   }
}
