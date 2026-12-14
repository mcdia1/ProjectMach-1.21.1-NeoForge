package dev.local.elytraflightfx.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.local.elytraflightfx.client.ContrailRenderer;
import dev.local.elytraflightfx.client.FlightModelPass;
import dev.local.elytraflightfx.client.MachProbe;
import dev.local.elytraflightfx.client.RealisticFlight;
import dev.local.elytraflightfx.client.SelfModelFallback;
import java.util.Locale;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({PlayerRenderer.class})
public abstract class PlayerRendererElytraPoseMixin {
   @Inject(method = "scale(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;F)V",
      at = @At("HEAD"))
   private void projectmach$captureDrivePose(AbstractClientPlayer player, PoseStack pose, float partial, CallbackInfo ci) {
      if (player instanceof net.minecraft.client.player.LocalPlayer) {
         FlightModelPass.captureDrivePose(player, pose.last().pose());
      }
   }

   @Inject(
      method = {"setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void projectmach$aircraftPose(
      AbstractClientPlayer player, PoseStack poseStack, float limbSwing, float limbSwingAmount, float partialTicks, float scale, CallbackInfo ci
   ) {
      FlightModelPass.vanillaPose(player);
      boolean remote = ContrailRenderer.noteRemotePoseHook(player);
      if (remote && ContrailRenderer.shouldReplaceRemotePose(player)) {
         ci.cancel();
      } else if (SelfModelFallback.isApplyingLocalPose(player)) {
         if (player.tickCount % 10 == 0) {
            MachProbe.event(
               "model_pose",
               "setupRotations CANCELLED ysm="
                  + RealisticFlight.isYsmModelHandled()
                  + " speed="
                  + String.format(Locale.ROOT, "%.2f", player.getDeltaMovement().length())
                  + " walkPos="
                  + String.format(Locale.ROOT, "%.2f", player.walkAnimation.position())
                  + " pose="
                  + player.getPose()
            );
         }

         ci.cancel();
      }
   }
}
