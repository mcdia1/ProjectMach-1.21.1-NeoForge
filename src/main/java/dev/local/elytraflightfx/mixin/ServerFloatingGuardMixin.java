package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.survival.FloatingGuard;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ServerGamePacketListenerImpl.class})
public abstract class ServerFloatingGuardMixin {
   @Inject(
      method = {"tick"},
      at = {@At("HEAD")}
   )
   private void projectmach$noFloatingKickForTheUnit(CallbackInfo ci) {
      FloatingGuard.resetIfWearingCore(this);
   }
}
