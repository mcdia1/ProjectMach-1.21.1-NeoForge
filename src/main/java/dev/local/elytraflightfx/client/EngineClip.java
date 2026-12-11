package dev.local.elytraflightfx.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

public final class EngineClip extends AbstractTickableSoundInstance {
   private static final float MIN_RUNNING_VOLUME = 0.01F;
   private float target;
   private float fadeSeconds;
   private boolean stopping;

   public EngineClip(SoundEvent event, boolean looping, float startVolume, float fadeSeconds) {
      super(event, SoundSource.PLAYERS, RandomSource.create());
      this.looping = looping;
      this.relative = true;
      this.delay = 0;
      this.pitch = 1.0F;
      this.fadeSeconds = Math.max(0.02F, fadeSeconds);
      this.volume = Math.max(0.01F, startVolume);
      this.target = this.volume;
   }

   private float step() {
      return Math.max(0.004F, 1.0F / (this.fadeSeconds * 20.0F));
   }

   public void setTarget(float value, float seconds) {
      this.target = value;
      this.fadeSeconds = Math.max(0.02F, seconds);
      this.stopping = value <= 0.01F;
   }

   public void fadeOut(float seconds) {
      this.setTarget(0.0F, seconds);
   }

   public void stopNow() {
      this.volume = 0.0F;
      this.stop();
   }

   public boolean isFading() {
      return Math.abs(this.volume - this.target) > 0.01F;
   }

   public void tick() {
      float delta = this.target - this.volume;
      float step = this.step();
      if (Math.abs(delta) <= step) {
         this.volume = this.target;
      } else {
         this.volume = this.volume + Math.signum(delta) * step;
      }

      if (this.volume < 0.0F) {
         this.volume = 0.0F;
      }

      if (this.stopping && this.volume <= 0.01F) {
         this.volume = 0.0F;
         this.stop();
      }
   }
}
