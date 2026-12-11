package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.client.ElytraPhysics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Abilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin({LocalPlayer.class})
public class LocalPlayerCreativeFlightMixin {
   @Redirect(
      method = {"aiStep"},
      remap = false,
      at = @At(
         value = "FIELD",
         target = "Lnet/minecraft/world/entity/player/Abilities;flying:Z",
         opcode = 181
      )
   )
   private void projectmach$blockCreativeFlightToggle(Abilities abilities, boolean value) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null || !ElytraPhysics.wearingUnit(player)) {
         abilities.flying = value;
      }
   }
}
