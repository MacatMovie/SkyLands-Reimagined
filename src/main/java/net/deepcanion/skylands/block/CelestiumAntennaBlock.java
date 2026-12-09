package net.deepcanion.skylands.block;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/** An ornament with optional connections along its placement axis. It can float freely. */
public final class CelestiumAntennaBlock extends WaterloggedAttachedBlock {
    public static final BooleanProperty BASE_CONNECTED = BooleanProperty.create("base_connected");
    public static final BooleanProperty TIP_CONNECTED = BooleanProperty.create("tip_connected");
    // A solid mounting surface and another antenna require different artwork.
    public static final BooleanProperty BASE_ANTENNA = BooleanProperty.create("base_antenna");
    public CelestiumAntennaBlock(Properties properties, Function<BlockState, VoxelShape> shape) {
        super(properties, shape);
        registerDefaultState(defaultBlockState().setValue(BASE_CONNECTED, true).setValue(TIP_CONNECTED, false).setValue(BASE_ANTENNA, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BASE_CONNECTED, TIP_CONNECTED, BASE_ANTENNA);
    }
    private static Direction base(BlockState state) {
        return switch (state.getValue(FACE)) {
            case FLOOR -> Direction.DOWN;
            case CEILING -> Direction.UP;
            case WALL -> state.getValue(FACING).getOpposite();
        };
    }
    private static boolean alignedAntenna(BlockState neighbor, Direction direction) {
        return neighbor.getBlock() instanceof CelestiumAntennaBlock
                && base(neighbor).getAxis() == direction.getAxis();
    }
    private static boolean connects(LevelReader level, BlockPos neighborPos, BlockState neighbor, Direction direction) {
        if (neighbor.getBlock() instanceof CelestiumAntennaBlock)
            return alignedAntenna(neighbor, direction);
        return neighbor.isFaceSturdy(level, neighborPos, direction.getOpposite());
    }
    private static BlockState refreshConnections(BlockState state, LevelReader level, BlockPos pos) {
        Direction base = base(state);
        Direction tip = base.getOpposite();
        BlockPos basePos = pos.relative(base), tipPos = pos.relative(tip);
        BlockState baseNeighbor = level.getBlockState(basePos), tipNeighbor = level.getBlockState(tipPos);
        return state.setValue(BASE_CONNECTED, connects(level, basePos, baseNeighbor, base))
                .setValue(TIP_CONNECTED, connects(level, tipPos, tipNeighbor, tip))
                .setValue(BASE_ANTENNA, alignedAntenna(baseNeighbor, base));
    }
    // One centered 6x6 prism along the full placement axis for every
    // connection state. Keep the existing collision/outline behavior; only
    // simplify the geometry, not placement, support or rendering.
    private static final VoxelShape SHAPE_X = box(0, 5, 5, 16, 11, 11);
    private static final VoxelShape SHAPE_Y = box(5, 0, 5, 11, 16, 11);
    private static final VoxelShape SHAPE_Z = box(5, 5, 0, 11, 11, 16);

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (base(state).getAxis()) {
            case X -> SHAPE_X;
            case Y -> SHAPE_Y;
            case Z -> SHAPE_Z;
        };
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return refreshConnections(state, context.getLevel(), context.getClickedPos());
    }
    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                               LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        BlockState result = super.updateShape(state, direction, neighbor, level, pos, neighborPos);
        if (!result.is(this)) return result;
        // Refresh both ends on a neighbor change, including old-world default states.
        return refreshConnections(result, level, pos);
    }
}
