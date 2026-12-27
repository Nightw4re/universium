package com.universium.astrafabrica.turret;

import net.minecraft.world.item.Item;

/**
 * A round for the bullet cannon. A plain item: bows, crossbows and dispensers know nothing of it.
 */
public class BulletItem extends Item {
    private final float damage;

    public BulletItem(Properties properties, float damage) {
        super(properties);
        this.damage = damage;
    }

    public float damage() {
        return damage;
    }
}
