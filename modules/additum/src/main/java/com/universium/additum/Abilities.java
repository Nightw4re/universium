package com.universium.additum;

import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What a companion lets its owner do while its item is in the inventory and switched on. A client only asks;
 * the server decides from its own definitions and the player's real inventory.
 */
final class Abilities {
    static final String ENDER_CHEST = "ender_chest";
    static final String CRAFTING = "crafting";
    static final List<String> ALL = List.of(ENDER_CHEST, CRAFTING);

    /** A key press: the player wants to use this ability. */
    record Use(String ability) implements CustomPacketPayload {
        static final Type<Use> TYPE = new Type<>(Identifier.fromNamespaceAndPath(AdditumMod.ID, "ability"));
        static final StreamCodec<FriendlyByteBuf, Use> CODEC = StreamCodec.of(
                (buffer, p) -> buffer.writeUtf(p.ability, 32), buffer -> new Use(buffer.readUtf(32)));

        @Override
        public Type<Use> type() {
            return TYPE;
        }
    }

    static void requested(Use payload, IPayloadContext context) {
        use(context.player(), payload.ability);
    }

    /** Server side. */
    static void use(Player player, String ability) {
        if (player.isSpectator() || !ALL.contains(ability)) return;
        Companion granting = granting(player, ability);
        if (granting == null) return;
        PetSounds.play(player, granting, "ability", player.getX(), player.getY(), player.getZ());
        if (ability.equals(ENDER_CHEST)) {
            openEnderChest(player);
        } else {
            openCrafting(player);
        }
    }

    static void openCrafting(Player player) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) ->
                // There is no crafting table block to stay close to.
                new CraftingMenu(id, inventory, ContainerLevelAccess.create(p.level(), p.blockPosition())) {
                    @Override
                    public boolean stillValid(Player viewer) {
                        return viewer.isAlive();
                    }
                }, Component.translatable("container.crafting")));
    }

    static void openEnderChest(Player player) {
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, p) -> ChestMenu.threeRows(id, inventory, p.getEnderChestInventory()),
                Component.translatable("container.enderchest")));
    }

    private static Companion granting(Player player, String ability) {
        for (Companion companion : Definitions.local().companions) {
            if (companion.abilities.contains(ability)
                    && player.getInventory().contains(stack -> GenericItem.active(stack, companion))) {
                return companion;
            }
        }
        return null;
    }
}
