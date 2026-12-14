package dev.local.elytraflightfx.client.lighting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import dev.local.elytraflightfx.client.lighting.LightField.Source;

/** Client thread only. One shared 16^3 scan and up to 32 palette probes per game tick. */
public final class SourceCache {
   private record Cell(long tick, List<Source> lights) {}
   private final LinkedHashMap<Long,Cell> cells = new LinkedHashMap<>(64,0.75F,true);
   private final long[] relevant = new long[27];
   private long budgetTick=Long.MIN_VALUE;
   public int reads, probes, rays, pilots, candidates;
   public long nanos;
   public int size() { return cells.size(); }
   public void clear() { cells.clear(); budgetTick=Long.MIN_VALUE; }
   public void unload(int x,int z) {
      cells.keySet().removeIf(k -> SectionPos.x(k)==x && SectionPos.z(k)==z);
   }

   public void budget(long tick) {
      if (tick!=budgetTick) {
         budgetTick=tick;
         reads=probes=rays=pilots=candidates=0;
         nanos=0;
      }
   }

   private static boolean emits(BlockState s) {
      return s.hasDynamicLightEmission() || s.getLightEmission(EmptyBlockGetter.INSTANCE,BlockPos.ZERO)>0;
   }

   private static Source source(BlockState state, BlockPos p, int level, int radius) {
      boolean soul = state.is(Blocks.SOUL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH)
         || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.SOUL_LANTERN) || state.is(Blocks.SOUL_CAMPFIRE);
      boolean warm = state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) || state.is(Blocks.LANTERN)
         || state.is(Blocks.CAMPFIRE) || state.is(Blocks.FIRE) || state.is(Blocks.LAVA);
      return new Source(p.asLong(),Vec3.atCenterOf(p),Math.min(radius,level+1),level/15F,
         soul ? 0.22F : 1, warm ? 0.55F : 0.91F, warm ? 0.24F : 1);
   }

   public void collect(ClientLevel world, Vec3 origin, int radius, long tick, int interval, LightField field) {
      BlockPos center=BlockPos.containing(origin);
      int cx=center.getX()>>4, cy=center.getY()>>4, cz=center.getZ()>>4;
      // Visit the pilot section first. Refresh the oldest eligible non-empty section fairly.
      int length=0;
      long chosen=0, oldest=Long.MAX_VALUE;
      LevelChunkSection pending=null;
      for (int i=-1; i<27; i++) {
         if (i==13) continue;
         int x=cx+(i<0 ? 0 : i%3-1), y=cy+(i<0 ? 0 : i/9-1), z=cz+(i<0 ? 0 : i/3%3-1);
         if (y<world.getMinSection() || y>=world.getMaxSection()) continue;
         double dx=Math.max(0,Math.abs(origin.x-(x*16+8))-8);
         double dy=Math.max(0,Math.abs(origin.y-(y*16+8))-8);
         double dz=Math.max(0,Math.abs(origin.z-(z*16+8))-8);
         if (dx*dx+dy*dy+dz*dz>radius*radius) continue;
         long key=SectionPos.asLong(x,y,z);
         LevelChunk chunk=world.getChunkSource().getChunk(x,z,ChunkStatus.FULL,false);
         if (chunk==null) { cells.remove(key); continue; }
         relevant[length++]=key;
         Cell cell=cells.get(key);
         if (reads==0 && probes<32 && (cell==null || tick-cell.tick>=interval)) {
            LevelChunkSection section=chunk.getSection(world.getSectionIndexFromSectionY(y));
            probes++;
            if (section.hasOnlyAir() || !section.maybeHas(SourceCache::emits)) {
               cell=new Cell(tick,List.of());
               put(key,cell);
            } else if (pending==null || (cell==null ? Long.MIN_VALUE : cell.tick)<oldest) {
               oldest=cell==null ? Long.MIN_VALUE : cell.tick;
               chosen=key;
               pending=section;
            }
         }
      }
      if (pending!=null) {
         int x=SectionPos.x(chosen)*16, y=SectionPos.y(chosen)*16, z=SectionPos.z(chosen)*16;
         BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
         List<Source> found=new ArrayList<>();
         for (int n=0;n<4096;n++) {
            int ix=n&15, iy=n>>8, iz=(n>>4)&15;
            reads++;
            BlockState s=pending.getBlockState(ix,iy,iz);
            if (s.isAir()) continue;
            pos.set(x+ix,y+iy,z+iz);
            int level=s.getLightEmission(world,pos);
            if (level>0) {
               found.add(source(s,pos,level,radius));
               if (found.size()==128) break;
            }
         }
         put(chosen,new Cell(tick,found));
      }
      // Read after refreshing so removed lamps cannot feed a second interval of stale light.
      for (int i=0;i<length;i++) {
         Cell cell=cells.get(relevant[i]);
         if (cell==null || tick-cell.tick>120) continue;
         for (Source s:cell.lights) {
            if (candidates>=4096) return;
            candidates++;
            field.consider(s,origin);
         }
      }
   }

   private void put(long key,Cell value) {
      if (!cells.containsKey(key) && cells.size()>=64) cells.remove(cells.keySet().iterator().next());
      cells.put(key,value);
   }
}
