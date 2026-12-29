package com.universium.webcraft.essentials;

import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

import com.universium.webcraft.quests.WebCraftQuestsMod;

/** Calls that differ between the 26.x versions. */
public final class EssentialsCompat {
    private EssentialsCompat() {}

    static void registerQuests(IEventBus modBus) {
        if (available("ftbquests", "26.1.2.10") && available("ftbteams", "26.1.2.5")
                && available("ftblibrary", "26.1.2.12")) {
            new WebCraftQuestsMod(modBus);
        }
    }

    private static boolean available(String id, String minimum) {
        return ModList.get().getModContainerById(id)
                .map(mod -> mod.getModInfo().getVersion().compareTo(new DefaultArtifactVersion(minimum)) >= 0)
                .orElse(false);
    }

    public static Component title(DisplayInfo display) {
        return display.getTitle();
    }

    public static Component description(DisplayInfo display) {
        return display.getDescription();
    }

    public static String frame(DisplayInfo display) {
        return display.getType().getSerializedName();
    }

    public static Identifier iconId(DisplayInfo display) {
        return display.getIcon().item().unwrapKey().map(key -> key.identifier()).orElse(null);
    }

    public static boolean hidden(DisplayInfo display) {
        return display.isHidden();
    }

    public static float x(AdvancementNode node, DisplayInfo display) {
        return display.getX();
    }

    public static float y(AdvancementNode node, DisplayInfo display) {
        return display.getY();
    }

    public static long clockTicks(ServerLevel level, Holder<WorldClock> clock) {
        return level.clockManager().getTotalTicks(clock);
    }
}
