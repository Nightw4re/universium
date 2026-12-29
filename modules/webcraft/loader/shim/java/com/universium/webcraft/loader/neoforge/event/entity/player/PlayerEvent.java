package com.universium.webcraft.loader.neoforge.event.entity.player;

import com.universium.webcraft.loader.bus.api.Event;
import net.minecraft.world.entity.player.Player;

public abstract class PlayerEvent extends Event {
    private final Player entity;

    PlayerEvent(Player entity) {
        this.entity = entity;
    }

    public Player getEntity() {
        return entity;
    }

    public static final class PlayerLoggedInEvent extends PlayerEvent {
        public PlayerLoggedInEvent(Player entity) {
            super(entity);
        }
    }

    public static final class PlayerLoggedOutEvent extends PlayerEvent {
        public PlayerLoggedOutEvent(Player entity) {
            super(entity);
        }
    }
}
