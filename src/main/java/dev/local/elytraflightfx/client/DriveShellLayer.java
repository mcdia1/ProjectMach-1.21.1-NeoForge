package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.client.compat.IrisCompat;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.IdentityHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Player layer for both skins. Never end the dispatcher's batch or touch Iris attachments. */
public final class DriveShellLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
   private static final Set<Integer> drawn = new HashSet<>();

   private DriveShellLayer(PlayerRenderer parent) { super(parent); }

   static void register(EntityRenderersEvent.AddLayers event) {
      for (var skin : event.getSkins()) {
         var parent = event.getSkin(skin);
         if (parent instanceof PlayerRenderer renderer) renderer.addLayer(new DriveShellLayer(renderer));
      }
   }

   // Iris requests shadows before the main pass. The custom pilot dispatcher suppresses
   // the normal player call, so keep only its previous object-space transform for one frame.
   private static Map<Entity, Matrix4f> previous = new IdentityHashMap<>(), current = new IdentityHashMap<>();
   private static Entity pivotOwner;
   private static final Vector3f pivot = new Vector3f();

   static void clear() {
      previous.clear();
      current.clear();
      pivotOwner = null;
      drawn.clear();
   }

   static void beginFrame(RenderFrameEvent.Pre event) {
      var recycle = previous;
      previous = current;
      current = recycle;
      current.clear();
      pivotOwner = null;
      drawn.clear();
   }

   static Matrix4f shadowTransform(Matrix4f pass, double x, double y, double z, Matrix4f relative) {
      return new Matrix4f(pass).translate((float)x,(float)y,(float)z).mul(relative);
   }

   public static void onDispatch(Entity entity, boolean suppressed, double x, double y, double z,
                                 PoseStack pose, MultiBufferSource buffers, int packed) {
      if (!(entity instanceof AbstractClientPlayer player) || !IrisCompat.shaderPackInUse()) return;
      if (!suppressed) {
         // The normal and driven dispatchers rotate around this same pilot pivot.
         pivotOwner = entity;
         pivot.set((float)x,(float)y,(float)z).mulPosition(pose.last().pose());
         return;
      }
      if (!IrisCompat.renderingShadowPass()) return;
      var relative = previous.get(player);
      Minecraft mc = Minecraft.getInstance();
      if (relative == null || player.level()!=mc.level || player.isInvisible() || player.isSpectator()
         || !AfterburnerFx.jetpackVisualsEnabled() || FlightModelPass.usesYsmPose(player)
         || AfterburnerFx.mode(true)==FxConfig.ThrusterMode.DISABLED_WITH_PACK
         || (player==mc.player && (mc.options.getCameraType().isFirstPerson() || AfterburnerFx.revealStrength()<0.999F))) return;
      float[] mesh = AfterburnerFx.meshForVanilla();
      if (mesh == null) return;
      Matrix4f model = shadowTransform(pose.last().pose(),x,y,z,relative);
      if (!model.isFinite() || Math.abs(model.determinant3x3())<1e-8F) return;
      emit(buffers.getBuffer(RenderType.entityCutoutNoCull(AfterburnerFx.JETPACK_TEXTURE)),
           mesh,model,model.normal(new Matrix3f()),packed,false,0,1);
   }
   static boolean submitted(int id) { return drawn.contains(id); }

   @Override public void render(PoseStack pose, MultiBufferSource buffers, int packed, AbstractClientPlayer player,
                                float walk, float speed, float partial, float age, float yaw, float pitch) {
      Minecraft mc = Minecraft.getInstance();
      boolean local = player == mc.player;
      boolean shadow = IrisCompat.renderingShadowPass();
      boolean pack = IrisCompat.shaderPackInUse();
      if (mc.level == null || player.level() != mc.level || player.isSpectator() || player.isInvisible()
         || !AfterburnerFx.jetpackVisualsEnabled() || FlightModelPass.hideDriveVisuals(player)
         || AfterburnerFx.mode(pack) == FxConfig.ThrusterMode.DISABLED_WITH_PACK) return;
      boolean pinned = local && AfterburnerFx.alwaysShowEquipped();
      boolean menu = (mc.screen != null && !EffectEditMode.isActive()) || mc.isPaused();
      if (ControlPanelScreen.isOpen() && !pinned) return;
      if (local && (mc.options.getCameraType().isFirstPerson() || (menu && !pinned))) return;
      // Standing pilots use the ordinary world pass. The dispatcher suppresses duplicate flight passes.
      float reveal = local ? AfterburnerFx.revealStrength() : ContrailRenderer.driveLayerReveal(player);
      // Keep the original animated wire and dissolve during deployment/stow.
      if (reveal < 0.999F || (!shadow && submitted(player.getId()))) return;
      double distance = mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(player.getPosition(partial));
      if (!local && distance > 320*320) return;
      boolean remoteGround = !local && !ContrailRenderer.driveUsesFlightPose(player);
      boolean followBody = !player.isFallFlying() && (remoteGround
         || (pinned && !RealisticFlight.isRealisticFlying(mc.player) && !EffectEditMode.isActive()));
      Matrix4f skinPose = pose.last().pose();
      if (followBody) {
         // Include the torso pivot for crouching and walking in both rendering paths.
         pose.pushPose();
         try {
            getParentModel().body.translateAndRotate(pose);
            skinPose = new Matrix4f(pose.last().pose());
         } finally {
            pose.popPose();
         }
         if (local && !shadow && !menu) {
            FlightModelPass.captureDrivePose(player, new Matrix4f(skinPose).translate(0,1.501F,0).scale(1/0.9375F));
         }
      }
      // The late pass skips menus and requires a valid flight quaternion for remote pilots.
      if (!remoteGround && !(local && menu) && DriveLighting.adaptive(player, pack, distance)) return;
      float[] mesh = AfterburnerFx.meshForVanilla();
      if (mesh == null) return;
      double time = (float)mc.level.getGameTime() + partial;
      Vec3 offset = EffectOffsets.raw("thruster");
      if (local) offset = offset.add(AfterburnerFx.driveJitter(player.getDeltaMovement().length(),time));
      float scale = (float)EffectOffsets.scale("thruster");
      Matrix4f model = transform(skinPose, offset, scale);
      if (!model.isFinite() || Math.abs(model.determinant3x3()) < 1e-8F) return;
      Matrix3f normals = model.normal(new Matrix3f());
      RenderType shell = RenderType.entityCutoutNoCull(AfterburnerFx.JETPACK_TEXTURE);
      emit(buffers.getBuffer(shell), mesh, model, normals, packed, false, time, scale);
      if (!shadow) {
         var glow = RenderType.entityTranslucentEmissive(AfterburnerFx.JETPACK_TEXTURE, false);
         emit(buffers.getBuffer(glow), mesh, model, normals, LightTexture.FULL_BRIGHT, true, time, scale);
         if (pack && player == pivotOwner) {
            current.put(player,new Matrix4f(model).translateLocal(-pivot.x,-pivot.y,-pivot.z));
         }
         drawn.add(player.getId());
      }
   }

   static Matrix4f transform(Matrix4f pose, Vec3 offset, float scale) {
      // Undo LivingEntityRenderer's translation and vanilla skin scale/mirror, retain interpolated pose.
      // Mesh X,Y,Z map to aircraft right, back, tail (+X,+Z,-Y).
      return new Matrix4f(pose).translate(0,1.501F,0).scale(-1/0.9375F,-1/0.9375F,1/0.9375F)
         .translate((float)offset.x,(float)offset.y,(float)offset.z).rotateX((float)Math.PI/2).scale(scale);
   }

   static void emit(VertexConsumer out, float[] data, Matrix4f model, Matrix3f normal, int light,
                    boolean glow, double time, float scale) {
      boolean mirrored = model.determinant3x3()<0;
      Vector3f p = new Vector3f(), n = new Vector3f();
      for (int i=0; i<data.length; i+=36) {
         if ((data[i+11]>2.5F) != glow) continue;
         boolean reverse = reversed(data,i) ^ mirrored;
         for (int j=0; j<4; j++) {
            int corner = Math.min(j,2);
            int k = i+12*(reverse && corner!=0 ? 3-corner : corner);
            p.set(data[k],data[k+1],data[k+2]).mulPosition(model);
            n.set(data[k+3],data[k+4],data[k+5]).mul(normal).normalize();
            int pulse = glow ? (int)Math.clamp(Math.round(255*(0.9+0.35*Math.sin(time*0.55+data[k+2]*scale*7))),0,255) : 255;
            out.addVertex(p.x,p.y,p.z).setColor(pulse,pulse,pulse,255).setUv(data[k+9],data[k+10])
               .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(n.x,n.y,n.z);
         }
      }
   }

   private static boolean reversed(float[] d, int i) {
      float x=d[i+12]-d[i], y=d[i+13]-d[i+1], z=d[i+14]-d[i+2];
      float a=d[i+24]-d[i], b=d[i+25]-d[i+1], c=d[i+26]-d[i+2];
      return (y*c-z*b)*d[i+3]+(z*a-x*c)*d[i+4]+(x*b-y*a)*d[i+5] < 0;
   }
}
