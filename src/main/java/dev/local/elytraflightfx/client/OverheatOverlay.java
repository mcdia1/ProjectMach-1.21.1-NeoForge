package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Post;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.bus.api.SubscribeEvent;

public class OverheatOverlay {
   private static final String TEXT = "///OVERHEAT///";
   private static final int COLOR = -54764;
   private static final int BLINK_TICKS = 4;
   private static final int HUD_BOTTOM_OFFSET = 78;
   private static final int LINE_HEIGHT = 14;

   @SubscribeEvent
   public void onRenderOverlay(Post event) {
      if (event.getName().equals(VanillaGuiLayers.HOTBAR)) {
         if (HeatAlarm.active()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && !mc.options.hideGui && mc.level != null) {
               long time = mc.level.getGameTime();
               int phase = (int)(time % 4L);
               if (phase < 2) {
                  GuiGraphics graphics = event.getGuiGraphics();
                  Font font = mc.font;
                  int screenWidth = event.getGuiGraphics().guiWidth();
                  int screenHeight = event.getGuiGraphics().guiHeight();
                  int x = (screenWidth - font.width("///OVERHEAT///")) / 2 + (Integer)FxConfig.HUD_X.get();
                  int y = screenHeight - 78 - 14 + (Integer)FxConfig.HUD_Y.get();
                  PoseStack pose = graphics.pose();
                  pose.pushPose();
                  pose.translate(x, y, 0.0F);
                  pose.scale(1.15F, 1.15F, 1.0F);
                  graphics.drawString(font, "///OVERHEAT///", 0, 0, -54764, true);
                  pose.popPose();
               }
            }
         }
      }
   }
}
