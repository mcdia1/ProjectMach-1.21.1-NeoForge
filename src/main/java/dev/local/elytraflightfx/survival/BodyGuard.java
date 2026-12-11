package dev.local.elytraflightfx.survival;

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
   private static final int SWEEP_INTERVAL_TICKS = 20;
   private static final Map<UUID, Long> PROTECTED_UNTIL = new HashMap<>();
   private static final Map<UUID, Boolean> PREVIOUS_NO_GRAVITY = new HashMap<>();
   private static long serverTicks;

   private BodyGuard() {
   }

   public static void protect(ServerPlayer player, boolean on) {
      if (player != null) {
         UUID id = player.getUUID();
         if (on) {
            boolean fresh = PROTECTED_UNTIL.put(id, serverTicks + 200L) == null;
            if (fresh) {
               PREVIOUS_NO_GRAVITY.put(id, player.isNoGravity());
               player.setInvulnerable(true);
               keepParked(player);
               LOG.info("[projectmach] body guard on for {} (the server copy is frozen during the chunk skip)", player.getName().getString());
            } else {
               keepParked(player);
            }
         } else if (PROTECTED_UNTIL.remove(id) != null) {
            releaseParking(player);
            if (player.isInvulnerable()) {
               player.setInvulnerable(false);
            }

            LOG.info("[projectmach] body guard off for {}", player.getName().getString());
         }
      }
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
      Boolean previous = PREVIOUS_NO_GRAVITY.remove(player.getUUID());
      if (previous != null && player.isNoGravity() != previous) {
         player.setNoGravity(previous);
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
      {
         serverTicks++;
         if (!PROTECTED_UNTIL.isEmpty()) {
            MinecraftServer server = event.getServer();
            if (server != null) {
               Iterator<Entry<UUID, Long>> park = PROTECTED_UNTIL.entrySet().iterator();

               while (park.hasNext()) {
                  ServerPlayer player = server.getPlayerList().getPlayer(park.next().getKey());
                  if (player != null) {
                     keepParked(player);
                  }
               }

               if (serverTicks % 20L == 0L) {
                  park = PROTECTED_UNTIL.entrySet().iterator();

                  while (park.hasNext()) {
                     Entry<UUID, Long> entry = park.next();
                     if (entry.getValue() <= serverTicks) {
                        park.remove();
                        ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                        if (player != null) {
                           releaseParking(player);
                           if (player.isInvulnerable()) {
                              player.setInvulnerable(false);
                           }

                           LOG.info("[projectmach] body guard expired for {} (no refresh from the client)", player.getName().getString());
                        }
                     }
                  }
               }
            }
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
      if (PROTECTED_UNTIL.remove(player.getUUID()) != null) {
         releaseParking(player);
         if (player.isInvulnerable()) {
            player.setInvulnerable(false);
         }
      }
   }
}
