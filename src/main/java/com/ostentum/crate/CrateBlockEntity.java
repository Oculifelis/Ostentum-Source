package com.ostentum.crate;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A crate's block entity. It keeps the id of its pile; the stacks live once per pile in {@link CratePiles}, and as a
 * container (hoppers, pipes, item capabilities) every crate shows the whole pile.
 */
public class CrateBlockEntity extends BlockEntity implements Container {
    long pileId = -1L;

    public CrateBlockEntity(BlockPos pos, BlockState state) {
        super(Crates.CRATE_BE.get(), pos, state);
    }

    public long pileId() {
        return this.pileId;
    }

    /** The pile on the server, or null on the client and while unplaced. */
    public CratePiles.Pile pile() {
        return this.level instanceof ServerLevel server && !this.isRemoved() ? CratePiles.pileAt(server, this.worldPosition) : null;
    }

    void markSaved() {
        super.setChanged();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.pileId = input.getLongOr("pile", -1L);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("pile", this.pileId);
    }

    /** The stacks belong to the pile, so breaking one crate never dumps them all; {@link CratePiles#removed} spills the overflow. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
    }

    @Override
    public int getContainerSize() {
        CratePiles.Pile pile = pile();
        return pile == null ? 0 : pile.getContainerSize();
    }

    @Override
    public boolean isEmpty() {
        CratePiles.Pile pile = pile();
        return pile == null || pile.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        CratePiles.Pile pile = pile();
        return pile == null ? ItemStack.EMPTY : pile.getItem(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        CratePiles.Pile pile = pile();
        return pile == null ? ItemStack.EMPTY : pile.removeItem(slot, count);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        CratePiles.Pile pile = pile();
        return pile == null ? ItemStack.EMPTY : pile.removeItemNoUpdate(slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        CratePiles.Pile pile = pile();
        if (pile != null) {
            pile.setItem(slot, stack);
        }
    }

    @Override
    public void setChanged() {
        super.setChanged();
        CratePiles.Pile pile = pile();
        if (pile != null) {
            pile.setChanged();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    /** Left alone: commands clear a block before replacing it, and one crate must not wipe the whole pile. */
    @Override
    public void clearContent() {
    }
}
