package com.universium.astrafabrica.forge;

import com.universium.astrafabrica.tech.TechnologyCard;
import java.util.EnumMap;
import com.universium.astrafabrica.fluid.AstraFluid;
import com.universium.astrafabrica.fluid.FluidKind;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.registries.ForgeRegistries;
import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.Registrar;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/** Registers through the deferred registers of Forge. */
final class Registration implements Registrar {
    private final Map<ResourceKey<?>, DeferredRegister<?>> registers = new LinkedHashMap<>();

    void register(BusGroup modBus) {
        registers.values().forEach(register -> register.register(modBus));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <R, T extends R> Supplier<T> add(ResourceKey<Registry<R>> registry, String name,
                                            Function<ResourceKey<R>, T> create) {
        DeferredRegister<R> register = (DeferredRegister<R>) registers.computeIfAbsent(registry,
                key -> DeferredRegister.create(registry, AstraFabrica.MOD_ID));
        ResourceKey<R> key = register.key(name);
        var holder = register.register(name, () -> create.apply(key));
        return holder::get;
    }

    private final Map<FluidKind, Supplier<FluidType>> types = new EnumMap<>(FluidKind.class);

    /** Made before the fluids that ask for them. */
    void fluidTypes() {
        for (FluidKind kind : FluidKind.values()) {
            types.put(kind, add(ForgeRegistries.Keys.FLUID_TYPES, kind.id, key -> new FluidType(
                    FluidType.Properties.create().descriptionId("fluid.astrafabrica." + kind.id))));
        }
    }

    /** The loader wants a kind of fluid named for every fluid that is not the game's own. */
    @Override
    public Fluid fluid(FluidKind kind, Supplier<Item> bucket) {
        Supplier<FluidType> type = types.get(kind);
        return new AstraFluid(kind, bucket) {
            @Override
            public FluidType getFluidType() {
                return type.get();
            }
        };
    }

    @Override
    public CreativeModeTab tab(Component title, Supplier<ItemStack> icon, List<Supplier<? extends Item>> items) {
        return CreativeModeTab.builder().title(title).icon(icon)
                .displayItems((parameters, output) -> items.forEach(entry -> TechnologyCard.listed(entry.get()).forEach(output::accept)))
                .build();
    }
}
