package dev.local.elytraflightfx.client;

import dev.local.elytraflightfx.FxConfig;
import dev.local.elytraflightfx.mixin.LightTextureAccessor;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.Level;
import dev.local.elytraflightfx.client.compat.IrisCompat;
import dev.local.elytraflightfx.client.lighting.LightField;
import dev.local.elytraflightfx.client.lighting.SourceCache;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaternionf;
import org.lwjgl.opengl.GL20;
import org.slf4j.LoggerFactory;

/** All mutable level reads run on the client thread. No GL allocation or texture binding. */
public final class DriveLighting {
   private static final SourceCache CACHE = new SourceCache();
   private static final Map<Integer,Probe> PROBES = new HashMap<>();
   private static ClientLevel world;
   private static boolean pack;
   private static FxConfig.DriveLightMode mode;
   private static int radius;
   private static long nextLog;
   private static final class Probe {
      final LightField field = new LightField();
      Vec3 center;
      long tick, traced, used;
      boolean moon;
   }

   static void invalidate() {
      DriveShellLayer.clear();
      CACHE.clear();
      PROBES.clear();
      world=null;
   }

   @SubscribeEvent public void logout(ClientPlayerNetworkEvent.LoggingOut e) { invalidate(); }
   @SubscribeEvent public void leave(LevelEvent.Unload e) { if (e.getLevel()==world) invalidate(); }
   @SubscribeEvent public void unload(ChunkEvent.Unload e) {
      if (e.getLevel()!=world) return;
      var pos=e.getChunk().getPos();
      CACHE.unload(pos.x,pos.z);
      PROBES.values().removeIf(p -> p.center==null || (Math.abs(p.center.x-pos.getMiddleBlockX())<26
            && Math.abs(p.center.z-pos.getMiddleBlockZ())<26));
   }

   private static FxConfig.DriveLightMode select(boolean iris) {
      if (!FxConfig.SPEC.isLoaded() || !FxConfig.DRIVE_LIGHT_ENABLED.get()) return FxConfig.DriveLightMode.VANILLA;
      var requested=FxConfig.DRIVE_LIGHT_MODE.get();
      if (AfterburnerFx.mode(iris)==FxConfig.ThrusterMode.VANILLA_RENDERTYPE) return FxConfig.DriveLightMode.VANILLA;
      if (requested==FxConfig.DriveLightMode.AUTO)
         return iris ? FxConfig.DriveLightMode.NATIVE : FxConfig.DriveLightMode.ADAPTIVE;
      return requested;
   }

   static boolean specialLightmap(ClientLevel level) {
      return level != null && (level.dimension() == Level.NETHER || level.dimension() == Level.END
         || !level.dimensionType().hasSkyLight() || level.dimensionType().hasCeiling()
         || level.effects().forceBrightLightmap());
   }

   static FxConfig.DriveLightMode dimensionMode(FxConfig.DriveLightMode selected, boolean automatic,
                                                 boolean special, boolean iris) {
      // In dimensions whose lightmap cannot be reconstructed from sky levels, use the
      // player's entity pass. A vanilla client can still request independent point lights.
      if (special && selected == FxConfig.DriveLightMode.ADAPTIVE && (automatic || iris)) {
         return FxConfig.DriveLightMode.NATIVE;
      }
      return selected;
   }

   private static void sync(ClientLevel level,boolean iris) {
      boolean automatic = FxConfig.SPEC.isLoaded() && FxConfig.DRIVE_LIGHT_MODE.get()==FxConfig.DriveLightMode.AUTO;
      var selected=dimensionMode(select(iris),automatic,specialLightmap(level),iris);
      int r=FxConfig.SPEC.isLoaded()?FxConfig.DRIVE_LIGHT_RADIUS.get():12;
      if (world!=level || iris!=pack || mode!=selected || r!=radius) {
         invalidate();
         world=level;
         pack=iris;
         mode=selected;
         radius=r;
         nextLog=0;
      }
   }

   static boolean adaptive(AbstractClientPlayer player, boolean iris, double d2) {
      ClientLevel level=Minecraft.getInstance().level;
      sync(level,iris);
      boolean use = mode==FxConfig.DriveLightMode.ADAPTIVE && !AfterburnerFx.driveProgramFailed() && (player==Minecraft.getInstance().player || d2<=24*24)
         && level.hasChunkAt(player.blockPosition());
      if (!use) log("entity",0);
      return use;
   }

   static int packed(Vec3 absolute) {
      var level=Minecraft.getInstance().level;
      BlockPos pos=BlockPos.containing(absolute);
      return level!=null && level.hasChunkAt(pos) ? LevelRenderer.getLightColor(level,pos) : 0;
   }

   private static void log(String backend,int lights) {
      if (!FxConfig.SPEC.isLoaded() || !FxConfig.DRIVE_LIGHT_DEBUG.get() || System.nanoTime()<nextLog) return;
      nextLog=System.nanoTime()+2_000_000_000L;
      LoggerFactory.getLogger("ProjectMach").info("[projectmach] drive lighting mode={} path={} pack={} lights={} sections={} reads={} probes={} rays={} updateUs={}",
         mode,backend,pack,lights,CACHE.size(),CACHE.reads,CACHE.probes,CACHE.rays,CACHE.nanos/1000);
   }

   private static int block(BlockPos pos,int fallback) {
      return world.hasChunkAt(pos) ? world.getBrightness(LightLayer.BLOCK,pos) : fallback;
   }

   private static Vec3 gradient(BlockPos p,int b) {
      Vec3 g=new Vec3(block(p.east(),b)-block(p.west(),b), block(p.above(),b)-block(p.below(),b),
         block(p.south(),b)-block(p.north(),b));
      double length=g.length();
      return length>0 ? g.scale(Math.min(1,length*0.5)/length) : Vec3.ZERO;
   }

   private static float visibility(Vec3 start, LightField.Source source) {
      if (!FxConfig.DRIVE_OCCLUSION.get()) return 1;
      if (CACHE.rays>=24) return 0;
      Vec3 end=source.position();
      BlockPos a=BlockPos.containing(start), b=BlockPos.containing(end);
      if (!world.hasChunksAt(Math.min(a.getX(),b.getX()),Math.min(a.getZ(),b.getZ()),
                            Math.max(a.getX(),b.getX()),Math.max(a.getZ(),b.getZ()))) return 0;
      Vec3 delta=end.subtract(start);
      if (delta.lengthSqr()<0.0025) return 1;
      CACHE.rays++;
      var hit=world.clip(new ClipContext(start.add(delta.normalize().scale(0.035)),end,
            ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,CollisionContext.empty()) {
         @Override public VoxelShape getBlockShape(BlockState state, BlockGetter level, BlockPos pos) {
            if (state.is(Blocks.GLASS) || state.is(Blocks.GLASS_PANE) || state.getBlock() instanceof StainedGlassBlock
                || state.getBlock() instanceof StainedGlassPaneBlock) return Shapes.empty();
            return super.getBlockShape(state,level,pos);
         }
      });
      return hit.getType()==HitResult.Type.MISS || hit.getBlockPos().equals(b) ? 1 : 0;
   }

   private static void held(Probe probe,Player owner,ItemStack item,int side,Vec3 center) {
      boolean soul=item.is(Items.SOUL_TORCH) || item.is(Items.SOUL_LANTERN);
      if (!soul && !item.is(Items.TORCH) && !item.is(Items.LANTERN)) return;
      double yaw=Math.toRadians(owner.yBodyRot);
      Vec3 hand=owner.getEyePosition().add(-Math.sin(yaw)*0.32-Math.cos(yaw)*side*0.35,-0.25,
         Math.cos(yaw)*0.32-Math.sin(yaw)*side*0.35);
      long id=0x7f00000000000000L+4L*owner.getId()+side;
      probe.field.consider(new LightField.Source(id,hand,Math.min(radius,10),soul?0.66F:0.92F,
         soul?0.22F:1,soul?0.91F:0.55F,soul?1:0.24F),center);
   }

   private static void sample(Probe p, Vec3 center, Vec3 side, long tick, int interval, boolean local) {
      BlockPos pos=BlockPos.containing(center);
      int b=world.getBrightness(LightLayer.BLOCK,pos);
      boolean skyWorld=!specialLightmap(world);
      int sky=skyWorld ? world.getBrightness(LightLayer.SKY,pos) : 0;
      double angle=skyWorld ? world.getTimeOfDay(1)*Math.PI*2 : 0;
      p.moon=Math.cos(angle)<0;
      float sun=skyWorld && sky==15 && world.canSeeSky(pos) ?
         (float)Math.min(1,Math.abs(Math.cos(angle))*4)*(1-world.getRainLevel(1)*0.78F)
            *(1-world.getThunderLevel(1)*0.65F)*(p.moon ? (0.04F+0.12F*world.getMoonBrightness()) : 1F) : 0;
      int count=local?FxConfig.DRIVE_MAX_LIGHTS.get():Math.min(2,FxConfig.DRIVE_MAX_LIGHTS.get());
      p.field.begin(count,b/15F,sky/15F*world.getSkyDarken(1),sun,gradient(pos,b));
      CACHE.collect(world,center,radius,tick,interval,p.field);
      // Explicit vanilla whitelist only. These positions approximate moving hands, never light the level.
      int seen=0;
      for (Player owner:world.players()) {
         if (++seen>24) break;
         if (owner.isSpectator() || owner.isInvisible() || center.distanceToSqr(owner.position())>radius*radius) continue;
         int hand=owner.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1;
         held(p,owner,owner.getMainHandItem(),hand,center);
         held(p,owner,owner.getOffhandItem(),-hand,center);
      }
      boolean trace=p.center==null || tick-p.traced>=4 || center.distanceToSqr(p.center)>4;
      if (trace) p.traced=tick;
      p.field.resolve(center.subtract(side),center.add(side),DriveLighting::visibility,trace);
      p.tick=tick;
      p.center=center;
   }

   private static Vec3 transform(Quaternionf q,Vec3 v) { return q==null ? v : EffectSpace.toLocal(q,v); }
   private static Vec3 worldVector(Quaternionf q,Vec3 v) { return q==null ? v : EffectSpace.toWorld(q,v); }

   static final class Uniforms {
      private int enabled,ambient,gradient,sun,lights,rgb,count,body,pilotLight;
      private final float[] positions=new float[32],colors=new float[32];
      void locate(int program) {
         pilotLight=GL20.glGetUniformLocation(program,"uPilotLight");
         enabled=GL20.glGetUniformLocation(program,"uAdaptive");
         ambient=GL20.glGetUniformLocation(program,"uAmbient");
         gradient=GL20.glGetUniformLocation(program,"uGradient");
         sun=GL20.glGetUniformLocation(program,"uCelestial");
         lights=GL20.glGetUniformLocation(program,"uLights[0]");
         rgb=GL20.glGetUniformLocation(program,"uEnergy[0]");
         count=GL20.glGetUniformLocation(program,"uLampCount");
         body=GL20.glGetUniformLocation(program,"uBodyShadow");
      }

      private void uploadPilotLight(Minecraft mc, int id, Vec3 center) {
         var entity = mc.player.getId()==id ? mc.player : world.getEntity(id);
         float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
         int coords = entity instanceof AbstractClientPlayer pilot && world.hasChunkAt(BlockPos.containing(pilot.getLightProbePosition(partial)))
            ? mc.getEntityRenderDispatcher().getPackedLightCoords(pilot,partial) : packed(center);
         int block = LightTexture.block(coords);
         int sky = LightTexture.sky(coords);
         var texture = mc.gameRenderer.lightTexture();
         if (texture instanceof LightTextureAccessor access) {
            var image = access.projectmach$lightPixels();
            if (image != null && image.getWidth()>block && image.getHeight()>sky) {
               int pixel = image.getPixelRGBA(block,sky);
               GL20.glUniform4f(pilotLight, (pixel & 255)/255F, ((pixel >>> 8) & 255)/255F,
                  ((pixel >>> 16) & 255)/255F, 1);
               return;
            }
         }
         // Only for a replaced lightmap with no vanilla pixels.
         float base = LightTexture.getBrightness(world.dimensionType(),block);
         if (world.effects().forceBrightLightmap()) base = base*0.75F + 0.25F;
         GL20.glUniform4f(pilotLight,base,base,base,1);
      }

      void upload(int id,Quaternionf rotation,Vec3 camera,Vec3 origin,Vec3 right,double scale) {
         GL20.glUniform1i(enabled,0);
         Minecraft mc=Minecraft.getInstance();
         sync(mc.level,IrisCompat.shaderPackInUse());
         GL20.glUniform4f(pilotLight,0,0,0,0);
         if (world==null || mc.player==null) return;
         boolean special=specialLightmap(world);
         if (!special && mode!=FxConfig.DriveLightMode.ADAPTIVE) return;
         boolean local=mc.player.getId()==id;
         Vec3 relative=worldVector(rotation,origin.subtract(camera));
         Vec3 center=mc.gameRenderer.getMainCamera().getPosition().add(relative);
         // Also cover wire-to-solid transitions and pilots skipped by the entity renderer.
         if (special) uploadPilotLight(mc,id,center);
         if (mode!=FxConfig.DriveLightMode.ADAPTIVE) return;
         if ((!local && relative.lengthSqr()>24*24) || !world.hasChunkAt(BlockPos.containing(center))) return;
         long tick=world.getGameTime();
         CACHE.budget(tick);
         if (PROBES.size()>=10 && !PROBES.containsKey(id)) PROBES.values().removeIf(p -> tick-p.used>10);
         if (PROBES.size()>=10 && !PROBES.containsKey(id)) {
            if (!local) return;
            PROBES.remove(PROBES.keySet().iterator().next());
         }
         Probe p=PROBES.computeIfAbsent(id,key -> new Probe());
         if (p.center!=null && (tick-p.used>20 || center.distanceToSqr(p.center)>radius*radius)) {
            p=new Probe();
            PROBES.put(id,p);
         }
         p.used=tick;
         int interval=local ? Math.round(20F/FxConfig.DRIVE_UPDATE_RATE.get()) : 8;
         if (p.center==null || tick-p.tick>=interval || (tick!=p.tick && center.distanceToSqr(p.center)>4)) {
            if (local || (CACHE.pilots<3 && CACHE.rays<=20)) {
               CACHE.pilots++;
               long t=System.nanoTime();
               sample(p,center,worldVector(rotation,right).scale(0.54*scale),tick,interval,local);
               CACHE.nanos+=System.nanoTime()-t;
            } else if (p.center==null) return;
         }
         LightField field=p.field;
         field.advance(System.nanoTime(),FxConfig.DRIVE_SMOOTHING_TAU.get());
         double angle=special ? 0 : world.getTimeOfDay(1)*Math.PI*2;
         Vec3 dir=transform(rotation,new Vec3(-Math.sin(angle),Math.cos(angle),0).scale(p.moon?-1:1));
         Vec3 g=transform(rotation,field.gradient);
         int n=0;
         for (LightField.Slot slot:field.slots) {
            var light=slot.light;
            if (light==null || slot.power<0.001F) continue;
            Vec3 d=transform(rotation,slot.position.subtract(center));
            int k=4*n++;
            positions[k]=(float)d.x; positions[k+1]=(float)d.y; positions[k+2]=(float)d.z;
            positions[k+3]=light.radius();
            colors[k]=slot.red*slot.power; colors[k+1]=slot.green*slot.power; colors[k+2]=slot.blue*slot.power;
            // Two independent, smoothed visibility samples packed as exactly representable bytes.
            colors[k+3]=Math.round(255*slot.left)*256+Math.round(255*slot.right);
         }
         GL20.glUniform4fv(lights,positions);
         GL20.glUniform4fv(rgb,colors);
         GL20.glUniform1i(count,n);
         GL20.glUniform1i(body,FxConfig.DRIVE_OCCLUSION.get()?1:0);
         GL20.glUniform4f(sun,(float)dir.x,(float)dir.y,(float)dir.z,field.sun);
         GL20.glUniform3f(gradient,(float)g.x,(float)g.y,(float)g.z);
         GL20.glUniform3f(ambient,field.block,field.sky,p.moon?1:0);
         GL20.glUniform1i(enabled,1);
         log("independent",n);
      }
   }
}
