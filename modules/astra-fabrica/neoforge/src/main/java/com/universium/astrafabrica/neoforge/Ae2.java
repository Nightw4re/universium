package com.universium.astrafabrica.neoforge;

import appeng.api.AECapabilities;
import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.fluid.Tanks;
import com.universium.astrafabrica.machine.MachineBlockEntity;
import com.universium.astrafabrica.machine.MachineKind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.jspecify.annotations.Nullable;

/**
 * Lets a pattern provider of Applied Energistics 2 hand a machine a whole batch at once. Only loaded when that mod is
 * there. The laboratory is left out: what it gives is drawn by chance, which no pattern can promise.
 */
final class Ae2 {
    private Ae2() {
    }

    static void register(RegisterCapabilitiesEvent event) {
        Content.machines.forEach((kind, type) -> {
            if (kind != MachineKind.LABORATORY) {
                event.registerBlockEntity(AECapabilities.CRAFTING_MACHINE, type.get(),
                        (machine, side) -> new Target(machine, side));
            }
        });
    }

    private record Target(MachineBlockEntity machine, @Nullable Direction side) implements ICraftingMachine {
        @Override
        public PatternContainerGroup getCraftingMachineInfo() {
            var block = machine.getBlockState().getBlock();
            return new PatternContainerGroup(AEItemKey.of(block), block.getName(), List.of());
        }

        @Override
        public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs, Direction from) {
            List<ItemStack> things = new ArrayList<>();
            List<Tanks.Held> fluids = new ArrayList<>();
            for (KeyCounter counter : inputs) {
                for (var entry : counter) {
                    long amount = entry.getLongValue();
                    if (amount > Integer.MAX_VALUE) {
                        return false;
                    }
                    if (entry.getKey() instanceof AEItemKey item) {
                        things.add(item.toStack((int) amount));
                    } else if (entry.getKey() instanceof AEFluidKey fluid) {
                        fluids.add(new Tanks.Held(fluid.getFluid(), (int) amount));
                    } else {
                        // Gases and the like: nothing here holds them.
                        return false;
                    }
                }
            }
            return machine.deliver(side != null ? side : from, things, fluids);
        }

        @Override
        public boolean acceptsPlans() {
            return true;
        }
    }
}
