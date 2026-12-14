package dev.local.elytraflightfx.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MobEffectInstance.class)
public interface AbsorptionDurationAccessor {
   // Let vanilla expire our layer and resume a queued weaker effect on the next tick.
   @Accessor(value = "duration", remap = false)
   void projectmach$expireAfter(int ticks);
}
