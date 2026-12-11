package dev.local.elytraflightfx.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

public class HudDebugLink {
   public static final KeyMapping DEBUG_KEY = new KeyMapping("key.projectmach.hud_debug", Type.KEYSYM, 301, "key.categories.projectmach");
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(300L)).build();
   private static final String ENDPOINT = "http://127.0.0.1:7691/api/preview";
   private static volatile boolean active;
   private static volatile boolean simEnabled;
   private static volatile long lastPreview;
   private static volatile double speedKmh = 1234.0;
   private static volatile double mach = 1.11;
   private static volatile double altitude = 247.0;
   private static volatile double vertical = 1.0;
   private static volatile int stage = 0;
   private static volatile boolean fallFlying = true;
   private static volatile String charge = "ready";
   private static volatile String chunk = "none";
   private static int ticks;

   public static boolean active() {
      return active;
   }

   public static double speedKmh() {
      return speedKmh;
   }

   public static double mach() {
      return mach;
   }

   public static double altitude() {
      return altitude;
   }

   public static double vertical() {
      return vertical;
   }

   public static int stage() {
      return stage;
   }

   public static boolean fallFlying() {
      return fallFlying;
   }

   public static String charge() {
      return charge;
   }

   public static String chunk() {
      return chunk;
   }

   public static void registerKey(RegisterKeyMappingsEvent event) {
      event.register(DEBUG_KEY);
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            if (ClientKeys.pressed(DEBUG_KEY)) {
               active = !active;
               mc.player.displayClientMessage(Component.literal(active ? "HUD 调试模式：浏览器模拟数据" : "HUD 调试模式：游戏实时数据"), true);
            }

            if (++ticks % 20 == 0) {
               poll();
            }
         }
      }
   }

   private static void poll() {
      try {
         HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:7691/api/preview")).timeout(Duration.ofMillis(400L)).GET().build();
         HTTP.sendAsync(request, BodyHandlers.ofString()).thenAccept(HudDebugLink::apply);
      } catch (Throwable var1) {
      }
   }

   private static void apply(HttpResponse<String> response) {
      try {
         if (response.statusCode() != 200 || response.body() == null || response.body().isBlank()) {
            return;
         }

         JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
         lastPreview = System.currentTimeMillis();
         lastPreview = System.currentTimeMillis();
         if (json.has("speed")) {
            speedKmh = json.get("speed").getAsDouble();
         }

         if (json.has("mach")) {
            mach = json.get("mach").getAsDouble();
         }

         if (json.has("altitude")) {
            altitude = json.get("altitude").getAsDouble();
         }

         if (json.has("vertical")) {
            vertical = json.get("vertical").getAsDouble();
         }

         if (json.has("stage")) {
            stage = json.get("stage").getAsInt();
         }

         if (json.has("fallFlying")) {
            fallFlying = json.get("fallFlying").getAsBoolean();
         }

         if (json.has("enabled")) {
            simEnabled = json.get("enabled").getAsBoolean();
         }

         if (json.has("charge")) {
            charge = json.get("charge").getAsString();
         }

         if (json.has("chunk")) {
            chunk = json.get("chunk").getAsString();
         }
      } catch (Throwable var2) {
      }
   }
}
