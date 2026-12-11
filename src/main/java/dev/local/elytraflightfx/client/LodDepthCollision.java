package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import java.nio.FloatBuffer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LodDepthCollision {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final int GRID = 3;
   private static final int GRID_HALF = 1;
   private static final int CONFIRM_FRAMES = 2;
   private static boolean disabled;
   private static int frameCounter;
   private static int confirm;
   private static long lastLogMs;
   private static int debugLoggedBinding;
   private static volatile double distance = Double.NaN;
   private static volatile Vec3 direction = Vec3.ZERO;
   private static volatile long atMs;
   private static volatile int hitX;
   private static volatile int hitZ;
   private static volatile double lastDepthSample = Double.NaN;
   private static volatile long lastReadMicros;

   @SubscribeEvent
   public void onRenderLevelStage(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_LEVEL) {
         Minecraft mc = Minecraft.getInstance();
         if (!disabled && mc.player != null && mc.level != null && ChunkSkip.isSkipping() && mc.player.isFallFlying()) {
            if ((frameCounter++ & 1) == 0) {
               Vec3 motion = mc.player.getDeltaMovement();
               double speed = motion.length();
               if (speed < 1.0) {
                  distance = Double.NaN;
                  confirm = 0;
               } else {
                  Vec3 flightDir = motion.normalize();
                  int width = mc.getWindow().getWidth();
                  int height = mc.getWindow().getHeight();
                  if (width > 2 && height > 2) {
                     int centerX = width / 2;
                     int centerY = height / 2;
                     int x0 = Math.max(0, centerX - 1);
                     int y0 = Math.max(0, centerY - 1);
                     int readW = Math.min(3, width - x0);
                     int readH = Math.min(3, height - y0);
                     FloatBuffer buffer = MemoryUtil.memAllocFloat(readW * readH);
                     RenderTarget mainTarget = mc.getMainRenderTarget();
                     int previousReadFbo = GL11.glGetInteger(36010);
                     int mainFbo = mainTarget != null ? mainTarget.frameBufferId : 0;
                     long startNs = System.nanoTime();

                     label358: {
                        try {
                           GL11.glPixelStorei(3333, 1);
                           if (mainFbo != 0 && previousReadFbo != mainFbo) {
                              GL30.glBindFramebuffer(36008, mainFbo);
                           }

                           GL11.glReadPixels(x0, y0, readW, readH, 6402, 5126, buffer);
                           break label358;
                        } catch (Throwable var64) {
                           disabled = true;
                           LOG.info("[projectmach] depth collision disabled: {}", var64.toString());
                           MemoryUtil.memFree(buffer);
                        } finally {
                           if (buffer != null && buffer.capacity() > 0) {
                           }
                        }

                        return;
                     }

                     lastReadMicros = (System.nanoTime() - startNs) / 1000L;
                     Matrix4f proj = new Matrix4f(event.getProjectionMatrix());
                     Matrix4f modelView = new Matrix4f(event.getModelViewMatrix()).mul(event.getPoseStack().last().pose());
                     Matrix4f inverse = new Matrix4f(proj).mul(modelView).invert();
                     Camera camera = mc.gameRenderer.getMainCamera();
                     Vector3f lookF = camera.getLookVector();
                     Vector3f upF = camera.getUpVector();
                     Vec3 look = new Vec3(lookF.x, lookF.y, lookF.z);
                     Vec3 up = new Vec3(upF.x, upF.y, upF.z);
                     Vec3 right = look.cross(up).normalize();
                     double best = Double.NaN;
                     Vec3 bestDir = Vec3.ZERO;
                     double centerDepth = Double.NaN;
                     String centerDebug = "none";

                     try {
                        for (int py = 0; py < readH; py++) {
                           for (int px = 0; px < readW; px++) {
                              float depth = buffer.get(py * readW + px);
                              if (px == 1 && py == 1) {
                                 centerDepth = depth;
                              }

                              if (depth > 0.0F && !(depth >= 0.99999F)) {
                                 double ndcX = 2.0 * (x0 + px) / width - 1.0;
                                 double ndcY = 2.0 * (y0 + py) / height - 1.0;
                                 double ndcZ = 2.0 * depth - 1.0;
                                 Vector4f point = new Vector4f((float)ndcX, (float)ndcY, (float)ndcZ, 1.0F);
                                 point.mul(inverse);
                                 if (!(Math.abs(point.w) < 1.0E-6F)) {
                                    point.div(point.w);
                                    double viewX = point.x;
                                    double viewY = point.y;
                                    double viewZ = point.z;
                                    double len = Math.sqrt(viewX * viewX + viewY * viewY + viewZ * viewZ);
                                    if (px == 1 && py == 1) {
                                       centerDebug = String.format("v=%.1f,%.1f,%.1f len=%.1f", viewX, viewY, viewZ, len);
                                    }

                                    if (len > 0.5) {
                                       Vector3f dir = new Vector3f((float)(viewX / len), (float)(viewY / len), (float)(viewZ / len));
                                       Vec3 worldDir = right.scale(dir.x).add(up.scale(dir.y)).add(look.scale(-dir.z));
                                       if (!(worldDir.lengthSqr() < 1.0E-9)) {
                                          worldDir = worldDir.normalize();
                                          if (!(worldDir.dot(flightDir) < 0.65) && (Double.isNaN(best) || len < best)) {
                                             best = len;
                                             bestDir = worldDir;
                                          }
                                       }
                                    }
                                 }
                              }
                           }
                        }
                     } finally {
                        if (mainFbo != 0 && previousReadFbo != mainFbo) {
                           GL30.glBindFramebuffer(36008, previousReadFbo);
                        }

                        MemoryUtil.memFree(buffer);
                     }

                     lastDepthSample = centerDepth;
                     if (Double.isNaN(best)) {
                        distance = Double.NaN;
                     } else {
                        distance = best;
                        direction = bestDir;
                        Vec3 eye = camera.getPosition();
                        Vec3 hit = eye.add(bestDir.scale(best));
                        hitX = (int)Math.floor(hit.x);
                        hitZ = (int)Math.floor(hit.z);
                        atMs = System.currentTimeMillis();
                     }

                     long now = System.currentTimeMillis();
                     if (debugLoggedBinding == 0) {
                        debugLoggedBinding = 1;
                        LOG.info("[projectmach] depth target: boundReadFbo={} mainFbo={} size={}x{}", new Object[]{previousReadFbo, mainFbo, width, height});
                     }

                     if (now - lastLogMs > 5000L) {
                        lastLogMs = now;
                        LOG.info(
                           "[projectmach] depth probe dist={} centerDepth={} took={}us flightDot={} center={}",
                           new Object[]{
                              Double.isNaN(distance) ? "none" : String.format("%.1f", distance),
                              Double.isNaN(centerDepth) ? "none" : String.format("%.4f", centerDepth),
                              lastReadMicros,
                              Double.isNaN(distance) ? "0" : String.format("%.2f", direction.dot(flightDir)),
                              centerDebug
                           }
                        );
                     }
                  }
               }
            }
         } else {
            distance = Double.NaN;
            confirm = 0;
         }
      }
   }

   public static boolean contact(LocalPlayer player) {
      if (!disabled && player != null && !Double.isNaN(distance) && System.currentTimeMillis() - atMs <= 300L) {
         double speed = player.getDeltaMovement().length();
         double threshold = Math.max(12.0, speed * 2.0 + 8.0);
         if (distance <= threshold) {
            confirm++;
         } else {
            confirm = 0;
         }

         return confirm >= 2;
      } else {
         confirm = 0;
         return false;
      }
   }

   public static int hitBlockX() {
      return hitX;
   }

   public static int hitBlockZ() {
      return hitZ;
   }

   public static long lastReadMicros() {
      return lastReadMicros;
   }
}
