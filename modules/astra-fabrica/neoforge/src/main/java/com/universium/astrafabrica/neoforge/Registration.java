package com.universium.astrafabrica.neoforge;

import com.universium.astrafabrica.tech.TechnologyCard;
import com.universium.astrafabrica.fluid.FluidKind;
import net.minecraft.world.level.material.Fluid;
import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.Registrar;
import com.universium.astrafabrica.Setup;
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
        registration.fluids.prepare(registration);
        Setup.register(registration);
        Content.FROM_NAVIS.forEach((old, now) -> {
            for (ResourceKey<?> kind : List.of(Registries.BLOCK, Registries.ITEM)) {
                registration.registers.get(kind).addAlias(Content.navisId(old), Content.id(now));
            }
        });
        Content.ITEMS_FROM_NAVIS.forEach((old, now) ->
                registration.registers.get(Registries.ITEM).addAlias(Content.navisId(old), Content.id(now)));
        registration.registers.get(Registries.BLOCK_ENTITY_TYPE)
                .addAlias(Content.navisId("energy_interface"), Content.id("energy_interface"));
        registration.registers.get(Registries.BLOCK_ENTITY_TYPE)
                .addAlias(Content.navisId("ammunition_store"), Content.id("ammunition_store"));
        registration.registers.values().forEach(register -> register.register(modBus));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <R, T extends R> Supplier<T> add(ResourceKey<Registry<R>> registry, String name,
                                            Function<ResourceKey<R>, T> create) {
        DeferredRegister<R> register = (DeferredRegister<R>) registers.computeIfAbsent(registry,
                key -> DeferredRegister.create(registry, AstraFabrica.MOD_ID));
        var holder = register.register(name, id -> create.apply(ResourceKey.create(registry, id)));
        return holder::get;
    }

    private final NeoFluids fluids = new NeoFluids();

    /** A fluid is made differently by each version of the loader, see {@link NeoFluids}. */
    @Override
    public Fluid fluid(FluidKind kind, Supplier<Item> bucket) {
        return fluids.create(kind, bucket);
    }

    @Override
    public CreativeModeTab tab(Component title, Supplier<ItemStack> icon, List<Supplier<? extends Item>> items) {
        return CreativeModeTab.builder().title(title).icon(icon)
                .displayItems((parameters, output) -> items.forEach(entry -> TechnologyCard.listed(entry.get()).forEach(output::accept)))
                .build();
    }
}
