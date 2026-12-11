package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.ElytraPhysics;
import dev.local.elytraflightfx.client.MachProbe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPacketListener.class})
public abstract class ClientPacketListenerMotionMixin {
   private static long projectmach$lastLogMs;

   @Inject(
      method = {"handleSetEntityMotion"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void projectmach$keepFlightVelocity(ClientboundSetEntityMotionPacket packet, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && packet.getId() == player.getId()) {
         if (ElytraPhysics.isHovering(player) || player.isFallFlying() && ElytraPhysics.wearingUnit(player)) {
            ci.cancel();
            long now = System.currentTimeMillis();
            if (now - projectmach$lastLogMs > 2000L) {
               projectmach$lastLogMs = now;
               MachProbe.event("motion", "server velocity packet ignored in flight (speed kept)");
            }
         }
      }
   }
}
