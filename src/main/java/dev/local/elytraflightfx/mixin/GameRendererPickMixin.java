package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.ShoulderAim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GameRenderer.class})
public class GameRendererPickMixin {
   @Inject(
      method = {"pick"},
      at = {@At("TAIL")},
      remap = false,
      require = 0
   )
   private void projectmach$shoulderPick(float partialTicks, CallbackInfo ci) {
      ShoulderAim.pickFromCamera(Minecraft.getInstance(), partialTicks);
   }
}
