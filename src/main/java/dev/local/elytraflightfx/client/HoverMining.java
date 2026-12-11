package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.item.MachDriveItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed;
import net.neoforged.bus.api.SubscribeEvent;

public final class HoverMining {
   private static final float AIRBORNE_PENALTY = 5.0F;

   @SubscribeEvent
   public void onBreakSpeed(BreakSpeed event) {
      Player player = event.getEntity();
      if (player != null && !player.onGround()) {
         if (MachDriveItem.isWorn(player)) {
            LocalPlayer local = Minecraft.getInstance().player;
            if (local != null && local.getUUID().equals(player.getUUID()) && ElytraPhysics.isHovering(local)) {
               event.setNewSpeed(event.getNewSpeed() * 5.0F);
            }
         }
      }
   }
}
