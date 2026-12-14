package dev.local.elytraflightfx.mixin.ysm;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.local.elytraflightfx.client.FlightModelPass;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// YSM 2.6.5 NeoForge: false tells its dispatcher wrapper that YSM already drew this entity.
@Pseudo
@Mixin(targets = "com.elfmcys.yesstevemodel.ooOoo0oooO00oOO0O0OO0Oo0", remap = false)
public abstract class YsmRenderDecisionMixin {
   @Inject(
      method = "oOo0OO0O0o000OO0O000oo0o(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)Z",
      at = @At("RETURN"), remap = false, require = 0
   )
   private static void projectmach$observeRender(Entity entity, float yaw, float partial, PoseStack pose,
      MultiBufferSource buffers, int light, CallbackInfoReturnable<Boolean> result) {
      if (!result.getReturnValueZ()) {
         FlightModelPass.ysmRendered(entity);
      }
   }
}
