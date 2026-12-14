package dev.local.elytraflightfx.compat;

import dev.local.elytraflightfx.mixin.AbsorptionDurationAccessor;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Server-thread equipment bonuses. There is one set per player, never one per slot. */
public final class CurioDriveBenefits {
   private static final AttributeModifier HEALTH = bonus("drive_health", 10.0);
   private static final AttributeModifier ARMOR = bonus("drive_armor", 5.0);
   // Minecraft displays knockback resistance in units of 0.1.
   private static final AttributeModifier RESISTANCE = bonus("drive_knockback_resistance", 0.5);
   private static final int DURATION = 60;
   private static final int AMPLIFIER = 2;
   private static final Map<ServerPlayer, Shield> ACTIVE = new WeakHashMap<>();

   private CurioDriveBenefits() {}

   private static AttributeModifier bonus(String id, double value) {
      return new AttributeModifier(ResourceLocation.fromNamespaceAndPath("projectmach", id), value,
         AttributeModifier.Operation.ADD_VALUE);
   }

   private static void apply(ServerPlayer player, Holder<Attribute> attribute, AttributeModifier bonus, boolean equipped) {
      var instance = player.getAttribute(attribute);
      if (instance == null) return;
      if (!equipped) instance.removeModifier(bonus.id());
      else if (!instance.hasModifier(bonus.id())) instance.addTransientModifier(bonus);
   }

   public static void tick(ServerPlayer player) {
      boolean equipped = player.isAlive() && !player.isSpectator() && !CuriosCompat.wornStack(player).isEmpty();
      if (!equipped && !ACTIVE.containsKey(player)) return;
      apply(player, Attributes.MAX_HEALTH, HEALTH, equipped);
      apply(player, Attributes.ARMOR, ARMOR, equipped);
      apply(player, Attributes.KNOCKBACK_RESISTANCE, RESISTANCE, equipped);
      if (equipped) {
         ACTIVE.computeIfAbsent(player, ignored -> new Shield()).tick(player);
      } else {
         Shield old = ACTIVE.remove(player);
         if (old.owns(player.getEffect(MobEffects.ABSORPTION))) {
            ((AbsorptionDurationAccessor)old.effect).projectmach$expireAfter(1);
         }
         if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
      }
   }

   private static final class Shield {
      private MobEffectInstance effect;
      private boolean issued;

      boolean owns(MobEffectInstance current) {
         return current != null && current == effect && current.getAmplifier() == AMPLIFIER
            && !current.isInfiniteDuration() && current.getDuration() <= DURATION
            && current.isAmbient() && !current.isVisible() && current.showIcon();
      }

      void tick(ServerPlayer player) {
         MobEffectInstance current = player.getEffect(MobEffects.ABSORPTION);
         if (!issued) {
            // Do not replace another source's equal or stronger absorption.
            if (current != null && current.getAmplifier() >= AMPLIFIER) return;
            issued = true;
            if (player.addEffect(newEffect())) effect = player.getEffect(MobEffects.ABSORPTION);
         } else if (owns(current) && current.getDuration() <= 10 && player.getAbsorptionAmount() > 0) {
            // Vanilla onEffectStarted grants 12 points on every addEffect. Renew the timer
            // without refilling damage, and never recreate a depleted shield each tick.
            float remaining = player.getAbsorptionAmount();
            if (player.addEffect(newEffect())) player.setAbsorptionAmount(remaining);
         }
      }

      private static MobEffectInstance newEffect() {
         return new MobEffectInstance(MobEffects.ABSORPTION, DURATION, AMPLIFIER, true, false, true);
      }
   }
}
