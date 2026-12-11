package dev.local.elytraflightfx.client;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.bus.api.SubscribeEvent;

public final class XaeroTrackedFeed {
   private static boolean initTried;
   private static Method minimapGetSession;
   private static Method minimapGetProcessor;
   private static Method minimapGetManager;
   private static Method mapGetSession;
   private static Method mapGetProcessor;
   private static Method mapGetManager;
   private static Method minimapUpdate;
   private static Method mapUpdate;
   private static boolean fedLogged;

   @SubscribeEvent
   public void onRenderTick(RenderFrameEvent.Pre event) {
      {
         init();
         if (minimapGetSession != null || mapGetSession != null) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.player != null) {
               List<UUID> ids = ContrailRenderer.drivenPlayerIds();
               if (!ids.isEmpty()) {
                  long now = System.currentTimeMillis();
                  ResourceKey<Level> dimension = mc.level.dimension();

                  for (UUID id : ids) {
                     double[] pose = ContrailRenderer.smoothedPose(id, now);
                     if (pose != null) {
                        feed(minimapGetSession, minimapGetProcessor, minimapGetManager, id, pose, dimension, true);
                        feed(mapGetSession, mapGetProcessor, mapGetManager, id, pose, dimension, false);
                     }
                  }
               }
            }
         }
      }
   }

   private static void feed(Method getSession, Method getProcessor, Method getManager, UUID id, double[] pose, ResourceKey<Level> dimension, boolean minimap) {
      if (getSession != null && getProcessor != null && getManager != null) {
         try {
            Object session = getSession.invoke(null);
            if (session == null) {
               return;
            }

            Object processor = getProcessor.invoke(session);
            if (processor == null) {
               return;
            }

            Object manager = getManager.invoke(processor);
            if (manager == null) {
               return;
            }

            Method update = minimap ? minimapUpdate : mapUpdate;
            if (update == null) {
               update = manager.getClass().getMethod("update", UUID.class, double.class, double.class, double.class, ResourceKey.class);
               if (minimap) {
                  minimapUpdate = update;
               } else {
                  mapUpdate = update;
               }
            }

            update.invoke(manager, id, pose[0], pose[1], pose[2], dimension);
            if (!fedLogged) {
               fedLogged = true;
               ContrailRenderer.logSync("xaero tracked feed active (" + (minimap ? "minimap" : "worldmap") + ")");
            }
         } catch (Throwable var11) {
         }
      }
   }

   private static void init() {
      if (!initTried) {
         initTried = true;

         try {
            Class<?> sessionClass = Class.forName("xaero.common.XaeroMinimapSession");
            minimapGetSession = sessionClass.getMethod("getCurrentSession");
            minimapGetProcessor = sessionClass.getMethod("getMinimapProcessor");
            minimapGetManager = minimapGetProcessor.getReturnType().getMethod("getSyncedTrackedPlayerManager");
         } catch (Throwable var2) {
            minimapGetSession = null;
            minimapGetProcessor = null;
            minimapGetManager = null;
         }

         try {
            Class<?> sessionClass = Class.forName("xaero.map.WorldMapSession");
            mapGetSession = sessionClass.getMethod("getCurrentSession");
            mapGetProcessor = sessionClass.getMethod("getMapProcessor");
            mapGetManager = mapGetProcessor.getReturnType().getMethod("getClientSyncedTrackedPlayerManager");
         } catch (Throwable var1) {
            mapGetSession = null;
            mapGetProcessor = null;
            mapGetManager = null;
         }
      }
   }
}
