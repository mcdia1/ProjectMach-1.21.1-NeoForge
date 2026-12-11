package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.RemoteHeadSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPacketListener.class})
public abstract class ClientPacketListenerEntitySyncMixin {
   @Inject(
      method = {"handleMoveEntity"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void projectmach$ignoreStaleMove(ClientboundMoveEntityPacket packet, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         Entity entity = packet.getEntity(mc.level);
         if (RemoteHeadSync.shouldIgnore(entity)) {
            ci.cancel();
         }
      }
   }

   @Inject(
      method = {"handleTeleportEntity"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void projectmach$ignoreStaleTeleport(ClientboundTeleportEntityPacket packet, CallbackInfo ci) {
      if (RemoteHeadSync.isFresh(packet.getId())) {
         ci.cancel();
      }
   }
}
