package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.RemoteHeadSync;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Entity.class})
public abstract class EntityRenderDistanceMixin {
   @Inject(
      method = {"shouldRenderAtSqrDistance"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void projectmach$keepSyncedPlayerVisible(double distanceSqr, CallbackInfoReturnable<Boolean> cir) {
      Entity self = (Entity)(Object)this;
      if (RemoteHeadSync.shouldIgnore(self)) {
         cir.setReturnValue(true);
      }
   }
}
