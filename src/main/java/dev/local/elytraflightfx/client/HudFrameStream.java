package dev.local.elytraflightfx.client;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RenderGuiEvent.Post;
import net.neoforged.bus.api.SubscribeEvent;
import org.lwjgl.opengl.GL11;

public class HudFrameStream {
   private static final String ENDPOINT = "http://127.0.0.1:7691/api/frame";
   private static final String WANTED_ENDPOINT = "http://127.0.0.1:7691/api/frame/wanted";
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(300L)).build();
   private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "projectmach-frame-stream");
      thread.setDaemon(true);
      return thread;
   });
   private static long lastCapture;
   private static long lastWantedCheck;
   private static volatile boolean wanted;
   private static final AtomicBoolean busy = new AtomicBoolean(false);
   private static ByteBuffer pixelBuffer;

   @SubscribeEvent
   public void onRenderGui(Post event) {
      long now = System.currentTimeMillis();
      if (!busy.get() && now - lastCapture >= 1200L) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null) {
            if (now - lastWantedCheck > 1500L) {
               lastWantedCheck = now;
               checkWanted();
            }

            if (wanted) {
               int width = mc.getWindow().getWidth();
               int height = mc.getWindow().getHeight();
               if (width > 0 && height > 0) {
                  if (busy.compareAndSet(false, true)) {
                     lastCapture = now;

                     try {
                        int needed = width * height * 4;
                        if (pixelBuffer == null || pixelBuffer.capacity() < needed) {
                           pixelBuffer = ByteBuffer.allocateDirect(needed);
                        }

                        pixelBuffer.clear();
                        GL11.glReadPixels(0, 0, width, height, 6408, 5121, pixelBuffer);
                        ByteBuffer frame = pixelBuffer;
                        int guiWidth = mc.getWindow().getGuiScaledWidth();
                        int guiHeight = mc.getWindow().getGuiScaledHeight();
                        WORKER.submit(() -> encodeAndSend(frame, width, height, guiWidth, guiHeight));
                     } catch (Throwable var13) {
                        busy.set(false);
                     }
                  }
               }
            }
         }
      }
   }

   private static void checkWanted() {
      HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:7691/api/frame/wanted")).timeout(Duration.ofMillis(400L)).GET().build();
      HTTP.sendAsync(request, BodyHandlers.ofString()).whenComplete((response, error) -> {
         if (error == null && response != null && response.statusCode() == 200) {
            wanted = response.body().contains("\"wanted\":true");
         } else {
            wanted = false;
         }
      });
   }

   private static void encodeAndSend(ByteBuffer buffer, int width, int height, int guiWidth, int guiHeight) {
      try {
         int targetWidth = 960;
         int targetHeight = Math.max(1, height * targetWidth / width);
         BufferedImage image = new BufferedImage(targetWidth, targetHeight, 2);
         float ratioX = (float)width / targetWidth;
         float ratioY = (float)height / targetHeight;

         for (int y = 0; y < targetHeight; y++) {
            int srcY = height - 1 - Math.min(height - 1, Math.round(y * ratioY));
            int rowStart = srcY * width * 4;

            for (int x = 0; x < targetWidth; x++) {
               int srcX = Math.min(width - 1, Math.round(x * ratioX));
               int index = rowStart + srcX * 4;
               int r = buffer.get(index) & 255;
               int g = buffer.get(index + 1) & 255;
               int b = buffer.get(index + 2) & 255;
               image.setRGB(x, y, 0xFF000000 | r << 16 | g << 8 | b);
            }
         }

         ByteArrayOutputStream png = new ByteArrayOutputStream();
         ImageIO.write(image, "png", png);
         String base64 = Base64.getEncoder().encodeToString(png.toByteArray());
         String json = "{\"image\":\""
            + base64
            + "\",\"width\":"
            + width
            + ",\"height\":"
            + height
            + ",\"guiWidth\":"
            + guiWidth
            + ",\"guiHeight\":"
            + guiHeight
            + "}";
         HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:7691/api/frame"))
            .timeout(Duration.ofMillis(1500L))
            .header("Content-Type", "application/json")
            .POST(BodyPublishers.ofString(json))
            .build();
         HTTP.send(request, BodyHandlers.discarding());
      } catch (Throwable var22) {
      } finally {
         busy.set(false);
      }
   }
}
