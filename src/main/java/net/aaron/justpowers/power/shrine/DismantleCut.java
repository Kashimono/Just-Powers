package net.aaron.justpowers.power.shrine;

import java.util.function.Predicate;
import net.aaron.justpowers.config.ShrineConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** A one-block-wide incision in the local coordinates of the struck face. */
public record DismantleCut(BlockPos center, Direction face, BlockPos step, int halfWidth, int depth) {
    public enum Angle { HORIZONTAL, VERTICAL, RISING, FALLING }

    public static DismantleCut onFace(BlockPos center, Direction face, Direction facing, Angle angle,
                                        int halfWidth, int depth) {
        boolean flat=face.getAxis().isVertical();
        Direction across=flat ? facing.getClockWise() : face.getCounterClockWise();
        Direction up=flat ? facing : Direction.UP;
        BlockPos right=BlockPos.ZERO.relative(across);
        BlockPos vertical=BlockPos.ZERO.relative(up);
        BlockPos step=switch (angle) {
            case HORIZONTAL -> right;
            case VERTICAL -> vertical;
            case RISING -> right.offset(vertical);
            case FALLING -> right.subtract(vertical);
        };
        return new DismantleCut(center,face,step,halfWidth,depth);
    }

    public Vec3 axis() { return Vec3.atLowerCornerOf(step).normalize(); }
    public double span() { return (halfWidth+0.5)*Vec3.atLowerCornerOf(step).length(); }

    /** A blocked center cancels the cut. Each side stops at a gap or a protected surface. */
    public boolean carve(Predicate<BlockPos> remove) {
        if (!lane(0,remove)) return false;
        for (int sign=-1;sign<=1;sign+=2) {
            for (int i=1;i<=halfWidth;i++) {
                if (!lane(sign*i,remove)) break;
            }
        }
        return true;
    }

    private boolean lane(int offset, Predicate<BlockPos> remove) {
        BlockPos surface=center.offset(step.multiply(offset));
        if (!remove.test(surface)) return false;
        int limit=Math.max(1,depth-Math.abs(offset));
        for (int i=1;i<limit;i++) {
            if (!remove.test(surface.relative(face.getOpposite(),i))) break;
        }
        return true;
    }

    void apply(ServerPlayer player) {
        if (!ShrineConfig.ARC_BREAK.get() || !player.mayBuild()) return;
        var level=player.serverLevel();
        double hardness=ShrineConfig.ARC_HARDNESS.get();
        boolean broken=carve(pos -> {
            if (level.isOutsideBuildHeight(pos)) return false;
            var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
            if (chunk==null) return false;
            var state=chunk.getBlockState(pos);
            if (ShrineBlocks.cut(level,player,pos,state,hardness,Long.MAX_VALUE)==0) return false;
            if (pos.get(face.getAxis())==center.get(face.getAxis())) ShrineBlocks.fragments(level,pos,state);
            return true;
        });
        if (broken) ShrineBlocks.crumble(level,center,0.68F);
    }
}
