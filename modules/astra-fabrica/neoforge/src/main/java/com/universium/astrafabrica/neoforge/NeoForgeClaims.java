package com.universium.astrafabrica.neoforge;

import com.mojang.authlib.GameProfile;
import com.universium.astrafabrica.motion.Claims;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

final class NeoForgeClaims implements Claims.Loader {
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    @Override
    public ServerPlayer actor(ServerLevel level, GameProfile profile) {
        return FakePlayerFactory.get(level, profile);
    }

    @Override
    public boolean mayBreak(ServerLevel level, ServerPlayer actor, BlockPos pos, BlockState state) {
        return !NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, actor)).isCanceled();
    }

    /** The event is told what was there and reads what is there, so the block is there while it is asked. */
    @Override
    public boolean mayPlace(ServerLevel level, ServerPlayer actor, BlockPos pos, BlockState next) {
        BlockSnapshot was = BlockSnapshot.create(level.dimension(), level, pos);
        BlockState before = level.getBlockState(pos);
        level.setBlock(pos, next, QUIET);
        try {
            return !EventHooks.onBlockPlace(actor, was, Direction.UP);
        } finally {
            level.setBlock(pos, before, QUIET);
        }
    }
}
