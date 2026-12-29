package com.universium.astrafabrica.forge;

import com.mojang.authlib.GameProfile;
import com.universium.astrafabrica.motion.Claims;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.Result;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.level.BlockEvent;

final class ForgeClaims implements Claims.Loader {
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    /** Forge has no player for machines: one that hears nothing. It has no connection. */
    private static final class Actor extends ServerPlayer {
        Actor(ServerLevel level, GameProfile profile) {
            super(level.getServer(), level, profile, ClientInformation.createDefault());
        }

        @Override
        public void sendSystemMessage(Component message) {
        }

        @Override
        public void sendOverlayMessage(Component message) {
        }
    }

    @Override
    public ServerPlayer actor(ServerLevel level, GameProfile profile) {
        ServerPlayer actor = new Actor(level, profile);
        // Making a player hands it the advancements of its id; an owner who is online takes theirs back.
        var players = level.getServer().getPlayerList();
        ServerPlayer real = players.getPlayer(profile.id());
        if (real != null) {
            players.getPlayerAdvancements(real);
        }
        return actor;
    }

    @Override
    public boolean mayBreak(ServerLevel level, ServerPlayer actor, BlockPos pos, BlockState state) {
        BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(level, pos, state, actor, Result.DEFAULT);
        return !BlockEvent.BreakEvent.BUS.post(event) && !event.getResult().isDenied();
    }

    @Override
    public boolean mayPlace(ServerLevel level, ServerPlayer actor, BlockPos pos, BlockState next) {
        BlockSnapshot was = BlockSnapshot.create(level.dimension(), level, pos);
        BlockState before = level.getBlockState(pos);
        level.setBlock(pos, next, QUIET);
        try {
            return !ForgeEventFactory.onBlockPlace(actor, was, Direction.UP);
        } finally {
            level.setBlock(pos, before, QUIET);
        }
    }
}
