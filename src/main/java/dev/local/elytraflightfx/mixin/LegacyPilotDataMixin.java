package dev.local.elytraflightfx.mixin;

import dev.local.elytraflightfx.survival.MachPlayerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ServerPlayer.class})
public abstract class LegacyPilotDataMixin {
   @Inject(
      method = {"readAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V"},
      at = {@At("TAIL")}
   )
   private void projectmach$readLegacyPilotData(CompoundTag saved, CallbackInfo ci) {
      if (saved.contains("ForgeData", CompoundTag.TAG_COMPOUND)) {
         ServerPlayer player = (ServerPlayer)(Object)this;
         MachPlayerData.readLegacyPilotData(player.getPersistentData(), saved);
      }
   }
}
