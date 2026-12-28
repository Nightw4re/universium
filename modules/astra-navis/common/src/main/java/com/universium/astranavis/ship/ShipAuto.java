package com.universium.astranavis.ship;

import com.universium.astranavis.Content;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Asks for the autopilot. With {@link #CYCLE} a pilot passes from steering to holding, to landing and back; with
 * {@link #RECALL} whoever holds a ship compass calls that ship of theirs; with {@link #STOP} a pilot brings the ship
 * to a standstill.
 */
public record ShipAuto(int what) implements CustomPacketPayload {
    public static final int CYCLE = 0;
    public static final int RECALL = 1;
    public static final int STOP = 2;
    public static final Type<ShipAuto> TYPE = new Type<>(Content.id("ship_auto"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShipAuto> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, ShipAuto::what, ShipAuto::new);

    @Override
    public Type<ShipAuto> type() {
        return TYPE;
    }
}
