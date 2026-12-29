package com.universium.astranavis.ship;

import com.universium.astranavis.Content;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * How a ship is doing, sent twice a second to whoever sits at its helm. Speed is in blocks a second, power by the
 * second, weight and strength in newtons, charge from 0 to 1, air as the holders that run out of all of them.
 */
public record ShipStatus(int entity, float speed, float energy, float storage, float made, float used, float weight,
                         float upright, float lift, float shield, float shieldCapacity, float charge, int lost,
                         int airOn, int airAll, int group, int flight1, int flight2, int flight3,
                         int bullets, int auto) implements CustomPacketPayload {
    public static final Type<ShipStatus> TYPE = new Type<>(Content.id("ship_status"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShipStatus> CODEC =
            StreamCodec.of((buffer, status) -> status.write(buffer), ShipStatus::read);

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(entity);
        for (float value : new float[] {speed, energy, storage, made, used, weight, upright, lift, shield,
                shieldCapacity, charge}) {
            buffer.writeFloat(value);
        }
        buffer.writeVarInt(lost);
        buffer.writeVarInt(airOn);
        buffer.writeVarInt(airAll);
        buffer.writeVarInt(group);
        buffer.writeVarInt(flight1);
        buffer.writeVarInt(flight2);
        buffer.writeVarInt(flight3);
        buffer.writeVarInt(bullets);
        buffer.writeVarInt(auto);
    }

    private static ShipStatus read(RegistryFriendlyByteBuf buffer) {
        return new ShipStatus(buffer.readVarInt(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(),
                buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(),
                buffer.readFloat(), buffer.readFloat(), buffer.readFloat(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
    }

    @Override
    public Type<ShipStatus> type() {
        return TYPE;
    }
}
