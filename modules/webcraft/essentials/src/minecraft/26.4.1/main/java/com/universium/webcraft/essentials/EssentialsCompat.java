package com.universium.webcraft.essentials;

import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClock;
import net.neoforged.bus.api.IEventBus;

/** Calls that differ between the 26.x versions. */
public final class EssentialsCompat {
    private EssentialsCompat() {}

    /** FTB publishes no build for this Minecraft version yet, so there are no quests to publish. */
    static void registerQuests(IEventBus modBus) {}

    public static Component title(DisplayInfo display) {
        return display.title();
    }

    public static Component description(DisplayInfo display) {
        return display.description();
    }

    public static String frame(DisplayInfo display) {
        return display.type().getSerializedName();
    }

    public static Identifier iconId(DisplayInfo display) {
        return display.icon().item().unwrapKey().map(key -> key.identifier()).orElse(null);
    }

    public static boolean hidden(DisplayInfo display) {
        return display.hidden();
    }

    public static float x(AdvancementNode node, DisplayInfo display) {
        return node.x();
    }

    public static float y(AdvancementNode node, DisplayInfo display) {
        return node.y();
    }

    public static long clockTicks(ServerLevel level, Holder<WorldClock> clock) {
        return level.clockManager().getInstance(clock).totalTicks();
    }
}
