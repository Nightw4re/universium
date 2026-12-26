package com.universium.astranavis.ship;

import com.universium.astranavis.Content;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Asks for the autopilot: with {@code recall} false a pilot passes from steering to holding, to landing and back;
 * with it true whoever holds a ship compass calls that ship of theirs.
 */
public record ShipAuto(boolean recall) implements CustomPacketPayload {
    public static final Type<ShipAuto> TYPE = new Type<>(Content.id("ship_auto"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShipAuto> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, ShipAuto::recall, ShipAuto::new);

    @Override
    public Type<ShipAuto> type() {
        return TYPE;
    }
}
