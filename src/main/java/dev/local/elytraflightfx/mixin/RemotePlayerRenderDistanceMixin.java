package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.RemoteHeadSync;
import net.minecraft.client.player.RemotePlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({RemotePlayer.class})
public abstract class RemotePlayerRenderDistanceMixin {
   @Inject(
      method = {"shouldRenderAtSqrDistance"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void projectmach$keepGhostVisible(double distanceSqr, CallbackInfoReturnable<Boolean> cir) {
      RemotePlayer self = (RemotePlayer)(Object)this;
      if (RemoteHeadSync.shouldIgnore(self)) {
         cir.setReturnValue(true);
      }
   }
}
