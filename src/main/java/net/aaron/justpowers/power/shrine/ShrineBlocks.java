package net.aaron.justpowers.power.shrine;

import net.aaron.justpowers.sound.PowerSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraftforge.common.ForgeHooks;

/** Shared permission checks for dry, loaded blocks cut by a Shrine skill. */
final class ShrineBlocks {
    static int cut(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state,
                   double penetration, long deadline) {
        if (state.isAir() || penetration<=0 || level.isOutsideBuildHeight(pos)
                || !level.getWorldBorder().isWithinBounds(pos) || state.hasBlockEntity()
                || !state.getFluidState().isEmpty() || state.is(BlockTags.WITHER_IMMUNE)
                || !player.isAlive() || player.isRemoved() || player.serverLevel()!=level
                || !state.canEntityDestroy(level,pos,player)) return 0;
        float hardness=state.getDestroySpeed(level,pos);
        if (hardness<0 || hardness>penetration || !level.mayInteract(player,pos) || !player.mayBuild()) return 0;
        if (ForgeHooks.onBlockBreakEvent(level,player.gameMode.getGameModeForPlayer(),player,pos)<0
                || level.getBlockState(pos)!=state || System.nanoTime()>=deadline || !player.isAlive()
                || player.isRemoved() || player.serverLevel()!=level || !player.mayBuild()) return 0;
        // Match destroyBlock(false) for dry blocks, omitting its per-block sound/particle packet.
        if (!level.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL,16)) return 0;
        level.gameEvent(GameEvent.BLOCK_DESTROY,pos,GameEvent.Context.of(player,state));
        return hardness>=3 ? 2 : 1;
    }

    static void crumble(ServerLevel level, BlockPos pos, float gain) {
        level.playSound(null,pos,PowerSounds.DESTROYED_BLOCK.get(),SoundSource.BLOCKS,gain,1F);
    }

    static void fragments(ServerLevel level, BlockPos pos, BlockState state) {
        double x=pos.getX()+0.5, y=pos.getY()+0.55, z=pos.getZ()+0.5;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,state),x,y,z,6,0.36,0.18,0.36,0.29);
        level.sendParticles(DustParticleOptions.REDSTONE,x,y,z,3,0.5,0.25,0.5,0.06);
        level.sendParticles(ParticleTypes.ASH,x,y,z,2,0.32,0.18,0.32,0.1);
    }
}
