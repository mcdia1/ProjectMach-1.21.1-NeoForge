package dev.local.elytraflightfx.client;

import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles;
import net.neoforged.bus.api.SubscribeEvent;

public class CameraHandler {
   private static long lastAimProbeNanos;
   private static double phaseYawA;
   private static double phaseYawB;
   private static double phaseYawC;
   private static double phasePitchA;
   private static double phasePitchB;
   private static double phasePitchC;
   private static double phaseRoll;
   private static double phaseDrift;

   @SubscribeEvent
   public void onComputeCameraAngles(ComputeCameraAngles event) {
      Minecraft flightMc = Minecraft.getInstance();
      if (RealisticFlight.isRealisticFlying(flightMc.player)) {
         float partial = (float)event.getPartialTick();
         float[] smoothed = RealisticFlight.smoothedCameraAngles();
         boolean frontView = CameraController.getMode() == 0 && flightMc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT;
         float[] applied = frontView ? RealisticFlight.frontCameraAngles() : smoothed;
         event.setYaw(applied[0]);
         event.setPitch(applied[1]);
         event.setRoll(RealisticFlight.isRollDisabled() ? 0.0F : applied[2] * RealisticFlight.cameraRollGain());
         if (CameraController.isOrbitActive() && flightMc.player != null) {
            Vec3 orbitPos = event.getCamera().getPosition();
            Vec3 orbitEye = flightMc.player.getEyePosition(partial);
            Vec3 orbitDir = orbitEye.subtract(orbitPos);
            if (orbitDir.lengthSqr() > 0.01) {
               orbitDir = orbitDir.normalize();
               float orbitYaw = (float)Math.toDegrees(Math.atan2(-orbitDir.x, orbitDir.z));
               float orbitPitch = (float)Math.toDegrees(-Math.asin(Math.max(-1.0, Math.min(1.0, orbitDir.y))));
               event.setYaw(orbitYaw);
               event.setPitch(orbitPitch);
               event.setRoll(0.0F);
            }
         }

         if (CameraController.isFlybyActive() && flightMc.player != null) {
            Vec3 cameraPos = event.getCamera().getPosition();
            Vec3 eye = flightMc.player.getEyePosition(partial);
            Vec3 dir = eye.subtract(cameraPos);
            if (dir.lengthSqr() > 0.01) {
               dir = dir.normalize();
               float flybyYaw = (float)Math.toDegrees(Math.atan2(-dir.x, dir.z));
               float flybyPitch = (float)Math.toDegrees(-Math.asin(Math.max(-1.0, Math.min(1.0, dir.y))));
               event.setYaw(flybyYaw);
               event.setPitch(flybyPitch);
               event.setRoll(0.0F);
            }
         }

         RealisticFlight.noteViewRoll(event.getRoll());
      } else {
         float flightRoll = FlightFeel.getCameraRoll((float)event.getPartialTick());
         if (Math.abs(flightRoll) > 0.01F) {
            event.setRoll(event.getRoll() + flightRoll);
         }
      }

      float ignitionPunch = Math.min(6.0F, ClientFxHandler.getShakePunch());
      float boomPunch = Math.min(6.0F, ClientFxHandler.getCrossingPunch());
      float amplitude;
      if (RealisticFlight.isRealisticFlying(Minecraft.getInstance().player)) {
         amplitude = Math.min(6.0F, ignitionPunch * 0.85F + boomPunch * 2.0F);
      } else {
         amplitude = Math.min(6.0F, ignitionPunch + boomPunch);
      }

      if (CameraController.isFlybyActive() && flightMc.player != null) {
         double flybyDistance = event.getCamera().getPosition().distanceTo(flightMc.player.getEyePosition((float)event.getPartialTick()));
         double flybyDamp = Math.max(0.12, Math.min(1.0, 9.0 / Math.max(1.0, flybyDistance)));
         amplitude *= (float)(0.6 * flybyDamp);
      }

      projectmach$probeAim(event, flightMc);
      float odBuzz = ClientFxHandler.getOverdriveBuzz();
      if (odBuzz > 0.0F) {
         double odTime = System.nanoTime() / 1.0E9;
         float odYaw = (float)(Math.sin(odTime * 333.0) * 0.55 + Math.sin(odTime * 445.0) * 0.3) * odBuzz;
         float odPitch = (float)(Math.cos(odTime * 297.0) * 0.45 + Math.cos(odTime * 419.0) * 0.25) * odBuzz;
         event.setYaw(event.getYaw() + odYaw);
         event.setPitch(event.getPitch() + odPitch);
      }

      float odRelease = ClientFxHandler.getOdReleaseShake();
      if (odRelease > 0.0F) {
         double releaseTime = System.nanoTime() / 1.0E9;
         float releaseYaw = (float)(Math.sin(releaseTime * 611.0) * 0.6 + Math.sin(releaseTime * 887.0) * 0.4) * odRelease;
         float releasePitch = (float)(Math.cos(releaseTime * 573.0) * 0.55 + Math.cos(releaseTime * 941.0) * 0.45) * odRelease;
         event.setYaw(event.getYaw() + releaseYaw);
         event.setPitch(event.getPitch() + releasePitch);
      }

      if (!(amplitude <= 0.02F)) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null) {
            double speed = 1.35;
            phaseYawA += 12.7 * speed;
            phaseYawB += 21.3 * speed;
            phaseYawC += 33.1 * speed;
            phasePitchA += 15.1 * speed;
            phasePitchB += 24.7 * speed;
            phasePitchC += 35.9 * speed;
            phaseRoll += 18.2 * speed;
            phaseDrift += 0.05;
            double buzzYaw = Math.sin(phaseYawA) * 0.55 + Math.sin(phaseYawB) * 0.3 + Math.sin(phaseYawC) * 0.15;
            double buzzPitch = Math.cos(phasePitchA) * 0.55 + Math.cos(phasePitchB) * 0.3 + Math.sin(phasePitchC) * 0.15;
            double buzzRoll = Math.sin(phaseRoll) * 0.45;
            double drift = Math.sin(phaseDrift) * 0.12;
            event.setYaw(event.getYaw() + (float)((buzzYaw + drift) * amplitude));
            event.setPitch(event.getPitch() + (float)((buzzPitch + drift) * amplitude));
            event.setRoll(event.getRoll() + (float)(buzzRoll * amplitude * 0.5));
         }
      }
   }

   private static void projectmach$probeAim(ComputeCameraAngles event, Minecraft mc) {
      LocalPlayer player = mc.player;
      if (player != null && mc.level != null && mc.options != null) {
         if (mc.options.getCameraType().isFirstPerson() && ElytraPhysics.wearingUnit(player) && !RealisticFlight.isRealisticFlying(player)) {
            long now = System.nanoTime();
            if (now - lastAimProbeNanos >= 1000000000L) {
               lastAimProbeNanos = now;
               float partial = (float)event.getPartialTick();
               float dyaw = Math.abs(Mth.wrapDegrees(event.getYaw() - player.getViewYRot(partial)));
               float dpitch = Math.abs(event.getPitch() - player.getViewXRot(partial));
               double dpos = event.getCamera().getPosition().distanceTo(player.getEyePosition(partial));
               MachProbe.event("aim_cam", String.format(Locale.ROOT, "dyaw=%.3f dpitch=%.3f dpos=%.3f roll=%.2f", dyaw, dpitch, dpos, event.getRoll()));
            }
         }
      }
   }
}
