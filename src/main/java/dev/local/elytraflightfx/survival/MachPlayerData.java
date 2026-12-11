package dev.local.elytraflightfx.survival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;

public final class MachPlayerData {
   private static final String ROOT = "ProjectMachPilot";
   private static final String MK = "Mk";
   private static final String TRACKS = "Tracks";
   private static final String MILEAGE = "MileageKm";
   private static final String LAST_X = "LastX";
   private static final String LAST_Z = "LastZ";
   private static final String LAST_DIM = "LastDim";
   private static final String FLIGHT_TICKS = "FlightTicks";
   private static final String DISTANCE = "DistanceKm";
   private static final String MAX_SPEED = "MaxSpeedKmh";
   private static final String MAX_ALTITUDE = "MaxAltitude";
   private static final String OVERDRIVE_BURNS = "OverdriveBurns";
   private static final String BORDER_JUMPS = "BorderJumps";
   private static final String OVERHEATS = "Overheats";
   private static final String CRASHES = "Crashes";
   private static final String CHARGES = "Charges";
   private static final String UPGRADES = "Upgrades";
   private static final String CORES_LOST = "CoresLost";
   private static final String FUEL_CHARGED = "FuelCharged";
   private static final String FIRST_FLIGHT_DAY = "FirstFlightDay";
   private static final String STAGE_TICKS = "StageTicks";
   private static final String SESSION_TICKS = "SessionTicks";
   private static final String MAX_SESSION_TICKS = "MaxSessionTicks";
   private static final String FUEL_BURNED = "FuelBurned";
   private static final double PLAUSIBLE_TOP_KMH = 15120.0;

   private MachPlayerData() {
   }

   private static CompoundTag root(Player player) {
      CompoundTag persistent = player.getPersistentData();
      if (!persistent.contains("ProjectMachPilot") || !(persistent.get("ProjectMachPilot") instanceof CompoundTag)) {
         persistent.put("ProjectMachPilot", new CompoundTag());
      }

      return persistent.getCompound("ProjectMachPilot");
   }

   public static void readLegacyPilotData(CompoundTag persistent, CompoundTag saved) {
      // Forge 1.20.1 and NeoForge 1.21.1 use different entity persistence keys.
      if (!persistent.contains(ROOT) && saved.get("ForgeData") instanceof CompoundTag legacy
            && legacy.get(ROOT) instanceof CompoundTag pilot) {
         persistent.put(ROOT, pilot.copy());
      }
   }

   public static void copy(Player from, Player to) {
      CompoundTag source = from.getPersistentData();
      if (source.contains("ProjectMachPilot") && source.get("ProjectMachPilot") instanceof CompoundTag) {
         to.getPersistentData().put("ProjectMachPilot", source.getCompound("ProjectMachPilot").copy());
      }
   }

   public static boolean logEnabled(Player player) {
      return player instanceof ServerPlayer server ? server.gameMode.getGameModeForPlayer() == GameType.SURVIVAL : false;
   }

   public static CompoundTag snapshot(Player player) {
      CompoundTag persistent = player.getPersistentData();
      return persistent.get("ProjectMachPilot") instanceof CompoundTag tag ? tag.copy() : new CompoundTag();
   }

   public static void restore(Player player, CompoundTag root) {
      if (root != null && !root.isEmpty()) {
         player.getPersistentData().put("ProjectMachPilot", root.copy());
      }
   }

   public static boolean hasLog(Player player) {
      return !(player.getPersistentData().get("ProjectMachPilot") instanceof CompoundTag tag)
         ? false
         : tag.contains("FlightTicks") || tag.contains("DistanceKm");
   }

   public static int mk(Player player) {
      CompoundTag tag = root(player);
      return !tag.contains("Mk") ? 1 : Math.max(1, Math.min(6, tag.getInt("Mk")));
   }

   public static void setMk(Player player, int level) {
      root(player).putInt("Mk", Math.max(1, Math.min(6, level)));
   }

   public static int track(Player player, int track) {
      CompoundTag tracks = trackTag(root(player), false);
      return tracks == null ? 0 : Math.max(0, Math.min(10, tracks.getInt(key(track))));
   }

   public static void setTrack(Player player, int track, int level) {
      CompoundTag tracks = trackTag(root(player), true);
      tracks.putInt(key(track), Math.max(0, Math.min(10, level)));
   }

   private static String key(int track) {
      return "t" + Math.max(0, Math.min(2, track));
   }

   private static CompoundTag trackTag(CompoundTag root, boolean create) {
      if (root.get("Tracks") instanceof CompoundTag existing) {
         return existing;
      } else if (!create) {
         return null;
      } else {
         CompoundTag created = new CompoundTag();
         root.put("Tracks", created);
         return created;
      }
   }

   public static double mileageKm(Player player) {
      return root(player).getDouble("MileageKm");
   }

   public static void addMileageKm(Player player, double km) {
      if (!(km <= 0.0)) {
         CompoundTag tag = root(player);
         tag.putDouble("MileageKm", tag.getDouble("MileageKm") + km);
         tag.putDouble("DistanceKm", tag.getDouble("DistanceKm") + km);
         if (!tag.contains("FirstFlightDay")) {
            tag.putLong("FirstFlightDay", player.level().getGameTime());
         }
      }
   }

   public static long flightTicks(Player player) {
      return root(player).getLong("FlightTicks");
   }

   public static void addFlightTick(Player player) {
      CompoundTag tag = root(player);
      tag.putLong("FlightTicks", tag.getLong("FlightTicks") + 1L);
   }

   public static double distanceKm(Player player) {
      return root(player).getDouble("DistanceKm");
   }

   public static double maxSpeedKmh(Player player) {
      CompoundTag tag = root(player);
      double stored = tag.getDouble("MaxSpeedKmh");
      if (stored > 15120.0) {
         tag.putDouble("MaxSpeedKmh", 0.0);
         return 0.0;
      } else {
         return stored;
      }
   }

   public static void recordSpeed(Player player, double kmh) {
      if (!(kmh <= 0.0) && !(kmh > 15120.0)) {
         CompoundTag tag = root(player);
         if (kmh > tag.getDouble("MaxSpeedKmh")) {
            tag.putDouble("MaxSpeedKmh", kmh);
         }
      }
   }

   public static double maxAltitude(Player player) {
      return root(player).getDouble("MaxAltitude");
   }

   public static void recordAltitude(Player player, double altitude) {
      CompoundTag tag = root(player);
      if (altitude > tag.getDouble("MaxAltitude")) {
         tag.putDouble("MaxAltitude", altitude);
      }
   }

   public static long stageTicks(Player player, int stage) {
      CompoundTag root = root(player);
      return root.get("StageTicks") instanceof CompoundTag stages ? stages.getLong("s" + Math.max(0, Math.min(5, stage))) : 0L;
   }

   public static void addStageTick(Player player, int stage) {
      CompoundTag root = root(player);
      CompoundTag stages;
      if (root.get("StageTicks") instanceof CompoundTag existing) {
         stages = existing;
      } else {
         stages = new CompoundTag();
         root.put("StageTicks", stages);
      }

      String key = "s" + Math.max(0, Math.min(5, stage));
      stages.putLong(key, stages.getLong(key) + 1L);
   }

   public static long sessionTicks(Player player) {
      return root(player).getLong("SessionTicks");
   }

   public static void addSessionTick(Player player) {
      CompoundTag root = root(player);
      long session = root.getLong("SessionTicks") + 1L;
      root.putLong("SessionTicks", session);
      if (session > root.getLong("MaxSessionTicks")) {
         root.putLong("MaxSessionTicks", session);
      }
   }

   public static void resetSession(Player player) {
      root(player).putLong("SessionTicks", 0L);
   }

   public static long maxSessionTicks(Player player) {
      return root(player).getLong("MaxSessionTicks");
   }

   public static double fuelBurned(Player player) {
      return root(player).getDouble("FuelBurned");
   }

   public static void addFuelBurned(Player player, double endurance) {
      if (!(endurance <= 0.0)) {
         CompoundTag root = root(player);
         root.putDouble("FuelBurned", root.getDouble("FuelBurned") + endurance);
      }
   }

   public static boolean hasLastPos(Player player) {
      return root(player).contains("LastX");
   }

   public static double lastX(Player player) {
      return root(player).getDouble("LastX");
   }

   public static double lastZ(Player player) {
      return root(player).getDouble("LastZ");
   }

   public static String lastDimension(Player player) {
      return root(player).getString("LastDim");
   }

   public static void setLastPos(Player player, double x, double z, String dimension) {
      CompoundTag tag = root(player);
      tag.putDouble("LastX", x);
      tag.putDouble("LastZ", z);
      tag.putString("LastDim", dimension);
   }

   public static void clearLastPos(Player player) {
      CompoundTag tag = root(player);
      tag.remove("LastX");
      tag.remove("LastZ");
      tag.remove("LastDim");
   }

   public static void count(Player player, MachPlayerData.Counter counter) {
      CompoundTag tag = root(player);
      String key = counter.key;
      tag.putLong(key, tag.getLong(key) + 1L);
   }

   public static long counter(Player player, MachPlayerData.Counter counter) {
      return root(player).getLong(counter.key);
   }

   public static double fuelCharged(Player player) {
      return root(player).getDouble("FuelCharged");
   }

   public static void addFuelCharged(Player player, double endurance) {
      CompoundTag tag = root(player);
      tag.putDouble("FuelCharged", tag.getDouble("FuelCharged") + Math.max(0.0, endurance));
      tag.putLong("Charges", tag.getLong("Charges") + 1L);
   }

   public static long firstFlightDay(Player player) {
      return root(player).contains("FirstFlightDay") ? root(player).getLong("FirstFlightDay") : -1L;
   }

   public static enum Counter {
      OVERDRIVE("OverdriveBurns"),
      BORDER_JUMP("BorderJumps"),
      OVERHEAT("Overheats"),
      CRASH("Crashes"),
      UPGRADE("Upgrades"),
      CORE_LOST("CoresLost"),
      CHARGE("Charges"),
      FLIGHT("Flights");

      private final String key;

      private Counter(String key) {
         this.key = key;
      }
   }
}
