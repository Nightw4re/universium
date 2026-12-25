package com.universium.webcraft.quests;

import com.universium.webcraft.api.RegisterWebCraftModulesEvent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;

import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class WebCraftQuestsMod {
    public static final String MOD_ID = "webcraft_quests";

    public WebCraftQuestsMod(IEventBus modBus) {
        modBus.addListener(this::register);
    }

    /** Counts visible quests by effective team for the supplied players on the game thread. */
    public static Map<UUID, Integer> completedCounts(MinecraftServer server, List<UUID> players) {
        return FtbQuestReader.completedCounts(server, players);
    }

    private void register(RegisterWebCraftModulesEvent event) {
        event.register(ResourceLocation.fromNamespaceAndPath(MOD_ID, "quests"),
                Map.of("data", new QuestDataRoute(FtbQuestReader::capture)));
    }
}
