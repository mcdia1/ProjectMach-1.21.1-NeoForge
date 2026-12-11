package dev.local.elytraflightfx.mixin.ysm;

import dev.local.elytraflightfx.client.ContrailRenderer;
import dev.local.elytraflightfx.client.ElytraPhysics;
import dev.local.elytraflightfx.client.MachProbe;
import dev.local.elytraflightfx.client.RealisticFlight;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
   targets = {"com.elfmcys.yesstevemodel.oo000ooO0O00oo0OO0ooO000"},
   remap = false
)
public class YsmGlideAnimationMixin {
   private static long projectmach$lastProbeNanos;

   @Redirect(
      method = {"ooOooOO0oO00o00o0o0oOOoO(Lnet/minecraft/world/entity/player/Player;Lcom/elfmcys/yesstevemodel/Oo0Oo0O0OoOoO0oooO00O0o0;)Z"},
      remap = false,
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/player/Player;getPose()Lnet/minecraft/world/entity/Pose;",
         remap = false
      )
   )
   private static Pose projectmach$hideGlidePose(Player player) {
      if (RealisticFlight.isYsmAnimMuted()) {
         projectmach$probe(player, "elytra_fly");
         if (projectmach$unitFlying(player)) {
            return Pose.STANDING;
         }
      }

      return player.getPose();
   }

   @Redirect(
      method = {"O0o0OoOOooOo0O0OOoo0Oo00(Lnet/minecraft/world/entity/player/Player;Lcom/elfmcys/yesstevemodel/Oo0Oo0O0OoOoO0oooO00O0o0;)Z"},
      remap = false,
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/player/Player;onGround()Z",
         remap = false
      )
   )
   private static boolean projectmach$hideJumpAnimation(Player player) {
      if (RealisticFlight.isYsmAnimMuted()) {
         projectmach$probe(player, "jump");
         if (projectmach$unitFlying(player)) {
            return true;
         }
      }

      return player.onGround();
   }

   @Inject(
      method = {"OOo0O00Ooo00O0Ooo0OoOo0o(Lnet/minecraft/world/entity/player/Player;Lcom/elfmcys/yesstevemodel/Oo0Oo0O0OoOoO0oooO00O0o0;)Z"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false
   )
   private static void projectmach$hoverPlaysCreativeFly(Player player, @Coerce Object model, CallbackInfoReturnable<Boolean> cir) {
      if (player instanceof LocalPlayer local && ElytraPhysics.isHovering(local)) {
         projectmach$probe(player, "fly(hover)");
         cir.setReturnValue(Boolean.TRUE);
      } else if (!(player instanceof LocalPlayer) && ContrailRenderer.isRemoteHovering(player)) {
         projectmach$probe(player, "fly(hover remote)");
         cir.setReturnValue(Boolean.TRUE);
      }
   }

   private static boolean projectmach$unitFlying(Player player) {
      return player instanceof LocalPlayer local && ElytraPhysics.wearingUnit(local) && local.isFallFlying();
   }

   private static void projectmach$probe(Player player, String condition) {
      long now = System.nanoTime();
      if (now - projectmach$lastProbeNanos >= 1000000000L) {
         projectmach$lastProbeNanos = now;
         MachProbe.event(
            "ysm_anim",
            condition
               + " local="
               + (player instanceof LocalPlayer)
               + " unit="
               + (player instanceof LocalPlayer local && ElytraPhysics.wearingUnit(local))
               + " flying="
               + player.isFallFlying()
               + " pose="
               + player.getPose()
               + " onGround="
               + player.onGround()
         );
      }
   }
}
