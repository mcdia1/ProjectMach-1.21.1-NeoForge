package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SafeLanding {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static int cooldown;

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         if (FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.ENABLE_SAFE_LANDING.get()) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            MinecraftServer server = mc.getSingleplayerServer();
            if (player != null && server != null && mc.level != null) {
               if (cooldown > 0) {
                  cooldown--;
               } else {
                  BlockPos pos = player.blockPosition();
                  if (!mc.level.hasChunkAt(pos)) {
                     cooldown = 10;
                     ServerBridge bridge = ServerBridge.current(mc);
                     bridge.requestChunk(player, pos);
                     LOG.info("[projectmach] safe landing: chunk missing at {} {} - background generation requested", pos.getX(), pos.getZ());
                  }
               }
            }
         }
      }
   }
}
