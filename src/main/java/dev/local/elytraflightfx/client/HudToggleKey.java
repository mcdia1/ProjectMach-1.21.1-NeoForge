package dev.local.elytraflightfx.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

public final class HudToggleKey {
   public static final KeyMapping TOGGLE_KEY = new KeyMapping("key.projectmach.hud_toggle", 293, "key.categories.projectmach");

   public static void registerKey(RegisterKeyMappingsEvent event) {
      event.register(TOGGLE_KEY);
   }

   public static boolean toggleSuspended() {
      UiSpecRenderer.suspended = !UiSpecRenderer.suspended;
      return UiSpecRenderer.suspended;
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            if (ClientKeys.pressed(TOGGLE_KEY)) {
               UiSpecRenderer.suspended = !UiSpecRenderer.suspended;
               mc.player.displayClientMessage(Component.literal(UiSpecRenderer.suspended ? "HUD 渲染：关（用于 A/B 对比帧率）" : "HUD 渲染：开"), true);
            }
         }
      }
   }
}
