package net.aaron.justpowers.power.shrine;

import java.util.Iterator;
import net.aaron.justpowers.config.ShrineConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** One outward sweep per cast. Only the scan position survives between bursts. */
public final class DomainTerrain {
    private static final int MAX_PROBES = 4096;
    private static final long WORK_NANOS = 4_000_000L;
    private final Vec3 center;
    private long lastCrumble=Long.MIN_VALUE;
    private final int radius;
    private final int firstY;
    private final Iterable<BlockPos.MutableBlockPos> columns;
    private Iterator<BlockPos.MutableBlockPos> cursor;

    public DomainTerrain(Vec3 center, int radius) {
        this.center = center;
        this.radius = radius;
        // On a slab, the block containing the feet is part of the floor too.
        firstY = (int)Math.ceil(center.y);
        columns = BlockPos.spiralAround(BlockPos.containing(center),radius,Direction.EAST,Direction.SOUTH);
        cursor = columns.iterator();
    }

    public boolean contains(BlockPos pos) {
        return pos.getY()>=firstY && pos.getCenter().distanceToSqr(center)<=radius*radius;
    }

    /** Highest block center in the sphere for this column, or a position below the floor. */
    public int ceiling(int x, int z) {
        double dx=x+0.5-center.x, dz=z+0.5-center.z;
        double remaining=radius*radius-dx*dx-dz*dz;
        return remaining<0 ? firstY-1 : (int)Math.floor(center.y+Math.sqrt(remaining)-0.5);
    }

    void cut(ServerLevel level, ServerPlayer player, double penetration, boolean heavy, long deadline) {
        if (!ShrineConfig.BREAK.get() || !player.mayBuild() || penetration<=0) return;
        int budget=ShrineConfig.BUDGET.get();
        int remaining=heavy ? budget : Math.max(1,budget/2);
        int broken=0, probes=0;
        long stop=Math.min(deadline,System.nanoTime()+WORK_NANOS);
        while (remaining>0 && probes++<MAX_PROBES && System.nanoTime()<stop) {
            if (!cursor.hasNext()) {
                cursor=columns.iterator();
                break;
            }
            var column=cursor.next();
            int x=column.getX(), z=column.getZ();
            int top=ceiling(x,z);
            if (top<firstY) continue;
            var chunk=level.getChunkSource().getChunkNow(x>>4,z>>4);
            if (chunk==null) continue;
            // Heightmaps skip the sky and already-cleared columns, even at radius 150.
            top=Math.min(top,chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x,z));
            int cuts=0;
            for (int y=top; y>=firstY && remaining>0 && cuts<12; y--) {
                if (probes++>=MAX_PROBES || System.nanoTime()>=stop || player.isRemoved()
                        || !player.isAlive() || player.serverLevel()!=level) return;
                BlockPos pos=new BlockPos(x,y,z);
                BlockState state=chunk.getBlockState(pos);
                if (state.isAir() || !contains(pos)) continue;
                int cost=ShrineBlocks.cut(level,player,pos,state,penetration,deadline);
                if (cost==0) continue;
                remaining-=cost;
                cuts++;
                // Sample debris instead of spawning a full vanilla break cloud for each block.
                if (broken++%12==0) ShrineBlocks.fragments(level,pos,state);
                // A single 4.55 s recording covers hundreds of simultaneous breaks.
                if (lastCrumble==Long.MIN_VALUE || System.nanoTime()-lastCrumble>=4_550_000_000L) {
                    lastCrumble=System.nanoTime();
                    ShrineBlocks.crumble(level,pos,0.36F);
                }
            }
        }
    }
}
