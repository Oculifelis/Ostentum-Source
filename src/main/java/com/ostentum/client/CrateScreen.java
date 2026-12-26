package com.ostentum.client;

import com.ostentum.Ostentum;
import com.ostentum.crate.CrateMenu;
import com.ostentum.crate.Crates;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** The crate screen: a six-row chest screen with page buttons above the top right corner. */
@EventBusSubscriber(modid = Ostentum.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public class CrateScreen extends ContainerScreen {
    private final CrateMenu crate;
    private Button back;
    private Button label;
    private Button next;

    public CrateScreen(CrateMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.crate = menu;
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.<net.minecraft.world.inventory.ChestMenu, CrateScreen>register(Crates.MENU.get(), (menu, inventory, title) -> new CrateScreen((CrateMenu) menu, inventory, title));
    }

    @Override
    protected void init() {
        super.init();
        int right = this.leftPos + this.imageWidth;
        int top = this.topPos - 14;
        this.back = this.addRenderableWidget(Button.builder(Component.literal("<"), b -> press(0)).bounds(right - 62, top, 14, 13).build());
        this.label = this.addRenderableWidget(Button.builder(Component.empty(), b -> { }).bounds(right - 47, top, 32, 13).build());
        this.label.active = false;
        this.next = this.addRenderableWidget(Button.builder(Component.literal(">"), b -> press(1)).bounds(right - 14, top, 14, 13).build());
        update();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        update();
    }

    private void update() {
        if (this.label == null) {
            return;
        }
        int pages = this.crate.pages();
        int page = Math.min(this.crate.page(), pages - 1) + 1;
        boolean many = pages > 1;
        this.back.visible = many;
        this.next.visible = many;
        this.label.visible = many;
        this.back.active = page > 1;
        this.next.active = page < pages;
        this.label.setMessage(Component.literal(page + "/" + pages));
    }

    private void press(int button) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.crate.containerId, button);
        }
    }
}
