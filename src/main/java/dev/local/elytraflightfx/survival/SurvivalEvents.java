package dev.local.elytraflightfx.survival;

import dev.local.elytraflightfx.compat.CurioDriveBenefits;
import dev.local.elytraflightfx.item.MachDriveItem;
import dev.local.elytraflightfx.network.ProgressNetwork;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@EventBusSubscriber(
   modid = "projectmach"
)
public final class SurvivalEvents {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final Map<UUID, ItemStack> KEPT_CORES = new HashMap<>();
   private static final Map<UUID, CompoundTag> DEATH_LOGS = new HashMap<>();

   private SurvivalEvents() {
   }

   @SubscribeEvent
   public static void onServerTick(ServerTickEvent.Post event) {
      {
         MinecraftServer server = event.getServer();
         if (server != null) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
               CurioDriveBenefits.tick(player);
               ItemStack worn = MachCoreData.wornCore(player);
               if (!worn.isEmpty() && player.tickCount % 20 == 0) {
                  ProgressNetwork.checkDrive(player);
               }
               boolean offlineBefore = !worn.isEmpty() && MachCoreData.offline(worn);
               double burstBefore = worn.isEmpty() ? 0.0 : MachCoreData.burstFuel(worn) + MachCoreData.burstHeat(worn);
               if (!worn.isEmpty() && !offlineBefore) {
                  player.resetFallDistance();
               }

               SurvivalEngine.tick(player);
               ItemStack after = MachCoreData.wornCore(player);
               boolean offlineAfter = !after.isEmpty() && MachCoreData.offline(after);
               double burstAfter = after.isEmpty() ? 0.0 : MachCoreData.burstFuel(after) + MachCoreData.burstHeat(after);
               boolean burstCharging = burstAfter > 0.0 || burstBefore > 0.0;
               if (offlineBefore != offlineAfter || burstCharging || player.tickCount % 10 == 0) {
                  SurvivalNetwork.send(player);
               }
            }
         }
      }
   }

   @SubscribeEvent
   public static void onLogin(PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         SurvivalNetwork.send(player);
         ProgressNetwork.onLogin(player);
      }
   }

   @SubscribeEvent
   public static void onLogout(PlayerLoggedOutEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         SurvivalReports.clear(player);
      }
   }

   @SubscribeEvent
   public static void onClone(Clone event) {
      MachPlayerData.copy(event.getOriginal(), event.getEntity());
      if (event.getEntity() instanceof ServerPlayer respawned) {
         CompoundTag saved = DEATH_LOGS.remove(respawned.getUUID());
         if (saved != null && !MachPlayerData.hasLog(respawned)) {
            MachPlayerData.restore(respawned, saved);
            LOG.info("[projectmach] restored the flight log snapshot after death (deaths keep the log)");
         }
      }

      if (event.getEntity() instanceof ServerPlayer copied) {
         LOG.info("[projectmach] pilot data carried over the player clone (death={}, mk={})", event.isWasDeath(), MachPlayerData.mk(copied));
      }

      if (event.isWasDeath()) {
         if (event.getEntity() instanceof ServerPlayer player) {
            ItemStack kept = KEPT_CORES.remove(player.getUUID());
            if (kept != null && !kept.isEmpty()) {
               player.setItemSlot(EquipmentSlot.CHEST, kept);
            }
         }
      }
   }

   @SubscribeEvent
   public static void onLivingHurt(LivingIncomingDamageEvent event) {
      if (event.getEntity() instanceof ServerPlayer player && !player.isCreative() && !player.isSpectator()) {
         ItemStack core = MachCoreData.wornCore(player);
         if (!core.isEmpty() && !MachCoreData.offline(core)) {
            if (event.getSource().is(DamageTypeTags.IS_FALL) || event.getSource().is(DamageTypes.FLY_INTO_WALL)) {
               event.setCanceled(true);
            }
         }
      }
   }

   @SubscribeEvent
   public static void onLivingFall(LivingFallEvent event) {
      if (event.getEntity() instanceof ServerPlayer player && !player.isCreative() && !player.isSpectator()) {
         ItemStack core = MachCoreData.wornCore(player);
         if (!core.isEmpty() && !MachCoreData.offline(core)) {
            event.setCanceled(true);
         }
      }
   }

   @SubscribeEvent
   public static void onLivingDeath(LivingDeathEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         DEATH_LOGS.put(player.getUUID(), MachPlayerData.snapshot(player));
         if (SurvivalConfig.survivalEnabled() && !player.isCreative()) {
            ItemStack core = MachCoreData.wornCore(player);
            if (!core.isEmpty()) {
               if (MachCoreData.offline(core)) {
                  MachPlayerData.count(player, MachPlayerData.Counter.CRASH);
               }

               boolean keepInventory = player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
               if (!keepInventory) {
                  boolean chestCore = player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof MachDriveItem;
                  if (!SurvivalConfig.dropCoreOnDeath() && chestCore) {
                     KEPT_CORES.put(player.getUUID(), core.copy());
                     player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                  } else {
                     MachCoreData.clearConsumables(core);
                     MachCoreData.setOffline(core, false);
                     MachPlayerData.count(player, MachPlayerData.Counter.CORE_LOST);
                  }
               }
            }
         }
      }
   }
}
