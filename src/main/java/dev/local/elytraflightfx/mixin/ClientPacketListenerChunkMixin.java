package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.ChunkSkip;
import dev.local.elytraflightfx.client.MachProbe;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPacketListener.class})
public class ClientPacketListenerChunkMixin {
   @Inject(
      method = {"handleLevelChunkWithLight"},
      at = {@At("HEAD")}
   )
   private void projectmach$onLevelChunkWithLight(ClientboundLevelChunkWithLightPacket packet, CallbackInfo ci) {
      if (ChunkSkip.isPushProbeTarget(packet.getX(), packet.getZ())) {
         MachProbe.event("cl_chunk_packet", "chunk=" + packet.getX() + "," + packet.getZ());
      }
   }
}
