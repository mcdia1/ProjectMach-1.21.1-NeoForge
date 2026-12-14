package dev.local.elytraflightfx.client;

import org.joml.Matrix4f;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Render-thread observations for the drive shell and its exhaust, keyed by the actual rendered player. */
public final class FlightModelPass {
   private enum Path { DISPATCHED, VANILLA, YSM }
   private static Map<Entity, Path> paths = new IdentityHashMap<>();
   private static Map<Entity, Path> previous = new IdentityHashMap<>();
   private static boolean ysmLoaded;

   private static final Matrix4f drivePose = new Matrix4f();
   private static Entity driveOwner;

   private FlightModelPass() {}

   // LivingEntityRenderer has already applied the complete pose, including the takeoff
   // blend, followed by the model-space X/Y mirror. Undo only that mirror for the pack.
   public static void captureDrivePose(Entity player, Matrix4f pose) {
      drivePose.set(pose).scale(-1.0F, -1.0F, 1.0F);
      driveOwner = drivePose.isFinite() && drivePose.determinant3x3() > 1.0E-8F ? player : null;
   }

   static Matrix4f drivePose(Entity player) {
      return player != null && player == driveOwner && !hideDriveVisuals(player) ? drivePose : null;
   }

   static void beginFrame(RenderFrameEvent.Pre event) {
      driveOwner = null;
      // The pilot transform is needed before the dispatcher reports this frame's renderer.
      Map<Entity, Path> expired = previous;
      previous = paths;
      paths = expired;
      paths.clear();
      ModList mods = ModList.get();
      ysmLoaded = mods.isLoaded("yes_steve_model") || mods.isLoaded("ysm") || mods.isLoaded("yesstevemodel");
   }

   // Never record the vanilla world pass that ProjectMach cancels before drawing the pilot itself.
   public static void dispatched(Entity entity) {
      if (ysmLoaded && entity instanceof AbstractClientPlayer) {
         paths.put(entity, Path.DISPATCHED);
      }
   }

   public static void vanillaPose(Entity entity) {
      if (paths.get(entity) == Path.DISPATCHED) {
         paths.put(entity, Path.VANILLA);
      }
   }

   public static void ysmRendered(Entity entity) {
      if (entity instanceof AbstractClientPlayer) {
         paths.put(entity, Path.YSM);
      }
   }

   static boolean usesYsmPose(Entity entity) {
      if (entity == null) return false;
      Path path = paths.get(entity);
      if (path == null || path == Path.DISPATCHED) path = previous.get(entity);
      if (path != null) return path != Path.VANILLA;
      return YsmModelCompat.renders(entity);
   }

   static boolean hideDriveVisuals(Entity entity) {
      if (entity == null) return false;
      Path path = paths.get(entity);
      // YSM replaces EntityRenderer.render. Even when its private symbols change,
      // a dispatched player bypassing PlayerRenderer.setupRotations has a custom body.
      if (path != null) return path != Path.VANILLA;
      return YsmModelCompat.renders(entity);
   }
}
