package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.ElytraPhysics;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({LocalPlayer.class})
public class LocalPlayerSneakMixin {
   @Inject(
      method = {"isShiftKeyDown"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void projectmach$suppressSneakWhileFlying(CallbackInfoReturnable<Boolean> cir) {
      if (ElytraPhysics.suppressSneak((LocalPlayer)(Object)this)) {
         cir.setReturnValue(Boolean.FALSE);
      }
   }
}
