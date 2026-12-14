package dev.local.elytraflightfx.network;

import dev.local.elytraflightfx.client.OnboardingHandler;
import dev.local.elytraflightfx.item.MachDriveItem;
import dev.local.elytraflightfx.survival.MachPlayerData;
import dev.local.elytraflightfx.survival.SurvivalConfig;
import dev.local.elytraflightfx.survival.SurvivalRules;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class ProgressNetwork {
   private static final String CONFIRMED = "projectmach:onboarding_confirmed";

   private ProgressNetwork() {}

   public static void register(RegisterPayloadHandlersEvent event) {
      var registrar = event.registrar("1");
      registrar.playBidirectional(Onboarding.TYPE, StreamCodec.unit(new Onboarding()), Onboarding::handle);
      registrar.playToServer(Flight.TYPE, StreamCodec.ofMember(Flight::encode, Flight::decode), Flight::handle);
   }

   // PlayerPersisted belongs to this save and is copied by NeoForge on respawn.
   public static void onLogin(ServerPlayer player) {
      if (!player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(CONFIRMED)) {
         PacketDistributor.sendToPlayer(player, new Onboarding());
      }
      checkDrive(player);
   }

   public static void confirmOnboarding() {
      PacketDistributor.sendToServer(new Onboarding());
   }

   private record Onboarding() implements CustomPacketPayload {
      static final Type<Onboarding> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "onboarding"));
      public Type<Onboarding> type() { return TYPE; }

      void handle(IPayloadContext context) {
         context.enqueueWork(() -> {
            if (context.flow() == PacketFlow.CLIENTBOUND) {
               OnboardingHandler.request();
            } else if (context.player() instanceof ServerPlayer player) {
               CompoundTag data = player.getPersistentData();
               CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
               persisted.putBoolean(CONFIRMED, true);
               data.put(Player.PERSISTED_NBT_TAG, persisted);
            }
         });
      }
   }

   // The inventory_changed criterion cannot see a drive already equipped through Curios.
   public static void checkDrive(ServerPlayer player) {
      if (player.isSpectator() || !player.isAlive()) return;
      if (MachDriveItem.isWorn(player)) {
         award(player, "sky_no_limit", "got_drive");
         return;
      }
      for (int i = 0; i < player.getInventory().getContainerSize(); ++i) {
         if (player.getInventory().getItem(i).getItem() instanceof MachDriveItem) {
            award(player, "sky_no_limit", "got_drive");
            return;
         }
      }
   }

   public static void reportFlight(double speed, int stage, boolean burning, boolean jump) {
      PacketDistributor.sendToServer(new Flight(speed, stage, burning, jump));
   }

   // Flight physics runs on the pilot, including when chunk skip parks the server body.
   // Only the server selects criteria and the recipient, from the authenticated connection.
   private record Flight(double speed, int stage, boolean burning, boolean jump) implements CustomPacketPayload {
      static final Type<Flight> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "flight_progress"));
      public Type<Flight> type() { return TYPE; }

      void encode(FriendlyByteBuf buf) {
         buf.writeDouble(speed);
         buf.writeByte(stage);
         buf.writeBoolean(burning);
         buf.writeBoolean(jump);
      }

      static Flight decode(FriendlyByteBuf buf) {
         return new Flight(buf.readDouble(), buf.readByte(), buf.readBoolean(), buf.readBoolean());
      }

      void handle(IPayloadContext context) {
         context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
               || !player.isFallFlying() || player.onGround() || !Double.isFinite(speed) || speed < 0.0
               || stage < 0 || stage > 3 || (burning && stage != 3) || (jump && !burning)) return;
            ItemStack drive = MachDriveItem.wornStack(player);
            if (drive.isEmpty() || MachDriveItem.dead(drive, player)) return;
            int license = !player.isCreative() && SurvivalConfig.survivalEnabled() ? MachPlayerData.mk(player) : 6;
            if (burning && license < 5 || jump && license < 6) return;
            award(player, "sky_no_limit", "got_drive");
            if (speed > SurvivalRules.MACH1_SPEED) award(player, "break_sound_barrier", "code");
            if (burning) award(player, "become_a_meteor", "code");
            if (jump) award(player, "transcend_time", "code");
         });
      }
   }

   private static void award(ServerPlayer player, String path, String criterion) {
      AdvancementHolder entry = player.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath("projectmach", path));
      if (entry != null && entry.value().criteria().containsKey(criterion)
         && !player.getAdvancements().getOrStartProgress(entry).isDone()) {
         player.getAdvancements().award(entry, criterion);
      }
   }
}
