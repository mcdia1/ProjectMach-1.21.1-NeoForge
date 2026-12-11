package dev.local.elytraflightfx.mixin.ysm;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import dev.local.elytraflightfx.client.ModelAnchor;
import dev.local.elytraflightfx.client.ModelMotion;
import dev.local.elytraflightfx.client.SelfModelFallback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"com.elfmcys.yesstevemodel.OoooOoo0o0000O0o00o0O0Oo"},
   remap = false
)
public class YsmModelMatrixMixin {
   @Inject(
      method = {"oOo0OO0O0o000OO0O000oo0o(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/elfmcys/yesstevemodel/O0OOo0OoOoo0o0o0oO000o00;[F[FIIIIFFFF)V"},
      at = {@At("HEAD")},
      remap = false,
      require = 0
   )
   private static void projectmach$captureModelMatrix(
      VertexConsumer consumer,
      Pose pose,
      @Coerce Object skeleton,
      float[] boneTransforms,
      float[] boneQuaternions,
      int light,
      int overlay,
      int packedLight,
      int packedOverlay,
      float partialTick,
      float scale,
      float extraA,
      float extraB,
      CallbackInfo ci
   ) {
      if (SelfModelFallback.isRenderingLocalModel()) {
         ModelAnchor.capture(new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.pose()));
         ModelMotion.sample(boneTransforms, boneQuaternions);
      }
   }
}
