package com.universium.webcraft.quests;

import com.universium.webcraft.api.RegisterWebCraftModulesEvent;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;

import java.util.Map;

public final class WebCraftQuestsMod {
    public static final String MOD_ID = "webcraft_quests";

    public WebCraftQuestsMod(IEventBus modBus) {
        modBus.addListener(RegisterWebCraftModulesEvent.class, this::register);
    }

    private void register(RegisterWebCraftModulesEvent event) {
        event.register(Identifier.fromNamespaceAndPath(MOD_ID, "quests"),
                Map.of("data", new QuestDataRoute(FtbQuestReader::capture)));
    }
}
