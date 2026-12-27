package com.universium.astranavis.neoforge.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.universium.astranavis.ship.Shipyard;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** At every click the game asks whether a window is still good; for a block of a flying ship the ship answers. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class MenuClickMixin {
    @WrapOperation(method = {"handleContainerClick", "handleContainerButtonClick", "handlePlaceRecipe"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;stillValid(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean astranavis$aboard(AbstractContainerMenu menu, Player player, Operation<Boolean> original) {
        return Shipyard.stillValid(menu, player, () -> original.call(menu, player));
    }
}
