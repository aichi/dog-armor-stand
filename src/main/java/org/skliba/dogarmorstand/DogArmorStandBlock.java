package org.skliba.dogarmorstand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class DogArmorStandBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty FRONT = BooleanProperty.create("front");
    public static final BooleanProperty HAS_ARMOR = BooleanProperty.create("has_armor");

    private static final java.util.Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
            box(0.0, 0.0, 0.0, 16.0, 2.0, 16.0),
            box(5.5, 3.0, 3.0, 7.5, 11.0, 5.0),
            box(8.5, 3.0, 3.0, 10.5, 11.0, 5.0),
            box(5.5, 3.0, 14.0, 7.5, 11.0, 16.0),
            box(8.5, 3.0, 14.0, 10.5, 11.0, 16.0),
            box(4.0, 8.0, 5.0, 12.0, 14.0, 14.0),
            box(7.0, 12.0, 4.0, 9.0, 16.0, 7.0),
            box(5.0, 11.0, 1.0, 11.0, 17.0, 5.0),
            box(6.0, 12.0, 0.0, 10.0, 15.0, 1.0),
            box(7.0, 8.0, 13.0, 9.0, 16.0, 15.0)));

    public DogArmorStandBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(FRONT, false)
                .setValue(HAS_ARMOR, false));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        Level level = context.getLevel();
        BlockPos basePos = context.getClickedPos();
        if (!canStandOn(level, basePos)) {
            return null;
        }

        return defaultBlockState()
                .setValue(FACING, facing)
                .setValue(FRONT, false)
                .setValue(HAS_ARMOR, false);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
                                     BlockPos pos, Direction direction, BlockPos neighborPos,
                                     BlockState neighbor, RandomSource random) {
        if (direction == Direction.DOWN && !canStandOn(level, pos)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canStandOn(level, pos);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // Keep the selection outline clean; SHAPE has many separate cuboids
        // for collision, and Minecraft outlines every edge of each cuboid.
        return Shapes.block();
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DogArmorStandBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (stack.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!(level.getBlockEntity(pos) instanceof DogArmorStandBlockEntity standBlockEntity)
                || Stand.action(standBlockEntity.hasArmor(), stack.getItem() == Items.WOLF_ARMOR, false) != Stand.Action.INSERT) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide()) {
            standBlockEntity.setArmor(stack);
            if (!player.isCreative()) {
                stack.shrink(1);
            }
        }

        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!(level.getBlockEntity(pos) instanceof DogArmorStandBlockEntity standBlockEntity)
                || Stand.action(standBlockEntity.hasArmor(), false, player.getMainHandItem().isEmpty()) != Stand.Action.TAKE) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide()) {
            ItemStack armor = standBlockEntity.takeArmor();
            if (!player.addItem(armor)) {
                Containers.dropItemStack(level, player.getX(), player.getY(), player.getZ(), armor);
            }
        }

        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(FACING, FRONT, HAS_ARMOR);
    }

    private static boolean canStandOn(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }
}
