package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

public final class ControlPanelKey {
   public static final KeyMapping KEY = new KeyMapping("key.projectmach.panel", Type.KEYSYM, 82, "key.categories.projectmach");
   private static int suppressPanelTicks;

   public static void suppressReopen() {
      KEY.consumeClick();
      suppressPanelTicks = 8;
   }

   public static void registerKey(RegisterKeyMappingsEvent event) {
      event.register(KEY);
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft minecraft = Minecraft.getInstance();
         boolean vanillaPressed = KEY.consumeClick();
         if (minecraft.player != null && minecraft.screen == null) {
            if (suppressPanelTicks > 0) {
               suppressPanelTicks--;
            } else {
               if ((vanillaPressed || MachBinds.pressed(0)) && CoreGate.allowPanel()) {
                  minecraft.setScreen(new ControlPanelScreen());
               }
            }
         }
      }
   }
}
