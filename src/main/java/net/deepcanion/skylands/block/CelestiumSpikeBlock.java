package net.deepcanion.skylands.block;

import java.util.function.Function;
import net.deepcanion.skylands.entity.RisingCelestiumSpikeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.tags.BlockTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * All four Celestium spike variants share these support rules, without changing
 * the unrelated crystal vines or other decorative spikes.
 *
 * Floor spikes are buoyant: removing their supporting block launches the spike
 * upwards. Ceiling spikes also rise, then try to attach to the next solid ceiling.
 */
public final class CelestiumSpikeBlock extends WaterloggedAttachedBlock {
    public enum Segment implements StringRepresentable {
        SINGLE, BASE, MIDDLE, TIP;
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    public static final EnumProperty<Segment> SEGMENT = EnumProperty.create("segment", Segment.class);

    public CelestiumSpikeBlock(Properties properties, Function<BlockState, VoxelShape> shape) {
        super(properties.offsetType(OffsetType.XZ).dynamicShape(), shape);
        registerDefaultState(defaultBlockState().setValue(SEGMENT, Segment.SINGLE));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SEGMENT);
    }

    private static Direction towardSupport(BlockState state) {
        return state.getValue(FACE) == AttachFace.CEILING ? Direction.UP : Direction.DOWN;
    }

    private boolean sameChain(BlockState state, BlockState other) {
        return other.is(this) && state.getValue(FACE) != AttachFace.WALL
                && other.getValue(FACE) == state.getValue(FACE);
    }

    public BlockState refreshSegment(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(FACE) == AttachFace.WALL) return state.setValue(SEGMENT, Segment.SINGLE);
        Direction support = towardSupport(state);
        boolean root = sameChain(state, level.getBlockState(pos.relative(support)));
        boolean extension = sameChain(state, level.getBlockState(pos.relative(support.getOpposite())));
        return state.setValue(SEGMENT, root ? (extension ? Segment.MIDDLE : Segment.TIP)
                : (extension ? Segment.BASE : Segment.SINGLE));
    }

    @Override protected float getMaxHorizontalOffset() { return 0.125F; }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape;
        if (state.getValue(FACE) == AttachFace.WALL) shape = super.getShape(state, level, pos, context);
        else shape = switch (state.getValue(SEGMENT)) {
            case SINGLE, BASE -> box(3.5, 0, 3.5, 12.5, 16, 12.5);
            case MIDDLE -> box(5, 0, 5, 11, 16, 11);
            case TIP -> box(5.5, 0, 5.5, 10.5, 16, 10.5);
        };
        var offset = state.getOffset(level, pos);
        return shape.move(offset.x, offset.y, offset.z);
    }

    @Override public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float distance) {
        if (state.getValue(FACE) == AttachFace.FLOOR && !sameChain(state, level.getBlockState(pos.above()))) {
            // Same fall-distance bonus and multiplier as vanilla pointed dripstone.
            entity.causeFallDamage(distance + 2.0F, 2.0F, level.damageSources().stalagmite());
        } else super.fallOn(level, state, pos, entity, distance);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Vertical placement only; same-variant spikes can extend in their own direction.
        if (context.getClickedFace().getAxis() != Direction.Axis.Y) return null;
        BlockState candidate = super.getStateForPlacement(context);
        if (candidate == null || !candidate.canSurvive(context.getLevel(), context.getClickedPos())) return null;
        BlockState root = context.getLevel().getBlockState(context.getClickedPos().relative(towardSupport(candidate)));
        if (sameChain(candidate, root)) candidate = candidate.setValue(FACING, root.getValue(FACING));
        return refreshSegment(candidate, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        AttachFace face = state.getValue(FACE);
        if (face == AttachFace.WALL) return false; // old saves can still contain this orientation
        BlockPos support = face == AttachFace.CEILING ? pos.above() : pos.below();
        // Same-direction, same-variant segments transmit support; no opposing chains or loops.
        BlockState supportState = level.getBlockState(support);
        return sameChain(state, supportState) || supportState.isCollisionShapeFullBlock(level, support) || supportState.is(BlockTags.WALLS);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        BlockState result = super.updateShape(state, direction, neighbor, level, pos, neighborPos);
        Direction supportDirection = state.getValue(FACE) == AttachFace.CEILING
                ? Direction.UP : Direction.DOWN;
        if ((direction == supportDirection || state.getValue(FACE) == AttachFace.WALL)
                && !state.canSurvive(level, pos)) {
            // Defer to the normal block-tick stage: never spawn entities directly
            // from neighbor updates, worldgen placement or client rendering.
            level.scheduleTick(pos, this, 1);
            // Keep the spike block alive until the scheduled rise. Returning AIR
            // here would bypass the entity conversion for thin wall supports.
            return state;
        }
        return direction.getAxis() == Direction.Axis.Y && result.is(this) ? refreshSegment(result, level, pos) : result;
    }

    @Override
    protected void neighborChanged(BlockState state, net.minecraft.world.level.Level level,
            BlockPos pos, Block block, BlockPos fromPos, boolean moved) {
        super.neighborChanged(state, level, pos, block, fromPos, moved);
        // Some wall blocks issue a neighbor notification without an updateShape
        // callback. Both paths must schedule the same rising conversion.
        if (!level.isClientSide() && !state.canSurvive(level, pos))
            level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.getBlockState(pos).is(this) || state.canSurvive(level, pos)) return;
        if (state.getValue(FACE) == AttachFace.FLOOR || state.getValue(FACE) == AttachFace.CEILING) {
            // Remove the source block first to avoid duplication. Retain water if
            // the original spike occupied a waterlogged position.
            if (level.setBlock(pos, state.getFluidState().createLegacyBlock(), Block.UPDATE_ALL)) {
                if (!RisingCelestiumSpikeEntity.spawn(level, pos, state.setValue(SEGMENT, Segment.SINGLE))) {
                    // A protection mod may cancel entity creation. Preserve the
                    // source rather than silently deleting it; only restore if
                    // no other block was placed during the spawn callback.
                    if (level.getBlockState(pos).equals(state.getFluidState().createLegacyBlock()))
                        level.setBlock(pos, refreshSegment(state, level, pos), Block.UPDATE_ALL);
                }
            }
        } else {
            // Only legacy wall-mounted spikes drop: this old orientation is no longer placeable.
            level.destroyBlock(pos, true);
        }
    }
}
