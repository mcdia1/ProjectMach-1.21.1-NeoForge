package dev.local.elytraflightfx.client;

import com.mojang.math.Axis;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre;
import net.neoforged.bus.api.SubscribeEvent;

public class TerrainLoadOverlay {
   private static final String ZH_CAUGHT = "已接住 · ";
   private static final String ZH_SECONDS = " 秒后开始加载区块";
   private static final String ZH_LOADING = "已接住 · 正在加载地形";
   private static final String ZH_LOADED = "地形已加载";
   private static final String ZH_PRELOAD = "预加载落点地面 ";
   private static final String ZH_PRELOAD_READY = "落点地面已就绪";
   private static final String ZH_PRELOAD_GIVEUP = "预载来不及 · 使用虚拟地面";
   private static final String ZH_MODE_ON = "预载模式：开";
   private static final String ZH_MODE_OFF = "预载模式：关";
   private static float visStickRoll;
   private static float visStickPitch;
   private static long stickFrameNanos;

   private static int pulse(float r, float g, float b) {
      float pulse = 0.75F + 0.25F * (float)Math.sin(System.nanoTime() / 1.0E8);
      return 0xFF000000 | (int)(r * pulse) << 16 | (int)(g * pulse) << 8 | (int)(b * pulse);
   }

   private static void drawMarkerIndicator(GuiGraphics hud, Minecraft mc, boolean english) {
      Camera camera = mc.gameRenderer.getMainCamera();
      Vec3 cam = camera.getPosition();
      double dx = ChunkSkip.getPreloadMarkX() - cam.x;
      double dy = ChunkSkip.getPreloadMarkY() - cam.y;
      double dz = ChunkSkip.getPreloadMarkZ() - cam.z;
      Vec3 forward = new Vec3(camera.getLookVector());
      Vec3 up = new Vec3(camera.getUpVector());
      Vec3 right = new Vec3(camera.getLeftVector()).scale(-1.0);
      double z = dx * forward.x + dy * forward.y + dz * forward.z;
      double tanHalf = Math.tan(Math.toRadians(((Integer)mc.options.fov().get()).intValue()) * 0.5);
      int width = mc.getWindow().getGuiScaledWidth();
      int height = mc.getWindow().getGuiScaledHeight();
      double aspect = (double)width / Math.max(1, height);
      double ndcX = z > 0.05 ? (dx * right.x + dy * right.y + dz * right.z) / (z * tanHalf * aspect) : 0.0;
      double ndcY = z > 0.05 ? (dx * up.x + dy * up.y + dz * up.z) / (z * tanHalf) : -1.0;
      int seconds = ChunkSkip.getMarkerTimeoutSeconds();
      if (seconds >= 0) {
         String text = english ? "Marker despawns in " + seconds + "s" : "标记将在 " + seconds + " 秒后消失";
         HudRenderer.drawHudString(hud, text, 8, 22, -6301441);
      }

      boolean onScreen = z > 0.05 && Math.abs(ndcX) < 0.92 && Math.abs(ndcY) < 0.92;
      if (!onScreen) {
         double dirX = ndcX;
         double dirY = -ndcY;
         if (z <= 0.05) {
            dirX = 0.0;
            dirY = 1.0;
         }

         double len = Math.sqrt(dirX * dirX + dirY * dirY);
         if (len < 1.0E-4) {
            dirX = 0.0;
            dirY = 1.0;
            len = 1.0;
         }

         dirX /= len;
         dirY /= len;
         double limitX = width * 0.5 - 34.0;
         double limitY = height * 0.5 - 34.0;
         double t = Math.min(limitX / Math.max(1.0E-4, Math.abs(dirX)), limitY / Math.max(1.0E-4, Math.abs(dirY)));
         int ax = (int)(width * 0.5 + dirX * t);
         int ay = (int)(height * 0.5 + dirY * t);
         float degrees = (float)Math.toDegrees(Math.atan2(dirY, dirX));
         hud.pose().pushPose();
         hud.pose().translate(ax, ay, 0.0);
         hud.pose().mulPose(Axis.ZP.rotationDegrees(degrees));
         int colour = -868443137;
         hud.fill(-16, -3, 2, 3, colour);
         hud.fill(2, -7, 7, 7, colour);
         hud.fill(7, -5, 11, 5, colour);
         hud.fill(11, -3, 14, 3, colour);
         hud.pose().popPose();
      }
   }

   @SubscribeEvent
   public void onRenderOverlay(Pre event) {
      if (event.getName().equals(ResourceLocation.fromNamespaceAndPath("minecraft", "crosshair"))) {
         if (CameraController.isActive()) {
            event.setCanceled(true);
         } else {
            boolean hideInFlight = !FxConfig.SPEC.isLoaded() || (Boolean)FxConfig.HIDE_CROSSHAIR_IN_FLIGHT.get();
            if (hideInFlight) {
               LocalPlayer player = Minecraft.getInstance().player;
               if (RealisticFlight.isRealisticFlying(player)) {
                  event.setCanceled(true);
               }
            }
         }
      }
   }

   private static void drawStick(GuiGraphics hud, Minecraft mc) {
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      if (HudLayout.visible(HudLayout.Element.STICK)) {
         float[] stickCentre = HudLayout.centre(HudLayout.Element.STICK, sw, sh);
         int cx = Math.round(stickCentre[0]);
         int cy = Math.round(stickCentre[1]);
         float stickScale = HudLayout.scale(HudLayout.Element.STICK);
         int radius = Math.max(10, Math.round(24.0F * stickScale));
         long now = System.nanoTime();
         float dt = stickFrameNanos == 0L ? 0.016F : Math.min(0.1F, (float)(now - stickFrameNanos) / 1.0E9F);
         stickFrameNanos = now;
         float k = 1.0F - (float)Math.exp(-dt / 0.028F);
         visStickRoll = visStickRoll + (RealisticFlight.getStickRoll() - visStickRoll) * k;
         visStickPitch = visStickPitch + (RealisticFlight.getStickPitch() - visStickPitch) * k;
         drawDiamondOutline(hud, cx, cy, radius, 1726543103);
         drawDisc(hud, cx, cy, 1, -1996488705);
         float roll = visStickRoll;
         float pitch = visStickPitch;
         float sum = Math.abs(roll) + Math.abs(pitch);
         if (sum > 1.0F) {
            roll /= sum;
            pitch /= sum;
         }

         int bx = cx + Math.round(roll * radius);
         int by = cy + Math.round(pitch * radius);
         drawDisc(hud, bx, by, 4, -8398593);
         drawDisc(hud, bx, by, 2, -1);
      }
   }

   private static void drawDiamondOutline(GuiGraphics hud, int cx, int cy, int radius, int color) {
      for (int t = 0; t <= radius; t++) {
         hud.fill(cx + t, cy - radius + t, cx + t + 1, cy - radius + t + 1, color);
         hud.fill(cx + radius - t, cy + t, cx + radius - t + 1, cy + t + 1, color);
         hud.fill(cx - t, cy + radius - t, cx - t + 1, cy + radius - t + 1, color);
         hud.fill(cx - radius + t, cy - t, cx - radius + t + 1, cy - t + 1, color);
      }
   }

   private static void drawRingSmooth(GuiGraphics hud, int cx, int cy, int radius, int color) {
      int inner = radius - 1;

      for (int dy = -radius; dy <= radius; dy++) {
         int outerX = (int)Math.sqrt(radius * radius - dy * dy);
         if (outerX > 0) {
            int innerX = Math.abs(dy) < inner ? (int)Math.sqrt(inner * inner - dy * dy) : -1;
            if (innerX < 0) {
               hud.fill(cx - outerX, cy + dy, cx + outerX + 1, cy + dy + 1, color);
            } else {
               hud.fill(cx - outerX, cy + dy, cx - innerX + 1, cy + dy + 1, color);
               hud.fill(cx + innerX, cy + dy, cx + outerX + 1, cy + dy + 1, color);
            }
         }
      }
   }

   private static void drawDisc(GuiGraphics hud, int cx, int cy, int radius, int color) {
      for (int dy = -radius; dy <= radius; dy++) {
         int dx = (int)Math.sqrt(radius * radius - dy * dy);
         hud.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
      }
   }
}
