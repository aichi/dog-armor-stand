package org.skliba.dogarmorstand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class DogArmorStandBlockEntity extends BlockEntity {
    private ItemStack armor = ItemStack.EMPTY;

    public DogArmorStandBlockEntity(BlockPos pos, BlockState state) {
        super(DogArmorStandMod.DOG_ARMOR_STAND_BLOCK_ENTITY, pos, state);
    }

    public boolean hasArmor() {
        return !armor.isEmpty();
    }

    public void setArmor(ItemStack armor) {
        this.armor = armor.copyWithCount(1);
        setChanged();
        updateArmorState(true);
        syncArmorData();
    }

    public ItemStack takeArmor() {
        ItemStack taken = armor;
        armor = ItemStack.EMPTY;
        setChanged();
        updateArmorState(false);
        syncArmorData();
        return taken;
    }

    public ItemStack getArmor() { return armor; }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null && !level.isClientSide() && hasArmor()) {
            // Called for block removal, including loss of support, not for chunk unload.
            ItemStack old = armor;
            armor = ItemStack.EMPTY;
            Containers.dropItemStack(level, pos.getX() + 0.5D, pos.getY() + 0.25D, pos.getZ() + 0.5D, old);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        armor = input.read("armor", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (hasArmor()) {
            output.store("armor", ItemStack.OPTIONAL_CODEC, armor);
        }
    }

    private void updateArmorState(boolean hasArmor) {
        if (level == null || level.isClientSide()) {
            return;
        }

        BlockState state = getBlockState();
        if (!state.is(DogArmorStandMod.DOG_ARMOR_STAND)) {
            return;
        }

        setPartArmorState(worldPosition, state, hasArmor);
    }

    private void syncArmorData() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private void setPartArmorState(BlockPos pos, BlockState state, boolean hasArmor) {
        if (state.getValue(DogArmorStandBlock.HAS_ARMOR) != hasArmor) {
            level.setBlock(pos, state.setValue(DogArmorStandBlock.HAS_ARMOR, hasArmor), 3);
        }
    }
}
