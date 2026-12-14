package dev.local.elytraflightfx.mixin.ysm;

import dev.local.elytraflightfx.client.MachProbe;
import dev.local.elytraflightfx.client.YsmFlightPose;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"com.elfmcys.yesstevemodel.Oo000O00O0OOoO00OOOO000O"},
   remap = false
)
public class YsmVariableEvalMixin {
   private static long projectmach$lastProbeNanos;

   @Inject(
      method = {"OOO0OoO0oooo0oo0OOOoo00O(Lcom/elfmcys/yesstevemodel/O000o00000000OOoO0OooOO0;)Ljava/lang/Object;"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false
   )
   private static void projectmach$zeroHeadYaw(@Coerce Object context, CallbackInfoReturnable<Object> cir) {
      if (YsmFlightPose.neutralize(context)) {
         projectmach$probe("head_yaw");
         cir.setReturnValue(0.0F);
      }
   }

   @Inject(
      method = {"o0OOOOO0ooO0oooO0O00O0o0(Lcom/elfmcys/yesstevemodel/O000o00000000OOoO0OooOO0;)Ljava/lang/Object;"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false
   )
   private static void projectmach$zeroHeadPitch(@Coerce Object context, CallbackInfoReturnable<Object> cir) {
      if (YsmFlightPose.neutralize(context)) {
         projectmach$probe("head_pitch");
         cir.setReturnValue(0.0F);
      }
   }

   @Inject(
      method = {"oO0O000o0oooOOO0O0oooOO0(Lcom/elfmcys/yesstevemodel/O000o00000000OOoO0OooOO0;)Ljava/lang/Object;"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false
   )
   private static void projectmach$zeroElytraRotZ(@Coerce Object context, CallbackInfoReturnable<Object> cir) {
      if (YsmFlightPose.neutralize(context)) {
         projectmach$probe("elytra_rot_z");
         cir.setReturnValue(0.0D);
      }
   }

   private static void projectmach$probe(String name) {
      long now = System.nanoTime();
      if (now - projectmach$lastProbeNanos >= 1000000000L) {
         projectmach$lastProbeNanos = now;
         MachProbe.event("ysm_glide_var", "pinned " + name + " eval to 0");
      }
   }
}
