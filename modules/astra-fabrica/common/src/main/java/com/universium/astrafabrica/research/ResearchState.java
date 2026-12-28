package com.universium.astrafabrica.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * What a laboratory remembers, also as an item: the field chosen, the failures counted in each, what it has found and
 * the attempt under way with its result already drawn. The result is never told before the attempt is done.
 */
public record ResearchState(Optional<Identifier> field, Map<Identifier, Integer> failures, List<Identifier> known,
                            Optional<Attempt> attempt, boolean prototype) {
    /** One experiment: the key of the card, or of the prototype, when it will succeed; none when it will fail. */
    public record Attempt(UUID id, Identifier field, Optional<Identifier> card, int power, int time, int left,
                          boolean prototype) {
        static final Codec<Attempt> CODEC = RecordCodecBuilder.create(fields -> fields.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Attempt::id),
                Identifier.CODEC.fieldOf("field").forGetter(Attempt::field),
                Identifier.CODEC.optionalFieldOf("card").forGetter(Attempt::card),
                Codec.INT.fieldOf("power").forGetter(Attempt::power),
                Codec.INT.fieldOf("time").forGetter(Attempt::time),
                Codec.INT.fieldOf("left").forGetter(Attempt::left),
                Codec.BOOL.optionalFieldOf("prototype", false).forGetter(Attempt::prototype)
        ).apply(fields, Attempt::new));
    }

    public static final Codec<ResearchState> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Identifier.CODEC.optionalFieldOf("field").forGetter(ResearchState::field),
            Codec.unboundedMap(Identifier.CODEC, Codec.INT).optionalFieldOf("failures", Map.of())
                    .forGetter(ResearchState::failures),
            Identifier.CODEC.listOf().optionalFieldOf("known", List.of()).forGetter(ResearchState::known),
            Attempt.CODEC.optionalFieldOf("attempt").forGetter(ResearchState::attempt),
            Codec.BOOL.optionalFieldOf("prototype", false).forGetter(ResearchState::prototype)
    ).apply(fields, ResearchState::new));

    /** A client gets the item without what the attempt drew. */
    public static final StreamCodec<RegistryFriendlyByteBuf, ResearchState> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC).map(
            state -> state,
            state -> new ResearchState(state.field, state.failures, state.known, Optional.empty(), state.prototype));
}
