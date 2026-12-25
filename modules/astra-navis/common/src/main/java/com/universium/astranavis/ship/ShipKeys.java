package com.universium.astranavis.ship;

import com.universium.astranavis.Content;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Which of the mod's own keys a player at a helm holds, sent when that changes. */
public record ShipKeys(boolean fire, boolean travel) implements CustomPacketPayload {
    public static final ShipKeys NONE = new ShipKeys(false, false);
    public static final Type<ShipKeys> TYPE = new Type<>(Content.id("ship_keys"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShipKeys> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, ShipKeys::fire,
            ByteBufCodecs.BOOL, ShipKeys::travel, ShipKeys::new);

    @Override
    public Type<ShipKeys> type() {
        return TYPE;
    }
}
