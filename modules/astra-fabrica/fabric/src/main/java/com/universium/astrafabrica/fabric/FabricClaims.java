package com.universium.astrafabrica.fabric;

import com.mojang.authlib.GameProfile;
import com.universium.astrafabrica.motion.Claims;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Fabric tells of breaking only, so a place is asked about as breaking there would be. A mod that protects placing and
 * not breaking is not heard.
 */
final class FabricClaims implements Claims.Loader {
    @Override
    public ServerPlayer actor(ServerLevel level, GameProfile profile) {
        return FakePlayer.get(level, profile);
    }

    @Override
    public boolean mayBreak(ServerLevel level, ServerPlayer actor, BlockPos pos, BlockState state) {
        return PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, actor, pos, state,
                level.getBlockEntity(pos));
    }

    @Override
    public boolean mayPlace(ServerLevel level, ServerPlayer actor, BlockPos pos, BlockState next) {
        return mayBreak(level, actor, pos, level.getBlockState(pos));
    }
}
