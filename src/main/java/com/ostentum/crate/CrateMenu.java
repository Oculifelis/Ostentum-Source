package com.ostentum.crate;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The crate screen's menu: a six-row chest view onto one page of the pile. Buttons 0 and 1 turn the page; shift-clicking
 * from the player's inventory fills the whole pile, not only the page on show.
 */
public class CrateMenu extends ChestMenu {
    public static final int ROWS = 6;
    public static final int PAGE = ROWS * 9;

    private final CrateBlockEntity crate;
    private final ContainerData data;
    private int page;

    /** Client side. */
    public CrateMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(PAGE), null, new SimpleContainerData(3));
    }

    /** Server side. */
    public CrateMenu(int id, Inventory inventory, CrateBlockEntity crate) {
        this(id, inventory, new PageView(crate), crate, null);
    }

    private CrateMenu(int id, Inventory inventory, Container view, CrateBlockEntity crate, ContainerData clientData) {
        super(Crates.MENU.get(), id, inventory, view, ROWS);
        this.crate = crate;
        if (view instanceof PageView pageView) {
            pageView.menu = this;
        }
        for (int i = 0; i < PAGE; i++) {
            Slot old = this.slots.get(i);
            PageSlot slot = new PageSlot(view, i, old.x, old.y);
            slot.index = i;
            this.slots.set(i, slot);
        }
        this.data = clientData != null ? clientData : new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> CrateMenu.this.page;
                    case 1 -> pages(pileSize());
                    default -> pileSize();
                };
            }

            @Override
            public void set(int index, int value) {
                if (index == 0) {
                    CrateMenu.this.page = value;
                }
            }

            @Override
            public int getCount() {
                return 3;
            }
        };
        this.addDataSlots(this.data);
    }

    private int pileSize() {
        return this.crate == null ? 0 : this.crate.getContainerSize();
    }

    private static int pages(int size) {
        return Math.max(1, (size + PAGE - 1) / PAGE);
    }

    public int page() {
        return this.data.get(0);
    }

    public int pages() {
        return Math.max(1, this.data.get(1));
    }

    public int size() {
        return this.data.get(2);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        int pages = pages(pileSize());
        if (id == 0) {
            this.page = Math.max(0, Math.min(this.page, pages - 1) - 1);
            return true;
        }
        if (id == 1) {
            this.page = Math.min(pages - 1, this.page + 1);
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= PAGE && this.crate != null && index < this.slots.size()) {
            Slot slot = this.slots.get(index);
            if (slot.hasItem()) {
                ItemStack rest = CratePiles.insert(this.crate, slot.getItem());
                slot.setByPlayer(rest);
                slot.setChanged();
            }
            return ItemStack.EMPTY;
        }
        return super.quickMoveStack(player, index);
    }

    /** The page on show, as a 54-slot container over the pile. */
    private static final class PageView implements Container {
        private final CrateBlockEntity crate;
        CrateMenu menu;

        PageView(CrateBlockEntity crate) {
            this.crate = crate;
        }

        private int at(int slot) {
            return (this.menu == null ? 0 : this.menu.page) * PAGE + slot;
        }

        private boolean inside(int slot) {
            return at(slot) < this.crate.getContainerSize();
        }

        @Override
        public int getContainerSize() {
            return PAGE;
        }

        @Override
        public boolean isEmpty() {
            return this.crate.isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            return inside(slot) ? this.crate.getItem(at(slot)) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItem(int slot, int count) {
            return inside(slot) ? this.crate.removeItem(at(slot), count) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return inside(slot) ? this.crate.removeItemNoUpdate(at(slot)) : ItemStack.EMPTY;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (inside(slot)) {
                this.crate.setItem(at(slot), stack);
            }
        }

        @Override
        public void setChanged() {
            this.crate.setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return this.crate.stillValid(player);
        }

        @Override
        public void clearContent() {
        }
    }

    /** A crate slot that exists only while the pile reaches it on the current page. */
    private final class PageSlot extends Slot {
        PageSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean isActive() {
            return page() * PAGE + this.getContainerSlot() < size();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return isActive();
        }

        @Override
        public boolean mayPickup(Player player) {
            return isActive();
        }
    }
}
