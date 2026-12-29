package com.universium.astraporta.block;

import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.util.RandomSource;
import net.minecraft.core.particles.ParticleTypes;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.gate.GeneratedRules;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A construction block of a gate: frame, node or interface, and the base of the Core. It has no logic of its own; it
 * can borrow the look of another full block, which Astra Fabrica does for blocks in its camouflage tag.
 */
public class GateBlock extends BaseEntityBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    /** The real light of a connected gate. */
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);

    public GateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(LIGHT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, LIGHT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CamoEntity(pos, state);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(ACTIVE) && random.nextInt(4) == 0 && level.getBlockEntity(pos) instanceof CamoEntity camo
                && camo.appearance() != null && camo.appearance().particles()) {
            level.addParticle(ParticleTypes.PORTAL, pos.getX() + random.nextDouble(), pos.getY() + 1.1,
                    pos.getZ() + random.nextDouble(), 0, -0.3, 0);
        }
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /**
     * Astra Fabrica asks before it changes a look. A gate block remembers two, so it takes the change itself and
     * answers no: with glowstone dust in the other hand the look in the hand is the one of the active gate, and
     * sneaking takes both off. For any other block the answer is yes.
     */
    public static boolean disguise(ServerLevel level, BlockPos pos, ServerPlayer player) {
        if (!(level.getBlockEntity(pos) instanceof CamoEntity camo)) {
            return true;
        }
        if (!locked(level, pos, player)) {
            if (player.isShiftKeyDown()) {
                camo.clearLooks();
            } else if (player.getMainHandItem().getItem() instanceof BlockItem item) {
                camo.look(player.getOffhandItem().is(Items.GLOWSTONE_DUST), item.getBlock().defaultBlockState());
            }
        }
        return false;
    }

    /** Sneaking with an empty hand gives the block its own look back. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof CamoEntity camo) {
            if (!level.isClientSide() && !locked(level, pos, player)) {
                camo.clearLooks();
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    private static boolean locked(Level level, BlockPos pos, Player player) {
        boolean locked = level instanceof ServerLevel server && GeneratedRules.unchangeable(server, pos);
        if (locked && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.translatable("astraporta.gate.locked"));
        }
        return locked;
    }

    /** The server's settings can make a gate of the world impossible to break. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return level instanceof ServerLevel server
                && GeneratedRules.unbreakable(server, pos, this instanceof CoreBlock)
                ? 0 : super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos,
                                               boolean movedByPiston) {
        GateRegistry.get(level.getServer()).connections(level.getServer()).recheck();
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }
}
