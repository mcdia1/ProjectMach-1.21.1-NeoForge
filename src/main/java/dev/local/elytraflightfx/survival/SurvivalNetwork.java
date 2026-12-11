package dev.local.elytraflightfx.survival;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public final class SurvivalNetwork {
   private static final String VERSION = "6";

   public static void register(RegisterPayloadHandlersEvent event) {
      PayloadRegistrar registrar = event.registrar(VERSION);
      registrar.playToClient(StateMessage.TYPE, StreamCodec.ofMember(StateMessage::encode, StateMessage::decode), StateMessage::handle);
      registrar.playToServer(FlightReport.TYPE, StreamCodec.ofMember(FlightReport::encode, FlightReport::decode), FlightReport::handle);
      registrar.playToServer(Action.TYPE, StreamCodec.ofMember(Action::encode, Action::decode), Action::handle);
      registrar.playToClient(Feedback.TYPE, StreamCodec.ofMember(Feedback::encode, Feedback::decode), Feedback::handle);
   }

   public static void sendAction(int action) {
      PacketDistributor.sendToServer(new SurvivalNetwork.Action(action));
   }

   public static void sendFeedback(ServerPlayer player, SurvivalFeedback feedback) {
      try {
         PacketDistributor.sendToPlayer(player, new SurvivalNetwork.Feedback(feedback));
      } catch (Throwable var3) {
      }
   }

   public static void sendReport(
      int stage, boolean flying, boolean hover, double speed, double altitude, boolean thrust, boolean jumpIgnition, boolean boostIgnition
   ) {
      PacketDistributor.sendToServer(new SurvivalNetwork.FlightReport(stage, flying, hover, speed, altitude, thrust, jumpIgnition, boostIgnition));
   }

   public static void send(ServerPlayer player) {
      try {
         PacketDistributor.sendToPlayer(player, SurvivalNetwork.StateMessage.of(player));
      } catch (Throwable var2) {
      }
   }

   private SurvivalNetwork() {
   }

   public static final class Action implements CustomPacketPayload {
      public static final Type<Action> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "survival/action"));

      @Override
      public Type<Action> type() {
         return TYPE;
      }

      private final int action;

      private Action(int action) {
         this.action = action;
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeVarInt(this.action);
      }

      public static SurvivalNetwork.Action decode(FriendlyByteBuf buf) {
         return new SurvivalNetwork.Action(buf.readVarInt());
      }

      public static void handle(SurvivalNetwork.Action message, IPayloadContext context) {
         context.enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer) context.player();
            if (player != null) {
               SurvivalFeedback feedback;
               if (!SurvivalConfig.survivalEnabled()) {
                  feedback = SurvivalFeedback.fail(0);
               } else {
                  feedback = switch (message.action) {
                     case 0 -> SurvivalEngine.upgradeMk(player).feedback();
                     case 1, 2, 3 -> SurvivalEngine.upgradeTrack(player, message.action - 1).feedback();
                     case 4 -> SurvivalEngine.chargeFromInventory(player);
                     default -> SurvivalFeedback.fail(14);
                  };
               }

               SurvivalNetwork.sendFeedback(player, feedback);
               SurvivalNetwork.send(player);
            }
         });

      }
   }

   public static final class Feedback implements CustomPacketPayload {
      public static final Type<Feedback> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "survival/feedback"));

      @Override
      public Type<Feedback> type() {
         return TYPE;
      }

      private final SurvivalFeedback feedback;

      private Feedback(SurvivalFeedback feedback) {
         this.feedback = feedback;
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeVarInt(this.feedback.code());
         buf.writeDouble(this.feedback.a());
         buf.writeDouble(this.feedback.b());
         buf.writeVarInt(this.feedback.index());
         buf.writeUtf(this.feedback.itemId(), 128);
         buf.writeBoolean(this.feedback.success());
      }

      public static SurvivalNetwork.Feedback decode(FriendlyByteBuf buf) {
         return new SurvivalNetwork.Feedback(
            new SurvivalFeedback(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readUtf(128), buf.readBoolean())
         );
      }

      public static void handle(SurvivalNetwork.Feedback message, IPayloadContext context) {
         context.enqueueWork(() -> ClientFeedback.set(message.feedback));

      }
   }

   public static final class FlightReport implements CustomPacketPayload {
      public static final Type<FlightReport> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "survival/flightreport"));

      @Override
      public Type<FlightReport> type() {
         return TYPE;
      }

      private final int stage;
      private final boolean flying;
      private final boolean hover;
      private final double speed;
      private final double altitude;
      private final boolean thrust;
      private final boolean jumpIgnition;
      private final boolean boostIgnition;

      private FlightReport(int stage, boolean flying, boolean hover, double speed, double altitude, boolean thrust, boolean jumpIgnition, boolean boostIgnition) {
         this.stage = stage;
         this.flying = flying;
         this.hover = hover;
         this.speed = speed;
         this.altitude = altitude;
         this.thrust = thrust;
         this.jumpIgnition = jumpIgnition;
         this.boostIgnition = boostIgnition;
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeVarInt(this.stage);
         buf.writeBoolean(this.flying);
         buf.writeBoolean(this.hover);
         buf.writeDouble(this.speed);
         buf.writeDouble(this.altitude);
         buf.writeBoolean(this.thrust);
         buf.writeBoolean(this.jumpIgnition);
         buf.writeBoolean(this.boostIgnition);
      }

      public static SurvivalNetwork.FlightReport decode(FriendlyByteBuf buf) {
         return new SurvivalNetwork.FlightReport(
            buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean()
         );
      }

      public static void handle(SurvivalNetwork.FlightReport message, IPayloadContext context) {
         context
            .enqueueWork(
               () -> {
                  ServerPlayer player = (ServerPlayer) context.player();
                  if (player != null) {
                     SurvivalReports.update(
                        player,
                        message.stage,
                        message.flying,
                        message.hover,
                        message.speed,
                        message.altitude,
                        message.thrust,
                        message.jumpIgnition,
                        message.boostIgnition
                     );
                  }
               }
            );

      }
   }

   public static final class StateMessage implements CustomPacketPayload {
      public static final Type<StateMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("projectmach", "survival/statemessage"));

      @Override
      public Type<StateMessage> type() {
         return TYPE;
      }

      private final boolean active;
      private final boolean creative;
      private final int mk;
      private final int heatLevel;
      private final int coolLevel;
      private final int fuelLevel;
      private final double mileageKm;
      private final boolean hasCore;
      private final double fuel;
      private final double heat;
      private final double tank;
      private final double cap;
      private final boolean offline;
      private final long flightTicks;
      private final double distanceKm;
      private final double maxSpeedKmh;
      private final double maxAltitude;
      private final double fuelCharged;
      private final long firstFlightDay;
      private final long maxSessionTicks;
      private final double fuelBurned;
      private final long[] stageTicks;
      private final long[] counters;

      private StateMessage(
         boolean active,
         boolean creative,
         int mk,
         int heatLevel,
         int coolLevel,
         int fuelLevel,
         double mileageKm,
         boolean hasCore,
         double fuel,
         double heat,
         double tank,
         double cap,
         boolean offline,
         long flightTicks,
         double distanceKm,
         double maxSpeedKmh,
         double maxAltitude,
         double fuelCharged,
         long firstFlightDay,
         long maxSessionTicks,
         double fuelBurned,
         long[] stageTicks,
         long[] counters
      ) {
         this.active = active;
         this.creative = creative;
         this.mk = mk;
         this.heatLevel = heatLevel;
         this.coolLevel = coolLevel;
         this.fuelLevel = fuelLevel;
         this.mileageKm = mileageKm;
         this.hasCore = hasCore;
         this.fuel = fuel;
         this.heat = heat;
         this.tank = tank;
         this.cap = cap;
         this.offline = offline;
         this.flightTicks = flightTicks;
         this.distanceKm = distanceKm;
         this.maxSpeedKmh = maxSpeedKmh;
         this.maxAltitude = maxAltitude;
         this.fuelCharged = fuelCharged;
         this.firstFlightDay = firstFlightDay;
         this.maxSessionTicks = maxSessionTicks;
         this.fuelBurned = fuelBurned;
         this.stageTicks = stageTicks;
         this.counters = counters;
      }

      public static SurvivalNetwork.StateMessage of(ServerPlayer player) {
         ItemStack core = MachCoreData.wornCore(player);
         int fuelLevel = MachPlayerData.track(player, 2);
         int heatLevel = MachPlayerData.track(player, 0);
         int coolLevel = MachPlayerData.track(player, 1);
         boolean worn = !core.isEmpty();
         if (worn) {
            MachCoreData.initialise(core, player);
         }

         boolean free = player.isCreative() || player.isSpectator();
         long[] stageTicks = new long[6];

         for (int i = 0; i < stageTicks.length; i++) {
            stageTicks[i] = MachPlayerData.stageTicks(player, i);
         }

         long[] counters = new long[]{
            MachPlayerData.counter(player, MachPlayerData.Counter.OVERDRIVE),
            MachPlayerData.counter(player, MachPlayerData.Counter.BORDER_JUMP),
            MachPlayerData.counter(player, MachPlayerData.Counter.OVERHEAT),
            MachPlayerData.counter(player, MachPlayerData.Counter.CRASH),
            MachPlayerData.counter(player, MachPlayerData.Counter.UPGRADE),
            MachPlayerData.counter(player, MachPlayerData.Counter.CORE_LOST),
            MachPlayerData.counter(player, MachPlayerData.Counter.CHARGE),
            MachPlayerData.counter(player, MachPlayerData.Counter.FLIGHT)
         };
         return new SurvivalNetwork.StateMessage(
            SurvivalConfig.survivalEnabled() && !player.isCreative() && !player.isSpectator(),
            player.isCreative(),
            MachPlayerData.mk(player),
            heatLevel,
            coolLevel,
            fuelLevel,
            MachPlayerData.mileageKm(player),
            worn,
            free ? SurvivalRules.tankMax(fuelLevel) : (worn ? MachCoreData.fuel(core) : 0.0),
            free ? 0.0 : (worn ? MachCoreData.heat(core) : 0.0),
            SurvivalRules.tankMax(fuelLevel),
            SurvivalRules.heatCap(heatLevel),
            !free && worn && MachCoreData.offline(core),
            MachPlayerData.flightTicks(player),
            MachPlayerData.distanceKm(player),
            MachPlayerData.maxSpeedKmh(player),
            MachPlayerData.maxAltitude(player),
            MachPlayerData.fuelCharged(player),
            MachPlayerData.firstFlightDay(player),
            MachPlayerData.maxSessionTicks(player),
            MachPlayerData.fuelBurned(player),
            stageTicks,
            counters
         );
      }

      public void encode(FriendlyByteBuf buf) {
         buf.writeBoolean(this.active);
         buf.writeBoolean(this.creative);
         buf.writeVarInt(this.mk);
         buf.writeVarInt(this.heatLevel);
         buf.writeVarInt(this.coolLevel);
         buf.writeVarInt(this.fuelLevel);
         buf.writeDouble(this.mileageKm);
         buf.writeBoolean(this.hasCore);
         buf.writeDouble(this.fuel);
         buf.writeDouble(this.heat);
         buf.writeDouble(this.tank);
         buf.writeDouble(this.cap);
         buf.writeBoolean(this.offline);
         buf.writeLong(this.flightTicks);
         buf.writeDouble(this.distanceKm);
         buf.writeDouble(this.maxSpeedKmh);
         buf.writeDouble(this.maxAltitude);
         buf.writeDouble(this.fuelCharged);
         buf.writeLong(this.firstFlightDay);
         buf.writeLong(this.maxSessionTicks);
         buf.writeDouble(this.fuelBurned);

         for (long ticks : this.stageTicks) {
            buf.writeLong(ticks);
         }

         for (long counter : this.counters) {
            buf.writeLong(counter);
         }
      }

      public static SurvivalNetwork.StateMessage decode(FriendlyByteBuf buf) {
         return new SurvivalNetwork.StateMessage(
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readDouble(),
            buf.readBoolean(),
            buf.readDouble(),
            buf.readDouble(),
            buf.readDouble(),
            buf.readDouble(),
            buf.readBoolean(),
            buf.readLong(),
            buf.readDouble(),
            buf.readDouble(),
            buf.readDouble(),
            buf.readDouble(),
            buf.readLong(),
            buf.readLong(),
            buf.readDouble(),
            readLongs(buf, 6),
            readLongs(buf, 8)
         );
      }

      private static long[] readLongs(FriendlyByteBuf buf, int count) {
         long[] values = new long[count];

         for (int i = 0; i < count; i++) {
            values[i] = buf.readLong();
         }

         return values;
      }

      public static void handle(SurvivalNetwork.StateMessage message, IPayloadContext context) {
         context
            .enqueueWork(
               () -> SurvivalClientState.update(
                  message.active,
                  message.creative,
                  message.mk,
                  message.heatLevel,
                  message.coolLevel,
                  message.fuelLevel,
                  message.mileageKm,
                  message.hasCore,
                  message.fuel,
                  message.heat,
                  message.tank,
                  message.cap,
                  message.offline,
                  message.flightTicks,
                  message.distanceKm,
                  message.maxSpeedKmh,
                  message.maxAltitude,
                  message.fuelCharged,
                  message.firstFlightDay,
                  message.maxSessionTicks,
                  message.fuelBurned,
                  message.stageTicks,
                  message.counters
               )
            );

      }
   }
}
