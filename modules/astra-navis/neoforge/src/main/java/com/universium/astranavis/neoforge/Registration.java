package com.universium.astranavis.neoforge;

import com.universium.astranavis.fluid.ShipFluid;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.Registrar;
import com.universium.astranavis.Setup;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers through the deferred registers of NeoForge. */
final class Registration implements Registrar {
    private final Map<ResourceKey<?>, DeferredRegister<?>> registers = new LinkedHashMap<>();
    private final NeoFluids fluids = new NeoFluids();

    static void register(IEventBus modBus) {
        Registration registration = new Registration();
        registration.fluids.prepare(registration);
        Setup.register(registration);
        registration.registers.values().forEach(register -> register.register(modBus));
    }

    /** A fluid is made differently by each version of the loader, see {@link NeoFluids}. */
    @Override
    public Fluid fluid(ShipFluid kind, Supplier<Item> bucket) {
        return fluids.create(kind, bucket);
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
