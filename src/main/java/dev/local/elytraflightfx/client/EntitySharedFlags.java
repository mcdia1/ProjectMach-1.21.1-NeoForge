package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.mixin.EntitySharedFlagInvoker;
import net.minecraft.world.entity.Entity;

public final class EntitySharedFlags {
   public static void setFallFlying(Entity entity, boolean flying) {
      try {
         EntitySharedFlagInvoker invoker = (EntitySharedFlagInvoker)entity;
         invoker.projectmach$setSharedFlag(7, flying);
      } catch (Throwable var3) {
      }
   }

   private EntitySharedFlags() {
   }
}
