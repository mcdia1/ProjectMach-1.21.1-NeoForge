package dev.local.elytraflightfx.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({Entity.class})
public interface EntitySharedFlagInvoker {
   @Invoker("setSharedFlag")
   void projectmach$setSharedFlag(int var1, boolean var2);
}
