package com.universium.astrafabrica.shield;

import net.minecraft.world.item.Item;

/** A card for an energy shield: it raises what the shield takes in or how fast it fills, or lets it take spells. */
public class ShieldCard extends Item {
    public enum Raises {
        CAPACITY, RECHARGE, SPELLS
    }

    private final Raises raises;
    private final int strength;

    /** @param strength how many times what a card of the first level adds */
    public ShieldCard(Properties properties, Raises raises, int strength) {
        super(properties);
        this.raises = raises;
        this.strength = strength;
    }

    public Raises raises() {
        return raises;
    }

    public int strength() {
        return strength;
    }
}
