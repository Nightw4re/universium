package com.universium.astrafabrica.client;

import com.universium.astrafabrica.archive.ArchiveMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

/** The archive's window: a page of cards, arrows between the pages and a button for whom it serves. */
public class ArchiveScreen extends OpenSheet<ArchiveMenu> {
    private static final int WIDTH = 176;
    private static final int HEIGHT = 200;

    private Button sharing;

    public ArchiveScreen(ArchiveMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        for (int step = 0; step < 2; step++) {
            int button = step;
            addRenderableWidget(Button.builder(Component.literal(step == 0 ? "<" : ">"), pressed -> press(button))
                    .bounds(leftPos + (step == 0 ? 8 : 42), topPos + 19, 14, 14).build());
        }
        sharing = addRenderableWidget(Button.builder(label(), pressed -> press(2))
                .bounds(leftPos + 62, topPos + 19, 106, 14).build());
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    private Component label() {
        return Component.translatable("astrafabrica.archive.sharing." + menu.sharing().name().toLowerCase(Locale.ROOT));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        sharing.setMessage(label());
    }

    @Override
    protected void written(GuiGraphicsExtractor graphics) {
        line(graphics, title, 8, 7);
        line(graphics, Component.literal(menu.page() + 1 + "/" + ArchiveMenu.PAGES), 25, 22);
    }

    /** Whether the window is on the screen with its slots and its button's words within it. */
    public boolean framed() {
        return leftPos >= 0 && topPos >= 0 && leftPos + imageWidth <= width && topPos + imageHeight <= height
                && menu.slots.stream().allMatch(slot -> slot.x > 0 && slot.y > 0 && slot.x + 17 < imageWidth
                        && slot.y + 17 < imageHeight)
                && font.width(label()) <= sharing.getWidth();
    }
}
