package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov;
import net.neoforged.bus.api.SubscribeEvent;

public class FovHandler {
   private static final double MAX_PROJECTED_FOV = 150.0;
   private static final double REFERENCE_FOV = 70.0;

   @SubscribeEvent
   public void onComputeFov(ComputeFov event) {
      if (FxConfig.SPEC.isLoaded() && (Boolean)FxConfig.ENABLE_FOV.get()) {
         if ((Boolean)FxConfig.FOV_IN_FIRST_PERSON.get() || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            float prev = ClientFxHandler.getFovMultiplierPrev();
            float current = ClientFxHandler.getFovMultiplier();
            float partial = (float)event.getPartialTick();
            float multiplier = prev + (current - prev) * Math.max(0.0F, Math.min(1.0F, partial));
            if (!(multiplier <= 1.0001F)) {
               double base = event.getFOV();
               double allowed = 150.0 / base;
               if (multiplier > allowed) {
                  multiplier = Math.max(1.0F, (float)allowed);
               }

               if (multiplier > 1.0001F) {
                  event.setFOV(base * multiplier);
               }
            }
         }
      } else if (!CameraController.isFlybyActive()) {
         ;
      }
   }
}
