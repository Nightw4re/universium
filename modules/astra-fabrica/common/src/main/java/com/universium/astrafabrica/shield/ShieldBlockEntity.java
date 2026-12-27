package com.universium.astrafabrica.shield;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.core.Edges;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.component.CustomData;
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

    private static final Codec<List<Cell>> SHAPE = Cell.CODEC.listOf();

    private List<Cell> shape = List.of();
    private Set<Edges.Cell> cells = Set.of();
    private long downUntil;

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
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!shape.isEmpty()) {
            output.store("shape", SHAPE, shape);
        }
        output.putLong("down_until", downUntil);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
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
        CompoundTag tag = components.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (tag.contains("shape") && level != null) {
            SHAPE.parse(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), tag.get("shape"))
                    .result().ifPresent(this::shape);
        }
    }
}
