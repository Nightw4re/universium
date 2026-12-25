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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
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
 * can borrow the look of another full block.
 */
public class GateBlock extends BaseEntityBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final BooleanProperty CAMO = BooleanProperty.create("camo");
    /** The real light of a connected gate. */
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);

    public GateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(CAMO, false).setValue(LIGHT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, CAMO, LIGHT);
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
        return state.getValue(CAMO) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    /**
     * A full block in the hand lends its look; with glowstone dust in the other hand it lends the look of the active
     * gate.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(stack.getItem() instanceof BlockItem item)
                || !(level.getBlockEntity(pos) instanceof CamoEntity camo)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!lends(item.getBlock())) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        BlockState look = item.getBlock().defaultBlockState();
        boolean lit = player.getOffhandItem().is(Items.GLOWSTONE_DUST);
        if (!level.isClientSide() && !locked(level, pos, player)) {
            camo.look(lit, look);
        }
        return InteractionResult.SUCCESS;
    }

    /** Whether a gate block can borrow the look of this block: a full block that is not itself part of gates. */
    public static boolean lends(Block block) {
        BlockState look = block.defaultBlockState();
        return !(block instanceof GateBlock) && look.getRenderShape() == RenderShape.MODEL
                && look.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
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
