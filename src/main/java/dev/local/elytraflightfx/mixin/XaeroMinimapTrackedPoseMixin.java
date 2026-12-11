package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.ContrailRenderer;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"xaero.hud.minimap.player.tracker.synced.ClientSyncedTrackedPlayerManager"},
   remap = false
)
public abstract class XaeroMinimapTrackedPoseMixin {
   private static final ThreadLocal<Boolean> PROJECTMACH_REENTERING = ThreadLocal.withInitial(() -> Boolean.FALSE);

   @Inject(
      method = {"update(Ljava/util/UUID;DDDLnet/minecraft/resources/ResourceKey;)V"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0,
      remap = false
   )
   private void projectmach$useLiveTrackedPosition(UUID id, double x, double y, double z, ResourceKey<?> dimension, CallbackInfo ci) {
      if (!PROJECTMACH_REENTERING.get()) {
         double[] pose = ContrailRenderer.trackedPose(id);
         if (pose != null) {
            ci.cancel();
            PROJECTMACH_REENTERING.set(Boolean.TRUE);

            try {
               Method update = this.getClass().getMethod("update", UUID.class, double.class, double.class, double.class, ResourceKey.class);
               update.invoke(this, id, pose[0], pose[1], pose[2], dimension);
            } catch (Throwable var15) {
            } finally {
               PROJECTMACH_REENTERING.set(Boolean.FALSE);
            }
         }
      }
   }
}
