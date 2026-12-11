package dev.local.elytraflightfx.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.local.elytraflightfx.client.FlightFeel;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GameRenderer.class})
public abstract class GameRendererRollMixin {
   @org.spongepowered.asm.mixin.injection.ModifyArg(
      method = "renderLevel(Lnet/minecraft/client/DeltaTracker;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobHurt(Lcom/mojang/blaze3d/vertex/PoseStack;F)V"),
      index = 0
   )
   private PoseStack projectmach$rollWorld(PoseStack poseStack) {
      if (FlightFeel.isRolling()) {
         float partialTicks = net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
         poseStack.mulPose(Axis.ZP.rotationDegrees(FlightFeel.getCameraRoll(partialTicks)));
      }
      return poseStack;
   }
}
