package com.universium.astranavis.client;

import com.universium.astrafabrica.client.OpenSheet;
import com.universium.astranavis.menu.UpgradeMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** The window of a module with its two cards. */
public class UpgradeScreen extends OpenSheet<UpgradeMenu> {
    private static final String[] KINDS = {"thrust", "torque", "force", "mass"};

    public UpgradeScreen(UpgradeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, UpgradeMenu.WIDTH, UpgradeMenu.HEIGHT);
    }

    @Override
    protected void written(GuiGraphicsExtractor graphics) {
        line(graphics, title, 8, 7);
        line(graphics, say("strength"), 30, UpgradeMenu.CARDS_Y + 4);
        line(graphics, say("efficiency"), 30, UpgradeMenu.CARDS_Y + 24);
        int kind = Math.floorMod(menu.get(UpgradeMenu.KIND), KINDS.length);
        line(graphics, say(KINDS[kind], menu.wide(UpgradeMenu.MAIN)), 8, 60);
        if (kind == UpgradeMenu.ENGINE) {
            line(graphics, say("hover", menu.wide(UpgradeMenu.UPRIGHT)), 8, 70);
            line(graphics, say("speed", menu.get(UpgradeMenu.SPEED)), 8, 80);
        }
        line(graphics, say("power", menu.wide(UpgradeMenu.POWER)), 90, UpgradeMenu.CARDS_Y + 24);
    }

    private static Component say(String key, Object... values) {
        return Component.translatable("astranavis.upgrade." + key, values);
    }
}
