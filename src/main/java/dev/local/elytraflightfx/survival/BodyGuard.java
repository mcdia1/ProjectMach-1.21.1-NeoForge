package dev.local.elytraflightfx.survival;

import dev.local.elytraflightfx.item.MachDriveItem;
import net.minecraft.nbt.CompoundTag;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@EventBusSubscriber(
   modid = "projectmach"
)
public final class BodyGuard {
   private static final Logger LOG = LoggerFactory.getLogger("ProjectMach");
   private static final int LEASE_TICKS = 200;
   private static final String PARKING = "projectmach:temporary_parking";
   private static final Map<UUID, Long> PROTECTED_UNTIL = new HashMap<>();
   private static long serverTicks;

   private BodyGuard() {
   }

   public static void protect(ServerPlayer player, boolean on) {
      if (player != null) {
         UUID id = player.getUUID();
         if (on && canPark(player)) {
            boolean fresh = PROTECTED_UNTIL.put(id, serverTicks + LEASE_TICKS) == null;
            if (fresh) {
               // The player can be saved while in transit, before the logout event.
               CompoundTag previous = new CompoundTag();
               previous.putBoolean("NoGravity", player.isNoGravity());
               previous.putBoolean("Invulnerable", player.isInvulnerable());
               previous.putBoolean("Gliding", player.isFallFlying());
               player.getPersistentData().put(PARKING, previous);
               player.setInvulnerable(true);
               keepParked(player);
               LOG.info("[projectmach] body guard on for {} (the server copy is frozen during the chunk skip)", player.getName().getString());
            } else {
               keepParked(player);
            }
         } else if (PROTECTED_UNTIL.remove(id) != null) {
            releaseParking(player);
            LOG.info("[projectmach] body guard off for {}", player.getName().getString());
         }
      }
   }

   private static boolean canPark(ServerPlayer player) {
      return player.isAlive() && !player.isSpectator() && MachDriveItem.isWorn(player);
   }

   private static void keepParked(ServerPlayer player) {
      if (!player.isNoGravity()) {
         player.setNoGravity(true);
      }

      if (!player.isFallFlying()) {
         player.startFallFlying();
      }

      if (player.onGround()) {
         player.setPos(player.getX(), player.getY() + 1.5, player.getZ());
         player.setOnGround(false);
      }

      player.fallDistance = 0.0F;
      if (player.getDeltaMovement().lengthSqr() > 1.0E-6) {
         player.setDeltaMovement(Vec3.ZERO);
      }
   }

   private static void releaseParking(ServerPlayer player) {
      CompoundTag data = player.getPersistentData();
      if (data.contains(PARKING, 10)) {
         CompoundTag previous = data.getCompound(PARKING);
         data.remove(PARKING);
         player.setNoGravity(previous.getBoolean("NoGravity"));
         player.setInvulnerable(previous.getBoolean("Invulnerable"));
         if (player.isFallFlying() && (!previous.getBoolean("Gliding") || !canPark(player))) {
            player.stopFallFlying();
         }
      }
   }

   public static boolean isProtected(ServerPlayer player) {
      if (player == null) {
         return false;
      } else {
         Long until = PROTECTED_UNTIL.get(player.getUUID());
         return until != null && until > serverTicks;
      }
   }

   @SubscribeEvent
   public static void onServerTick(ServerTickEvent.Post event) {
      serverTicks++;
      MinecraftServer server = event.getServer();
      Iterator<Entry<UUID, Long>> park = PROTECTED_UNTIL.entrySet().iterator();
      while (park.hasNext()) {
         Entry<UUID, Long> entry = park.next();
         ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
         if (player == null || !canPark(player) || entry.getValue() <= serverTicks) {
            park.remove();
            if (player != null) {
               releaseParking(player);
            }
         } else {
            keepParked(player);
         }
      }
   }

   @SubscribeEvent
   public static void onLivingAttack(LivingIncomingDamageEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         if (!event.getSource().is(DamageTypes.GENERIC_KILL)) {
            if (isProtected(player)) {
               event.setCanceled(true);
            }
         }
      }
   }

   @SubscribeEvent
   public static void onLogin(PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         clear(player);
      }
   }

   @SubscribeEvent
   public static void onLogout(PlayerLoggedOutEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         clear(player);
      }
   }

   @SubscribeEvent
   public static void onRespawn(PlayerRespawnEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         clear(player);
      }
   }

   private static void clear(ServerPlayer player) {
      PROTECTED_UNTIL.remove(player.getUUID());
      releaseParking(player);
   }
}
