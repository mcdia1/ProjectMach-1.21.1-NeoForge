package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Milestones {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final String SONIC_BARRIER = "break_sound_barrier";
   private static final String BECOME_A_METEOR = "become_a_meteor";
   private static final String TRANSCEND_TIME = "transcend_time";

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      if (FxConfig.SPEC.isLoaded()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null && !mc.player.isSpectator()) {
            int stage = DabrBoost.getStage();
            if (stage >= 2 && !(Boolean)FxConfig.MILESTONE_SONIC_BARRIER.get()) {
               grant(mc, "break_sound_barrier", FxConfig.MILESTONE_SONIC_BARRIER);
            }

            if (stage >= 3 && !(Boolean)FxConfig.MILESTONE_OVERDRIVE.get()) {
               grant(mc, "become_a_meteor", FxConfig.MILESTONE_OVERDRIVE);
            }

            if (BorderDash.leapStarts() > 0 && !(Boolean)FxConfig.MILESTONE_BORDER_LEAP.get()) {
               grant(mc, "transcend_time", FxConfig.MILESTONE_BORDER_LEAP);
            }
         }
      }
   }

   private static void grant(Minecraft mc, String id, BooleanValue flag) {
      MinecraftServer server = mc.getSingleplayerServer();
      if (server != null) {
         ServerPlayer serverPlayer = null;

         for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
            if (candidate.getUUID().equals(mc.player.getUUID())) {
               serverPlayer = candidate;
               break;
            }
         }

         if (serverPlayer != null) {
            AdvancementHolder advancement = server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath("projectmach", id));
            if (advancement != null) {
               flag.set(true);
               FxConfig.saveClient();
               boolean granted = serverPlayer.getAdvancements().award(advancement, "code");
               MachProbe.event("milestone", id + " granted=" + granted);
               LOG.info("[projectmach] milestone advancement {} {}", id, granted ? "granted" : "already had it");
            }
         }
      }
   }
}
