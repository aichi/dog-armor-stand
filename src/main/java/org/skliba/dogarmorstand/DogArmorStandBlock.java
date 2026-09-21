package org.skliba.dogarmorstand;

import com.mojang.serialization.MapCodec;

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
    public static final MapCodec<DogArmorStandBlock> CODEC = simpleCodec(DogArmorStandBlock::new);
    public static final BooleanProperty FRONT = BooleanProperty.create("front");
    public static final BooleanProperty HAS_ARMOR = BooleanProperty.create("has_armor");

    private static final VoxelShape BASE_SHAPE = Shapes.or(
            box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0),
            box(6.5, 3.0, 1.0, 9.5, 12.0, 16.0));
    private static final VoxelShape FRONT_SHAPE = Shapes.or(
            box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0),
            box(4.0, 3.0, 3.0, 12.0, 16.0, 16.0));

    public DogArmorStandBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(FRONT, false)
                .setValue(HAS_ARMOR, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        Level level = context.getLevel();
        BlockPos basePos = context.getClickedPos();
        BlockPos frontPos = basePos.relative(facing);
        if (!level.getBlockState(frontPos).canBeReplaced(context) || !canStandOn(level, basePos) || !canStandOn(level, frontPos)) {
            return null;
        }

        return defaultBlockState()
                .setValue(FACING, facing)
                .setValue(FRONT, false)
                .setValue(HAS_ARMOR, false);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        if (!level.isClientSide()) {
            level.setBlock(pos.relative(state.getValue(FACING)), state.setValue(FRONT, true), UPDATE_ALL);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.player.Player player) {
        if (!level.isClientSide()) {
            BlockPos basePos = basePos(pos, state);
            if (level.getBlockEntity(basePos) instanceof DogArmorStandBlockEntity standBlockEntity) {
                standBlockEntity.dropArmor(level, basePos);
            }

            BlockPos otherPos = otherPartPos(pos, state);
            BlockState otherState = level.getBlockState(otherPos);
            if (otherState.is(this) && otherState.getValue(FRONT) != state.getValue(FRONT)) {
                level.destroyBlock(otherPos, false);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canStandOn(level, pos);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FRONT) ? FRONT_SHAPE : BASE_SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(FRONT) ? null : new DogArmorStandBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (stack.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (stack.getItem() != Items.WOLF_ARMOR) {
            return InteractionResult.PASS;
        }

        BlockPos basePos = basePos(pos, state);
        if (!(level.getBlockEntity(basePos) instanceof DogArmorStandBlockEntity standBlockEntity) || standBlockEntity.hasArmor()) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide()) {
            standBlockEntity.setArmor(stack.copyWithCount(1));
            if (!player.isCreative()) {
                stack.shrink(1);
            }
        }

        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        BlockPos basePos = basePos(pos, state);
        if (!(level.getBlockEntity(basePos) instanceof DogArmorStandBlockEntity standBlockEntity) || !standBlockEntity.hasArmor()) {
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

    private static BlockPos otherPartPos(BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        return state.getValue(FRONT) ? pos.relative(facing.getOpposite()) : pos.relative(facing);
    }

    private static BlockPos basePos(BlockPos pos, BlockState state) {
        return state.getValue(FRONT) ? pos.relative(state.getValue(FACING).getOpposite()) : pos;
    }

    private static boolean canStandOn(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }
}
