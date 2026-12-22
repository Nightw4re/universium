package com.universium.additum;

import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The one block of the mod; its block entity holds the item that says which model it shows. */
final class PlacedBlock extends BaseEntityBlock {
    static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty LIGHT = BlockStateProperties.LEVEL;
    static final BooleanProperty SOLID = BooleanProperty.create("solid");

    /** Set by the client, which has something to do for a placed model every tick; the server has not. */
    static BlockEntityTicker<PlacedBlockEntity> clientTicker;

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return level.isClientSide() ? createTickerHelper(type, AdditumMod.PLACED.get(), clientTicker) : null;
    }

    PlacedBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(LIGHT, 0)
                .setValue(SOLID, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIGHT, SOLID);
    }

    /** Faces whoever places it. */
    BlockState stateFor(BlockPlaceContext context, Place place) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(LIGHT, Math.max(0, Math.min(15, place.light))).setValue(SOLID, place.solid);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlacedBlockEntity(pos, state);
    }

    private static Definitions.Def definition(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PlacedBlockEntity placed ? placed.definition() : null;
    }

    /** The outline and collision box follow the model, up to one block wide and one and a half tall. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Definitions.Def def = definition(level, pos);
        float[] size = def == null || !(level.getBlockEntity(pos) instanceof PlacedBlockEntity placed)
                ? null : size(placed.definitions(), def);
        if (size == null) return Shapes.block();
        float scale = scale(def);
        boolean turned = state.getValue(FACING).getAxis() == Direction.Axis.X;
        double x = clamp((turned ? size[2] : size[0]) * scale, 1.0) / 2;
        double z = clamp((turned ? size[0] : size[2]) * scale, 1.0) / 2;
        return Shapes.box(0.5 - x, 0, 0.5 - z, 0.5 + x, clamp(size[1] * scale, 1.5), 0.5 + z);
    }

    /**
     * The size of what stands there, before scaling; null when unknown. Read from the registry for a look of the
     * game, so that the server and the client collide with the same box.
     */
    static float[] size(Definitions definitions, Definitions.Def def) {
        if (!(def.source() instanceof Companion c) || c.model != null) return definitions.sizes.get(def.name());
        if (c.entity == null) return new float[] {1, 1, 1};
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(c.entity)).orElse(null);
        if (type == null) return null;
        float age = c.baby ? 0.5f : 1;
        return new float[] {type.getWidth() * age, type.getHeight() * age, type.getWidth() * age};
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(SOLID) ? getShape(state, level, pos, context) : Shapes.empty();
    }

    static float scale(Definitions.Def def) {
        return def.place() == null || def.place().scale == null ? 1.0f : def.place().scale;
    }

    private static double clamp(double value, double max) {
        return Math.max(0.125, Math.min(max, value));
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        Definitions.Def def = definition(level, pos);
        float hardness = def == null || def.place() == null ? 1.0f : def.place().hardness;
        return hardness <= 0 ? 1.0f : player.getDestroySpeed(state, pos) / hardness / 30;
    }

    static SoundType sound(Place place) {
        return switch (place.sound) {
            case "wood" -> SoundType.WOOD;
            case "metal" -> SoundType.METAL;
            case "wool" -> SoundType.WOOL;
            case "glass" -> SoundType.GLASS;
            case "grass" -> SoundType.GRASS;
            default -> SoundType.STONE;
        };
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, Entity entity) {
        Definitions.Def def = definition(level, pos);
        return def == null || def.place() == null ? SoundType.STONE : sound(def.place());
    }

    /** Middle click. */
    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return level.getBlockEntity(pos) instanceof PlacedBlockEntity placed ? placed.stack().copy() : ItemStack.EMPTY;
    }
}
