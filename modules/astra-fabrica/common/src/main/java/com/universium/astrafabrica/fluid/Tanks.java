package com.universium.astrafabrica.fluid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The tanks of one block, in thousandths of a bucket: first the ones that are filled from outside, then the ones only
 * emptied. A fluid is in at most one of the filled ones, so that one pipe cannot fill them all with the same.
 */
public final class Tanks {
    public static final int BUCKET = 1000;

    /** What one tank holds. */
    public record Held(Fluid fluid, int amount) {
        public static final Held NOTHING = new Held(Fluids.EMPTY, 0);
        public static final Codec<Held> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                BuiltInRegistries.FLUID.byNameCodec().fieldOf("fluid").forGetter(Held::fluid),
                Codec.intRange(0, 32_000).fieldOf("amount").forGetter(Held::amount)
        ).apply(fields, Held::new));

        public boolean isEmpty() {
            return amount <= 0 || fluid == Fluids.EMPTY;
        }
    }

    private final Held[] held;
    private final int capacity;
    private final int inputs;
    /** Whether what is filled in may also be taken out from outside, as of a tank that only stores. */
    private final boolean stores;
    private final Runnable changed;
    /** The only fluid the tank of a store takes, or empty for any. */
    private Fluid only = Fluids.EMPTY;

    public Tanks(int inputs, int outputs, int capacity, boolean stores, Runnable changed) {
        this.inputs = inputs;
        this.capacity = capacity;
        this.stores = stores;
        this.changed = changed;
        held = new Held[inputs + outputs];
        Arrays.fill(held, Held.NOTHING);
    }

    public int size() {
        return held.length;
    }

    public int inputs() {
        return inputs;
    }

    public int capacity() {
        return capacity;
    }

    public Held held(int tank) {
        return held[tank];
    }

    public Fluid only() {
        return only;
    }

    public void only(Fluid fluid) {
        only = fluid;
        changed.run();
    }

    public void set(int tank, Held what) {
        held[tank] = what.isEmpty() ? Held.NOTHING : what;
        changed.run();
    }

    public boolean takesIn(int tank, Fluid fluid) {
        if (tank >= inputs || fluid == Fluids.EMPTY || only != Fluids.EMPTY && only != fluid) {
            return false;
        }
        for (int i = 0; i < inputs; i++) {
            if (i != tank && !held[i].isEmpty() && held[i].fluid() == fluid) {
                return false;
            }
        }
        return held[tank].isEmpty() || held[tank].fluid() == fluid;
    }

    public boolean givesOut(int tank) {
        return stores || tank >= inputs;
    }

    /** Puts into one filled tank; tells how much went in, or would. */
    public int insert(int tank, Fluid fluid, int amount, boolean simulate) {
        if (!takesIn(tank, fluid)) {
            return 0;
        }
        int moved = Math.clamp(amount, 0, capacity - held[tank].amount());
        if (moved > 0 && !simulate) {
            set(tank, new Held(fluid, held[tank].amount() + moved));
        }
        return moved;
    }

    /** Takes out of one tank from outside; tells how much came out, or would. */
    public int extract(int tank, Fluid fluid, int amount, boolean simulate) {
        return givesOut(tank) ? take(tank, fluid, amount, simulate) : 0;
    }

    /** As {@link #extract}, of any tank: for the block itself and for a bucket in the hand. */
    public int take(int tank, Fluid fluid, int amount, boolean simulate) {
        if (held[tank].isEmpty() || held[tank].fluid() != fluid) {
            return 0;
        }
        int moved = Math.clamp(amount, 0, held[tank].amount());
        if (moved > 0 && !simulate) {
            set(tank, new Held(fluid, held[tank].amount() - moved));
        }
        return moved;
    }

    /** Into whichever filled tank takes it. */
    public int fill(Fluid fluid, int amount, boolean simulate) {
        for (int i = 0; i < inputs; i++) {
            int moved = insert(i, fluid, amount, simulate);
            if (moved > 0) {
                return moved;
            }
        }
        return 0;
    }

    /**
     * A bucket used on the block: a full one is emptied into the tanks, an empty one is filled from what was made and,
     * when there is nothing, from what was put in, so that a wrong fluid comes out again.
     */
    public boolean bucket(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof BucketItem bucket)) {
            return false;
        }
        Fluid carried = bucket.getContent();
        if (carried != Fluids.EMPTY) {
            if (fill(carried, BUCKET, true) == BUCKET) {
                fill(carried, BUCKET, false);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
            }
            return true;
        }
        for (int step = 0; step < held.length; step++) {
            // The outputs first.
            int tank = (inputs + step) % held.length;
            Held there = held[tank];
            if (there.amount() >= BUCKET && Buckets.of(there.fluid()) != Items.AIR) {
                take(tank, there.fluid(), BUCKET, false);
                player.setItemInHand(hand,
                        ItemUtils.createFilledResult(stack, player, new ItemStack(Buckets.of(there.fluid()))));
                break;
            }
        }
        return true;
    }

    /** All that is held, to take back an exchange that was not committed. */
    public List<Held> snapshot() {
        return List.of(held);
    }

    public void restore(List<Held> before) {
        for (int i = 0; i < held.length; i++) {
            held[i] = before.get(i);
        }
        changed.run();
    }

    public void load(ValueInput input) {
        Arrays.fill(held, Held.NOTHING);
        List<Held> saved = input.read("tanks", Held.CODEC.listOf()).orElse(List.of());
        for (int i = 0; i < Math.min(saved.size(), held.length); i++) {
            held[i] = saved.get(i);
        }
        only = input.read("only", BuiltInRegistries.FLUID.byNameCodec()).orElse(Fluids.EMPTY);
    }

    public void save(ValueOutput output) {
        if (held.length > 0) {
            output.store("tanks", Held.CODEC.listOf(), new ArrayList<>(snapshot()));
        }
        if (only != Fluids.EMPTY) {
            output.store("only", BuiltInRegistries.FLUID.byNameCodec(), only);
        }
    }
}
