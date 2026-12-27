package com.universium.astranavis.neoforge.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.universium.astranavis.ship.Shipyard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Each tick the game asks whether a window is still good; for a block of a flying ship the ship answers. */
@Mixin(ServerPlayer.class)
abstract class MenuPlayerMixin {
    @WrapOperation(method = {"tick", "doTick"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;stillValid(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean astranavis$aboard(AbstractContainerMenu menu, Player player, Operation<Boolean> original) {
        return Shipyard.stillValid(menu, player, () -> original.call(menu, player));
    }
}
