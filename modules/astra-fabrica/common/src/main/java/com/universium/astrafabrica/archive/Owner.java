package com.universium.astrafabrica.archive;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.scores.PlayerTeam;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** Who placed a block, by id and by the name teams go by. */
public record Owner(UUID id, String name) {
    public static final Codec<Owner> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Owner::id),
            Codec.STRING.fieldOf("name").forGetter(Owner::name)
    ).apply(fields, Owner::new));

    public static Owner of(Player player) {
        return new Owner(player.getUUID(), player.getScoreboardName());
    }

    /**
     * Whether an archive of this owner and sharing serves a user. One that nobody placed serves everybody; a machine
     * that nobody placed is served only by such a one and by public ones.
     */
    public static boolean serves(@Nullable Owner archive, Sharing sharing, @Nullable Owner user, Level level) {
        if (archive == null || sharing == Sharing.PUBLIC) {
            return true;
        }
        if (user == null) {
            return false;
        }
        if (user.id.equals(archive.id)) {
            return true;
        }
        if (sharing != Sharing.TEAM) {
            return false;
        }
        PlayerTeam team = level.getScoreboard().getPlayersTeam(archive.name);
        return team != null && team == level.getScoreboard().getPlayersTeam(user.name);
    }
}
