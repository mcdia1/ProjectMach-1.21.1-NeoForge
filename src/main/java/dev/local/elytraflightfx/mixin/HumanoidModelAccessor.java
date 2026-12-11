package dev.local.elytraflightfx.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({HumanoidModel.class})
public interface HumanoidModelAccessor {
   @Accessor(
      value = "rightArm",
      remap = false
   )
   ModelPart projectmach$rightArm();

   @Accessor(
      value = "leftArm",
      remap = false
   )
   ModelPart projectmach$leftArm();

   @Accessor(
      value = "rightLeg",
      remap = false
   )
   ModelPart projectmach$rightLeg();

   @Accessor(
      value = "leftLeg",
      remap = false
   )
   ModelPart projectmach$leftLeg();
}
