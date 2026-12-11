package dev.local.elytraflightfx.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

public class WindLoopSound extends AbstractTickableSoundInstance {
   private static final float FADE_IN_STEP = 0.09F;
   private static final float FADE_OUT_STEP = 0.025F;
   private static final float SMOOTHING = 0.2F;
   private float fadeStep = 0.025F;
   private final SoundEvent event;
   private float targetVolume;
   private float targetPitch = 1.0F;
   private boolean stopping;

   public WindLoopSound(SoundEvent event) {
      super(event, SoundSource.PLAYERS, RandomSource.create());
      this.event = event;
      this.looping = true;
      this.delay = 0;
      this.relative = true;
      this.volume = 0.02F;
      this.pitch = 0.9F;
   }

   public boolean matches(SoundEvent other) {
      return this.event == other;
   }

   public void tick() {
      if (this.stopping) {
         this.volume = this.volume - this.fadeStep;
         if (this.volume <= 0.005F) {
            this.volume = 0.0F;
            this.stop();
         }
      } else {
         if (this.volume < this.targetVolume) {
            this.volume = Math.min(this.targetVolume, this.volume + 0.09F);
         } else {
            this.volume = this.volume + (this.targetVolume - this.volume) * 0.2F;
         }

         this.pitch = this.pitch + (this.targetPitch - this.pitch) * 0.2F;
      }
   }

   public void setTarget(float volume, float pitch) {
      this.targetVolume = volume;
      this.targetPitch = pitch;
      this.stopping = false;
   }

   public void fadeOut() {
      this.stopping = true;
      this.targetVolume = 0.0F;
   }

   public void fadeOutQuick() {
      this.fadeStep = 0.14F;
      this.stopping = true;
      this.targetVolume = 0.0F;
   }
}
