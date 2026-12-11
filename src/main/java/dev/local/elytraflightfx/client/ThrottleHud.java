package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Post;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.bus.api.SubscribeEvent;

public final class ThrottleHud {
   private static final String FALLBACK_LABEL = "THR ";

   @SubscribeEvent
   public void onRenderOverlay(Post event) {
      if (event.getName().equals(VanillaGuiLayers.HOTBAR)) {
         if (UiSpecRenderer.enabled && !UiSpecRenderer.suspended) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player != null && !mc.options.hideGui && !player.isSpectator() && mc.screen == null) {
               if (player.isFallFlying() || RealisticFlight.isRealisticFlying(player)) {
                  if (!FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.ENABLE_HUD.get()) {
                     GuiGraphics graphics = event.getGuiGraphics();
                     double value = Throttle.value();
                     int percent = (int)Math.round(value * 100.0);
                     String text = "THR " + percent + "%";
                     int x = 8;
                     int y = 8;
                     int colour = Throttle.atZero() ? -4204312 : -852993;
                     boolean drawn = MsdfFont.available() && MsdfFont.drawPlain(graphics, text, x, y + 9.0F, 9.0F, colour);
                     if (!drawn) {
                        graphics.drawString(mc.font, text, x, y, colour, true);
                     }

                     int barY = y + 12;
                     int barWidth = 64;
                     graphics.fill(x, barY, x + barWidth, barY + 3, 1711276032);
                     int filled = (int)Math.round(barWidth * value);
                     if (filled > 0) {
                        int fillColour = Throttle.atZero() ? -7362116 : -8394753;
                        graphics.fill(x, barY, x + filled, barY + 3, fillColour);
                     }
                  }
               }
            }
         }
      }
   }
}
