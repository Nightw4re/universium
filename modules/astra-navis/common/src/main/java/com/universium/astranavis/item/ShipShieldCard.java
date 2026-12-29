package com.universium.astranavis.item;

import com.universium.astrafabrica.shield.ShieldCard;
import net.minecraft.world.item.Item;

/**
 * A card for an energy shield of Astra Fabrica that makes it the shield of a large ship. On the ground it takes in as
 * much as a netherite capacity card does; aboard a ship the numbers are those of
 * {@code data/astrafabrica/ship_module/energy_shield/ship.json}.
 */
public class ShipShieldCard extends ShieldCard {
    public ShipShieldCard(Item.Properties properties) {
        super(properties, Raises.CAPACITY, 8);
    }
}
