package net.deepcanion.skylands.block;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Delicate, directional ice spikes; retains all original state properties. */
public final class IceSpikesBlock extends WaterloggedAttachedBlock implements Fallable {
    public IceSpikesBlock(Properties properties, Function<BlockState, VoxelShape> shape) { super(properties, shape); }
    private static Direction support(BlockState state) {
        return switch (state.getValue(FACE)) {
            case FLOOR -> Direction.DOWN;
            case CEILING -> Direction.UP;
            case WALL -> state.getValue(FACING).getOpposite();
        };
    }
    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction direction = support(state);
        BlockPos at = pos.relative(direction);
        return level.getBlockState(at).isFaceSturdy(level, at, direction.getOpposite());
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState candidate = super.getStateForPlacement(context);
        return candidate.canSurvive(context.getLevel(), context.getClickedPos()) ? candidate : null;
    }
    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == support(state) && !state.canSurvive(level, pos)) level.scheduleTick(pos, this, 1);
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.canSurvive(level, pos)) return;
        if (state.getValue(FACE) == AttachFace.CEILING) {
            FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, state);
            falling.setHurtsEntities(2.0F, 40);
            falling.disableDrop();
        } else {
            level.destroyBlock(pos, false);
        }
    }
    @Override public DamageSource getFallDamageSource(Entity entity) { return entity.damageSources().fallingStalactite(entity); }
    @Override public void onBrokenAfterFall(Level level, BlockPos pos, FallingBlockEntity entity) {
        level.levelEvent(2001, pos, net.minecraft.world.level.block.Block.getId(defaultBlockState()));
    }
    @Override public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float distance) {
        if (state.getValue(FACE) == AttachFace.FLOOR) entity.causeFallDamage(distance + 2.0F, 2.0F, level.damageSources().stalagmite());
        else super.fallOn(level, state, pos, entity, distance);
    }
}
