package dev.local.elytraflightfx.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.local.elytraflightfx.client.ContrailRenderer;
import dev.local.elytraflightfx.client.DriveShellLayer;
import dev.local.elytraflightfx.client.FlightModelPass;
import dev.local.elytraflightfx.client.SelfModelFallback;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({EntityRenderDispatcher.class})
public class EntityRenderDispatcherMixin {
   @Inject(
      method = {"render"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private <E extends Entity> void projectmach$skipVanillaLocalPlayer(
      E entity,
      double x,
      double y,
      double z,
      float rotationYaw,
      float partialTicks,
      PoseStack poseStack,
      MultiBufferSource bufferSource,
      int packedLight,
      CallbackInfo ci
   ) {
      boolean suppressed = SelfModelFallback.suppressVanillaRender(entity) || ContrailRenderer.suppressVanillaRender(entity);
      DriveShellLayer.onDispatch(entity, suppressed, x, y, z, poseStack, bufferSource, packedLight);
      if (suppressed) {
         ci.cancel();
      } else {
         FlightModelPass.dispatched(entity);
      }
   }
}
