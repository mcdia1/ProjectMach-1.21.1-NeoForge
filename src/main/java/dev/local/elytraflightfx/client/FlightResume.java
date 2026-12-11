package dev.local.elytraflightfx.client;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.loading.FMLPaths;

public final class FlightResume {
   private static final Path LEGACY_FILE = FMLPaths.CONFIGDIR.get().resolve("projectmach-flight-resume.txt");
   private static final long MAX_AGE_MS = 43200000L;
   private static final long WRITE_INTERVAL_NS = 1000000000L;
   private static final int RESTORE_TIMEOUT_TICKS = 400;
   private static final double MIN_RESTORE_DISTANCE = 32.0;
   private static final String MAGIC = "v2";
   private boolean staleLastTick;
   private ClientLevel lastLevel;
   private long lastWriteNs;
   private FlightResume.Kind lastKind;
   private String lastWorldKey;
   private double lastWrittenX = Double.NaN;
   private double lastWrittenY = Double.NaN;
   private double lastWrittenZ = Double.NaN;
   private boolean checkedThisJoin;
   private FlightResume.Saved pending;
   private Path pendingFile;
   private int restoreTicks;

   private static Path fileFor(UUID id) {
      return FMLPaths.CONFIGDIR.get().resolve("projectmach-flight-resume-" + id + ".txt");
   }

   @SubscribeEvent
   public void onLoggingOut(LoggingOut event) {
      this.checkedThisJoin = false;
      this.staleLastTick = false;
      this.pending = null;
      this.pendingFile = null;
      this.lastLevel = null;
      LocalPlayer player = event.getPlayer();
      Minecraft mc = Minecraft.getInstance();
      if (player != null && mc.level != null && ChunkSkip.isPositionStale()) {
         this.write(mc, player, true);
      }
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent.Post event) {
      {
         Minecraft mc = Minecraft.getInstance();
         LocalPlayer player = mc.player;
         if (mc.level != this.lastLevel) {
            this.lastLevel = mc.level;
            this.staleLastTick = false;
         }

         if (player != null && mc.level != null) {
            boolean stale = ChunkSkip.isPositionStale();
            if (stale) {
               this.staleLastTick = true;
               long now = System.nanoTime();
               if (now - this.lastWriteNs >= 1000000000L) {
                  this.lastWriteNs = now;
                  this.write(mc, player, false);
               }
            } else if (this.staleLastTick) {
               this.staleLastTick = false;
               deleteQuietly(fileFor(player.getUUID()));
               MachProbe.event("flight_resume", "cleared: the packet gate opened normally");
            }

            if (!this.checkedThisJoin) {
               this.checkedThisJoin = this.tryRestore(mc, player);
            }
         }
      }
   }

   private boolean write(Minecraft mc, LocalPlayer player, boolean flush) {
      if (player.level() == null) {
         return false;
      } else {
         FlightResume.Kind kind = null;
         String worldKey = null;
         if (mc.getSingleplayerServer() != null) {
            kind = FlightResume.Kind.SP;
            worldKey = mc.getSingleplayerServer().getWorldData().getLevelName();
         } else {
            int hash = PeerServerBridge.currentWorldHash();
            if (PeerServerBridge.active(mc) && hash != Integer.MIN_VALUE) {
               kind = FlightResume.Kind.PEER;
               worldKey = Integer.toString(hash);
            }
         }

         if (kind != null) {
            this.lastKind = kind;
            this.lastWorldKey = worldKey;
         } else if (flush) {
            kind = this.lastKind;
            worldKey = this.lastWorldKey;
         }

         if (kind != null && worldKey != null) {
            double x = player.getX();
            double y = player.getY();
            double z = player.getZ();
            if (!flush && !Double.isNaN(this.lastWrittenX)) {
               double dx = x - this.lastWrittenX;
               double dy = y - this.lastWrittenY;
               double dz = z - this.lastWrittenZ;
               if (dx * dx + dy * dy + dz * dz < 256.0) {
                  return true;
               }
            }

            this.lastWrittenX = x;
            this.lastWrittenY = y;
            this.lastWrittenZ = z;
            String dimension = player.level().dimension().location().toString();
            String text = "v2"
               + System.lineSeparator()
               + kind.name()
               + System.lineSeparator()
               + worldKey.replace('\n', ' ').replace('\r', ' ')
               + System.lineSeparator()
               + dimension
               + System.lineSeparator()
               + x
               + System.lineSeparator()
               + y
               + System.lineSeparator()
               + z
               + System.lineSeparator()
               + player.getYRot()
               + System.lineSeparator()
               + player.getXRot()
               + System.lineSeparator()
               + System.currentTimeMillis()
               + System.lineSeparator();

            try {
               Files.writeString(fileFor(player.getUUID()), text, StandardCharsets.UTF_8);
               if (flush) {
                  MachProbe.event("flight_resume", "snapshot flushed x=" + fmt(x) + " y=" + fmt(y) + " z=" + fmt(z) + " kind=" + kind);
               }

               return true;
            } catch (Throwable var18) {
               return false;
            }
         } else {
            return false;
         }
      }
   }

   private boolean tryRestore(Minecraft mc, LocalPlayer player) {
      if (this.pending == null && this.pendingFile == null) {
         Path own = fileFor(player.getUUID());
         FlightResume.Saved snapshot = null;
         if (Files.exists(own)) {
            snapshot = read(own);
            if (snapshot == null) {
               deleteQuietly(own);
            }
         }

         this.pendingFile = snapshot != null ? own : null;
         if (snapshot == null && Files.exists(LEGACY_FILE)) {
            snapshot = read(LEGACY_FILE);
            this.pendingFile = LEGACY_FILE;
            if (snapshot == null) {
               deleteQuietly(LEGACY_FILE);
            }
         }

         if (snapshot == null) {
            return true;
         }

         this.pending = snapshot;
         this.restoreTicks = 0;
         MachProbe.event(
            "flight_resume",
            "snapshot found kind="
               + this.pending.kind
               + " dim="
               + this.pending.dimension
               + " at "
               + fmt(this.pending.x)
               + ","
               + fmt(this.pending.y)
               + ","
               + fmt(this.pending.z)
         );
      }

      FlightResume.Saved saved = this.pending;
      if (saved == null) {
         return true;
      } else if (++this.restoreTicks > 400) {
         this.finish("timed out waiting for the world or the peer bridge");
         return true;
      } else if (System.currentTimeMillis() - saved.savedAt > 43200000L) {
         this.finish("snapshot too old");
         return true;
      } else if (mc.level != null && player.level() != null) {
         String dimension = player.level().dimension().location().toString();
         if (!dimension.equals(saved.dimension)) {
            this.finish("dimension changed");
            return true;
         } else {
            if (saved.kind == FlightResume.Kind.SP) {
               if (mc.getSingleplayerServer() == null) {
                  this.finish("not the same single player world");
                  return true;
               }

               if (!saved.worldKey.equals(mc.getSingleplayerServer().getWorldData().getLevelName())) {
                  this.finish("world changed");
                  return true;
               }
            } else {
               if (mc.getSingleplayerServer() != null) {
                  this.finish("single player now");
                  return true;
               }

               if (!PeerServerBridge.active(mc)) {
                  return false;
               }

               int hash = PeerServerBridge.currentWorldHash();
               if (hash == Integer.MIN_VALUE) {
                  return false;
               }

               if (!Integer.toString(hash).equals(saved.worldKey)) {
                  this.finish("world changed");
                  return true;
               }
            }

            double dx = player.getX() - saved.x;
            double dy = player.getY() - saved.y;
            double dz = player.getZ() - saved.z;
            if (dx * dx + dy * dy + dz * dz < 1024.0) {
               this.finish("already at the flight position");
               return true;
            } else {
               ServerBridge bridge = ServerBridge.current(mc);
               if (bridge != null && bridge.resumeFlightAt(player, saved.x, saved.y, saved.z, saved.yaw, saved.pitch)) {
                  this.finish(null);
                  MachProbe.event("flight_resume", "restore requested x=" + fmt(saved.x) + " y=" + fmt(saved.y) + " z=" + fmt(saved.z));
                  return true;
               } else {
                  return false;
               }
            }
         }
      } else {
         return false;
      }
   }

   private void finish(String reason) {
      this.pending = null;
      if (this.pendingFile != null) {
         deleteQuietly(this.pendingFile);
         this.pendingFile = null;
      }

      if (reason != null) {
         MachProbe.event("flight_resume", "cleared: " + reason);
      }
   }

   private static FlightResume.Saved read(Path path) {
      try {
         List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
         if (!lines.isEmpty() && !lines.get(0).trim().isEmpty()) {
            FlightResume.Saved saved = new FlightResume.Saved();
            if ("v2".equals(lines.get(0).trim())) {
               if (lines.size() < 10) {
                  return null;
               }

               saved.kind = FlightResume.Kind.valueOf(lines.get(1).trim());
               saved.worldKey = lines.get(2).trim();
               saved.dimension = lines.get(3).trim();
               saved.x = Double.parseDouble(lines.get(4).trim());
               saved.y = Double.parseDouble(lines.get(5).trim());
               saved.z = Double.parseDouble(lines.get(6).trim());
               saved.yaw = Float.parseFloat(lines.get(7).trim());
               saved.pitch = Float.parseFloat(lines.get(8).trim());
               saved.savedAt = Long.parseLong(lines.get(9).trim());
            } else {
               if (lines.size() < 6) {
                  return null;
               }

               saved.kind = FlightResume.Kind.SP;
               saved.worldKey = lines.get(0).trim();
               saved.dimension = lines.get(1).trim();
               saved.x = Double.parseDouble(lines.get(2).trim());
               saved.y = Double.parseDouble(lines.get(3).trim());
               saved.z = Double.parseDouble(lines.get(4).trim());
               saved.yaw = 0.0F;
               saved.pitch = 0.0F;
               saved.savedAt = Long.parseLong(lines.get(5).trim());
            }

            return saved;
         } else {
            return null;
         }
      } catch (Throwable var3) {
         return null;
      }
   }

   private static void deleteQuietly(Path path) {
      try {
         Files.deleteIfExists(path);
      } catch (Throwable var2) {
      }
   }

   private static String fmt(double value) {
      return String.format(Locale.ROOT, "%.0f", value);
   }

   private static enum Kind {
      SP,
      PEER;
   }

   private static final class Saved {
      FlightResume.Kind kind;
      String worldKey;
      String dimension;
      double x;
      double y;
      double z;
      float yaw;
      float pitch;
      long savedAt;
   }
}
