package com.universium.additum;

import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;

/** Sounds of what a player does with a companion, played by the server so that everyone nearby hears them. */
final class PetSounds {
    private static final Logger LOG = LogUtils.getLogger();
    /** A modified client may ask as often as it likes; others hear it at most this often (ticks). */
    private static final int PAUSE = 10;
    private static final Map<UUID, Long> LAST = new HashMap<>();

    /** Server side. */
    static void play(Player player, Companion companion, String key, double x, double y, double z) {
        Companion.Sound sound = companion.sounds.get(key);
        if (sound == null) return;
        long now = player.level().getGameTime();
        Long last = LAST.get(player.getUUID());
        if (last != null && now >= last && now - last < PAUSE) return;
        LAST.put(player.getUUID(), now);
        player.level().playSound(null, x, y, z, event(sound), SoundSource.NEUTRAL, sound.volume, sound.pitch);
    }

    static SoundEvent event(Companion.Sound sound) {
        return SoundEvent.createVariableRangeEvent(Identifier.parse(sound.sound));
    }

    /** A mistyped id would otherwise only show as a pet that is invisible or silent. */
    static void warnUnknown(ServerAboutToStartEvent event) {
        for (Companion companion : Definitions.local().companions) {
            if (companion.entity != null
                    && BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(companion.entity)).isEmpty()) {
                LOG.warn("Additum: {}: there is no entity {}", companion.id, companion.entity);
            }
            if (companion.block != null
                    && BuiltInRegistries.BLOCK.getOptional(Identifier.parse(companion.block)).isEmpty()
                    && BuiltInRegistries.ITEM.getOptional(Identifier.parse(companion.block)).isEmpty()) {
                LOG.warn("Additum: {}: there is no block or item {}", companion.id, companion.block);
            }
            for (Companion.Click click : companion.clicks.values()) {
                if ("give".equals(click.action)
                        && BuiltInRegistries.ITEM.getOptional(Identifier.parse(click.item)).isEmpty()) {
                    LOG.warn("Additum: {}: there is no item {}", companion.id, click.item);
                }
                if ("effect".equals(click.action)
                        && BuiltInRegistries.MOB_EFFECT.getOptional(Identifier.parse(click.effect)).isEmpty()) {
                    LOG.warn("Additum: {}: there is no effect {}", companion.id, click.effect);
                }
            }
            companion.sounds.forEach((key, sound) -> {
                if (BuiltInRegistries.SOUND_EVENT.getOptional(Identifier.parse(sound.sound)).isEmpty()) {
                    LOG.warn("Additum: {}: sound \"{}\" is not a registered sound: {}",
                            companion.id, key, sound.sound);
                }
            });
        }
    }
}
