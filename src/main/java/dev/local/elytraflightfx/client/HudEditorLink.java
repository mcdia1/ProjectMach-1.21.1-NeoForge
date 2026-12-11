package dev.local.elytraflightfx.client;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

public class HudEditorLink {
   private static final String ENDPOINT = "http://127.0.0.1:7691/api/game";
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(300L)).build();
   private static boolean broken;
   private static int ticks;

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         if (!broken && ++ticks % 20 == 0) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player != null && mc.level != null) {
               StringBuilder json = new StringBuilder(512);
               json.append('{');
               json.append("\"windowWidth\":").append(mc.getWindow().getWidth()).append(',');
               json.append("\"windowHeight\":").append(mc.getWindow().getHeight()).append(',');
               json.append("\"guiWidth\":").append(mc.getWindow().getGuiScaledWidth()).append(',');
               json.append("\"guiHeight\":").append(mc.getWindow().getGuiScaledHeight()).append(',');
               json.append("\"guiScale\":").append(mc.getWindow().getGuiScale()).append(',');
               json.append("\"refWidth\":").append(HudRenderer.measure(mc.font, "0123456789", 1.6F)).append(',');
               json.append("\"widths\":[");
               List<UiSpec.Element> specElements = UiSpec.elements();

               for (int i = 0; i < specElements.size(); i++) {
                  UiSpec.Element element = specElements.get(i);
                  String text = UiSpecRenderer.resolve(element, player);
                  if (i > 0) {
                     json.append(',');
                  }

                  json.append(Math.round(UiSpecRenderer.width(mc.font, element, player)));
               }

               json.append("],");
               json.append("\"speed\":").append(Math.round(HudRenderer.measuredKmh())).append(',');
               json.append("\"mach\":").append(Math.round(HudRenderer.measuredMach() * 100.0) / 100.0).append(',');
               json.append("\"altitude\":").append(Math.round(player.getY())).append(',');
               json.append("\"vertical\":").append(Math.round(HudRenderer.measuredVertical() * 100.0) / 100.0).append(',');
               json.append("\"stage\":").append(DabrBoost.getStage()).append(',');
               json.append("\"fallFlying\":").append(player.isFallFlying()).append(',');
               json.append("\"skipping\":").append(ChunkSkip.isSkipping()).append(',');
               json.append("\"fallbackLoading\":").append(ChunkSkip.isFallbackLoading()).append(',');
               json.append("\"terrainLoading\":").append(ChunkSkip.isTerrainLoading()).append(',');
               json.append("\"hudVisible\":").append(ElytraPhysics.wearingUnit(player) && !mc.options.hideGui).append(',');
               int guiWidth = mc.getWindow().getGuiScaledWidth();
               int guiHeight = mc.getWindow().getGuiScaledHeight();
               json.append("\"widgets\":{");
               boolean first = true;

               for (HudLayout.Element element : HudLayout.Element.values()) {
                  float[] b = HudLayout.bounds(element, guiWidth, guiHeight);
                  if (!first) {
                     json.append(',');
                  }

                  first = false;
                  json.append('"').append(element.id).append("\":[");
                  json.append(Math.round(b[0])).append(',');
                  json.append(Math.round(b[1])).append(',');
                  json.append(Math.round(b[2] - b[0])).append(',');
                  json.append(Math.round(b[3] - b[1]));
                  json.append(']');
               }

               json.append('}');
               json.append('}');

               try {
                  HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:7691/api/game"))
                     .timeout(Duration.ofMillis(400L))
                     .header("Content-Type", "application/json")
                     .POST(BodyPublishers.ofString(json.toString()))
                     .build();
                  HTTP.sendAsync(request, BodyHandlers.discarding());
               } catch (Throwable var14) {
                  broken = true;
               }
            }
         }
      }
   }
}
