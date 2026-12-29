package com.universium.astrafabrica.shield;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.core.Edges;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * What an emitter keeps besides what its state says: the shape picked for it, which goes with it when it is broken, and
 * until when it is down.
 */
public class ShieldBlockEntity extends BlockEntity {
    /** A block of the shape, from the emitter, and what was there. */
    public record Cell(BlockPos at, BlockState state) {
        static final Codec<Cell> CODEC = RecordCodecBuilder.create(cell -> cell.group(
                BlockPos.CODEC.fieldOf("at").forGetter(Cell::at),
                BlockState.CODEC.fieldOf("state").forGetter(Cell::state)).apply(cell, Cell::new));
    }

    /** Places for cards. */
    public static final int CARDS = 3;

    private static final Codec<List<Cell>> SHAPE = Cell.CODEC.listOf();

    private List<Cell> shape = List.of();
    private Set<Edges.Cell> cells = Set.of();
    private long downUntil;
    private long charge;
    /** Not kept: whether something ran into it since it was last drawn, and when that was. */
    private boolean hit;
    private long drawnAt;
    /** Not a container of the level: pipes and hoppers do not reach the cards. */
    private final SimpleContainer cards = new SimpleContainer(CARDS) {
        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            ShieldBlockEntity.this.setChanged();
        }
    };

    public ShieldBlockEntity(BlockPos pos, BlockState state) {
        super(Content.shield.get(), pos, state);
    }

    public List<Cell> shape() {
        return shape;
    }

    /** The places of the shape as they are from the emitter. */
    Set<Edges.Cell> cells() {
        return cells;
    }

    public void shape(List<Cell> now) {
        shape = List.copyOf(now);
        Set<Edges.Cell> made = new HashSet<>();
        shape.forEach(cell -> made.add(new Edges.Cell(cell.at().getX(), cell.at().getY(), cell.at().getZ())));
        cells = made;
        setChanged();
    }

    public Container cards() {
        return cards;
    }

    public static boolean isCard(ItemStack stack) {
        return stack.getItem() instanceof ShieldCard;
    }

    /** Whether it has the card that lets it take spells. */
    public boolean takesSpells() {
        return strength(ShieldCard.Raises.SPELLS) > 0;
    }

    /** The strength of all the cards of a kind together. */
    private int strength(ShieldCard.Raises raises) {
        int strength = 0;
        for (ItemStack stack : cards.getItems()) {
            if (stack.getItem() instanceof ShieldCard card && card.raises() == raises) {
                strength += card.strength();
            }
        }
        return strength;
    }

    /** What it takes in before it goes down. */
    public long capacity(Breathing breathing) {
        return breathing.shieldCharge(strength(ShieldCard.Raises.CAPACITY));
    }

    /** FE it takes into its charge each tick. */
    public long recharge(Breathing breathing) {
        return breathing.shieldRecharge(strength(ShieldCard.Raises.RECHARGE));
    }

    public long charge() {
        return charge;
    }

    public void charge(long now) {
        if (now != charge) {
            charge = now;
            setChanged();
        }
    }

    /** Takes a blow out of the charge; false when it is more than is there, which empties it. */
    boolean absorb(long blow) {
        boolean held = blow <= charge;
        charge(held ? charge - blow : 0);
        return held;
    }

    void hit() {
        hit = true;
    }

    /** Whether it is to be drawn now: in its turn when it is shown, after a blow when it is hidden. */
    boolean drawn(long time, boolean shown, int period) {
        boolean now = shown ? time % period == 0 || hit && time - drawnAt >= period / 2
                : hit && time - drawnAt >= period / 2;
        if (now) {
            hit = false;
            drawnAt = time;
        }
        return now;
    }

    /** The cards are not kept with the item of the emitter: they drop when it is gone. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropContents(level, pos, cards);
        }
    }

    long downUntil() {
        return downUntil;
    }

    void downUntil(long time) {
        downUntil = time;
        setChanged();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        shape(input.read("shape", SHAPE).orElse(List.of()));
        downUntil = input.getLongOr("down_until", 0);
        charge = input.getLongOr("charge", 0);
        NonNullList<ItemStack> kept = NonNullList.withSize(CARDS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, kept);
        for (int i = 0; i < CARDS; i++) {
            cards.getItems().set(i, kept.get(i));
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!shape.isEmpty()) {
            output.store("shape", SHAPE, shape);
        }
        output.putLong("down_until", downUntil);
        output.putLong("charge", charge);
        ContainerHelper.saveAllItems(output, cards.getItems());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        // Not for the item that breaking drops, whose loot table leaves this out: it is for who takes the block away
        // without breaking it, as a ship of Astra Navis going down does.
        if (!cards.isEmpty()) {
            components.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(cards.getItems()));
        }
        if (!shape.isEmpty() && level != null) {
            CompoundTag tag = new CompoundTag();
            tag.put("shape", SHAPE.encodeStart(level.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                    shape).getOrThrow());
            components.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        components.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(cards.getItems());
        CompoundTag tag = components.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (tag.contains("shape") && level != null) {
            SHAPE.parse(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), tag.get("shape"))
                    .result().ifPresent(this::shape);
        }
    }
}
