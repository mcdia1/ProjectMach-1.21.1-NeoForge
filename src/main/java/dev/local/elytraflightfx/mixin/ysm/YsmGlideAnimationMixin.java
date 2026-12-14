package dev.local.elytraflightfx.mixin.ysm;

import dev.local.elytraflightfx.client.YsmFlightPose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.elfmcys.yesstevemodel.oo000ooO0O00oo0OO0ooO000", remap = false)
public abstract class YsmGlideAnimationMixin {
   // The flight flag can arrive before Pose.FALL_FLYING, especially on a remote proxy.
   // Decide all three competing animation conditions from the same pilot state.
   @Inject(
      method = "ooOooOO0oO00o00o0o0oOOoO(Lnet/minecraft/world/entity/player/Player;Lcom/elfmcys/yesstevemodel/Oo0Oo0O0OoOoO0oooO00O0o0;)Z",
      at = @At("HEAD"), cancellable = true, remap = false, require = 0
   )
   private static void projectmach$glide(Player player, @Coerce Object model, CallbackInfoReturnable<Boolean> cir) {
      YsmFlightPose pose = YsmFlightPose.select(player);
      if (pose != YsmFlightPose.UNMANAGED) cir.setReturnValue(pose == YsmFlightPose.GLIDE);
   }

   @Inject(
      method = "O0o0OoOOooOo0O0OOoo0Oo00(Lnet/minecraft/world/entity/player/Player;Lcom/elfmcys/yesstevemodel/Oo0Oo0O0OoOoO0oooO00O0o0;)Z",
      at = @At("HEAD"), cancellable = true, remap = false, require = 0
   )
   private static void projectmach$jump(Player player, @Coerce Object model, CallbackInfoReturnable<Boolean> cir) {
      if (YsmFlightPose.select(player) != YsmFlightPose.UNMANAGED) cir.setReturnValue(false);
   }

   @Inject(
      method = "OOo0O00Ooo00O0Ooo0OoOo0o(Lnet/minecraft/world/entity/player/Player;Lcom/elfmcys/yesstevemodel/Oo0Oo0O0OoOoO0oooO00O0o0;)Z",
      at = @At("HEAD"), cancellable = true, remap = false, require = 0
   )
   private static void projectmach$hover(Player player, @Coerce Object model, CallbackInfoReturnable<Boolean> cir) {
      YsmFlightPose pose = YsmFlightPose.select(player);
      if (pose != YsmFlightPose.UNMANAGED) cir.setReturnValue(pose == YsmFlightPose.HOVER);
   }
}
