package com.universium.webcraft.loader.fml;

import com.universium.webcraft.loader.neoforgespi.language.ForgeMods;
import com.universium.webcraft.loader.neoforgespi.language.IModInfo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The installed mods as Forge knows them. */
public final class ModList {
    private static final ModList INSTANCE = new ModList();
    private final Map<String, ModContainer> containers = new LinkedHashMap<>();

    public static ModList get() {
        return INSTANCE;
    }

    public boolean isLoaded(String id) {
        return net.minecraftforge.fml.ModList.isLoaded(id);
    }

    public synchronized Optional<ModContainer> getModContainerById(String id) {
        if (!isLoaded(id)) return Optional.empty();
        return Optional.of(containers.computeIfAbsent(id, ModContainer::new));
    }

    synchronized List<ModContainer> containers() {
        return List.copyOf(containers.values());
    }

    public List<IModInfo> getMods() {
        return ForgeMods.all();
    }

    IModInfo info(String id) {
        return getMods().stream().filter(mod -> mod.getModId().equals(id)).findFirst().orElseThrow();
    }
}
