package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.survival.MachCoreData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

public final class CoreGate {
   private static final String NEED_CORE = "item.projectmach.mach_drive.need_core";

   private CoreGate() {
   }

   public static boolean worn() {
      LocalPlayer player = Minecraft.getInstance().player;
      return player != null && MachCoreData.hasCore(player);
   }

   public static boolean allowPanel() {
      if (worn()) {
         return true;
      } else {
         LocalPlayer player = Minecraft.getInstance().player;
         if (player != null) {
            player.displayClientMessage(Component.translatable("item.projectmach.mach_drive.need_core"), true);
            PanelSounds.close();
         }

         return false;
      }
   }
}
