package com.universium.astraporta.ui;

import com.universium.astraporta.AstraPorta;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** What a player may see of a gate, sent to their screen. */
public record GateViewPayload(CompoundTag data) implements CustomPacketPayload {
    public static final Type<GateViewPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, "view"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GateViewPayload> CODEC =
            ByteBufCodecs.COMPOUND_TAG.map(GateViewPayload::new, GateViewPayload::data).cast();

    @Override
    public Type<GateViewPayload> type() {
        return TYPE;
    }
}
