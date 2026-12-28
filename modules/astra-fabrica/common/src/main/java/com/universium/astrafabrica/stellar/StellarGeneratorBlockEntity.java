package com.universium.astrafabrica.stellar;

import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.world.item.crafting.RecipeManager;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.block.EnergyInterfaceBlockEntity;
import com.universium.astrafabrica.fluid.FluidStore;
import com.universium.astrafabrica.fluid.Tanks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Burns a bucket-sized charge of its fuel at a time. It takes a charge only when there is room for a tick of it, and
 * waits, without losing any, while what it made is not taken away.
 */
public class StellarGeneratorBlockEntity extends EnergyInterfaceBlockEntity implements FluidStore {
    public static final long BUFFER = 1_000_000;
    public static final int TANK = 8 * Tanks.BUCKET;

    private final Tanks tanks = new Tanks(1, 0, TANK, false, this::setChanged);
    /** FE a tick of the charge that burns, and the ticks left of it. */
    private int power;
    private int burning;

    public StellarGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(Content.stellarGenerator.get(), pos, state);
    }

    @Override
    public Tanks tanks() {
        return tanks;
    }

    @Override
    public long capacity() {
        return BUFFER;
    }

    public int burning() {
        return burning;
    }

    @Override
    public boolean accepts(@Nullable Direction side) {
        return false;
    }

    @Override
    public boolean gives(@Nullable Direction side) {
        return true;
    }

    void tick() {
        if (burning == 0) {
            light();
        }
        if (burning > 0 && stored() + power <= BUFFER) {
            burning--;
            insert(power);
            setChanged();
        }
        give();
    }

    /** A datapack reload brings a new manager, so what was kept for the old one goes with it. */
    private static final Map<RecipeManager, List<StellarFuel>> FUELS = new WeakHashMap<>();

    private static List<StellarFuel> fuels(RecipeManager manager) {
        return FUELS.computeIfAbsent(manager, key -> key.getRecipes().stream()
                .map(holder -> holder.value() instanceof StellarFuel one ? one : null)
                .filter(Objects::nonNull).toList());
    }

    private void light() {
        Tanks.Held held = tanks.held(0);
        if (held.isEmpty()) {
            return;
        }
        var fuel = fuels(((ServerLevel) level).getServer().getRecipeManager()).stream()
                .filter(one -> one.fluid().test(held.fluid()) && held.amount() >= one.fluid().amount())
                .findFirst().orElse(null);
        if (fuel == null || stored() + fuel.power() > BUFFER) {
            return;
        }
        tanks.take(0, held.fluid(), fuel.fluid().amount(), false);
        power = fuel.power();
        burning = fuel.time();
        setChanged();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        tanks.load(input);
        power = input.getIntOr("power", 0);
        burning = input.getIntOr("burning", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        tanks.save(output);
        output.putInt("power", power);
        output.putInt("burning", burning);
    }
}
