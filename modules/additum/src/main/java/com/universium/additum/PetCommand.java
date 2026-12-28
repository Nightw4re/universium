package com.universium.additum;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The player told a companion to stay or to come along. The companion only exists on the client, so the client says
 * where it stands; the server checks that the player has it and that the spot is near.
 */
record PetCommand(String companion, boolean stay, int pose, double x, double y, double z, float yaw)
        implements CustomPacketPayload {
    private static final double NEAR = 32;

    static final Type<PetCommand> TYPE = new Type<>(Identifier.fromNamespaceAndPath(AdditumMod.ID, "command"));
    static final StreamCodec<FriendlyByteBuf, PetCommand> CODEC = StreamCodec.of((buffer, c) -> {
        buffer.writeUtf(c.companion, 48);
        buffer.writeBoolean(c.stay);
        buffer.writeVarInt(c.pose);
        buffer.writeDouble(c.x);
        buffer.writeDouble(c.y);
        buffer.writeDouble(c.z);
        buffer.writeFloat(c.yaw);
    }, buffer -> new PetCommand(buffer.readUtf(48), buffer.readBoolean(), buffer.readVarInt(), buffer.readDouble(),
            buffer.readDouble(), buffer.readDouble(), buffer.readFloat()));

    @Override
    public Type<PetCommand> type() {
        return TYPE;
    }

    static void received(PetCommand command, IPayloadContext context) {
        command.apply(context.player());
    }

    /** Server side. */
    private void apply(Player player) {
        if (player.isSpectator()) return;
        for (Companion c : Definitions.local().companions) {
            if (!c.id.equals(companion) || !c.type.equals("follow") || !c.needsItem() || !c.commandable()) continue;
            ItemStack stack = GenericItem.find(player, c);
            if (stack.isEmpty()) return;
            if (stay) {
                int stages = c.animations == null ? 0 : c.animations.rest.size();
                // Written this way so that NaN is refused.
                if (!(player.distanceToSqr(x, y, z) <= NEAR * NEAR) || !Float.isFinite(yaw)
                        || pose < -1 || pose >= Math.max(1, stages)) {
                    return;
                }
                stack.set(AdditumMod.STAY.get(),
                        new Stay(player.level().dimension().identifier().toString(), x, y, z, yaw, pose));
            } else {
                stack.remove(AdditumMod.STAY.get());
            }
            PetSounds.play(player, c, stay ? "stay" : "follow", player.getX(), player.getY(), player.getZ());
            player.sendOverlayMessage(Component.translatableWithFallback(
                    "additum.companion." + (stay ? "stay" : "follow"), stay ? "%s waits here" : "%s follows",
                    stack.getHoverName()));
        }
    }
}
