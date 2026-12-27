package com.universium.astrafabrica.motion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.universium.astrafabrica.core.Sweep;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import org.jspecify.annotations.Nullable;

/**
 * A turn about a hinge: the middle of the block at {@code hinge}, along {@code axis} by the right-hand rule, so many
 * quarters.
 */
public record Turn(BlockPos hinge, Direction axis, int quarters) {
    static final Codec<Turn> CODEC = RecordCodecBuilder.create(turn -> turn.group(
            BlockPos.CODEC.fieldOf("hinge").forGetter(Turn::hinge),
            Direction.CODEC.fieldOf("axis").forGetter(Turn::axis),
            Codec.INT.fieldOf("quarters").forGetter(Turn::quarters)).apply(turn, Turn::new));

    /** Properties that say nothing about which way a block points. */
    private static final Set<Property<?>> UNTURNED = Set.of(BlockStateProperties.LIT, BlockStateProperties.POWERED,
            BlockStateProperties.PERSISTENT, BlockStateProperties.DISTANCE, BlockStateProperties.WATERLOGGED,
            BlockStateProperties.SNOWY);

    Turn back() {
        return new Turn(hinge, axis, 4 - quarters);
    }

    private static Vec3i turned(Vec3i at, Direction axis, int quarters) {
        Vec3i about = axis.getUnitVec3i();
        Vec3i now = at;
        for (int i = 0; i < quarters % 4; i++) {
            now = about.multiply(dot(about, now)).offset(about.cross(now));
        }
        return now;
    }

    private static int dot(Vec3i one, Vec3i other) {
        return one.getX() * other.getX() + one.getY() * other.getY() + one.getZ() * other.getZ();
    }

    private static Direction turned(Direction way, Direction axis, int quarters) {
        Vec3i to = turned(way.getUnitVec3i(), axis, quarters);
        return Direction.getApproximateNearest(to.getX(), to.getY(), to.getZ());
    }

    /** Where a place of the closed group is after the turn. */
    BlockPos of(BlockPos pos) {
        return hinge.offset(turned(pos.subtract(hinge), axis, quarters));
    }

    /** The two ways across the axis, from the first of which a turn goes to the second. */
    private Vec3i[] across() {
        Vec3i first = switch (axis.getAxis()) {
            case X -> new Vec3i(0, 1, 0);
            case Y -> new Vec3i(0, 0, 1);
            case Z -> new Vec3i(1, 0, 0);
        };
        return new Vec3i[] {first, axis.getUnitVec3i().cross(first)};
    }

    /** How far from the hinge a closed place is, across the axis. */
    int radius(BlockPos pos) {
        Vec3i from = pos.subtract(hinge);
        Vec3i[] across = across();
        return Math.max(Math.abs(dot(from, across[0])), Math.abs(dot(from, across[1])));
    }

    /** The one of the places beside each other along the axis that is level with the hinge. */
    BlockPos level(BlockPos pos) {
        Vec3i about = axis.getUnitVec3i();
        return pos.immutable().subtract(about.multiply(dot(pos.subtract(hinge), about)));
    }

    /** The places the block of a closed place passes through. */
    List<BlockPos> path(BlockPos pos) {
        Vec3i from = pos.subtract(hinge);
        Vec3i[] across = across();
        BlockPos base = hinge.offset(axis.getUnitVec3i().multiply(dot(from, axis.getUnitVec3i())));
        return Sweep.path(new Sweep.Cell(dot(from, across[0]), dot(from, across[1])), quarters == 3 ? -1 : quarters)
                .stream()
                .map(cell -> base.offset(across[0].multiply(cell.u())).offset(across[1].multiply(cell.w())))
                .toList();
    }

    /** The block as the turn leaves it, or null when it has no such form or could not come back from it. */
    @Nullable BlockState of(BlockState state) {
        BlockState turned = form(state);
        return turned != null && state == back().form(turned) ? turned : null;
    }

    private @Nullable BlockState form(BlockState state) {
        if (axis.getAxis() == Direction.Axis.Y) {
            Rotation by = quarters == 2 ? Rotation.CLOCKWISE_180
                    : (axis == Direction.UP) == (quarters == 1) ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90;
            return state.rotate(by);
        }
        if (state.getBlock() instanceof StairBlock) {
            return stair(state);
        }
        BlockState turned = state;
        for (Property<?> property : state.getProperties()) {
            if (property == BlockStateProperties.AXIS) {
                Direction.Axis was = state.getValue(BlockStateProperties.AXIS);
                turned = turned.setValue(BlockStateProperties.AXIS,
                        turned(Direction.get(Direction.AxisDirection.POSITIVE, was), axis, quarters).getAxis());
            } else if (property == BlockStateProperties.FACING
                    || property == BlockStateProperties.HORIZONTAL_FACING) {
                @SuppressWarnings("unchecked")
                var facing = (net.minecraft.world.level.block.state.properties.EnumProperty<Direction>) property;
                Direction to = turned(state.getValue(facing), axis, quarters);
                if (!facing.getPossibleValues().contains(to)) {
                    return null;
                }
                turned = turned.setValue(facing, to);
            } else if (property == SlabBlock.TYPE) {
                SlabType type = state.getValue(SlabBlock.TYPE);
                if (type != SlabType.DOUBLE) {
                    if (quarters != 2) {
                        return null;
                    }
                    turned = turned.setValue(SlabBlock.TYPE, type == SlabType.TOP ? SlabType.BOTTOM : SlabType.TOP);
                }
            } else if (!UNTURNED.contains(property)) {
                return null;
            }
        }
        return turned;
    }

    /** A straight stair is two solid sides, one up or down and one level; they must stay so. */
    private @Nullable BlockState stair(BlockState state) {
        if (state.getValue(StairBlock.SHAPE) != StairsShape.STRAIGHT) {
            return null;
        }
        Direction one = turned(state.getValue(StairBlock.FACING), axis, quarters);
        Direction two = turned(state.getValue(StairBlock.HALF) == Half.BOTTOM ? Direction.DOWN : Direction.UP, axis,
                quarters);
        if (one.getAxis().isVertical() == two.getAxis().isVertical()) {
            return null;
        }
        Direction upright = one.getAxis().isVertical() ? one : two;
        Direction level = upright == one ? two : one;
        return state.setValue(StairBlock.FACING, level)
                .setValue(StairBlock.HALF, upright == Direction.DOWN ? Half.BOTTOM : Half.TOP);
    }
}
