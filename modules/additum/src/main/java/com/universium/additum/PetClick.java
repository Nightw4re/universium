package com.universium.additum;

import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A player clicked a companion with an empty hand. The client only says which one; what happens, whether this player
 * may, and how long they have to wait is decided by the server from its own definitions.
 */
record PetClick(UUID owner, String companion, String keys) implements CustomPacketPayload {
    static final Type<PetClick> TYPE = new Type<>(Identifier.fromNamespaceAndPath(AdditumMod.ID, "click"));
    static final StreamCodec<FriendlyByteBuf, PetClick> CODEC = StreamCodec.of((buffer, c) -> {
        buffer.writeUUID(c.owner);
        buffer.writeUtf(c.companion, 48);
        buffer.writeUtf(c.keys, 32);
    }, buffer -> new PetClick(buffer.readUUID(), buffer.readUtf(48), buffer.readUtf(32)));

    /** How far from where the pet should be the clicking player may stand. */
    private static final double REACH = 6;
    private static final Cooldowns COOLDOWNS = new Cooldowns();

    @Override
    public Type<PetClick> type() {
        return TYPE;
    }

    static void stopped(ServerStoppedEvent event) {
        COOLDOWNS.clear();
    }

    static void received(PetClick click, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) click.apply(player);
    }

    private void apply(ServerPlayer clicker) {
        if (clicker.isSpectator() || !clicker.isAlive() || !clicker.getMainHandItem().isEmpty()) return;
        ServerPlayer keeper = clicker.level().getServer().getPlayerList().getPlayer(owner);
        if (keeper == null || keeper.level() != clicker.level() || keeper.isSpectator() || keeper.isInvisible()) return;
        for (Companion c : Definitions.local().companions) {
            if (!c.id.equals(companion) || !c.type.equals("follow") || !c.needsItem() || !Bonuses.has(keeper, c)) {
                continue;
            }
            Companion.Click does = c.onClick(keys);
            if (!does.reward() || keeper != clicker && !does.anyone) return;
            ItemStack stack = GenericItem.find(keeper, c);
            if (!near(clicker, keeper, c, stack.get(AdditumMod.STAY.get()))) return;
            long now = clicker.level().getServer().getTickCount();
            // Both clicks of a pet doing the same thing share one wait, or the second would be a way around it.
            String kind = c.id + "/" + does.action + "/" + does.item + "/" + does.effect;
            long left = COOLDOWNS.left(clicker.getUUID(), kind, now);
            if (left > 0) {
                clicker.sendOverlayMessage(Component.translatableWithFallback("additum.companion.wait",
                        "%s: ready in %s s", stack.getHoverName(), (left + 19) / 20));
                return;
            }
            if (perform(clicker, does)) {
                COOLDOWNS.start(clicker.getUUID(), kind, now, does.cooldown);
                PetSounds.play(clicker, c, "ability", clicker.getX(), clicker.getY(), clicker.getZ());
            }
            return;
        }
    }

    /** Only the owner's client moves a pet, so the server knows where it should be, not exactly where it is. */
    private static boolean near(Player clicker, Player keeper, Companion c, Stay stay) {
        if (stay != null && stay.dimension().equals(clicker.level().dimension().identifier().toString())) {
            return clicker.distanceToSqr(stay.x(), stay.y(), stay.z()) <= REACH * REACH;
        }
        double limit = REACH + c.follow.distance;
        return clicker.distanceToSqr(keeper) <= limit * limit;
    }

    private static boolean perform(ServerPlayer player, Companion.Click click) {
        if (click.action.equals("ender_chest")) {
            // Always the clicker's own chest, never the owner's.
            Abilities.openEnderChest(player);
            return true;
        }
        if (click.action.equals("crafting")) {
            Abilities.openCrafting(player);
            return true;
        }
        if (click.action.equals("effect")) {
            var effect = BuiltInRegistries.MOB_EFFECT.get(Identifier.parse(click.effect)).orElse(null);
            if (effect == null) return false;
            player.addEffect(new MobEffectInstance(effect, Math.round(click.seconds * 20), click.amplifier));
            return true;
        }
        var item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(click.item)).orElse(null);
        if (item == null) return false;
        ItemStack gift = new ItemStack(item, click.count);
        if (!player.getInventory().add(gift)) player.spawnAtLocation(player.level(), gift);
        return true;
    }
}
