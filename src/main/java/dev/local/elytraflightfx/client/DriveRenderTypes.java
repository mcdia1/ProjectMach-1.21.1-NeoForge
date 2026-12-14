package dev.local.elytraflightfx.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Explicit shader-pack fallback. Source frame and camera offsets are shared with the ray marcher. */
final class DriveRenderTypes {
   private static final ResourceLocation PLUME = ResourceLocation.fromNamespaceAndPath("projectmach","textures/effect/plume.png");
   private static final ResourceLocation RING = ResourceLocation.fromNamespaceAndPath("projectmach","textures/effect/shockwave_ring.png");

   static void draw(Quaternionf rotation, Vec3 camera, Vec3 pack, Vec3 flame, Vec3 forward, Vec3 right, Vec3 up,
                    float reveal, double scale, double power, double circle, float[] mesh, ResourceLocation atlas) {
      Vec3 shell = world(pack.subtract(camera),rotation);
      Vec3 nozzle = world(flame.subtract(camera),rotation);
      Vec3 axis = world(forward,rotation).scale(-1);
      Vec3 x = world(right,rotation), y = world(up,rotation);
      try (PackState state = new PackState(true,false); ByteBufferBuilder bytes = new ByteBufferBuilder(262144)) {
         MultiBufferSource.BufferSource batch = MultiBufferSource.immediate(bytes);
         if (reveal>0.01 && mesh!=null) {
            int packed = DriveLighting.packed(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().add(shell));
            RenderType type = RenderType.entityTranslucent(atlas);
            VertexConsumer out = batch.getBuffer(type);
            int alpha = Math.clamp(Math.round(reveal*255),0,255);
            // NEW_ENTITY uses quads. Repeat the last corner of each original triangle.
            for (int i=0; i<mesh.length; i+=36) {
               for (int n=0; n<4; n++) {
                  int k = i+12*Math.min(2,n);
                  Vec3 p = shell.add(x.scale(scale*mesh[k])).add(y.scale(scale*mesh[k+1])).add(axis.scale(scale*mesh[k+2]));
                  Vec3 normal = x.scale(mesh[k+3]).add(y.scale(mesh[k+4])).add(axis.scale(mesh[k+5]));
                  vertex(out,p,mesh[k+9],mesh[k+10],alpha,normal.normalize(),mesh[k+11]>2.5F ? LightTexture.FULL_BRIGHT : packed);
               }
            }
            batch.endBatch(type);
         }
         if (power>0.01) {
            RenderType type = RenderType.entityTranslucentEmissive(PLUME,false);
            VertexConsumer out = batch.getBuffer(type);
            double len = 3.0938*(0.38+0.62*power)*EffectOffsets.length("afterburner");
            double width = 0.28125*EffectOffsets.scale("afterburner");
            for (int side=-1; side<=1; side+=2) {
               Vec3 start = nozzle.add(x.scale(side*EffectOffsets.spacing("afterburner")*0.5));
               Vec3 end = start.add(axis.scale(len));
               plane(out,start,end,x.scale(width),y,power);
               plane(out,start,end,y.scale(width),x,power);
            }
            batch.endBatch(type);
         }
         if (circle>0.01) {
            RenderType type = RenderType.entityTranslucentEmissive(RING,false);
            double size = 0.14*(0.82+0.18*circle);
            plane(batch.getBuffer(type),nozzle.subtract(y.scale(size)),nozzle.add(y.scale(size)),x.scale(size),axis,circle);
            batch.endBatch(type);
         }
      }
   }

   private static Vec3 world(Vec3 v, Quaternionf rot) {
      if (rot==null) return v;
      Vector3f p = rot.transform(new Vector3f((float)v.x,(float)v.y,(float)v.z));
      return new Vec3(p.x,p.y,p.z);
   }

   private static void plane(VertexConsumer out, Vec3 start, Vec3 end, Vec3 offset, Vec3 normal, double power) {
      int alpha = (int)Math.clamp(Math.round(power*255),0,255);
      vertex(out,start.subtract(offset),0,0,alpha,normal,LightTexture.FULL_BRIGHT);
      vertex(out,start.add(offset),1,0,alpha,normal,LightTexture.FULL_BRIGHT);
      vertex(out,end.add(offset),1,1,alpha,normal,LightTexture.FULL_BRIGHT);
      vertex(out,end.subtract(offset),0,1,alpha,normal,LightTexture.FULL_BRIGHT);
   }

   private static void vertex(VertexConsumer out, Vec3 p, float u, float v, int alpha, Vec3 normal, int packed) {
      out.addVertex((float)p.x,(float)p.y,(float)p.z).setColor(255,255,255,alpha).setUv(u,v)
         .setOverlay(OverlayTexture.NO_OVERLAY).setLight(packed)
         .setNormal((float)normal.x,(float)normal.y,(float)normal.z);
   }
}
