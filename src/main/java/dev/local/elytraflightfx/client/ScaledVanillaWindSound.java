package dev.local.elytraflightfx.client;

import net.minecraft.client.resources.sounds.ElytraOnPlayerSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

final class ScaledVanillaWindSound implements TickableSoundInstance {
   private final ElytraOnPlayerSoundInstance delegate;

   ScaledVanillaWindSound(ElytraOnPlayerSoundInstance delegate) {
      this.delegate = delegate;
   }

   public void tick() {
      this.delegate.tick();
   }

   public boolean isStopped() {
      return this.delegate.isStopped();
   }

   public ResourceLocation getLocation() {
      return this.delegate.getLocation();
   }

   public WeighedSoundEvents resolve(SoundManager manager) {
      return this.delegate.resolve(manager);
   }

   public Sound getSound() {
      return this.delegate.getSound();
   }

   public SoundSource getSource() {
      return this.delegate.getSource();
   }

   public boolean isLooping() {
      return this.delegate.isLooping();
   }

   public boolean isRelative() {
      return this.delegate.isRelative();
   }

   public int getDelay() {
      return this.delegate.getDelay();
   }

   public float getVolume() {
      return this.delegate.getVolume() * ElytraSoundMute.windGain();
   }

   public float getPitch() {
      return this.delegate.getPitch();
   }

   public double getX() {
      return this.delegate.getX();
   }

   public double getY() {
      return this.delegate.getY();
   }

   public double getZ() {
      return this.delegate.getZ();
   }

   public Attenuation getAttenuation() {
      return this.delegate.getAttenuation();
   }

   public boolean canStartSilent() {
      return this.delegate.canStartSilent();
   }

   public boolean canPlaySound() {
      return this.delegate.canPlaySound();
   }
}
