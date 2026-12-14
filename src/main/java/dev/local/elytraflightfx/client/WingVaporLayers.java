package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.local.elytraflightfx.FxConfig;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Consumes the same centered pairs as the strip, but emits complete NEW_ENTITY quads. */
final class WingVaporLayers {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("projectmach","textures/effect/wing_vapor.png");
   private static final class Slice {
      final Vector3d center = new Vector3d(), edge = new Vector3d(), normal = new Vector3d();
      float age, seed;
      int alpha, light;
   }
   private Slice last = new Slice(), current = new Slice();
   private final ClientLevel world;
   private final Vec3 camera;
   private final VertexConsumer out;
   private final int layers = FxConfig.WING_VAPOR_FALLBACK_LAYERS.get();
   private final double brightness = FxConfig.WING_VAPOR_FALLBACK_BRIGHTNESS.get() * FxConfig.WING_VAPOR_BRIGHTNESS.get();
   private final boolean lit = FxConfig.WING_VAPOR_IRIS_RENDER_TYPE.get() == FxConfig.VaporType.ENTITY_TRANSLUCENT;

   static RenderType type() {
      return switch (FxConfig.WING_VAPOR_IRIS_RENDER_TYPE.get()) {
         case ENTITY_TRANSLUCENT -> RenderType.entityTranslucent(TEXTURE);
         case ENTITY_TRANSLUCENT_EMISSIVE -> RenderType.entityTranslucentEmissive(TEXTURE, false);
         case EYES -> RenderType.eyes(TEXTURE);
      };
   }

   WingVaporLayers(ClientLevel world, Vec3 camera, VertexConsumer out) {
      this.world = world;
      this.camera = camera;
      this.out = out;
   }

   void pair(boolean start, Vector3d center, Vector3d side, double width, float age, float seed, int alpha) {
      current.center.set(center);
      current.edge.set(side).mul(width);
      if (center.lengthSquared() > 1e-10) current.normal.set(center).normalize().negate();
      else current.normal.set(0,1,0);
      current.age = age;
      current.seed = seed;
      current.alpha = alpha;
      current.light = LightTexture.FULL_BRIGHT;
      if (lit) {
         BlockPos p = BlockPos.containing(camera.x+center.x, camera.y+center.y, camera.z+center.z);
         if (world.hasChunkAt(p)) current.light = LevelRenderer.getLightColor(world, p);
      }
      if (!start) for (int i=layers-1; i>=0; i--) {
         int a = fade(last,i), b = fade(current,i);
         if (a==0 && b==0) continue;
         vertex(last,i,-1,a);
         vertex(last,i,1,a);
         vertex(current,i,1,b);
         vertex(current,i,-1,b);
      }
      Slice tmp = last;
      last = current;
      current = tmp;
   }

   private static int fade(Slice s, int layer) {
      double t = s.age;
      double weight = switch (layer) {
         case 0 -> 0.96*Math.pow(1-t, 3.5);
         case 1 -> 0.83*Math.min(1,0.3+t*5)*(1-t*t);
         default -> 0.46*Math.min(1,t*3.8)*(1-t*t*t);
      };
      int a = (int)Math.round(s.alpha*weight);
      return a<26 ? 0 : a;
   }

   private int tint(float value) { return (int)Math.clamp(Math.round(value*brightness),0,255); }

   private void vertex(Slice s, int layer, int sign, int alpha) {
      double k = sign * (layer==0 ? 0.44 : layer==1 ? 0.93 : 1.35);
      float u = sign<0 ? 0 : 1;
      float v = s.age*(0.9F-0.14F*layer) + s.seed*0.09F + layer*0.13F;
      out.addVertex((float)(s.center.x+s.edge.x*k),(float)(s.center.y+s.edge.y*k),(float)(s.center.z+s.edge.z*k))
         .setColor(tint(255-62*s.age),tint(255-41*s.age),tint(255-23*s.age),alpha)
         .setUv(layer==1 ? 1-u : u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(s.light)
         .setNormal((float)s.normal.x,(float)s.normal.y,(float)s.normal.z);
   }
}
