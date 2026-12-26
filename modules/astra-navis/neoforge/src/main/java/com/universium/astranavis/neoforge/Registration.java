package com.universium.astranavis.neoforge;

import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.Content;
import com.universium.astranavis.Registrar;
import com.universium.astranavis.Setup;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers through the deferred registers of NeoForge. */
final class Registration implements Registrar {
    private final Map<ResourceKey<?>, DeferredRegister<?>> registers = new LinkedHashMap<>();

    static void register(IEventBus modBus) {
        Registration registration = new Registration();
        Setup.register(registration);
        // The reactors of earlier builds turn into energy interfaces, so that ships built with them keep their blocks.
        for (ResourceKey<?> kind : List.of(Registries.BLOCK, Registries.ITEM)) {
            for (String gone : new String[] {"reactor", "heavy_reactor"}) {
                registration.registers.get(kind).addAlias(Content.id(gone), Content.id("energy_interface"));
            }
        }
        registration.registers.values().forEach(register -> register.register(modBus));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <R, T extends R> Supplier<T> add(ResourceKey<Registry<R>> registry, String name,
                                            Function<ResourceKey<R>, T> create) {
        DeferredRegister<R> register = (DeferredRegister<R>) registers.computeIfAbsent(registry,
                key -> DeferredRegister.create(registry, AstraNavis.MOD_ID));
        var holder = register.register(name, id -> create.apply(ResourceKey.create(registry, id)));
        return holder::get;
    }

    @Override
    public CreativeModeTab tab(Component title, Supplier<ItemStack> icon, List<Supplier<? extends Item>> items) {
        return CreativeModeTab.builder().title(title).icon(icon)
                .displayItems((parameters, output) -> items.forEach(entry -> output.accept(entry.get())))
                .build();
    }
}
